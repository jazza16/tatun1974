package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.util.Base64
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.local.AppDatabase
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.DocumentSettingsRepository
import com.example.model.AirQuality
import com.example.model.CitizenDisasterReport
import com.example.model.CurrentWeather
import com.example.model.DocumentSettings
import com.example.model.MarineWeather
import com.example.model.MukomukoDistricts
import com.example.model.WeatherFullReport
import com.example.ui.components.DisasterChartCategory
import com.example.ui.components.MonthlyDisasterSummary
import com.example.ui.components.PieSliceData
import com.example.ui.components.buildBmkgForecastRows
import com.example.ui.components.buildMonthlyDisasterSummaries
import com.example.ui.components.buildPieSlices
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Helper untuk mengekspor laporan bencana warga dan statistik bulanan ke format PDF dan CSV.
 * Digunakan oleh Petugas Pusdalops BPBD Kabupaten Mukomuko untuk arsip digital,
 * lampiran laporan resmi harian, dan analisis data spreadsheet (Excel).
 */
object ReportExporter {

    const val A4_PAGE_WIDTH = 595
    const val A4_PAGE_HEIGHT = 842
    const val STANDARD_MARGIN = 36f
    const val STANDARD_CONTENT_WIDTH = A4_PAGE_WIDTH - (STANDARD_MARGIN * 2f)
    const val A4_CENTER_X = A4_PAGE_WIDTH / 2f

    @Volatile
    private var cachedMukomukoLogo: Bitmap? = null

    @Volatile
    private var cachedBpbdLogo: Bitmap? = null

    private fun getExportCacheDir(context: Context): File {
        return File(context.cacheDir, "exported_reports").apply {
            if (!exists()) mkdirs()
        }
    }

    private fun sanitizeCsvCell(raw: String?): String {
        val cleaned = (raw ?: "").replace("\r", " ").replace("\n", " ").trim()
        val formulaSafe = if (cleaned.isNotEmpty() && cleaned[0] in charArrayOf('=', '+', '-', '@', '\t')) {
            "'$cleaned"
        } else {
            cleaned
        }
        val escaped = formulaSafe.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    /**
     * Memuat dan membersihkan background pada Logo Kabupaten Mukomuko (perisai) atau Logo BPBD (lingkaran)
     * sehingga 100% transparan (ARGB_8888 tanpa background warna/kotak apapun) serta di-crop tepat
     * pada batas tepi logo agar ukurannya proporsional dan sejajar saat digambar di kop surat.
     */
    fun getCleanTransparentLogo(context: Context, isMukomukoShield: Boolean): Bitmap? {
        if (isMukomukoShield) {
            cachedMukomukoLogo?.let { return it }
        } else {
            cachedBpbdLogo?.let { return it }
        }

        return try {
            val resId = if (isMukomukoShield) {
                com.example.R.drawable.ic_mukomuko_logo
            } else {
                com.example.R.drawable.ic_bpbd_mukomuko_circle
            }
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val src = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
            val w = src.width
            val h = src.height
            val pixels = IntArray(w * h)
            src.getPixels(pixels, 0, w, 0, 0, w, h)

            val visited = BooleanArray(w * h)
            val queue = IntArray(w * h)
            var head = 0
            var tail = 0

            fun enqueue(x: Int, y: Int) {
                val idx = y * w + x
                if (!visited[idx]) {
                    visited[idx] = true
                    queue[tail++] = idx
                }
            }

            for (x in 0 until w) {
                enqueue(x, 0)
                enqueue(x, h - 1)
            }
            for (y in 0 until h) {
                enqueue(0, y)
                enqueue(w - 1, y)
            }

            fun isBackgroundPixel(color: Int): Boolean {
                val a = (color ushr 24) and 0xFF
                if (a < 30) return true
                val r = (color ushr 16) and 0xFF
                val g = (color ushr 8) and 0xFF
                val b = color and 0xFF
                return if (isMukomukoShield) {
                    // Menghapus background luar di sekitar garis tepi hitam perisai Kab. Mukomuko
                    (r + g + b) > 260 && abs(r - g) < 28 && abs(g - b) < 28
                } else {
                    // Menghapus background luar di sekitar cincin gelap luar lingkaran BPBD
                    r > 195 && g > 195 && b > 195
                }
            }

            while (head < tail) {
                val idx = queue[head++]
                val color = pixels[idx]
                if (isBackgroundPixel(color)) {
                    pixels[idx] = Color.TRANSPARENT
                    val x = idx % w
                    val y = idx / w
                    if (x > 0) enqueue(x - 1, y)
                    if (x < w - 1) enqueue(x + 1, y)
                    if (y > 0) enqueue(x, y - 1)
                    if (y < h - 1) enqueue(x, y + 1)
                }
            }

            // Haluskan piksel tepi luar yang berbatasan langsung dengan area transparan
            for (y in 1 until h - 1) {
                for (x in 1 until w - 1) {
                    val idx = y * w + x
                    if (pixels[idx] != Color.TRANSPARENT && isBackgroundPixel(pixels[idx])) {
                        if (pixels[idx - 1] == Color.TRANSPARENT ||
                            pixels[idx + 1] == Color.TRANSPARENT ||
                            pixels[idx - w] == Color.TRANSPARENT ||
                            pixels[idx + w] == Color.TRANSPARENT
                        ) {
                            pixels[idx] = Color.TRANSPARENT
                        }
                    }
                }
            }

            // Cari bounding box ketat dari piksel non-transparan agar rasio aspek logo akurat
            var minX = w
            var minY = h
            var maxX = 0
            var maxY = 0
            for (y in 0 until h) {
                for (x in 0 until w) {
                    val alpha = (pixels[y * w + x] ushr 24) and 0xFF
                    if (alpha > 16) {
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                        if (y < minY) minY = y
                        if (y > maxY) maxY = y
                    }
                }
            }

            val cleanedFull = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            cleanedFull.setPixels(pixels, 0, w, 0, 0, w, h)

            val trimmed = if (maxX > minX && maxY > minY) {
                Bitmap.createBitmap(
                    cleanedFull,
                    minX,
                    minY,
                    (maxX - minX + 1).coerceAtLeast(1),
                    (maxY - minY + 1).coerceAtLeast(1)
                )
            } else {
                cleanedFull
            }

            if (isMukomukoShield) {
                cachedMukomukoLogo = trimmed
            } else {
                cachedBpbdLogo = trimmed
            }
            trimmed
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Menghasilkan Data URI Base64 PNG transparan (`data:image/png;base64,...`)
     * untuk digunakan pada kop surat HTML cetak PDF (`PdfGenerator`).
     */
    fun getCleanLogoDataUri(context: Context, isMukomukoShield: Boolean): String {
        return try {
            val bmp = getCleanTransparentLogo(context, isMukomukoShield) ?: return ""
            val baos = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, baos)
            val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            "data:image/png;base64,$base64"
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Mengembalikan 4 baris teks Kop Surat Standar Resmi SIPAGAR KITA
     * (mengacu pada format baku Kop Surat Tugas Relawan).
     */
    fun buildStandardKopLines(documentSettings: DocumentSettings? = null): List<String> {
        val settings = (documentSettings ?: DocumentSettings()).clamped()
        return listOf(
            settings.kopHeaderLine1,
            settings.kopHeaderLine2,
            settings.kopHeaderLine3,
            settings.kopAddressLine
        )
    }

    /**
     * Membentuk Kop Surat Standar dalam format teks biasa (untuk ekspor teks / berbagi dokumen non-PDF).
     */
    fun buildStandardKopPlainText(documentSettings: DocumentSettings? = null): String {
        val lines = buildStandardKopLines(documentSettings)
        return buildString {
            lines.forEach { appendLine(it) }
            appendLine("================================================================")
        }
    }

    /**
     * Menulis 4 baris Kop Surat Standar Resmi ke bagian paling atas berkas CSV/Excel.
     */
    fun writeStandardKopSuratCsvHeader(
        writer: java.io.Writer,
        documentSettings: DocumentSettings? = null
    ) {
        buildStandardKopLines(documentSettings).forEach { line ->
            writer.write("${sanitizeCsvCell(line)}\n")
        }
    }

    /**
     * Menggambar **Kop Surat Standar Resmi Perangkat Daerah** sesuai **Peraturan Bupati Mukomuko
     * Nomor 16 Tahun 2024 tentang Tata Naskah Dinas** (Lampiran II.B hal. 55–56):
     * - Sebelah KIRI  : 1 Logo Daerah Kabupaten Mukomuko (perisai proporsional tinggi 52 pt, transparan & tajam)
     * - Sebelah KANAN : Kosong (tanpa logo kedua sesuai ketentuan Kop Naskah Dinas Perangkat Daerah)
     * - Bagian TENGAH : Huruf Sans-Serif (Arial) terpusat proporsional dengan perbandingan ukuran huruf
     *                   Pemerintah Daerah terhadap Perangkat Daerah **3 : 4** (`13.5 pt` reguler vs `18.0 pt` bold)
     * - Bawah Kop     : Garis ganda resmi warna hitam pekat (2.2 pt tebal + 0.8 pt tipis)
     *
     * @return Posisi koordinat Y berikutnya setelah garis ganda kop surat + `spacingAfterLine`.
     */
    fun drawKopSuratResmi(
        context: Context,
        canvas: Canvas,
        pageWidth: Int,
        margin: Float = 36f,
        pageNumber: Int = 1,
        documentSettings: DocumentSettings? = null,
        spacingAfterLine: Float = 15f
    ): Float {
        // Kop surat hanya dicetak pada Halaman 1; halaman 2 dst langsung dimulai dari konten.
        if (pageNumber > 1) {
            return margin
        }
        val settings = (documentSettings ?: DocumentSettingsRepository.getCachedOrDefaultSettings(context)).clamped()
        val isSandbox = com.example.training.SandboxTrainingManager.isSandboxModeActive()

        val targetLogoHeight = 52f
        val topTextBaseY = if (isSandbox) 50f else 48f
        val logoTop = topTextBaseY - 9f
        val logoBottom = logoTop + targetLogoHeight

        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            isDither = true
        }

        val logoSlotWidth = 48f
        var actualLogoRight = margin + logoSlotWidth
        // 1. Logo KIRI SAJA: Lambang Kabupaten Mukomuko (Perbup Mukomuko No. 16/2024 Hal. 55-56; sisi kanan kosong)
        try {
            val leftLogo = getCleanTransparentLogo(context, isMukomukoShield = true)
            if (leftLogo != null && leftLogo.height > 0) {
                val aspect = leftLogo.width.toFloat() / leftLogo.height.toFloat()
                val leftLogoWidth = (targetLogoHeight * aspect).coerceAtMost(logoSlotWidth)
                val slotStart = margin + 2f
                actualLogoRight = slotStart + leftLogoWidth
                val dstLeft = RectF(slotStart, logoTop, actualLogoRight, logoBottom)
                canvas.drawBitmap(leftLogo, null, dstLeft, bitmapPaint)
            }
        } catch (_: Exception) {
        }

        val logoTextClearance = 12f
        val textAreaLeft = actualLogoRight + logoTextClearance
        val textAreaRight = (pageWidth - margin).coerceAtLeast(textAreaLeft + 180f)
        // Pusat teks mengikuti sumbu tengah halaman agar lurus dengan judul laporan di bawah kop,
        // dengan batas lebar aman agar tidak pernah menyentuh sisi kanan logo.
        val textCenterX = pageWidth / 2f
        val maxHalfWidth = minOf(
            (textCenterX - textAreaLeft).coerceAtLeast(90f),
            (textAreaRight - textCenterX).coerceAtLeast(90f)
        )
        val maxKopTextWidth = (maxHalfWidth * 2f).coerceAtLeast(180f)

        // 2. Teks Kop Surat Resmi (Sans-Serif / Arial — rasio 3:4 & Perangkat Daerah Bold)
        val kopGovPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val kopAgencyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val kopAddressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        fun drawCenteredFitKopLine(
            text: String,
            yPos: Float,
            basePaint: Paint,
            defaultSize: Float,
            minSize: Float = 6.5f
        ) {
            val workingPaint = Paint(basePaint).apply {
                textSize = defaultSize
            }
            val measured = workingPaint.measureText(text)
            if (measured > maxKopTextWidth && measured > 0f) {
                workingPaint.textSize = (defaultSize * (maxKopTextWidth / measured)).coerceAtLeast(minSize)
            }
            canvas.drawText(text, textCenterX, yPos, workingPaint)
        }

        // Perbandingan huruf Pemerintah Daerah : Perangkat Daerah = 3 : 4 (13.5 pt : 18.0 pt)
        val line1Size = 13.5f
        val line2Size = 18.0f

        var y = topTextBaseY
        drawCenteredFitKopLine(
            text = settings.kopHeaderLine1,
            yPos = y,
            basePaint = kopGovPaint,
            defaultSize = line1Size,
            minSize = settings.minFontSize.coerceAtLeast(7.0f)
        )
        y += 18.5f
        drawCenteredFitKopLine(
            text = settings.kopHeaderLine2,
            yPos = y,
            basePaint = kopAgencyBoldPaint,
            defaultSize = line2Size,
            minSize = settings.minFontSize.coerceAtLeast(8.0f)
        )
        y += 13.5f
        drawCenteredFitKopLine(
            text = settings.kopHeaderLine3,
            yPos = y,
            basePaint = kopAgencyBoldPaint,
            defaultSize = 9.4f,
            minSize = settings.minFontSize.coerceAtLeast(6.5f)
        )
        y += 12f
        drawCenteredFitKopLine(
            text = settings.kopAddressLine,
            yPos = y,
            basePaint = kopAddressPaint,
            defaultSize = 8.8f,
            minSize = settings.minFontSize.coerceAtLeast(6.4f)
        )

        // 3. Garis Penutup Kop Surat Ganda Resmi Warna Hitam (diletakkan aman di bawah batas bawah logo)
        y = maxOf(y + 9f, logoBottom + 9f)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = 2.2f
        }
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 3f
        linePaint.strokeWidth = 0.8f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)

        if (isSandbox) {
            drawSandboxTrainingWatermark(canvas, pageWidth, A4_PAGE_HEIGHT, margin)
        }

        return y + spacingAfterLine
    }

    /**
     * Menggambar pita peringatan atas & watermark diagonal transparan pada halaman PDF
     * selama Mode Latihan Petugas (Sandbox) aktif agar dokumen latihan tidak pernah tertukar
     * dengan rilis resmi Pusdalops-PB BPBD Kabupaten Mukomuko.
     */
    fun drawSandboxTrainingWatermark(
        canvas: Canvas,
        pageWidth: Int,
        pageHeight: Int,
        margin: Float = STANDARD_MARGIN
    ) {
        // 1. Pita merah/oranye di bagian paling atas halaman
        val bannerRect = RectF(margin, 14f, pageWidth - margin, 32f)
        val bannerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(254, 243, 199)
            style = Paint.Style.FILL
        }
        val bannerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(217, 119, 6)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f
        }
        val bannerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.5f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawRoundRect(bannerRect, 4f, 4f, bannerFill)
        canvas.drawRoundRect(bannerRect, 4f, 4f, bannerStroke)
        canvas.drawText(
            "★ ${com.example.training.SandboxTrainingManager.WATERMARK_HEADER_TEXT} ★",
            pageWidth / 2f,
            26f,
            bannerTextPaint
        )

        // 2. Watermark diagonal tipis di tengah halaman
        canvas.save()
        canvas.rotate(-32f, pageWidth / 2f, pageHeight / 2f)
        val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(34, 0, 0, 0)
            textSize = 26f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(
            "SIMULASI LATIHAN PETUGAS - NON PRODUKSI",
            pageWidth / 2f,
            pageHeight / 2f,
            watermarkPaint
        )
        canvas.restore()
    }

    const val STANDARD_FOOTER_LOGO_PT = 13.5f

    private fun createMonochromeFooterLogoPaint(tintColor: Int?): Paint {
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        if (tintColor == null) return paint
        val tr = Color.red(tintColor) / 255f
        val tg = Color.green(tintColor) / 255f
        val tb = Color.blue(tintColor) / 255f
        val matrix = ColorMatrix(
            floatArrayOf(
                (1f - tr) * 0.213f, (1f - tr) * 0.715f, (1f - tr) * 0.072f, 0f, tr * 255f,
                (1f - tg) * 0.213f, (1f - tg) * 0.715f, (1f - tg) * 0.072f, 0f, tg * 255f,
                (1f - tb) * 0.213f, (1f - tb) * 0.715f, (1f - tb) * 0.072f, 0f, tb * 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        return paint
    }

    fun warmUpBpbdFooterLogo(context: Context) {
        getCleanTransparentLogo(context.applicationContext, isMukomukoShield = false)
    }

    fun getCachedBpbdFooterLogo(): Bitmap? = cachedBpbdLogo

    /**
     * Menggambar Logo BPBD Mukomuko versi ringkas monokrom di bawah garis pembatas footer,
     * selaras dengan warna tulisan footer. Mengembalikan lebar gambar yang terpakai (0f jika belum tersedia).
     */
    fun drawFooterBpbdLogoOnly(
        canvas: Canvas,
        pageHeight: Int,
        margin: Float,
        logoBitmap: Bitmap? = cachedBpbdLogo,
        maxLogoPt: Float = STANDARD_FOOTER_LOGO_PT,
        bottomPaddingPt: Float = 9.5f,
        monochromeTintColor: Int? = Color.rgb(51, 65, 85),
        leftX: Float = margin
    ): Float {
        val bmp = logoBitmap ?: return 0f
        val ratio = if (bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else 1f
        val (logoW, logoH) = if (ratio >= 1f) {
            maxLogoPt to (maxLogoPt / ratio)
        } else {
            (maxLogoPt * ratio) to maxLogoPt
        }
        val logoBottom = pageHeight - bottomPaddingPt
        val logoTop = logoBottom - logoH
        val logoRect = RectF(leftX, logoTop, leftX + logoW, logoBottom)
        canvas.drawBitmap(bmp, null, logoRect, createMonochromeFooterLogoPaint(monochromeTintColor))
        return logoW
    }

    /**
     * Menggambar atribusi footer resmi di bagian paling bawah setiap halaman PDF (Data-Driven).
     * Menampilkan Logo BPBD Mukomuko berukuran ringkas tanpa warna (monokrom sesuai warna teks),
     * berada di bawah garis pembatas footer dan tepat di samping tulisan atribusi SIPAGAR KITA.
     */
    fun drawFooterAtribusiResmi(
        canvas: Canvas,
        pageWidth: Int,
        pageHeight: Int,
        margin: Float = STANDARD_MARGIN,
        documentSettings: DocumentSettings? = null,
        textColor: Int? = null,
        context: Context? = null
    ) {
        val settings = (documentSettings ?: DocumentSettingsRepository.getCachedOrDefaultSettings(context)).clamped()
        val footerLineY = pageHeight - 28f
        val footerTextY = pageHeight - 15.5f
        val resolvedTextColor = textColor ?: Color.rgb(51, 65, 85)

        val logoBmp = if (context != null) {
            getCleanTransparentLogo(context, isMukomukoShield = false)
        } else {
            cachedBpbdLogo
        }

        val lineStartX = margin
        val lineEndX = pageWidth - margin
        val availableWidth = (lineEndX - lineStartX).coerceAtLeast(80f)

        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.5f
            isAntiAlias = true
        }
        canvas.drawLine(lineStartX, footerLineY, lineEndX, footerLineY, linePaint)

        val isSandbox = com.example.training.SandboxTrainingManager.isSandboxModeActive()
        val effectiveFooterText = if (isSandbox) {
            "${com.example.training.SandboxTrainingManager.WATERMARK_SHORT_BADGE} • ${settings.footerText}"
        } else {
            settings.footerText
        }

        val footerPaint = Paint().apply {
            color = resolvedTextColor
            textSize = 7.2f
            isFakeBoldText = isSandbox
            isAntiAlias = true
            textAlign = Paint.Align.LEFT
        }

        val maxLogoPt = STANDARD_FOOTER_LOGO_PT
        val logoGap = 5f
        val (logoW, logoH) = if (logoBmp != null) {
            val ratio = if (logoBmp.height > 0) logoBmp.width.toFloat() / logoBmp.height.toFloat() else 1f
            if (ratio >= 1f) {
                maxLogoPt to (maxLogoPt / ratio)
            } else {
                (maxLogoPt * ratio) to maxLogoPt
            }
        } else {
            0f to 0f
        }
        val logoReserveW = if (logoW > 0f) logoW + logoGap else 0f
        val maxTextWidth = (availableWidth - logoReserveW).coerceAtLeast(60f)

        val cleanText = effectiveFooterText.replace("\r", " ").replace("\n", " ").trim()
        val spacedText = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(cleanText)
        val configuredPaint = PdfTextAutoShrinkHelper.configurePdfPaint(Paint(footerPaint), 0.03f)
        val resolvedSize = PdfTextAutoShrinkHelper.computeAutoShrinkFontSize(
            text = spacedText,
            paint = configuredPaint,
            maxWidth = maxTextWidth,
            initialFontSize = 7.2f,
            minFontSize = settings.minFontSize
        )
        val drawPaint = Paint(configuredPaint).apply {
            textSize = resolvedSize
            textAlign = Paint.Align.LEFT
        }
        val finalText = PdfTextAutoShrinkHelper.fitTextToWidth(
            text = spacedText,
            paint = drawPaint,
            maxWidth = maxTextWidth
        )
        val textWidth = drawPaint.measureText(finalText).coerceAtMost(maxTextWidth)
        val totalBlockW = logoReserveW + textWidth
        val blockStartX = (lineStartX + (availableWidth - totalBlockW) / 2f).coerceAtLeast(lineStartX)

        if (logoBmp != null && logoW > 0f && logoH > 0f) {
            val textOpticalCenterY = footerTextY - (resolvedSize * 0.36f)
            val minLogoTop = footerLineY + 2f
            val maxLogoTop = (pageHeight - 3f - logoH).coerceAtLeast(minLogoTop)
            val logoTop = (textOpticalCenterY - logoH / 2f).coerceIn(minLogoTop, maxLogoTop)
            val logoRect = RectF(blockStartX, logoTop, blockStartX + logoW, logoTop + logoH)
            canvas.drawBitmap(logoBmp, null, logoRect, createMonochromeFooterLogoPaint(resolvedTextColor))
        }

        canvas.drawText(finalText, blockStartX + logoReserveW, footerTextY, drawPaint)
    }

    internal data class DocumentSignatureBoxState(
        val showOfficerIdentity: Boolean,
        val headerText: String,
        val primaryText: String,
        val secondaryText: String,
        val approvedTte: com.example.model.SignatureRequestRecord?
    )

    internal fun resolveDocumentSignatureBoxState(
        context: Context?,
        defaultRoleTitle: String,
        resolvedOfficer: com.example.data.repository.ResolvedDocumentOfficer,
        approvedTte: com.example.model.SignatureRequestRecord?
    ): DocumentSignatureBoxState {
        val isOfficialSession = DocumentSettingsRepository.isOfficialOfficerSessionActive(context)
        if (!isOfficialSession) {
            return DocumentSignatureBoxState(
                showOfficerIdentity = false,
                headerText = "Pusdalops-PB BPBD Kab. Mukomuko",
                primaryText = "Dokumen Informasi Publik",
                secondaryText = "Diunduh melalui Mode Warga",
                approvedTte = null
            )
        }
        val sigRoleText = if (approvedTte != null) {
            val cleanJab = approvedTte.targetSignatoryJabatan
                .replace(Regex("^\\[SLOT:[A-Za-z0-9_]+]\\s*", RegexOption.IGNORE_CASE), "")
                .trim()
            cleanJab.ifBlank {
                approvedTte.targetSignatoryRole.ifBlank { defaultRoleTitle }
            }
        } else {
            defaultRoleTitle
        }
        val sigNameText = if (approvedTte != null && approvedTte.targetSignatoryName.isNotBlank()) {
            approvedTte.targetSignatoryName
        } else {
            resolvedOfficer.formattedName
        }
        val sigNipText = if (approvedTte != null && approvedTte.targetSignatory.isNotBlank()) {
            "NIP. ${approvedTte.targetSignatory}"
        } else {
            resolvedOfficer.nipLine
        }
        return DocumentSignatureBoxState(
            showOfficerIdentity = true,
            headerText = "Disahkan Oleh: $sigRoleText",
            primaryText = sigNameText,
            secondaryText = sigNipText,
            approvedTte = approvedTte
        )
    }

    /**
     * Blok TTE khusus 5 Dokumen Pribadi Developer (Arsitek Sistem) yang ditujukan kepada
     * Pemerintah Daerah / BPBD. Penandatangan TTE wajib beridentitas ARSITEK SISTEM
     * (Pengembang Mandiri), terpisah dari jabatan dinas BPBD (Manajer Pusdalops-PB / NIP).
     */
    internal fun resolveDeveloperDocumentSignatureBoxState(
        approvedTte: com.example.model.SignatureRequestRecord?,
        developerName: String = com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME,
        roleTitle: String = com.example.model.TteDocumentCategory.DEVELOPER_ROLE_TITLE,
        roleSubtitle: String = com.example.model.TteDocumentCategory.DEVELOPER_IDENTITY_SUB
    ): DocumentSignatureBoxState {
        val sigNameText = approvedTte?.targetSignatoryName
            ?.takeIf { it.isNotBlank() }
            ?: developerName
        return DocumentSignatureBoxState(
            showOfficerIdentity = true,
            headerText = "Ditandatangani Oleh: $roleTitle",
            primaryText = sigNameText,
            secondaryText = roleSubtitle,
            approvedTte = approvedTte
        )
    }

    internal fun resolveOfficerMetaTextForMode(
        context: Context?,
        officialText: String,
        publicModeText: String
    ): String {
        return if (DocumentSettingsRepository.isOfficialOfficerSessionActive(context)) {
            officialText
        } else {
            publicModeText
        }
    }

    /**
     * Menggambar blok tanda tangan Tata Naskah Dinas dengan formasi Piramida Terbalik (3 Kolom)
     * secara 100% Data-Driven (mengambil nama, gelar, jabatan, NIP dari `DocumentSettings` / API)
     * disertai Auto-Shrink Text agar teks nama/gelar panjang mengecil otomatis di dalam batas kolom.
     *
     * @return Posisi Y akhir setelah blok tanda tangan.
     */
    fun drawBlokTandaTanganPiramidaTerbalik(
        canvas: Canvas,
        pageWidth: Int,
        startY: Float,
        margin: Float = 36f,
        context: Context? = null,
        documentSettings: DocumentSettings? = null,
        approvedTteRecords: List<com.example.model.SignatureRequestRecord> = emptyList(),
        documentCategory: String? = null,
        documentKey: String? = null
    ): Float {
        val settings = (documentSettings ?: DocumentSettingsRepository.getCachedOrDefaultSettings(context)).clamped()
        val isOfficialSession = DocumentSettingsRepository.isOfficialOfficerSessionActive(context)
        val signatories = DocumentSettingsRepository.resolveSignatories(context, settings)
        val koordSig = signatories[DocumentSettings.SLOT_KOORD_ADMIN]
        val manajerSig = signatories[DocumentSettings.SLOT_MANAJER_PUSDALOPS]
        val pengawasSig = signatories[DocumentSettings.SLOT_PENGAWAS]

        val resolvedTteList = when {
            !isOfficialSession -> emptyList()
            approvedTteRecords.isNotEmpty() -> approvedTteRecords
            context != null && (!documentKey.isNullOrBlank() || !documentCategory.isNullOrBlank()) -> {
                runCatching {
                    val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
                    repo.allRequests.value.filter { rec ->
                        rec.isApproved &&
                            rec.docId.isNotBlank() &&
                            ((!documentKey.isNullOrBlank() && rec.mailId.equals(documentKey, ignoreCase = true)) ||
                                (!documentCategory.isNullOrBlank() && rec.mailType.equals(documentCategory, ignoreCase = true)))
                    }
                }.getOrDefault(emptyList())
            }
            else -> emptyList()
        }

        val approvedBySlot = HashMap<String, com.example.model.SignatureRequestRecord>()
        if (isOfficialSession) {
            resolvedTteList.forEach { rec ->
                if (rec.isApproved && rec.docId.isNotBlank()) {
                    val slot = PdfGenerator.resolveSignatorySlotForTte(rec, koordSig, manajerSig, pengawasSig)
                    if (slot != DocumentSettings.SLOT_OPERATOR) {
                        approvedBySlot.putIfAbsent(slot, rec)
                    }
                }
            }
        }

        val usableWidth = pageWidth - (margin * 2f)
        val colWidth = usableWidth / 3f
        val sideBoxMaxW = (colWidth + 24f).coerceIn(180f, 214f)
        val centerBoxMaxW = 216f.coerceAtMost(usableWidth * 0.58f)

        // Titik tengah masing-masing kolom (disamakan dengan proporsi kolom SPT Tindak Lanjut Laporan Warga)
        val leftColCenterX = margin + (colWidth * 0.55f)
        val centerColCenterX = pageWidth / 2f
        val rightColCenterX = pageWidth - margin - (colWidth * 0.55f)

        val roleFontSize = 9.0f
        val nameFontSize = 9.4f
        val nipFontSize = 8.8f

        val rolePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.NORMAL)
                textSize = roleFontSize
                textAlign = Paint.Align.CENTER
            }
        )
        val roleBoldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                textSize = roleFontSize
                textAlign = Paint.Align.CENTER
            }
        )
        val namePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                textSize = nameFontSize
                isUnderlineText = true
                textAlign = Paint.Align.CENTER
            }
        )
        val nipPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.NORMAL)
                textSize = nipFontSize
                textAlign = Paint.Align.CENTER
            }
        )
        val qrCaptionPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                textSize = 6.8f
            }
        )

        fun drawQrInColumn(centerX: Float, topAfterRoleY: Float, maxW: Float, tte: com.example.model.SignatureRequestRecord?) {
            if (tte == null || !tte.isApproved || tte.docId.isBlank()) return
            val verifyUrl = QrCodeGenerator.buildVerifyUrl(tte.docId)
            TteSignaturePlacementStandard.drawQrCenteredInBounds(
                canvas = canvas,
                centerXPt = centerX,
                topPt = topAfterRoleY + 6f,
                bottomPt = topAfterRoleY + TteSignaturePlacementStandard.STANDARD_MULTI_COL_GAP_PT - 11f,
                maxWidthPt = maxW,
                verifyUrl = verifyUrl,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_MULTI_COL_PT
            )
        }

        // --- BARIS 1: Kiri (Koord. Administrasi) & Kanan (Manajer Pusdalops PB) ---
        var yRow1 = startY
        koordSig?.let {
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.roleLine1, leftColCenterX, yRow1, sideBoxMaxW, roleBoldPaint, roleFontSize, 6.8f)
        }
        manajerSig?.let {
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.roleLine1, rightColCenterX, yRow1, sideBoxMaxW, roleBoldPaint, roleFontSize, 6.8f)
        }

        yRow1 += 12.5f
        koordSig?.let {
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.roleLine2, leftColCenterX, yRow1, sideBoxMaxW, rolePaint, roleFontSize, 6.8f)
        }
        manajerSig?.let {
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.roleLine2, rightColCenterX, yRow1, sideBoxMaxW, rolePaint, roleFontSize, 6.8f)
        }

        val leftTte = approvedBySlot[DocumentSettings.SLOT_KOORD_ADMIN]
        val rightTte = approvedBySlot[DocumentSettings.SLOT_MANAJER_PUSDALOPS]
        drawQrInColumn(leftColCenterX, yRow1, sideBoxMaxW, leftTte)
        drawQrInColumn(rightColCenterX, yRow1, sideBoxMaxW, rightTte)

        // Ruang tanda tangan proporsional SPT Tindak Lanjut Laporan Warga (standar 85 pt dari baris jabatan ke nama pejabat)
        yRow1 += TteSignaturePlacementStandard.STANDARD_MULTI_COL_GAP_PT
        if (isOfficialSession) {
            koordSig?.let {
                PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.formattedName, leftColCenterX, yRow1, sideBoxMaxW, namePaint, nameFontSize, 6.8f)
            }
            manajerSig?.let {
                PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.formattedName, rightColCenterX, yRow1, sideBoxMaxW, namePaint, nameFontSize, 6.8f)
            }

            yRow1 += 12.5f
            koordSig?.let {
                PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.nipLine, leftColCenterX, yRow1, sideBoxMaxW, nipPaint, nipFontSize, 6.5f)
            }
            manajerSig?.let {
                PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.nipLine, rightColCenterX, yRow1, sideBoxMaxW, nipPaint, nipFontSize, 6.5f)
            }
        } else {
            yRow1 += 12.5f
        }

        // --- BARIS 2 (Merge 3 Kolom - Bawah Tengah): Pengawas / Kepala Pelaksana BPBD ---
        var yRow2 = yRow1 + 16f
        pengawasSig?.let {
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.roleLine1, centerColCenterX, yRow2, centerBoxMaxW, roleBoldPaint, roleFontSize, 6.8f)
        }
        yRow2 += 12.5f
        pengawasSig?.let {
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.roleLine2, centerColCenterX, yRow2, centerBoxMaxW, rolePaint, roleFontSize, 6.8f)
        }

        val centerTte = approvedBySlot[DocumentSettings.SLOT_PENGAWAS]
        drawQrInColumn(centerColCenterX, yRow2, centerBoxMaxW, centerTte)

        // Ruang tanda tangan Pengawas / QR TTE proporsional SPT
        yRow2 += TteSignaturePlacementStandard.STANDARD_MULTI_COL_GAP_PT
        if (isOfficialSession) {
            pengawasSig?.let {
                PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.formattedName, centerColCenterX, yRow2, centerBoxMaxW, namePaint, nameFontSize, 6.8f)
            }
            yRow2 += 12.5f
            pengawasSig?.let {
                PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, it.nipLine, centerColCenterX, yRow2, centerBoxMaxW, nipPaint, nipFontSize, 6.5f)
            }
        } else {
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas,
                "Dokumen Informasi Publik (Mode Warga)",
                centerColCenterX,
                yRow2,
                centerBoxMaxW,
                nipPaint,
                nipFontSize,
                6.5f
            )
            yRow2 += 12.5f
        }

        return yRow2 + 8f
    }

    /**
     * Menggambar blok tanda tangan 2 kolom sejajar sesuai Perka BNPB No. 15 Tahun 2012
     * (Lampiran hal. 39–41 tentang Pedoman Pusdalops-PB):
     * - Kolom Kiri  : Operator Pusdalops-PB
     * - Kolom Kanan : Supervisor Pusdalops-PB BPBD Mukomuko
     *
     * @return Posisi Y akhir setelah blok tanda tangan.
     */
    fun drawBlokTandaTanganOperatorSupervisor(
        canvas: Canvas,
        pageWidth: Int,
        startY: Float,
        margin: Float = 36f,
        context: Context? = null,
        documentSettings: DocumentSettings? = null,
        operatorName: String = "",
        operatorNip: String = "",
        approvedTteRecords: List<com.example.model.SignatureRequestRecord> = emptyList(),
        documentCategory: String? = null,
        documentKey: String? = null
    ): Float {
        val settings = (documentSettings ?: DocumentSettingsRepository.getCachedOrDefaultSettings(context)).clamped()
        val isOfficialSession = DocumentSettingsRepository.isOfficialOfficerSessionActive(context)
        val signatories = DocumentSettingsRepository.resolveSignatories(context, settings)
        val koordSig = signatories[DocumentSettings.SLOT_KOORD_ADMIN]
        val manajerSig = signatories[DocumentSettings.SLOT_MANAJER_PUSDALOPS]
        val supervisorSig = signatories[DocumentSettings.SLOT_SUPERVISOR]
        val pengawasSig = signatories[DocumentSettings.SLOT_PENGAWAS]

        val defaultOperatorName = "YUDHA SOFRIANTO, S.A.P."
        val defaultOperatorNip = "199807202025061002"
        val manajerNip = com.example.model.SignatureRequestRecord.normalizeNip(manajerSig?.nipLine.orEmpty())
            .ifBlank { "197401282006041006" }
        val supervisorNip = com.example.model.SignatureRequestRecord.normalizeNip(supervisorSig?.nipLine.orEmpty())
            .ifBlank { "198812242010102001" }
        val koordNip = com.example.model.SignatureRequestRecord.normalizeNip(koordSig?.nipLine.orEmpty())
            .ifBlank { "197903122006041007" }
        val pengawasNip = com.example.model.SignatureRequestRecord.normalizeNip(pengawasSig?.nipLine.orEmpty())
            .ifBlank { "197906072006041011" }

        val officerAuth = context?.let { runCatching { com.example.data.local.OfficerAuthManager(it) }.getOrNull() }
        val activeRole = officerAuth?.getOfficerRole()?.trim().orEmpty()
        val isActiveNonOperatorTier = officerAuth != null && (
            com.example.security.UserRole.isManajer(activeRole) ||
                com.example.security.UserRole.isPengawas(activeRole) ||
                com.example.security.UserRole.isKoordAdministrasi(activeRole) ||
                officerAuth.isAdministratorSessionActive()
            )
        val rawOpCandidateName = operatorName.trim().takeIf { it.isNotBlank() && it != "-" }
            ?: if (isActiveNonOperatorTier) defaultOperatorName
            else officerAuth?.getOfficerName()?.trim().orEmpty().ifBlank { defaultOperatorName }
        val rawOpCandidateNip = com.example.model.SignatureRequestRecord.normalizeNip(operatorNip)
            .ifBlank {
                if (isActiveNonOperatorTier) defaultOperatorNip
                else com.example.model.SignatureRequestRecord.normalizeNip(officerAuth?.getOfficerBadgeId().orEmpty())
            }
        val isOpColliding = rawOpCandidateNip.isBlank() ||
            rawOpCandidateNip.equals(manajerNip, ignoreCase = true) ||
            rawOpCandidateNip.equals(supervisorNip, ignoreCase = true) ||
            rawOpCandidateNip.equals(koordNip, ignoreCase = true) ||
            rawOpCandidateNip.equals(pengawasNip, ignoreCase = true)
        val resolvedOpNip = if (isOpColliding) defaultOperatorNip else rawOpCandidateNip
        val resolvedOpName = if (isOpColliding) defaultOperatorName else rawOpCandidateName

        val resolvedSupervisor = supervisorSig?.let { sig ->
            val cleanName = sig.formattedName.trim()
                .takeIf { it.isNotBlank() && it != "-" }
                ?: "DESTRI GANDALIA, S.STP, M.A.P"
            val cleanNip = com.example.model.SignatureRequestRecord.normalizeNip(sig.nipLine)
                .ifBlank { "198812242010102001" }
            sig.copy(
                roleLine1 = sig.roleLine1.ifBlank { "Supervisor Pusdalops-PB" },
                roleLine2 = sig.roleLine2.ifBlank { "BPBD Mukomuko" },
                formattedName = cleanName,
                nip = cleanNip,
                nipLine = "NIP. $cleanNip"
            )
        } ?: com.example.model.ResolvedSignatory(
            slotKey = DocumentSettings.SLOT_SUPERVISOR,
            roleLine1 = "Supervisor Pusdalops-PB",
            roleLine2 = "BPBD Mukomuko",
            formattedName = "DESTRI GANDALIA, S.STP, M.A.P",
            nip = "198812242010102001",
            nipLine = "NIP. 198812242010102001"
        )

        val resolvedTteList = when {
            !isOfficialSession -> emptyList()
            approvedTteRecords.isNotEmpty() -> approvedTteRecords
            context != null && (!documentKey.isNullOrBlank() || !documentCategory.isNullOrBlank()) -> {
                runCatching {
                    val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
                    repo.allRequests.value.filter { rec ->
                        rec.isApproved &&
                            rec.docId.isNotBlank() &&
                            ((!documentKey.isNullOrBlank() && rec.mailId.equals(documentKey, ignoreCase = true)) ||
                                (!documentCategory.isNullOrBlank() && rec.mailType.equals(documentCategory, ignoreCase = true)))
                    }
                }.getOrDefault(emptyList())
            }
            else -> emptyList()
        }

        val approvedBySlot = HashMap<String, com.example.model.SignatureRequestRecord>()
        if (isOfficialSession) {
            resolvedTteList.forEach { rec ->
                if (rec.isApproved && rec.docId.isNotBlank()) {
                    val slot = PdfGenerator.resolveSignatorySlotForTte(
                        record = rec,
                        koordAdmin = koordSig,
                        manajerPusdalops = manajerSig,
                        pengawasKalaksa = pengawasSig,
                        operatorNip = resolvedOpNip,
                        supervisorPusdalops = resolvedSupervisor
                    )
                    approvedBySlot.putIfAbsent(slot, rec)
                }
            }
        }

        val usableWidth = pageWidth - (margin * 2f)
        val colWidth = usableWidth / 3f
        val sideBoxMaxW = (colWidth + 24f).coerceIn(180f, 214f)
        val leftColCenterX = margin + (colWidth * 0.55f)
        val rightColCenterX = pageWidth - margin - (colWidth * 0.55f)

        val roleFontSize = 9.0f
        val nameFontSize = 9.4f
        val nipFontSize = 8.8f

        val rolePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.NORMAL)
                textSize = roleFontSize
                textAlign = Paint.Align.CENTER
            }
        )
        val roleBoldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                textSize = roleFontSize
                textAlign = Paint.Align.CENTER
            }
        )
        val namePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)
                textSize = nameFontSize
                isUnderlineText = true
                textAlign = Paint.Align.CENTER
            }
        )
        val nipPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.NORMAL)
                textSize = nipFontSize
                textAlign = Paint.Align.CENTER
            }
        )

        fun drawQrInColumn(centerX: Float, topAfterRoleY: Float, maxW: Float, tte: com.example.model.SignatureRequestRecord?) {
            if (tte == null || !tte.isApproved || tte.docId.isBlank()) return
            val verifyUrl = QrCodeGenerator.buildVerifyUrl(tte.docId)
            TteSignaturePlacementStandard.drawQrCenteredInBounds(
                canvas = canvas,
                centerXPt = centerX,
                topPt = topAfterRoleY + 6f,
                bottomPt = topAfterRoleY + TteSignaturePlacementStandard.STANDARD_MULTI_COL_GAP_PT - 11f,
                maxWidthPt = maxW,
                verifyUrl = verifyUrl,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_MULTI_COL_PT
            )
        }

        // Baris tunggal 2 kolom sejajar: Kiri = Operator Pusdalops-PB, Kanan = Supervisor Pusdalops-PB
        var yRow = startY
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Operator Pusdalops-PB", leftColCenterX, yRow, sideBoxMaxW, roleBoldPaint, roleFontSize, 6.8f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, resolvedSupervisor.roleLine1, rightColCenterX, yRow, sideBoxMaxW, roleBoldPaint, roleFontSize, 6.8f)

        yRow += 12.5f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "BPBD Mukomuko", leftColCenterX, yRow, sideBoxMaxW, rolePaint, roleFontSize, 6.8f)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, resolvedSupervisor.roleLine2, rightColCenterX, yRow, sideBoxMaxW, rolePaint, roleFontSize, 6.8f)

        val operatorTte = approvedBySlot[DocumentSettings.SLOT_OPERATOR]
        val supervisorTte = approvedBySlot[DocumentSettings.SLOT_SUPERVISOR]
            ?: approvedBySlot[DocumentSettings.SLOT_MANAJER_PUSDALOPS]
        drawQrInColumn(leftColCenterX, yRow, sideBoxMaxW, operatorTte)
        drawQrInColumn(rightColCenterX, yRow, sideBoxMaxW, supervisorTte)

        yRow += TteSignaturePlacementStandard.STANDARD_MULTI_COL_GAP_PT
        if (isOfficialSession) {
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, resolvedOpName, leftColCenterX, yRow, sideBoxMaxW, namePaint, nameFontSize, 6.8f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, resolvedSupervisor.formattedName, rightColCenterX, yRow, sideBoxMaxW, namePaint, nameFontSize, 6.8f)

            yRow += 12.5f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "NIP. $resolvedOpNip", leftColCenterX, yRow, sideBoxMaxW, nipPaint, nipFontSize, 6.5f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, resolvedSupervisor.nipLine, rightColCenterX, yRow, sideBoxMaxW, nipPaint, nipFontSize, 6.5f)
        } else {
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas,
                "Dokumen Informasi Publik (Mode Warga)",
                pageWidth / 2f,
                yRow,
                usableWidth * 0.7f,
                nipPaint,
                nipFontSize,
                6.5f
            )
            yRow += 12.5f
        }

        return yRow + 8f
    }

    /**
     * Menggambar teks multi-baris secara otomatis (word-wrap) menggunakan StaticLayout
     * agar teks deskripsi/catatan yang panjang turun ke baris berikutnya dan tidak keluar batas.
     *
     * @return Tinggi total (height) dari blok teks yang digambar dalam satuan point.
     */
    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        topY: Float,
        maxWidth: Int,
        paint: Paint,
        maxLines: Int = Int.MAX_VALUE
    ): Float {
        val staticLayout = buildAutoFitStaticLayout(
            text = text,
            maxWidth = maxWidth,
            paint = paint,
            maxLines = maxLines,
            minTextSize = paint.textSize
        )

        canvas.save()
        canvas.translate(x, topY)
        staticLayout.draw(canvas)
        canvas.restore()

        return staticLayout.height.toFloat()
    }

    private fun buildFullWrappedTextLayout(
        text: String,
        maxWidth: Int,
        paint: Paint,
        lineSpacingExtra: Float = 1.6f,
        lineSpacingMultiplier: Float = 1.15f
    ): StaticLayout {
        val rawSafe = text.replace("\r\n", "\n").replace("\r", "\n").trim().ifEmpty { "-" }
        val safeText = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(rawSafe)
        val safeWidth = maxWidth.coerceAtLeast(24)
        val tp = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(paint).apply {
                isAntiAlias = true
            },
            letterSpacingEm = 0.032f
        )
        return StaticLayout.Builder
            .obtain(safeText, 0, safeText.length, tp, safeWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(lineSpacingExtra, lineSpacingMultiplier)
            .setIncludePad(false)
            .build()
    }

    private fun drawStaticLayout(
        canvas: Canvas,
        layout: StaticLayout,
        x: Float,
        topY: Float
    ) {
        canvas.save()
        canvas.translate(x, topY)
        layout.draw(canvas)
        canvas.restore()
    }

    /**
     * Membangun StaticLayout dengan word-wrap, jarak spasi antar-kata yang tegas, dan pengecilan
     * textSize otomatis hingga minTextSize agar teks panjang tetap muat rapi di dalam lebar kolom
     * tanpa kata-kata tampak menempel pada hasil PDF.
     */
    private fun buildAutoFitStaticLayout(
        text: String,
        maxWidth: Int,
        paint: Paint,
        maxLines: Int = 2,
        minTextSize: Float = 5.8f,
        lineSpacingExtra: Float = 2.0f,
        lineSpacingMultiplier: Float = 1.2f
    ): StaticLayout {
        val rawSafe = text.ifBlank { "-" }
        val safeText = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(rawSafe)
        val safeWidth = maxWidth.coerceAtLeast(20)
        var currentSize = paint.textSize
        var layout: StaticLayout
        while (true) {
            val tp = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(paint).apply {
                    isAntiAlias = true
                    textSize = currentSize
                },
                letterSpacingEm = 0.032f
            )
            val fullLayout = StaticLayout.Builder
                .obtain(safeText, 0, safeText.length, tp, safeWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(lineSpacingExtra, lineSpacingMultiplier)
                .setIncludePad(false)
                .build()
            val longestLineWidth = (0 until fullLayout.lineCount).maxOfOrNull { fullLayout.getLineWidth(it) } ?: 0f
            val fitsLinesAndWidth = fullLayout.lineCount <= maxLines && longestLineWidth <= safeWidth + 0.5f
            if (fitsLinesAndWidth || currentSize <= minTextSize) {
                val builder = StaticLayout.Builder
                    .obtain(safeText, 0, safeText.length, tp, safeWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(lineSpacingExtra, lineSpacingMultiplier)
                    .setIncludePad(false)
                if (maxLines < Int.MAX_VALUE) {
                    builder.setMaxLines(maxLines)
                    builder.setEllipsize(TextUtils.TruncateAt.END)
                }
                layout = builder.build()
                break
            }
            currentSize = (currentSize - 0.35f).coerceAtLeast(minTextSize)
        }
        return layout
    }

    suspend fun generateRekapLaporanDraftPdfFile(
        context: Context,
        reports: List<CitizenDisasterReport>,
        officerName: String,
        officerNip: String = ""
    ): File = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        exportToPdf(
            context = context,
            reports = reports,
            officerName = officerName,
            officerNip = officerNip,
            shareAfterExport = false
        ) ?: throw IllegalStateException("Gagal membuat draf PDF Rekapitulasi Laporan Bencana Warga")
    }

    /**
     * Menghasilkan dokumen PDF resmi A4 berisi rekapitulasi laporan bencana tervalidasi.
     */
    fun exportToPdf(
        context: Context,
        reports: List<CitizenDisasterReport>,
        officerName: String,
        officerNip: String = "",
        shareAfterExport: Boolean = true
    ): File? {
        if (reports.isEmpty()) {
            if (shareAfterExport) {
                Toast.makeText(context, "Tidak ada data laporan untuk diekspor ke PDF", Toast.LENGTH_SHORT).show()
            }
            return null
        }
        if (com.example.training.SandboxTrainingManager.isSandboxModeActive() ||
            reports.any { com.example.training.SandboxTrainingManager.isSandboxReportId(it.id) }
        ) {
            com.example.training.SandboxTrainingManager.markTrainingStepCompleted(
                com.example.training.SandboxTrainingManager.STEP_4_PRINT_PDF
            )
        }

        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        val pdfFile = File(getExportCacheDir(context), "Laporan_Bencana_Pusdalops_BPBD_Mukomuko.pdf")

        var rekapSlotAnchors: List<TteSignaturePlacementStandard.StandardSignatureSlotAnchor> = emptyList()
        var officialRekapNoCaptured = ""

        fun renderRekapLaporanPages(
            startPage: (Int) -> Canvas,
            finishPage: () -> Unit
        ): List<TteSignaturePlacementStandard.StandardSignatureSlotAnchor> {
            val pageWidth = A4_PAGE_WIDTH
            val pageHeight = A4_PAGE_HEIGHT
            var currentPageNumber = 1
            var currentCanvas = startPage(currentPageNumber)

            val titlePaint = Paint().apply {
                color = Color.BLACK
                textSize = 13f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }

            val textPaint = Paint().apply {
                color = Color.BLACK
                textSize = 8.5f
            }

            val boldPaint = Paint().apply {
                color = Color.BLACK
                textSize = 8.5f
                isFakeBoldText = true
            }

            val linePaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                strokeWidth = 1f
            }

            val headerBoxPaint = Paint().apply {
                color = Color.rgb(241, 245, 249)
            }

            val sdf = SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
            val printDate = sdf.format(Date())

            val margin = STANDARD_MARGIN
            val tableLeft = margin
            val tableRight = pageWidth - margin
            val contentWidth = tableRight - tableLeft
            val centerX = pageWidth / 2f

            val settings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
            var y = drawKopSuratResmi(context, currentCanvas, pageWidth, margin = margin, documentSettings = settings)
            val resolvedOfficer = DocumentSettingsRepository.resolveOfficerIdentity(
                context = context,
                rawName = officerName,
                rawNip = officerNip,
                settings = settings
            )

            // Document Title & Nomor Naskah Dinas Resmi (Permendagri 1/2023 & 83/2022)
            val rekapDocKey = com.example.model.TteDocumentCategory.buildStableKey(
                com.example.model.TteDocumentCategory.REKAP_LAPORAN_BENCANA,
                "REKAP_WARGA_${reports.size}"
            )
            val officialRekapNo = com.example.model.OfficialDocumentNumbering.resolveSequentialOfficialNumber(
                context = context,
                classification = com.example.model.ArchiveClassification.OPERASI_DARURAT,
                subTag = "REKAP-WARGA",
                documentKey = rekapDocKey
            )
            officialRekapNoCaptured = officialRekapNo
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = currentCanvas,
                text = "REKAPITULASI RESMI LAPORAN BENCANA WARGA TERVALIDASI",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = titlePaint,
                initialFontSize = 12.0f,
                minFontSize = 8.0f
            )
            y += 11.5f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = currentCanvas,
                text = "Nomor : $officialRekapNo",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = Paint(boldPaint).apply { textAlign = Paint.Align.CENTER },
                initialFontSize = 8.6f,
                minFontSize = 6.8f
            )
            y += 12f
            textPaint.textAlign = Paint.Align.LEFT
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = currentCanvas,
                text = "Waktu Cetak: $printDate",
                x = tableLeft,
                y = y,
                maxWidth = contentWidth,
                basePaint = textPaint,
                initialFontSize = settings.bodyFontSize,
                minFontSize = settings.minFontSize
            )
            y += 10.5f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = currentCanvas,
                text = resolveOfficerMetaTextForMode(
                    context = context,
                    officialText = "Petugas Validasi: ${resolvedOfficer.formattedName} (${resolvedOfficer.nipLine})",
                    publicModeText = "Akses Informasi Publik (Mode Warga)  |  Pusdalops-PB BPBD Kab. Mukomuko"
                ),
                x = tableLeft,
                y = y,
                maxWidth = contentWidth,
                basePaint = textPaint,
                initialFontSize = settings.bodyFontSize,
                minFontSize = settings.minFontSize
            )
            y += 10f

            // Summary KPI Box (sepenuhnya simetris pada lebar kertas kerja A4)
            val kpiRect = RectF(tableLeft, y, tableRight, y + 26f)
            currentCanvas.drawRoundRect(kpiRect, 4f, 4f, headerBoxPaint)
            currentCanvas.drawRoundRect(kpiRect, 4f, 4f, Paint(linePaint).apply { style = Paint.Style.STROKE })
            val totalReports = reports.size
            val totalDead = reports.sumOf { it.casualtiesDead }
            val totalInjured = reports.sumOf { it.casualtiesInjured }
            val totalMissing = reports.sumOf { it.casualtiesMissing }
            val centeredBoldPaint = Paint(boldPaint).apply { textAlign = Paint.Align.CENTER }
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = currentCanvas,
                text = "Total: $totalReports Laporan Tervalidasi  |  Korban: $totalDead Meninggal, $totalInjured Luka-Luka, $totalMissing Hilang",
                x = centerX,
                y = y + 16.5f,
                maxWidth = contentWidth - 16f,
                basePaint = centeredBoldPaint,
                initialFontSize = 8.5f,
                minFontSize = settings.minFontSize
            )
            y += 34f

            // Proporsi Kolom Tabel Presisi A4 (Total = 100% dari contentWidth = 523pt)
            val colWeights = floatArrayOf(0.055f, 0.125f, 0.16f, 0.255f, 0.125f, 0.28f)
            val colBounds = FloatArray(colWeights.size + 1)
            colBounds[0] = tableLeft
            for (i in colWeights.indices) {
                colBounds[i + 1] = colBounds[i] + (contentWidth * colWeights[i])
            }
            colBounds[colWeights.size] = tableRight
            fun colStart(i: Int) = colBounds[i]
            fun colWidth(i: Int) = colBounds[i + 1] - colBounds[i]
            fun colCenter(i: Int) = (colBounds[i] + colBounds[i + 1]) / 2f

            val headerCenterPaint = Paint(boldPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8.0f }
            val headerLeftPaint = Paint(boldPaint).apply { textAlign = Paint.Align.LEFT; textSize = 8.0f }
            val cellCenterPaint = Paint(textPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8.0f }
            val cellCenterBoldPaint = Paint(boldPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8.0f }
            val cellWrapPaint = Paint(textPaint).apply { textSize = 8.0f }
            val zebraPaint = Paint().apply { color = Color.rgb(248, 250, 252) }
            val gridBorderPaint = Paint(linePaint).apply { style = Paint.Style.STROKE; strokeWidth = 0.7f }

            fun drawReportTableHeader(targetCanvas: Canvas, topY: Float): Float {
                val hdrH = 19f
                targetCanvas.drawRect(tableLeft, topY, tableRight, topY + hdrH, headerBoxPaint)
                targetCanvas.drawRect(tableLeft, topY, tableRight, topY + hdrH, gridBorderPaint)
                for (i in 1 until colWeights.size) {
                    targetCanvas.drawLine(colBounds[i], topY, colBounds[i], topY + hdrH, gridBorderPaint)
                }
                val baseY = topY + 12.5f
                PdfTextAutoShrinkHelper.drawAutoShrinkText(targetCanvas, "No", colCenter(0), baseY, colWidth(0) - 4f, headerCenterPaint, 8.0f, 6.0f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(targetCanvas, "ID Laporan", colCenter(1), baseY, colWidth(1) - 6f, headerCenterPaint, 8.0f, 6.0f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(targetCanvas, "Bencana", colStart(2) + 5f, baseY, colWidth(2) - 10f, headerLeftPaint, 8.0f, 6.0f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(targetCanvas, "Wilayah", colStart(3) + 5f, baseY, colWidth(3) - 10f, headerLeftPaint, 8.0f, 6.0f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(targetCanvas, "Status", colCenter(4), baseY, colWidth(4) - 6f, headerCenterPaint, 8.0f, 6.0f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(targetCanvas, "Catatan Tindak Lanjut TRC", colStart(5) + 5f, baseY, colWidth(5) - 10f, headerLeftPaint, 8.0f, 5.8f)
                return topY + hdrH
            }

            y = drawReportTableHeader(currentCanvas, y)
            var currentPageTableTopY = y

            // Render Rows dengan word-wrap penuh (tanpa pemotongan teks) & pengukuran tinggi sebelum cek pindah halaman
            val maxRowBottomY = pageHeight - 52f
            val cellTopPad = 5f
            reports.forEachIndexed { idx, rep ->
                val wilayahText = buildString {
                    append("${rep.village}, ${rep.district}")
                    if (rep.incidentLocation.isNotBlank()) {
                        append(" (${rep.incidentLocation})")
                    }
                }
                val noteText = rep.additionalNotes.ifBlank { "-" }

                val bencanaLayout = buildFullWrappedTextLayout(
                    text = rep.disasterType,
                    maxWidth = (colWidth(2) - 10f).toInt(),
                    paint = cellWrapPaint
                )
                val wilayahLayout = buildFullWrappedTextLayout(
                    text = wilayahText,
                    maxWidth = (colWidth(3) - 10f).toInt(),
                    paint = cellWrapPaint
                )
                val noteLayout = buildFullWrappedTextLayout(
                    text = noteText,
                    maxWidth = (colWidth(5) - 10f).toInt(),
                    paint = cellWrapPaint
                )

                val rowHeight = max(
                    max(bencanaLayout.height.toFloat(), wilayahLayout.height.toFloat()),
                    noteLayout.height.toFloat()
                ).coerceAtLeast(15f) + (cellTopPad * 2f)

                if (y > currentPageTableTopY && y + rowHeight > maxRowBottomY) {
                    drawFooterAtribusiResmi(currentCanvas, pageWidth, pageHeight, margin = margin, documentSettings = settings)
                    finishPage()

                    currentPageNumber += 1
                    currentCanvas = startPage(currentPageNumber)

                    y = drawKopSuratResmi(context, currentCanvas, pageWidth, margin = margin, pageNumber = currentPageNumber, documentSettings = settings)
                    y = drawReportTableHeader(currentCanvas, y)
                    currentPageTableTopY = y
                }

                val rowTopY = y
                val rowBottomY = rowTopY + rowHeight
                if (idx % 2 == 1) {
                    currentCanvas.drawRect(tableLeft, rowTopY, tableRight, rowBottomY, zebraPaint)
                }

                drawStaticLayout(currentCanvas, bencanaLayout, colStart(2) + 5f, rowTopY + cellTopPad)
                drawStaticLayout(currentCanvas, wilayahLayout, colStart(3) + 5f, rowTopY + cellTopPad)
                drawStaticLayout(currentCanvas, noteLayout, colStart(5) + 5f, rowTopY + cellTopPad)

                val centerBaseline = rowTopY + (rowHeight / 2f) + 2.5f

                PdfTextAutoShrinkHelper.drawAutoShrinkText(currentCanvas, "${idx + 1}", colCenter(0), centerBaseline, colWidth(0) - 4f, cellCenterPaint, 8.0f, 6.0f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(currentCanvas, "#${rep.id.takeLast(7)}", colCenter(1), centerBaseline, colWidth(1) - 6f, cellCenterBoldPaint, 8.0f, 6.0f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(currentCanvas, rep.status, colCenter(4), centerBaseline, colWidth(4) - 6f, cellCenterBoldPaint, 7.8f, 5.8f)

                currentCanvas.drawRect(tableLeft, rowTopY, tableRight, rowBottomY, gridBorderPaint)
                for (i in 1 until colWeights.size) {
                    currentCanvas.drawLine(colBounds[i], rowTopY, colBounds[i], rowBottomY, gridBorderPaint)
                }
                y = rowBottomY
            }

            // Lampiran Bukti Foto Dokumentasi Lapangan untuk Pelaporan Berjenjang
            val reportsWithPhotos = reports.mapNotNull { rep ->
                val bmp = ImageUtils.decodePhotoSourceToBitmap(rep.photoUri, context)
                    ?: ImageUtils.getInlineDataUriForReport(rep.id)?.let { ImageUtils.decodePhotoSourceToBitmap(it, context) }
                if (bmp != null && !bmp.isRecycled && bmp.width > 1 && bmp.height > 1) {
                    rep to bmp
                } else {
                    null
                }
            }

            if (reportsWithPhotos.isNotEmpty()) {
                val photoCardHeight = 132f
                val photoGap = 14f
                val cardWidth = (contentWidth - photoGap) / 2f
                val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(148, 163, 184)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.9f
                }
                val photoBitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

                if (y + 32f + photoCardHeight > maxRowBottomY) {
                    drawFooterAtribusiResmi(currentCanvas, pageWidth, pageHeight, margin = margin, documentSettings = settings)
                    finishPage()
                    currentPageNumber += 1
                    currentCanvas = startPage(currentPageNumber)
                    y = drawKopSuratResmi(context, currentCanvas, pageWidth, margin = margin, pageNumber = currentPageNumber, documentSettings = settings)
                } else {
                    y += 12f
                }

                currentCanvas.drawRect(tableLeft, y, tableRight, y + 18f, headerBoxPaint)
                currentCanvas.drawRect(tableLeft, y, tableRight, y + 18f, gridBorderPaint)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = currentCanvas,
                    text = "LAMPIRAN BUKTI FOTO DOKUMENTASI LAPANGAN (BUKTI DUKUNG PELAPORAN BERJENJANG)",
                    x = centerX,
                    y = y + 12f,
                    maxWidth = contentWidth - 16f,
                    basePaint = centeredBoldPaint,
                    initialFontSize = 8.2f,
                    minFontSize = 6.0f
                )
                y += 24f

                val chunkedPhotos = reportsWithPhotos.chunked(2)
                for (pair in chunkedPhotos) {
                    if (y + photoCardHeight > maxRowBottomY) {
                        drawFooterAtribusiResmi(currentCanvas, pageWidth, pageHeight, margin = margin, documentSettings = settings)
                        finishPage()
                        currentPageNumber += 1
                        currentCanvas = startPage(currentPageNumber)
                        y = drawKopSuratResmi(context, currentCanvas, pageWidth, margin = margin, pageNumber = currentPageNumber, documentSettings = settings)
                    }

                    pair.forEachIndexed { colIdx, (rep, bmp) ->
                        val leftX = tableLeft + colIdx * (cardWidth + photoGap)
                        val cardRect = RectF(leftX, y, leftX + cardWidth, y + photoCardHeight)
                        val imgRect = RectF(leftX + 4f, y + 4f, leftX + cardWidth - 4f, y + 96f)
                        currentCanvas.drawBitmap(bmp, null, imgRect, photoBitmapPaint)
                        currentCanvas.drawRect(cardRect, framePaint)
                        val captionMaxW = (cardWidth - 12f).coerceAtLeast(80f)
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = currentCanvas,
                            text = "#${rep.id.takeLast(7)} • ${rep.disasterType}",
                            x = leftX + 6f,
                            y = y + 108f,
                            maxWidth = captionMaxW,
                            basePaint = boldPaint,
                            initialFontSize = boldPaint.textSize,
                            minFontSize = settings.minFontSize
                        )
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = currentCanvas,
                            text = "${rep.village}, ${rep.district} (GPS: %.4f, %.4f)".format(rep.latitude, rep.longitude),
                            x = leftX + 6f,
                            y = y + 119f,
                            maxWidth = captionMaxW,
                            basePaint = textPaint,
                            initialFontSize = textPaint.textSize,
                            minFontSize = settings.minFontSize
                        )
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = currentCanvas,
                            text = "Pelapor: ${rep.reporterName} • Status: ${rep.status}",
                            x = leftX + 6f,
                            y = y + 128f,
                            maxWidth = captionMaxW,
                            basePaint = textPaint,
                            initialFontSize = textPaint.textSize,
                            minFontSize = settings.minFontSize
                        )
                    }
                    y += photoCardHeight + 10f
                }
            }

            // Blok Tanda Tangan 2 Pejabat & QR TTE Resmi (Operator & Supervisor sesuai Perka BNPB No. 15/2012)
            val rekapReserveH = TteSignaturePlacementStandard.RESERVE_HEIGHT_DUAL_COL
            if (y + rekapReserveH > pageHeight - 36f) {
                drawFooterAtribusiResmi(currentCanvas, pageWidth, pageHeight, margin = margin, documentSettings = settings)
                finishPage()
                currentPageNumber += 1
                currentCanvas = startPage(currentPageNumber)
                y = drawKopSuratResmi(context, currentCanvas, pageWidth, margin = margin, pageNumber = currentPageNumber, documentSettings = settings) + 8f
            } else {
                y += 14f
            }

            val anchors = TteSignaturePlacementStandard.buildDualOperatorSupervisorAnchors(
                pageIndex = currentPageNumber - 1,
                pageWidth = pageWidth,
                startY = y,
                margin = margin
            )

            drawBlokTandaTanganOperatorSupervisor(
                canvas = currentCanvas,
                pageWidth = pageWidth,
                startY = y,
                margin = margin,
                context = context,
                documentSettings = settings,
                operatorName = resolvedOfficer.formattedName,
                operatorNip = resolvedOfficer.nip,
                documentCategory = com.example.model.TteDocumentCategory.REKAP_LAPORAN_BENCANA,
                documentKey = rekapDocKey
            )

            drawFooterAtribusiResmi(currentCanvas, pageWidth, pageHeight, margin = 36f, documentSettings = settings)
            finishPage()
            return anchors
        }

        if (!isRobolectric) {
            val pdfDoc = PdfDocument()
            var activePage: PdfDocument.Page? = null
            try {
                rekapSlotAnchors = renderRekapLaporanPages(
                    startPage = { pageNum ->
                        val pageInfo = PdfDocument.PageInfo.Builder(A4_PAGE_WIDTH, A4_PAGE_HEIGHT, pageNum).create()
                        val page = pdfDoc.startPage(pageInfo)
                        activePage = page
                        page.canvas
                    },
                    finishPage = {
                        activePage?.let { pdfDoc.finishPage(it) }
                        activePage = null
                    }
                )
                FileOutputStream(pdfFile).use { out ->
                    pdfDoc.writeTo(out)
                }
                TteSignaturePlacementStandard.appendAnchorsToPdfFile(pdfFile, rekapSlotAnchors)
            } catch (e: Exception) {
                android.util.Log.e("ReportExporter", "Gagal membuat PDF Rekapitulasi", e)
                if (shareAfterExport) {
                    Toast.makeText(context, "Gagal membuat PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                }
                return null
            } finally {
                try {
                    activePage?.let { pdfDoc.finishPage(it) }
                } catch (_: Exception) {}
                try {
                    pdfDoc.close()
                } catch (_: Exception) {}
            }
        } else {
            val offscreenPages = mutableListOf<Bitmap>()
            rekapSlotAnchors = try {
                renderRekapLaporanPages(
                    startPage = { _ ->
                        val bmp = Bitmap.createBitmap(A4_PAGE_WIDTH, A4_PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
                        offscreenPages.add(bmp)
                        Canvas(bmp)
                    },
                    finishPage = {}
                )
            } finally {
                offscreenPages.forEach { runCatching { if (!it.isRecycled) it.recycle() } }
            }
            val pageCount = (rekapSlotAnchors.maxOfOrNull { it.pageIndex + 1 } ?: 1).coerceAtLeast(1)
            val fallbackStream = "BT\n/F1 11 Tf 40 800 Td (REKAPITULASI RESMI LAPORAN BENCANA WARGA TERVALIDASI) Tj\n0 -14 Td (NOMOR: ${officialRekapNoCaptured.ifBlank { "300.2.6/001-REKAP-WARGA/BPBD-MMK" }}) Tj\nET"
            val kidsRef = (0 until pageCount).joinToString(" ") { idx -> "${3 + idx} 0 R" }
            val fallbackPdf = buildString {
                appendLine("%PDF-1.4")
                appendLine("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj")
                appendLine("2 0 obj << /Type /Pages /Kids [$kidsRef] /Count $pageCount >> endobj")
                val contentObjNum = 3 + pageCount
                val fontObjNum = contentObjNum + 1
                for (idx in 0 until pageCount) {
                    val objNum = 3 + idx
                    appendLine("$objNum 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents $contentObjNum 0 R /Resources << /Font << /F1 $fontObjNum 0 R >> >> >> endobj")
                }
                appendLine("$contentObjNum 0 obj << /Length ${fallbackStream.length} >> stream")
                appendLine(fallbackStream)
                appendLine("endstream endobj")
                appendLine("$fontObjNum 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj")
                appendLine("%%EOF")
            }.toByteArray(Charsets.US_ASCII)
            val taggedBytes = TteSignaturePlacementStandard.appendAnchorsToPdfBytes(fallbackPdf, rekapSlotAnchors)
            FileOutputStream(pdfFile).use { out ->
                out.write(taggedBytes)
                out.flush()
            }
        }

        if (shareAfterExport) {
            // Open / Share PDF via Intent
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Laporan Resmi Bencana Pusdalops BPBD Mukomuko")
                putExtra(Intent.EXTRA_TEXT, "Terlampir dokumen PDF rekapitulasi resmi laporan bencana warga tervalidasi Pusdalops BPBD Kabupaten Mukomuko.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, "Buka / Bagikan Berkas PDF").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Toast.makeText(context, "Dokumen PDF berhasil dibuat & siap dibagikan!", Toast.LENGTH_SHORT).show()
        }
        return pdfFile
    }

    /**
     * Menghasilkan berkas CSV agar data laporan warga dapat diolah di Microsoft Excel / Google Sheets.
     */
    fun exportToCsv(
        context: Context,
        reports: List<CitizenDisasterReport>,
        officerName: String = "",
        officerNip: String = ""
    ) {
        if (reports.isEmpty()) {
            Toast.makeText(context, "Tidak ada data laporan untuk diekspor ke CSV", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            if (com.example.training.SandboxTrainingManager.isSandboxModeActive() ||
                reports.any { com.example.training.SandboxTrainingManager.isSandboxReportId(it.id) }
            ) {
                com.example.training.SandboxTrainingManager.markTrainingStepCompleted(
                    com.example.training.SandboxTrainingManager.STEP_4_PRINT_PDF
                )
            }
            val settings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
            val resolvedOfficer = DocumentSettingsRepository.resolveOfficerIdentity(
                context = context,
                rawName = officerName,
                rawNip = officerNip,
                settings = settings
            )
            val csvFile = File(getExportCacheDir(context), "Laporan_Bencana_Pusdalops_Mukomuko.csv")
            csvFile.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write("\uFEFF")
                writeStandardKopSuratCsvHeader(writer, settings)
                writer.write("\"DOKUMEN RESMI: REKAPITULASI LAPORAN BENCANA WARGA TERVALIDASI\"\n")
                if (com.example.training.SandboxTrainingManager.isSandboxModeActive()) {
                    writer.write("\"# ${com.example.training.SandboxTrainingManager.WATERMARK_HEADER_TEXT}\"\n")
                }
                writer.write("\n")
                // CSV Header (Dilengkapi Nama & NIP Petugas Validasi yang tersinkronisasi & Data-Driven)
                writer.write("No,ID_Laporan,Jenis_Bencana,Waktu_Kejadian,Kecamatan,Desa,Detail_Lokasi,Latitude,Longitude,Akurasi_GPS_m,Korban_Meninggal,Korban_Luka,Korban_Hilang,Status,Catatan_Tindak_Lanjut_TRC,Nama_Pelapor,Nomor_Telepon,Petugas_Validasi,NIP_Petugas_Validasi\n")

                val isOfficialCsvSession = DocumentSettingsRepository.isOfficialOfficerSessionActive(context)
                val csvOfficerName = if (isOfficialCsvSession) resolvedOfficer.formattedName else "Mode Warga (Publik)"
                val csvOfficerNip = if (isOfficialCsvSession) resolvedOfficer.nip else "-"
                // CSV Data Rows (sanitized against CSV formula injection & RFC-4180 quoted)
                reports.forEachIndexed { idx, rep ->
                    val row = listOf(
                        "${idx + 1}",
                        sanitizeCsvCell(rep.id),
                        sanitizeCsvCell(rep.disasterType),
                        sanitizeCsvCell(rep.incidentTime),
                        sanitizeCsvCell(rep.district),
                        sanitizeCsvCell(rep.village),
                        sanitizeCsvCell(rep.incidentLocation),
                        "${rep.latitude}",
                        "${rep.longitude}",
                        "${rep.gpsAccuracyMeters ?: 0f}",
                        "${rep.casualtiesDead}",
                        "${rep.casualtiesInjured}",
                        "${rep.casualtiesMissing}",
                        sanitizeCsvCell(rep.status),
                        sanitizeCsvCell(rep.additionalNotes),
                        sanitizeCsvCell(rep.reporterName),
                        sanitizeCsvCell(rep.reporterPhone),
                        sanitizeCsvCell(csvOfficerName),
                        sanitizeCsvCell(csvOfficerNip)
                    ).joinToString(",")
                    writer.write(row + "\n")
                }
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", csvFile)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Data CSV Laporan Bencana Pusdalops Mukomuko")
                putExtra(Intent.EXTRA_TEXT, "Terlampir berkas data CSV laporan bencana warga Kabupaten Mukomuko untuk pengolahan spreadsheet / Excel.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, "Buka / Bagikan Berkas CSV").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Toast.makeText(context, "Berkas CSV berhasil dibuat & siap diolah di Excel!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Gagal membuat CSV: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }

    data class DistrictWeatherExportItem(
        val districtName: String,
        val category: String,
        val temperature: Double,
        val feelsLike: Double,
        val humidity: Int,
        val windSpeed: Double,
        val windDirection: String = "Barat Daya (SW)",
        val precipitation: Double = 0.0,
        val weatherDesc: String
    )

    /**
     * Menyusun dataset standar 15 Kecamatan untuk Buletin Peta Cuaca dari cache BMKG lokal.
     */
    fun buildDefaultWeatherMapExportItems(
        context: Context
    ): List<DistrictWeatherExportItem> {
        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        val cachedMap = if (isRobolectric) {
            emptyMap()
        } else {
            try {
                kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                    kotlinx.coroutines.withTimeoutOrNull(400L) {
                        AppDatabase.getDatabase(context).weatherDao().getAllCached().associateBy { it.districtId }
                    } ?: emptyMap()
                }
            } catch (_: Exception) {
                emptyMap()
            }
        }
        return MukomukoDistricts.list.mapIndexed { idx, district ->
            val cached = cachedMap[district.id]
            val temp = cached?.temperature ?: (25.4 + (idx % 3) * 0.4)
            val feels = cached?.feelsLike ?: (temp + 6.2)
            val hum = cached?.humidity ?: (91 + (idx % 8))
            val wind = cached?.windSpeed ?: (1.0 + (idx % 4))
            val rain = cached?.precipitation ?: if (idx % 5 == 1) 6.5 else 0.0
            val desc = when {
                rain >= 5.0 -> "Langit kelabu tertutup awan tebal, potensi hujan dalam beberapa jam ke depan."
                hum >= 95 -> "Awan menutupi sebagian langit Mukomuko, cuaca terasa sejuk dan teduh."
                else -> "Sebagian besar cerah dengan sedikit awan putih tipis di pesisir."
            }
            DistrictWeatherExportItem(
                districtName = district.name,
                category = district.category,
                temperature = temp,
                feelsLike = feels,
                humidity = hum,
                windSpeed = wind,
                windDirection = "Barat Daya (SW)",
                precipitation = rain,
                weatherDesc = desc
            )
        }
    }

    /**
     * Memperbaiki otomatis berkas PDF Peta Cuaca 15 Kecamatan lama di cache yang terpotong
     * (anchor tanda tangan berada di luar tinggi halaman A4 > 805pt) agar menampilkan utuh
     * ke-15 Kecamatan, kotak Petunjuk Kesiapsiagaan, serta blok TTE QR Pejabat.
     */
    fun healLegacyTruncatedWeatherMapPdfIfNeeded(
        context: Context,
        targetPdfFile: File,
        sourceUrl: String = ""
    ): File {
        if (!targetPdfFile.exists() || targetPdfFile.length() <= 32L) return targetPdfFile
        return try {
            val anchors = TteSignaturePlacementStandard.extractAnchorsFromPdfFile(targetPdfFile)
            val hasOffPageAnchor = anchors.any { it.bottomPt > 805f || it.topPt > 750f }
            val matchedReq = try {
                val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
                repo.allRequests.value.firstOrNull { rec ->
                    (sourceUrl.isNotBlank() && (rec.pdfUrl.equals(sourceUrl, ignoreCase = true) || rec.signedPdfUrl.equals(sourceUrl, ignoreCase = true)))
                } ?: if (hasOffPageAnchor) {
                    repo.allRequests.value.firstOrNull { rec ->
                        rec.mailType.equals(com.example.model.TteDocumentCategory.PETA_CUACA_15_KECAMATAN, ignoreCase = true)
                    }
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
            val isWeatherMapRequest = matchedReq?.mailType?.equals(
                com.example.model.TteDocumentCategory.PETA_CUACA_15_KECAMATAN,
                ignoreCase = true
            ) == true || matchedReq?.nomorSurat?.contains("PETA-CUACA", ignoreCase = true) == true

            if (!hasOffPageAnchor && !isWeatherMapRequest) {
                return targetPdfFile
            }
            if (!hasOffPageAnchor && anchors.isNotEmpty() && anchors.all { it.bottomPt <= 805f }) {
                return targetPdfFile
            }

            val layerName = matchedReq?.docTitle
                ?.substringAfter("(", "")
                ?.substringBefore(")", "")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: "Suhu Udara"
            val defaultItems = buildDefaultWeatherMapExportItems(context)
            val regenerated = exportWeatherMapToPdf(
                context = context,
                items = defaultItems,
                activeLayerName = layerName,
                shareAfterExport = false,
                overrideNomorSurat = matchedReq?.nomorSurat?.takeIf { it.isNotBlank() },
                overrideApprovedTte = matchedReq?.takeIf { it.isApproved && it.docId.isNotBlank() }
            )
            if (regenerated.exists() && regenerated.length() > 128L) {
                regenerated.copyTo(targetPdfFile, overwrite = true)
            }
            targetPdfFile
        } catch (_: Exception) {
            targetPdfFile
        }
    }

    /**
     * Menghasilkan dokumen PDF resmi A4 berisi Peta Cuaca & Iklim 15 Kecamatan Kabupaten Mukomuko,
     * mencakup overlay Curah Hujan Radar, Suhu Udara, dan Kecepatan Angin untuk diseminasi informasi publik.
     */
    fun exportWeatherMapToPdf(
        context: Context,
        items: List<DistrictWeatherExportItem>,
        activeLayerName: String,
        shareAfterExport: Boolean = true,
        overrideNomorSurat: String? = null,
        overrideApprovedTte: com.example.model.SignatureRequestRecord? = null
    ): File {
        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        val outputFile = File(getExportCacheDir(context), "Peta_Cuaca_15_Kecamatan_Mukomuko_${System.currentTimeMillis()}.pdf")
        val capturedAnchors = mutableListOf<TteSignaturePlacementStandard.StandardSignatureSlotAnchor>()
        val pageWidth = A4_PAGE_WIDTH
        val pageHeight = A4_PAGE_HEIGHT
        if (!isRobolectric) {
            val pdfDoc = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
                val page = pdfDoc.startPage(pageInfo)
                val canvas = page.canvas
                drawWeatherMapPageToCanvas(
                    context = context,
                    canvas = canvas,
                    pageWidth = pageWidth,
                    pageHeight = pageHeight,
                    items = items,
                    activeLayerName = activeLayerName,
                    overrideNomorSurat = overrideNomorSurat,
                    overrideApprovedTte = overrideApprovedTte,
                    onSlotAnchors = { capturedAnchors.addAll(it) }
                )
                pdfDoc.finishPage(page)

                FileOutputStream(outputFile).use { out ->
                    pdfDoc.writeTo(out)
                }
                TteSignaturePlacementStandard.appendAnchorsToPdfFile(outputFile, capturedAnchors)
            } finally {
                try {
                    pdfDoc.close()
                } catch (_: Exception) {}
            }
        } else {
            val bmp = Bitmap.createBitmap(pageWidth, pageHeight, Bitmap.Config.ARGB_8888)
            try {
                drawWeatherMapPageToCanvas(
                    context = context,
                    canvas = Canvas(bmp),
                    pageWidth = pageWidth,
                    pageHeight = pageHeight,
                    items = items,
                    activeLayerName = activeLayerName,
                    overrideNomorSurat = overrideNomorSurat,
                    overrideApprovedTte = overrideApprovedTte,
                    onSlotAnchors = { capturedAnchors.addAll(it) }
                )
            } finally {
                runCatching { if (!bmp.isRecycled) bmp.recycle() }
            }
            val fallbackStream = "BT\n/F1 11 Tf 40 800 Td (BULETIN PETA CUACA & PERINGATAN DINI 15 KECAMATAN) Tj\nET"
            val fallbackPdf = buildString {
                appendLine("%PDF-1.4")
                appendLine("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj")
                appendLine("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj")
                appendLine("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj")
                appendLine("4 0 obj << /Length ${fallbackStream.length} >> stream")
                appendLine(fallbackStream)
                appendLine("endstream endobj")
                appendLine("5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj")
                appendLine("%%EOF")
            }.toByteArray(Charsets.US_ASCII)
            val taggedBytes = TteSignaturePlacementStandard.appendAnchorsToPdfBytes(fallbackPdf, capturedAnchors)
            FileOutputStream(outputFile).use { out ->
                out.write(taggedBytes)
                out.flush()
            }
        }

        if (shareAfterExport) {
            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outputFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Peta Cuaca 15 Kecamatan Mukomuko")
                    putExtra(Intent.EXTRA_TEXT, "Terlampir dokumen PDF Buletin Peta Cuaca & Radar BMKG 15 Kecamatan Kabupaten Mukomuko.")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(shareIntent, "Buka / Bagikan Peta Cuaca PDF").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                Toast.makeText(context, "Dokumen PDF Peta Cuaca berhasil diterbitkan!", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {}
        }

        return outputFile
    }

    internal fun drawWeatherMapPageToCanvas(
        context: Context,
        canvas: Canvas,
        pageWidth: Int = A4_PAGE_WIDTH,
        pageHeight: Int = A4_PAGE_HEIGHT,
        items: List<DistrictWeatherExportItem>,
        activeLayerName: String,
        documentSettings: DocumentSettings? = null,
        overrideNomorSurat: String? = null,
        overrideApprovedTte: com.example.model.SignatureRequestRecord? = null,
        onSlotAnchors: ((List<TteSignaturePlacementStandard.StandardSignatureSlotAnchor>) -> Unit)? = null
    ) {
        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 7.6f
            isAntiAlias = true
        }

        val boldTextPaint = Paint().apply {
            color = Color.BLACK
            textSize = 7.6f
            isFakeBoldText = true
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.8f
        }

        val headerBgPaint = Paint().apply {
            color = Color.rgb(241, 245, 249)
        }

        val margin = STANDARD_MARGIN
        val settings = (documentSettings ?: runCatching { DocumentSettingsRepository.getCachedOrDefaultSettings(context) }.getOrElse { DocumentSettings() }).clamped()
        var y = drawKopSuratResmi(
            context = context,
            canvas = canvas,
            pageWidth = pageWidth,
            margin = margin,
            documentSettings = settings,
            spacingAfterLine = 22f
        )

        // Judul Dokumen & Nomor Naskah Dinas Resmi
        val weatherMapDocKey = com.example.model.TteDocumentCategory.buildStableKey(
            com.example.model.TteDocumentCategory.PETA_CUACA_15_KECAMATAN,
            "PETA_CUACA_${activeLayerName}_${items.size}"
        )
        val officialWeatherMapNo = overrideNomorSurat?.takeIf { it.isNotBlank() }
            ?: com.example.model.OfficialDocumentNumbering.resolveSequentialOfficialNumber(
                context = context,
                classification = com.example.model.ArchiveClassification.PENCEGAHAN_KESIAPSIAGAAN,
                subTag = "PETA-CUACA",
                documentKey = weatherMapDocKey
            )
        val docTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.8f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val docNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.4f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "BULETIN PETA CUACA & PERINGATAN DINI 15 KECAMATAN",
            x = pageWidth / 2f,
            y = y,
            maxWidth = pageWidth - (margin * 2f),
            basePaint = docTitlePaint,
            initialFontSize = 10.8f,
            minFontSize = 8.5f
        )
        y += 10.5f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Nomor : $officialWeatherMapNo",
            x = pageWidth / 2f,
            y = y,
            maxWidth = pageWidth - (margin * 2f),
            basePaint = docNumberPaint,
            initialFontSize = 8.4f,
            minFontSize = 6.8f
        )
        y += 10.5f

        val sdf = SimpleDateFormat("EEEE, dd MMMM yyyy - HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        val currentTimeStr = sdf.format(Date())
        val resolvedOfficer = DocumentSettingsRepository.resolveOfficerIdentity(
            context = context,
            settings = settings
        )
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.8f
            textAlign = Paint.Align.CENTER
        }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Waktu Penerbitan: $currentTimeStr  |  Mode Overlay: $activeLayerName",
            x = pageWidth / 2f,
            y = y,
            maxWidth = pageWidth - (margin * 2f),
            basePaint = metaPaint,
            initialFontSize = 7.8f,
            minFontSize = settings.minFontSize
        )
        y += 9.5f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = resolveOfficerMetaTextForMode(
                context = context,
                officialText = "Petugas: ${resolvedOfficer.formattedName} (${resolvedOfficer.nipLine})",
                publicModeText = "Akses Publik: Mode Warga  |  Pusdalops-PB BPBD Kab. Mukomuko"
            ),
            x = pageWidth / 2f,
            y = y,
            maxWidth = pageWidth - (margin * 2f),
            basePaint = metaPaint,
            initialFontSize = 7.8f,
            minFontSize = settings.minFontSize
        )
        y += 10.5f

        // Kotak Ringkasan Ekstrem Cuaca (Presisi dalam batas margin halaman A4)
        val maxRain = items.maxByOrNull { it.precipitation }
        val maxTemp = items.maxByOrNull { it.temperature }
        val minTemp = items.minByOrNull { it.temperature }
        val maxWind = items.maxByOrNull { it.windSpeed }

        val tableLeft = margin
        val tableRight = pageWidth - margin
        val tableWidth = pageWidth - (margin * 2f) // 523f untuk A4 (595 - 72)

        val summaryTitlePaint = Paint(boldTextPaint).apply {
            color = Color.BLACK
            textSize = 7.4f
            textAlign = Paint.Align.LEFT
        }
        val summaryBodyPaint = Paint(textPaint).apply {
            color = Color.BLACK
            textSize = 7.0f
            textAlign = Paint.Align.LEFT
        }

        val summaryInnerPad = 10f
        val summaryGap = 12f
        val summaryColWidth = ((tableWidth - (summaryInnerPad * 2f) - summaryGap) / 2f).toInt()
        val leftSummaryText =
            "• Curah Hujan Tertinggi: ${maxRain?.districtName ?: "-"} (${maxRain?.precipitation ?: 0.0} mm/j)\n" +
            "• Suhu Ekstrem: Maks ${maxTemp?.districtName ?: "-"} (${maxTemp?.temperature ?: 0.0}°C) | Min ${minTemp?.districtName ?: "-"} (${minTemp?.temperature ?: 0.0}°C)"
        val rightSummaryText =
            "• Angin Maksimal: ${maxWind?.districtName ?: "-"} (${maxWind?.windSpeed?.toInt() ?: 0} km/j - ${maxWind?.windDirection ?: "-"})\n" +
            "• Pemantauan: Siaga Sensor Telemetri & Stasiun BMKG"

        val leftSummaryLayout = buildAutoFitStaticLayout(
            text = leftSummaryText,
            maxWidth = summaryColWidth,
            paint = summaryBodyPaint,
            maxLines = 3,
            minTextSize = 6.2f,
            lineSpacingExtra = 0.8f,
            lineSpacingMultiplier = 1.05f
        )
        val rightSummaryLayout = buildAutoFitStaticLayout(
            text = rightSummaryText,
            maxWidth = summaryColWidth,
            paint = summaryBodyPaint,
            maxLines = 3,
            minTextSize = 6.2f,
            lineSpacingExtra = 0.8f,
            lineSpacingMultiplier = 1.05f
        )

        val summaryContentH = max(leftSummaryLayout.height, rightSummaryLayout.height).toFloat()
        val summaryBoxHeight = 16f + summaryContentH + 5f
        val summaryRect = RectF(tableLeft, y, tableRight, y + summaryBoxHeight)
        canvas.drawRoundRect(summaryRect, 6f, 6f, Paint().apply { color = Color.rgb(254, 242, 242) })
        canvas.drawRoundRect(summaryRect, 6f, 6f, Paint().apply { color = Color.rgb(252, 165, 165); style = Paint.Style.STROKE; strokeWidth = 1f })

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "RINGKASAN PARAMETER METEOROLOGI KABUPATEN MUKOMUKO",
            x = tableLeft + summaryInnerPad,
            y = y + 11.5f,
            maxWidth = tableWidth - (summaryInnerPad * 2f),
            basePaint = summaryTitlePaint,
            initialFontSize = 7.4f,
            minFontSize = 6.2f
        )

        canvas.save()
        canvas.translate(tableLeft + summaryInnerPad, y + 15.5f)
        leftSummaryLayout.draw(canvas)
        canvas.restore()

        canvas.save()
        canvas.translate(tableRight - summaryInnerPad - summaryColWidth, y + 15.5f)
        rightSummaryLayout.draw(canvas)
        canvas.restore()

        y += summaryBoxHeight + 7f

        // Tabel 15 Kecamatan - Pembagian Lebar Kolom Proporsional 8 Kolom (Kondisi 27% agar muat 1-2 baris)
        val colWeights = floatArrayOf(
            0.15f,  // 0: Kecamatan (15%)
            0.16f,  // 1: Karakter Wilayah (16%)
            0.085f, // 2: Hujan (8.5%)
            0.085f, // 3: Suhu (8.5%)
            0.085f, // 4: Terasa (8.5%)
            0.085f, // 5: Angin (8.5%)
            0.08f,  // 6: RH (8%)
            0.27f   // 7: Kondisi (27%)
        )
        val colBounds = FloatArray(colWeights.size + 1)
        colBounds[0] = tableLeft
        for (i in colWeights.indices) {
            colBounds[i + 1] = colBounds[i] + (tableWidth * colWeights[i])
        }
        colBounds[colWeights.size] = tableRight

        fun colStart(idx: Int) = colBounds[idx]
        fun colWidth(idx: Int) = colBounds[idx + 1] - colBounds[idx]
        fun colCenter(idx: Int) = (colBounds[idx] + colBounds[idx + 1]) / 2f

        val headerTextLeftPaint = Paint(boldTextPaint).apply {
            color = Color.BLACK
            textSize = 7.1f
            textAlign = Paint.Align.LEFT
        }
        val headerTextCenterPaint = Paint(boldTextPaint).apply {
            color = Color.BLACK
            textSize = 7.1f
            textAlign = Paint.Align.CENTER
        }
        val cellTextLeftPaint = Paint(textPaint).apply {
            color = Color.BLACK
            textSize = 6.8f
            textAlign = Paint.Align.LEFT
        }
        val cellBoldLeftPaint = Paint(boldTextPaint).apply {
            color = Color.BLACK
            textSize = 6.9f
            textAlign = Paint.Align.LEFT
        }
        val cellTextCenterPaint = Paint(textPaint).apply {
            color = Color.BLACK
            textSize = 6.9f
            textAlign = Paint.Align.CENTER
        }

        // Table Header
        val tableStartY = y
        val headerHeight = 20f
        val thRect = RectF(tableLeft, y, tableRight, y + headerHeight)
        canvas.drawRect(thRect, headerBgPaint)
        canvas.drawLine(tableLeft, y, tableRight, y, linePaint)
        canvas.drawLine(tableLeft, y + headerHeight, tableRight, y + headerHeight, linePaint)

        val headerBaselineY = y + 12.5f
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Kecamatan", colStart(0) + 4f, headerBaselineY, headerTextLeftPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Karakter Wilayah", colStart(1) + 4f, headerBaselineY, headerTextLeftPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Hujan", colCenter(2), headerBaselineY - 2.5f, headerTextCenterPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "(mm/j)", colCenter(2), headerBaselineY + 4.5f, Paint(headerTextCenterPaint).apply { textSize = 5.9f })
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Suhu", colCenter(3), headerBaselineY - 2.5f, headerTextCenterPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "(°C)", colCenter(3), headerBaselineY + 4.5f, Paint(headerTextCenterPaint).apply { textSize = 5.9f })
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Terasa", colCenter(4), headerBaselineY - 2.5f, headerTextCenterPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "(°C)", colCenter(4), headerBaselineY + 4.5f, Paint(headerTextCenterPaint).apply { textSize = 5.9f })
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Angin", colCenter(5), headerBaselineY - 2.5f, headerTextCenterPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "(km/j)", colCenter(5), headerBaselineY + 4.5f, Paint(headerTextCenterPaint).apply { textSize = 5.9f })
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "RH (%)", colCenter(6), headerBaselineY, headerTextCenterPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Kondisi", colStart(7) + 4f, headerBaselineY, headerTextLeftPaint)
        y += headerHeight

        // Pra-hitung tinggi Kotak SOP Peringatan Dini & Kotak TTE agar ke-15 baris tabel dijamin muat 100% di atasnya
        val sopTextWidth = (tableWidth - 20f).toInt()
        val sopNoteText =
            "1. Wilayah pesisir (Kota Mukomuko, Teramang Jaya, Ipuh, Air Rami) mewaspadai pasang surut air laut dan angin kencang.\n" +
            "2. Wilayah perbukitan (V Koto, Malin Deman, Selagan Raya) mewaspadai potensi longsor bila curah hujan >15 mm/jam berturut-turut."
        val sopLayout = buildAutoFitStaticLayout(
            text = sopNoteText,
            maxWidth = sopTextWidth,
            paint = Paint(textPaint).apply { color = Color.BLACK; textSize = 6.9f; textAlign = Paint.Align.LEFT },
            maxLines = 3,
            minTextSize = 6.0f,
            lineSpacingExtra = 0.8f,
            lineSpacingMultiplier = 1.05f
        )
        val noteBoxHeight = 16f + sopLayout.height + 5f
        val reservedSigBoxH = 98f
        val reservedFooterH = 36f
        val maxTableBottomY = (pageHeight - reservedFooterH - reservedSigBoxH - 7f - noteBoxHeight - 7f).coerceAtLeast(y + 270f)
        val maxRowBudgetH = ((maxTableBottomY - y) / items.size.coerceAtLeast(1).toFloat()).coerceIn(18.5f, 26.5f)

        // Table Rows (15 Kecamatan) dengan tinggi baris terkendali agar tidak pernah memotong baris ke-15 & blok TTE
        items.forEachIndexed { index, item ->
            val kecLayout = buildAutoFitStaticLayout(
                text = "${index + 1}. ${item.districtName}",
                maxWidth = (colWidth(0) - 7f).toInt(),
                paint = cellBoldLeftPaint,
                maxLines = 2,
                minTextSize = 5.4f,
                lineSpacingExtra = 0.6f,
                lineSpacingMultiplier = 1.04f
            )
            val katLayout = buildAutoFitStaticLayout(
                text = item.category,
                maxWidth = (colWidth(1) - 7f).toInt(),
                paint = cellTextLeftPaint,
                maxLines = 2,
                minTextSize = 5.4f,
                lineSpacingExtra = 0.6f,
                lineSpacingMultiplier = 1.04f
            )
            val kondisiLayout = buildAutoFitStaticLayout(
                text = item.weatherDesc,
                maxWidth = (colWidth(7) - 8f).toInt(),
                paint = cellTextLeftPaint,
                maxLines = 2,
                minTextSize = 5.4f,
                lineSpacingExtra = 0.6f,
                lineSpacingMultiplier = 1.04f
            )

            val maxTextHeight = max(kecLayout.height, max(katLayout.height, kondisiLayout.height)).toFloat()
            val rowHeight = (maxTextHeight + 4.5f).coerceIn(18.5f, maxRowBudgetH)
            val rowBaselineY = y + (rowHeight / 2f) + 2.3f

            if (index % 2 == 1) {
                canvas.drawRect(RectF(tableLeft, y, tableRight, y + rowHeight), Paint().apply { color = Color.rgb(248, 250, 252) })
            }

            // Kolom 0: Kecamatan (StaticLayout vertikal rata tengah)
            canvas.save()
            canvas.translate(colStart(0) + 4f, y + (rowHeight - kecLayout.height) / 2f)
            kecLayout.draw(canvas)
            canvas.restore()

            // Kolom 1: Karakter Wilayah (StaticLayout vertikal rata tengah)
            canvas.save()
            canvas.translate(colStart(1) + 4f, y + (rowHeight - katLayout.height) / 2f)
            katLayout.draw(canvas)
            canvas.restore()

            // Kolom 2: Hujan highlight (Rata Tengah, hitam pekat sesuai tata naskah dinas)
            val rainPaint = if (item.precipitation >= 5.0) {
                Paint(cellTextCenterPaint).apply { color = Color.BLACK; isFakeBoldText = true }
            } else {
                Paint(cellTextCenterPaint).apply { color = Color.BLACK }
            }
            canvas.drawText("%.1f".format(item.precipitation), colCenter(2), rowBaselineY, rainPaint)

            // Kolom 3 & 4: Suhu & Terasa (Rata Tengah)
            canvas.drawText("%.1f°C".format(item.temperature), colCenter(3), rowBaselineY, cellTextCenterPaint)
            canvas.drawText("%.1f°C".format(item.feelsLike), colCenter(4), rowBaselineY, cellTextCenterPaint)

            // Kolom 5 & 6: Angin & Kelembapan (Rata Tengah)
            canvas.drawText("${item.windSpeed.toInt()}", colCenter(5), rowBaselineY, cellTextCenterPaint)
            canvas.drawText("${item.humidity}%", colCenter(6), rowBaselineY, cellTextCenterPaint)

            // Kolom 7: Kondisi (StaticLayout vertikal rata tengah, berakhir presisi di dalam margin kanan)
            canvas.save()
            canvas.translate(colStart(7) + 4f, y + (rowHeight - kondisiLayout.height) / 2f)
            kondisiLayout.draw(canvas)
            canvas.restore()

            y += rowHeight
            canvas.drawLine(tableLeft, y, tableRight, y, linePaint)
        }

        // Garis Vertikal Pemisah Kolom & Bingkai Tabel
        for (boundX in colBounds) {
            canvas.drawLine(boundX, tableStartY, boundX, y, linePaint)
        }
        canvas.drawRect(
            RectF(tableLeft, tableStartY, tableRight, y),
            Paint().apply { color = Color.rgb(148, 163, 184); style = Paint.Style.STROKE; strokeWidth = 0.9f }
        )

        y += 7f

        // Catatan SOP Peringatan Dini
        val noteRect = RectF(tableLeft, y, tableRight, y + noteBoxHeight)
        canvas.drawRoundRect(noteRect, 6f, 6f, Paint().apply { color = Color.rgb(255, 251, 235) })
        canvas.drawRoundRect(noteRect, 6f, 6f, Paint().apply { color = Color.rgb(253, 230, 138); style = Paint.Style.STROKE; strokeWidth = 1f })

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "PETUNJUK KESIAPSIAGAAN & DISPOSISI KEBENCANAAN:",
            x = tableLeft + 10f,
            y = y + 11.5f,
            maxWidth = tableWidth - 20f,
            basePaint = Paint(boldTextPaint).apply { color = Color.BLACK; textAlign = Paint.Align.LEFT },
            initialFontSize = 7.3f,
            minFontSize = 6.2f
        )
        canvas.save()
        canvas.translate(tableLeft + 10f, y + 15.5f)
        sopLayout.draw(canvas)
        canvas.restore()

        y += noteBoxHeight + 7f

        // Sumber Informasi & Blok Pengesahan Pejabat / Petugas (beserta QR TTE di tengah apabila disetujui)
        val approvedWeatherMapTte = overrideApprovedTte ?: try {
            val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
            val canonicalKey = com.example.model.TteDocumentCategory.buildStableKey(
                com.example.model.TteDocumentCategory.PETA_CUACA_15_KECAMATAN,
                "PETA_CUACA_${activeLayerName}_${items.size}"
            )
            repo.allRequests.value.firstOrNull { rec ->
                rec.isApproved &&
                    rec.docId.isNotBlank() &&
                    (rec.mailId.equals(canonicalKey, ignoreCase = true) ||
                        rec.nomorSurat.equals(officialWeatherMapNo, ignoreCase = true) ||
                        rec.mailType.equals(com.example.model.TteDocumentCategory.PETA_CUACA_15_KECAMATAN, ignoreCase = true))
            }
        } catch (_: Exception) {
            null
        }

        val leftInfoW = tableWidth * 0.58f
        val rightSigW = tableWidth - leftInfoW - 8f
        val rightSigLeft = tableLeft + leftInfoW + 8f
        val availBottomH = (pageHeight - 34f - y).coerceAtLeast(92f)
        val sigBoxH = reservedSigBoxH.coerceAtMost(availBottomH)

        drawWrappedText(
            canvas = canvas,
            text = "Sumber Data & Informasi: Stasiun Meteorologi BMKG Fatmawati Bengkulu & Jaringan Sensor Telemetri BPBD Mukomuko.\nDokumen diseminasi peringatan dini cuaca & iklim 15 Kecamatan Kabupaten Mukomuko.",
            x = tableLeft,
            topY = y + 4f,
            maxWidth = leftInfoW.toInt(),
            paint = Paint(textPaint).apply { color = Color.BLACK; textSize = 7.0f; textAlign = Paint.Align.LEFT },
            maxLines = 5
        )

        val sigBox = RectF(rightSigLeft, y, tableRight, y + sigBoxH)
        canvas.drawRoundRect(sigBox, 5f, 5f, Paint().apply { color = Color.rgb(248, 250, 252) })
        canvas.drawRoundRect(sigBox, 5f, 5f, Paint().apply { color = Color.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 0.8f })
        val sigCenterX = sigBox.centerX()
        val sigInnerMaxW = (rightSigW - 10f).coerceAtLeast(80f)
        val weatherMapSigState = resolveDocumentSignatureBoxState(
            context = context,
            defaultRoleTitle = "Petugas / Manajer Pusdalops-PB",
            resolvedOfficer = resolvedOfficer,
            approvedTte = approvedWeatherMapTte
        )

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = weatherMapSigState.headerText,
            x = sigCenterX,
            y = sigBox.top + 11.5f,
            maxWidth = sigInnerMaxW,
            basePaint = Paint(boldTextPaint).apply { textAlign = Paint.Align.CENTER; textSize = 6.8f },
            initialFontSize = 6.8f,
            minFontSize = 5.4f
        )

        val weatherSlotTop = sigBox.top + 15.5f
        val weatherSlotBottom = sigBox.bottom - 22.5f
        onSlotAnchors?.invoke(
            listOf(
                TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                    slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_BOX,
                    pageIndex = 0,
                    centerXPt = sigCenterX,
                    topPt = weatherSlotTop,
                    bottomPt = weatherSlotBottom,
                    maxWidthPt = sigInnerMaxW,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
                )
            )
        )

        weatherMapSigState.approvedTte?.let { tte ->
            TteSignaturePlacementStandard.drawQrCenteredInBounds(
                canvas = canvas,
                centerXPt = sigCenterX,
                topPt = weatherSlotTop,
                bottomPt = weatherSlotBottom,
                maxWidthPt = sigInnerMaxW,
                verifyUrl = tte.effectiveVerifyUrl,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
            )
        }

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = weatherMapSigState.primaryText,
            x = sigCenterX,
            y = sigBox.bottom - 14.0f,
            maxWidth = sigInnerMaxW,
            basePaint = Paint(boldTextPaint).apply {
                textAlign = Paint.Align.CENTER
                isUnderlineText = weatherMapSigState.showOfficerIdentity
                textSize = 6.8f
            },
            initialFontSize = 6.8f,
            minFontSize = 5.4f
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = weatherMapSigState.secondaryText,
            x = sigCenterX,
            y = sigBox.bottom - 5.2f,
            maxWidth = sigInnerMaxW,
            basePaint = Paint(textPaint).apply { textAlign = Paint.Align.CENTER; textSize = 6.2f },
            initialFontSize = 6.2f,
            minFontSize = 5.0f
        )

        drawFooterAtribusiResmi(
            canvas = canvas,
            pageWidth = pageWidth,
            pageHeight = pageHeight,
            margin = margin,
            documentSettings = settings,
            textColor = Color.BLACK
        )
    }

    /**
     * Mengambil data ringkasan bencana bulanan (Januari s/d bulan berjalan) dan proporsi Pie Chart
     * dari database lokal + baseline musiman BPBD Mukomuko untuk dilampirkan otomatis pada PDF Laporan Harian.
     */
    suspend fun buildDefaultMonthlyAnalyticsForAttachment(
        context: Context,
        selectedYear: Int = Calendar.getInstance().get(Calendar.YEAR),
        districtFilter: String? = null
    ): Pair<List<MonthlyDisasterSummary>, List<PieSliceData>> {
        val reports = try {
            AppDatabase.getDatabase(context).weatherDao().getAllCitizenDisasterReportsSync().map { entity ->
                CitizenDisasterReport(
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
                    reporterName = entity.reporterName,
                    reporterPhone = entity.reporterPhone,
                    additionalNotes = entity.additionalNotes,
                    timestamp = entity.timestamp,
                    status = entity.status
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
        val currentMonthIndex = Calendar.getInstance().get(Calendar.MONTH)
        val allMonths = buildMonthlyDisasterSummaries(
            reports = reports,
            selectedYear = selectedYear,
            districtFilter = districtFilter,
            includeHistoricalBaseline = false
        )
        val activeMonths = allMonths.filter { it.monthIndex <= currentMonthIndex }
            .ifEmpty { allMonths.take(currentMonthIndex + 1) }
        val pieSlices = buildPieSlices(activeMonths, reports, pieMode = 0, includeHistoricalBaseline = false)
        return Pair(activeMonths, pieSlices)
    }

    /**
     * Menghasilkan dokumen PDF resmi A4 berisi Ringkasan & Statistik Data Bencana Bulanan
     * (lengkap dengan visualisasi Grafik Batang, Pie Chart proporsi bencana, KPI Eksekutif,
     * dan Tabel Matriks Januari s/d Bulan Berjalan) untuk lampiran laporan resmi harian Pusdalops BPBD.
     *
     * Menyimpan berkas langsung ke folder Downloads perangkat (via MediaStore pada Android 10+)
     * serta membuka lembar berbagi/pratinjau PDF melalui FileProvider.
     */
    fun generateMonthlyAnalyticsDraftPdfFile(
        context: Context,
        monthlyData: List<MonthlyDisasterSummary>,
        pieSlices: List<PieSliceData>,
        selectedYear: Int,
        scopeLabel: String,
        isHistoricalBaselineIncluded: Boolean = false
    ): File {
        val safeScope = scopeLabel.replace(Regex("[^A-Za-z0-9]"), "_").take(20)
        val draftDir = File(context.cacheDir, "tte_draft_pdfs").apply { if (!exists()) mkdirs() }
        val outFile = File(draftDir, "Draft_Statistik_Bencana_${selectedYear}_$safeScope.pdf")
        val pdfDoc = PdfDocument()
        val capturedAnchors = mutableListOf<TteSignaturePlacementStandard.StandardSignatureSlotAnchor>()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(A4_PAGE_WIDTH, A4_PAGE_HEIGHT, 1).create()
            val page = pdfDoc.startPage(pageInfo)
            drawMonthlyDisasterAnalyticsPage(
                context = context,
                canvas = page.canvas,
                monthlyData = monthlyData,
                pieSlices = pieSlices,
                selectedYear = selectedYear,
                scopeLabel = scopeLabel,
                isHistoricalBaselineIncluded = isHistoricalBaselineIncluded,
                onSlotAnchors = { capturedAnchors.addAll(it) }
            )
            pdfDoc.finishPage(page)
            FileOutputStream(outFile).use { out ->
                pdfDoc.writeTo(out)
                out.flush()
            }
            TteSignaturePlacementStandard.appendAnchorsToPdfFile(outFile, capturedAnchors)
        } finally {
            runCatching { pdfDoc.close() }
        }
        return outFile
    }

    fun exportMonthlyDisasterAnalyticsToPdf(
        context: Context,
        monthlyData: List<MonthlyDisasterSummary>,
        pieSlices: List<PieSliceData>,
        selectedYear: Int,
        scopeLabel: String,
        isHistoricalBaselineIncluded: Boolean = false
    ): File? {
        if (monthlyData.isEmpty()) {
            Toast.makeText(context, "Tidak ada data ringkasan bencana bulanan untuk diunduh", Toast.LENGTH_SHORT).show()
            return null
        }

        return try {
            val safeScope = scopeLabel.replace(Regex("[^A-Za-z0-9]"), "_").take(20)
            val fileName = "Ringkasan_Statistik_Bencana_Bulanan_BPBD_Mukomuko_${selectedYear}_$safeScope.pdf"
            val cachePdfFile = File(getExportCacheDir(context), fileName)

            val pdfDoc = PdfDocument()
            val capturedAnchors = mutableListOf<TteSignaturePlacementStandard.StandardSignatureSlotAnchor>()
            try {
                val pageWidth = A4_PAGE_WIDTH // Standar A4 (points)
                val pageHeight = A4_PAGE_HEIGHT // Standar A4 (points)
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
                val page = pdfDoc.startPage(pageInfo)
                drawMonthlyDisasterAnalyticsPage(
                    context = context,
                    canvas = page.canvas,
                    monthlyData = monthlyData,
                    pieSlices = pieSlices,
                    selectedYear = selectedYear,
                    scopeLabel = scopeLabel,
                    isHistoricalBaselineIncluded = isHistoricalBaselineIncluded,
                    onSlotAnchors = { capturedAnchors.addAll(it) }
                )
                pdfDoc.finishPage(page)

                // Simpan ke subfolder cacheDir yang sesuai file_paths.xml untuk FileProvider Share/View
                FileOutputStream(cachePdfFile).use { out ->
                    pdfDoc.writeTo(out)
                }
                TteSignaturePlacementStandard.appendAnchorsToPdfFile(cachePdfFile, capturedAnchors)
            } finally {
                try {
                    pdfDoc.close()
                } catch (_: Exception) {}
            }

            // Simpan juga langsung ke folder Downloads perangkat (Android 10+ / API 29+) tanpa izin penyimpanan
            var savedToDownloads = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    val resolver = context.contentResolver
                    val contentValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val downloadUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                    if (downloadUri != null) {
                        resolver.openOutputStream(downloadUri)?.use { outStream ->
                            cachePdfFile.inputStream().use { inStream ->
                                inStream.copyTo(outStream)
                            }
                        }
                        savedToDownloads = true
                    }
                } catch (_: Exception) {}
            }

            // Buka dialog bagikan / lihat PDF via FileProvider
            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cachePdfFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(
                        Intent.EXTRA_SUBJECT,
                        "Laporan PDF Statistik Bencana Bulanan BPBD Mukomuko ($selectedYear)"
                    )
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Terlampir dokumen PDF resmi Ringkasan & Statistik Data Bencana Bulanan ($selectedYear - $scopeLabel) untuk lampiran laporan harian Pusdalops BPBD Kabupaten Mukomuko."
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                val chooser = Intent.createChooser(shareIntent, "Unduh / Lampirkan PDF Statistik Bulanan").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            } catch (_: Exception) {}

            val toastMsg = if (savedToDownloads) {
                "PDF tersimpan di folder Downloads/$fileName & siap dilampirkan!"
            } else {
                "Dokumen PDF berhasil dibuat & siap dilampirkan!"
            }
            Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()

            cachePdfFile
        } catch (e: Exception) {
            Toast.makeText(context, "Gagal mengunduh PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            null
        }
    }

    /**
     * Menggambar 1 halaman penuh Laporan Resmi Ringkasan & Statistik Data Bencana Bulanan
     * ke atas Canvas A4 (baik saat diunduh mandiri maupun sebagai halaman lampiran Laporan Harian).
     *
     * Hanya menampilkan baris dari Januari hingga bulan berjalan saat ini (`Calendar.MONTH`).
     */
    fun drawMonthlyDisasterAnalyticsPage(
        context: Context,
        canvas: Canvas,
        monthlyData: List<MonthlyDisasterSummary>,
        pieSlices: List<PieSliceData>,
        selectedYear: Int,
        scopeLabel: String,
        documentSettings: DocumentSettings? = null,
        isHistoricalBaselineIncluded: Boolean = false,
        pageIndex: Int = 0,
        onSlotAnchors: ((List<TteSignaturePlacementStandard.StandardSignatureSlotAnchor>) -> Unit)? = null,
        embeddedApprovedTte: com.example.model.SignatureRequestRecord? = null,
        defaultSignatoryRoleTitle: String? = null,
        signatoryOfficerOverride: com.example.data.repository.ResolvedDocumentOfficer? = null
    ) {
        val nowCal = Calendar.getInstance()
        val currentYear = nowCal.get(Calendar.YEAR)
        val currentMonthIndex = nowCal.get(Calendar.MONTH)
        val activeMonthlyData = when {
            selectedYear < currentYear -> monthlyData
            selectedYear == currentYear -> monthlyData
                .filter { it.monthIndex <= currentMonthIndex }
                .ifEmpty { monthlyData.take(currentMonthIndex + 1) }
            else -> emptyList()
        }
        if (activeMonthlyData.isEmpty()) return

        val lastMonthNameUpper = activeMonthlyData.last().monthFull.uppercase(Locale.getDefault())
        val lastMonthShort = activeMonthlyData.last().monthShort

        val settings = (documentSettings ?: DocumentSettingsRepository.getCachedOrDefaultSettings(context)).clamped()
        val resolvedOfficer = DocumentSettingsRepository.resolveOfficerIdentity(
            context = context,
            settings = settings
        )
        val resolvedBoxSignatory = signatoryOfficerOverride ?: resolvedOfficer
        val rawOfficerName = "${resolvedOfficer.formattedName} (${resolvedOfficer.nipLine})"

        val pageWidth = A4_PAGE_WIDTH
        val pageHeight = A4_PAGE_HEIGHT
        val margin = STANDARD_MARGIN

        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 11.5f
            isFakeBoldText = true
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }

        val sectionHeaderPaint = Paint().apply {
            color = Color.BLACK
            textSize = 9f
            isFakeBoldText = true
            isAntiAlias = true
        }

        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 7.8f
            isAntiAlias = true
        }

        val boldTextPaint = Paint().apply {
            color = Color.BLACK
            textSize = 7.8f
            isFakeBoldText = true
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.8f
            isAntiAlias = true
        }

        // 1. Kop Surat Resmi Terstandarisasi (Kiri: Kab. Mukomuko, Kanan: BPBD)
        var y = drawKopSuratResmi(context, canvas, pageWidth, margin, documentSettings = settings)

        // 2. Judul Dokumen, Nomor Resmi & Metadata
        val usableWidth = pageWidth - (margin * 2f)
        val analyticsDocKey = com.example.model.TteDocumentCategory.buildStableKey(
            com.example.model.TteDocumentCategory.ANALISIS_TREN_BENCANA,
            "${selectedYear}_${scopeLabel}_${isHistoricalBaselineIncluded}"
        )
        val officialAnalyticsNo = com.example.model.OfficialDocumentNumbering.resolveSequentialOfficialNumber(
            context = context,
            classification = com.example.model.ArchiveClassification.LAPORAN_BULANAN,
            subTag = "STAT-$selectedYear",
            documentKey = analyticsDocKey
        )
        val docTitlePaint = Paint(titlePaint).apply {
            color = Color.BLACK
            textSize = 10.5f
        }
        val docNumberPaint = Paint(titlePaint).apply {
            color = Color.BLACK
            textAlign = Paint.Align.CENTER
            textSize = 8.4f
        }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "LAPORAN RESMI RINGKASAN & STATISTIK DATA BENCANA BULANAN TAHUN $selectedYear",
            x = pageWidth / 2f,
            y = y,
            maxWidth = usableWidth,
            basePaint = docTitlePaint,
            initialFontSize = 10.5f,
            minFontSize = 7.5f
        )
        y += 11f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Nomor : $officialAnalyticsNo",
            x = pageWidth / 2f,
            y = y,
            maxWidth = usableWidth,
            basePaint = docNumberPaint,
            initialFontSize = 8.4f,
            minFontSize = 6.8f
        )
        y += 10.5f

        val sdf = SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        val printDateStr = sdf.format(Date())
        val metaPaint = Paint(textPaint).apply {
            textAlign = Paint.Align.CENTER
            color = Color.BLACK
        }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Cakupan Wilayah: $scopeLabel  |  Waktu Unduh: $printDateStr",
            x = pageWidth / 2f,
            y = y,
            maxWidth = usableWidth,
            basePaint = metaPaint,
            initialFontSize = 7.8f,
            minFontSize = settings.minFontSize
        )
        y += 10.5f
        val sourceLabel = if (isHistoricalBaselineIncluded) {
            "Referensi Baseline Historis (Estimasi) + Laporan Riil"
        } else {
            "Data Riil Laporan Tercatat Pusdalops BPBD"
        }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = resolveOfficerMetaTextForMode(
                context = context,
                officialText = "Petugas: $rawOfficerName  |  Sumber: $sourceLabel",
                publicModeText = "Akses Publik: Mode Warga  |  Sumber: $sourceLabel"
            ),
            x = pageWidth / 2f,
            y = y,
            maxWidth = usableWidth,
            basePaint = metaPaint,
            initialFontSize = 7.6f,
            minFontSize = settings.minFontSize
        )
        y += 15f

        // 3. Kotak Ringkasan Eksekutif (KPI hingga Bulan Berjalan)
        val totalAnnual = activeMonthlyData.sumOf { it.totalIncidents }
        val totalAffected = activeMonthlyData.sumOf { it.casualtiesAffected }
        val totalResolved = activeMonthlyData.sumOf { it.resolvedCount }
        val resolvedPct = if (totalAnnual > 0) ((totalResolved * 100f) / totalAnnual).roundToInt().coerceIn(0, 100) else 0
        val avgMonthly = totalAnnual / activeMonthlyData.size.coerceAtLeast(1).toFloat()
        val peakMonth = activeMonthlyData.filter { it.totalIncidents > 0 }.maxByOrNull { it.totalIncidents }
        val domCatEntry = DisasterChartCategory.entries.associateWith { cat ->
            activeMonthlyData.sumOf { it.countsByCategory[cat] ?: 0 }
        }.maxByOrNull { it.value }?.takeIf { it.value > 0 }

        val kpiPad = 10f
        val kpiGap = 12f
        val kpiColWidth = ((usableWidth - (kpiPad * 2f) - kpiGap) / 2f).toInt()
        val kpiBodyPaint = Paint(textPaint).apply {
            textSize = 7.0f
        }
        val peakLabel = if (peakMonth != null) {
            "${peakMonth.monthFull} (${peakMonth.totalIncidents} kejadian - Dominan Kec. ${peakMonth.topDistrict})"
        } else {
            "Nihil (0 kejadian tercatat)"
        }
        val leftKpiText =
            "• Total Kejadian: $totalAnnual kejadian (Rata-rata ${String.format(Locale.getDefault(), "%.1f", avgMonthly)}/bln)\n" +
            "• Bulan Puncak Kejadian: $peakLabel"
        val domText = if (domCatEntry != null) "${domCatEntry.key.shortLabel} (${domCatEntry.value} kejadian)" else "Nihil (0 kejadian)"
        val rightKpiText =
            "• Bencana Dominan: $domText\n" +
            "• Penanganan Tuntas TRC: $totalResolved/$totalAnnual selesai ($resolvedPct%) • Terdampak: $totalAffected jiwa"

        val leftKpiLayout = buildAutoFitStaticLayout(
            text = leftKpiText,
            maxWidth = kpiColWidth,
            paint = kpiBodyPaint,
            maxLines = 4,
            minTextSize = 5.6f,
            lineSpacingExtra = 1.5f,
            lineSpacingMultiplier = 1.12f
        )
        val rightKpiLayout = buildAutoFitStaticLayout(
            text = rightKpiText,
            maxWidth = kpiColWidth,
            paint = kpiBodyPaint,
            maxLines = 4,
            minTextSize = 5.6f,
            lineSpacingExtra = 1.5f,
            lineSpacingMultiplier = 1.12f
        )

        val kpiContentHeight = max(leftKpiLayout.height, rightKpiLayout.height).toFloat()
        val kpiBoxHeight = 18f + kpiContentHeight + 7f
        val kpiRect = RectF(margin, y, pageWidth - margin, y + kpiBoxHeight)
        canvas.drawRoundRect(kpiRect, 6f, 6f, Paint().apply { color = Color.rgb(239, 246, 255) })
        canvas.drawRoundRect(kpiRect, 6f, 6f, Paint().apply {
            color = Color.rgb(147, 197, 253)
            style = Paint.Style.STROKE
            strokeWidth = 1f
            isAntiAlias = true
        })

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "I. RINGKASAN EKSEKUTIF STATISTIK KEBENCANAAN TAHUN $selectedYear (JANUARI – $lastMonthNameUpper)",
            x = margin + kpiPad,
            y = y + 12f,
            maxWidth = usableWidth - (kpiPad * 2f),
            basePaint = Paint(boldTextPaint).apply { color = Color.BLACK; textSize = 7.4f },
            initialFontSize = 7.4f,
            minFontSize = 6.2f
        )

        canvas.save()
        canvas.translate(margin + kpiPad, y + 17f)
        leftKpiLayout.draw(canvas)
        canvas.restore()

        canvas.save()
        canvas.translate((pageWidth - margin) - kpiPad - kpiColWidth, y + 17f)
        rightKpiLayout.draw(canvas)
        canvas.restore()

        y += kpiBoxHeight + 18f

        // 4. Visualisasi Grafik Batang & Pie Chart Proporsi Bencana
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "II. VISUALISASI GRAFIK BATANG TREN BULANAN & PIE CHART PROPORSI BENCANA",
            x = margin,
            y = y,
            maxWidth = usableWidth,
            basePaint = sectionHeaderPaint,
            initialFontSize = 9.0f,
            minFontSize = 7.2f
        )
        y += 8f

        val chartBoxHeight = 142f
        val chartGap = 8f
        val barBoxW = (usableWidth - chartGap) * 0.585f
        val barBoxRect = RectF(margin, y, margin + barBoxW, y + chartBoxHeight)
        val pieBoxRect = RectF(margin + barBoxW + chartGap, y, pageWidth - margin, y + chartBoxHeight)

        // Kotak Kiri: Grafik Batang Bulanan (Jan s/d Bulan Berjalan)
        canvas.drawRoundRect(barBoxRect, 6f, 6f, Paint().apply { color = Color.rgb(248, 250, 252) })
        canvas.drawRoundRect(barBoxRect, 6f, 6f, Paint(linePaint).apply { style = Paint.Style.STROKE })
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Grafik Batang Kejadian Bulanan (Jan–$lastMonthShort $selectedYear)",
            x = barBoxRect.left + 8f,
            y = barBoxRect.top + 12f,
            maxWidth = barBoxRect.width() - 16f,
            basePaint = boldTextPaint,
            initialFontSize = 7.8f,
            minFontSize = 6.4f
        )

        val chartLeft = barBoxRect.left + 24f
        val chartRight = barBoxRect.right - 8f
        val chartTop = barBoxRect.top + 24f
        val chartBottom = barBoxRect.bottom - 28f
        val cWidth = chartRight - chartLeft
        val cHeight = chartBottom - chartTop
        val maxMonthInc = max(activeMonthlyData.maxOfOrNull { it.totalIncidents } ?: 10, 6)

        val axisLabelPaint = Paint(textPaint).apply {
            textSize = 6.5f
            textAlign = Paint.Align.RIGHT
            color = Color.BLACK
        }
        for (step in 0..3) {
            val frac = step / 3f
            val gy = chartBottom - cHeight * frac
            val gVal = (maxMonthInc * frac).roundToInt()
            canvas.drawLine(chartLeft, gy, chartRight, gy, Paint(linePaint).apply { strokeWidth = 0.5f })
            canvas.drawText("$gVal", chartLeft - 3f, gy + 2f, axisLabelPaint)
        }

        val slotW = cWidth / activeMonthlyData.size.coerceAtLeast(1).toFloat()
        val barW = slotW * 0.56f
        val barMonthPaint = Paint(textPaint).apply {
            textSize = 6.5f
            textAlign = Paint.Align.CENTER
        }
        val barValPaint = Paint(boldTextPaint).apply {
            textSize = 6.5f
            textAlign = Paint.Align.CENTER
        }

        activeMonthlyData.forEachIndexed { idx, m ->
            val cx = chartLeft + slotW * idx + slotW / 2f
            val bLeft = cx - barW / 2f
            var currBottom = chartBottom

            DisasterChartCategory.entries.forEach { cat ->
                val count = m.countsByCategory[cat] ?: 0
                if (count > 0) {
                    val segH = (count.toFloat() / maxMonthInc) * cHeight
                    val segTop = (currBottom - segH).coerceAtLeast(chartTop)
                    val catPaint = Paint().apply {
                        color = getCategoryRgbColor(cat)
                        isAntiAlias = true
                    }
                    canvas.drawRect(bLeft, segTop, bLeft + barW, currBottom, catPaint)
                    currBottom = segTop
                }
            }

            canvas.drawText("${m.totalIncidents}", cx, (currBottom - 2.5f).coerceAtLeast(chartTop - 2f), barValPaint)
            canvas.drawText(m.monthShort, cx, chartBottom + 9f, barMonthPaint)
        }

        // Legenda ringkas terpusat secara horizontal di bawah grafik batang
        val legY = barBoxRect.bottom - 7f
        val legPaint = PdfTextAutoShrinkHelper.configurePdfPaint(Paint(textPaint).apply { textSize = 6.3f }, 0.025f)
        val legendEntries = DisasterChartCategory.entries.map { cat ->
            cat to PdfTextAutoShrinkHelper.normalizePdfWordSpacing(cat.shortLabel)
        }
        val totalLegendWidth = legendEntries.sumOf { (_, lbl) ->
            (7f + legPaint.measureText(lbl) + 10f).toDouble()
        }.toFloat() - 10f
        var legX = (barBoxRect.centerX() - (totalLegendWidth / 2f)).coerceAtLeast(barBoxRect.left + 8f)
        legendEntries.forEach { (cat, labelText) ->
            canvas.drawRect(legX, legY - 5f, legX + 5f, legY, Paint().apply { color = getCategoryRgbColor(cat) })
            canvas.drawText(labelText, legX + 7f, legY - 0.5f, legPaint)
            legX += 7f + legPaint.measureText(labelText) + 10f
        }

        // Kotak Kanan: Pie / Donut Chart Proporsi Bencana
        canvas.drawRoundRect(pieBoxRect, 6f, 6f, Paint().apply { color = Color.rgb(248, 250, 252) })
        canvas.drawRoundRect(pieBoxRect, 6f, 6f, Paint(linePaint).apply { style = Paint.Style.STROKE })
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Pie Chart Proporsi Bencana",
            x = pieBoxRect.left + 8f,
            y = pieBoxRect.top + 12f,
            maxWidth = pieBoxRect.width() - 16f,
            basePaint = boldTextPaint,
            initialFontSize = 7.8f,
            minFontSize = 6.4f
        )

        val pieOval = RectF(
            pieBoxRect.left + 8f,
            pieBoxRect.top + 28f,
            pieBoxRect.left + 76f,
            pieBoxRect.top + 96f
        )
        var startAng = -90f
        pieSlices.forEachIndexed { idx, slice ->
            val sweep = (slice.percentage / 100f) * 360f
            val slicePaint = Paint().apply {
                color = getSliceRgbColor(slice.shortLabel, idx)
                style = Paint.Style.FILL
                isAntiAlias = true
            }
            canvas.drawArc(pieOval, startAng, sweep, true, slicePaint)
            startAng += sweep
        }
        // Lubang tengah Donut Chart
        canvas.drawCircle(
            pieOval.centerX(),
            pieOval.centerY(),
            17f,
            Paint().apply { color = Color.rgb(248, 250, 252); isAntiAlias = true }
        )
        canvas.drawText(
            "$totalAnnual",
            pieOval.centerX(),
            pieOval.centerY() + 3f,
            Paint(boldTextPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8f }
        )

        // Legenda Persentase Pie Chart di sebelah kanan Donut
        var pLegY = pieBoxRect.top + 26f
        val pLegX = pieBoxRect.left + 82f
        val maxLegendTextWidth = (pieBoxRect.right - (pLegX + 8f) - 5f).toInt()
        val smallLegPaint = Paint(textPaint).apply { textSize = 6.2f; textAlign = Paint.Align.CENTER }
        val smallBoldPaint = Paint(boldTextPaint).apply { textSize = 6.0f }
        pieSlices.take(6).forEachIndexed { idx, slice ->
            val cRgb = getSliceRgbColor(slice.shortLabel, idx)
            canvas.drawRect(pLegX, pLegY + 1f, pLegX + 5.5f, pLegY + 6.5f, Paint().apply { color = cRgb })
            val pctStr = "${String.format(Locale.getDefault(), "%.1f", slice.percentage)}%"
            val legendItemLayout = buildAutoFitStaticLayout(
                text = "${slice.shortLabel.take(12)}: ${slice.count} ($pctStr)",
                maxWidth = maxLegendTextWidth,
                paint = smallBoldPaint,
                maxLines = 1,
                minTextSize = 5.0f
            )
            canvas.save()
            canvas.translate(pLegX + 8f, pLegY)
            legendItemLayout.draw(canvas)
            canvas.restore()
            pLegY += 15f
        }
        PdfTextAutoShrinkHelper.drawPdfText(
            canvas,
            "Total: $totalAnnual Kejadian ($selectedYear)",
            pieBoxRect.centerX(),
            pieBoxRect.bottom - 8f,
            smallLegPaint
        )

        y += chartBoxHeight + 28f

        // 5. Tabel Rekapitulasi Bulanan (Januari s/d Bulan Berjalan)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "III. TABEL REKAPITULASI DATA KEJADIAN BENCANA BULANAN (JANUARI – $lastMonthNameUpper $selectedYear)",
            x = margin,
            y = y,
            maxWidth = (pageWidth - margin * 2),
            basePaint = sectionHeaderPaint,
            initialFontSize = 9.0f,
            minFontSize = 7.2f
        )
        y += 8f

        val tableTopY = y
        val tableRight = pageWidth - margin
        // Koordinat batas vertikal tiap kolom (13 kolom, total tepat 523pt dari x=36 hingga x=559)
        val xNo = margin                  // 36..50   (14pt)
        val xBulan = margin + 14f         // 50..92   (42pt)
        val xBanjir = margin + 56f        // 92..119  (27pt)
        val xEkstrem = margin + 83f       // 119..149 (30pt)
        val xLongsor = margin + 113f      // 149..179 (30pt)
        val xAbrasi = margin + 143f       // 179..206 (27pt)
        val xKarhutla = margin + 170f     // 206..237 (31pt)
        val xLain = margin + 201f         // 237..265 (28pt)
        val xTotal = margin + 229f        // 265..290 (25pt)
        val xJiwa = margin + 254f         // 290..334 (44pt - Dampak)
        val xSelesai = margin + 298f      // 334..374 (40pt - Selesai)
        val xKec = margin + 338f          // 374..489 (115pt - Kec. Dominan)
        val xStatus = margin + 453f       // 489..559 (70pt - Status, pas di tableRight=559)

        val colNoCenter = (xNo + xBulan) / 2f
        val colBulanText = xBulan + 3f
        val colBanjirCenter = (xBanjir + xEkstrem) / 2f
        val colEkstremCenter = (xEkstrem + xLongsor) / 2f
        val colLongsorCenter = (xLongsor + xAbrasi) / 2f
        val colAbrasiCenter = (xAbrasi + xKarhutla) / 2f
        val colKarhutlaCenter = (xKarhutla + xLain) / 2f
        val colLainCenter = (xLain + xTotal) / 2f
        val colTotalCenter = (xTotal + xJiwa) / 2f
        val colJiwaCenter = (xJiwa + xSelesai) / 2f
        val colSelesaiCenter = (xSelesai + xKec) / 2f
        val colKecText = xKec + 4f
        val colStatusCenter = (xStatus + tableRight) / 2f

        val thHeight = 18f
        canvas.drawRect(RectF(margin, y, tableRight, y + thHeight), Paint().apply { color = Color.rgb(226, 232, 240) })
        val thPaintLeft = Paint(boldTextPaint).apply { textSize = 6.3f; textAlign = Paint.Align.LEFT }
        val thPaintCenter = Paint(boldTextPaint).apply { textSize = 6.3f; textAlign = Paint.Align.CENTER }
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "No", colNoCenter, y + 12f, thPaintCenter)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Bulan", colBulanText, y + 12f, thPaintLeft)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Banjir", colBanjirCenter, y + 12f, thPaintCenter)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Ekstrem", colEkstremCenter, y + 12f, thPaintCenter)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Longsor", colLongsorCenter, y + 12f, thPaintCenter)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Abrasi", colAbrasiCenter, y + 12f, thPaintCenter)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Karhutla", colKarhutlaCenter, y + 12f, thPaintCenter)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Lainnya", colLainCenter, y + 12f, thPaintCenter)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Total", colTotalCenter, y + 12f, thPaintCenter)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Dampak", colJiwaCenter, y + 12f, thPaintCenter)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Selesai", colSelesaiCenter, y + 12f, thPaintCenter)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Kec. Dominan", colKecText, y + 12f, thPaintLeft)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Status", colStatusCenter, y + 12f, thPaintCenter)
        y += thHeight
        canvas.drawLine(margin, y, tableRight, y, linePaint)

        val rowH = 17.5f
        val cellPaint = Paint(textPaint).apply { textSize = 6.4f; textAlign = Paint.Align.LEFT }
        val cellCenterPaint = Paint(textPaint).apply { textSize = 6.4f; textAlign = Paint.Align.CENTER }
        val cellBoldPaint = Paint(boldTextPaint).apply { textSize = 6.4f; textAlign = Paint.Align.LEFT }
        val cellBoldCenterPaint = Paint(boldTextPaint).apply { textSize = 6.4f; textAlign = Paint.Align.CENTER }
        val rightColPaint = Paint(textPaint).apply { textSize = 6.1f; textAlign = Paint.Align.LEFT }
        val kecCellPaint = Paint(textPaint).apply { textSize = 6.1f; textAlign = Paint.Align.LEFT }

        val wJiwa = (xSelesai - xJiwa - 6f).toInt()
        val wSelesai = (xKec - xSelesai - 6f).toInt()
        val wKec = (xStatus - xKec - 8f).toInt()
        val wStatus = (tableRight - xStatus - 6f).toInt()

        activeMonthlyData.forEachIndexed { idx, m ->
            if (idx % 2 == 1) {
                canvas.drawRect(
                    RectF(margin, y, tableRight, y + rowH),
                    Paint().apply { color = Color.rgb(248, 250, 252) }
                )
            }
            val ry = y + 12f
            val cBanjir = m.countsByCategory[DisasterChartCategory.BANJIR] ?: 0
            val cEkstrem = m.countsByCategory[DisasterChartCategory.CUACA_EKSTREM] ?: 0
            val cLongsor = m.countsByCategory[DisasterChartCategory.LONGSOR] ?: 0
            val cAbrasi = m.countsByCategory[DisasterChartCategory.ABRASI] ?: 0
            val cKarhutla = m.countsByCategory[DisasterChartCategory.KEBAKARAN] ?: 0
            val cLain = m.countsByCategory[DisasterChartCategory.GEMPA_LAINNYA] ?: 0

            val statusText = when {
                m.totalIncidents >= 10 -> "SIAGA TINGGI"
                m.totalIncidents >= 6 -> "WASPADA"
                else -> "TERKENDALI"
            }
            val statusColor = Color.BLACK

            canvas.drawText("${idx + 1}", colNoCenter, ry, cellCenterPaint)
            canvas.drawText(m.monthFull, colBulanText, ry, cellBoldPaint)
            canvas.drawText("$cBanjir", colBanjirCenter, ry, cellCenterPaint)
            canvas.drawText("$cEkstrem", colEkstremCenter, ry, cellCenterPaint)
            canvas.drawText("$cLongsor", colLongsorCenter, ry, cellCenterPaint)
            canvas.drawText("$cAbrasi", colAbrasiCenter, ry, cellCenterPaint)
            canvas.drawText("$cKarhutla", colKarhutlaCenter, ry, cellCenterPaint)
            canvas.drawText("$cLain", colLainCenter, ry, cellCenterPaint)
            canvas.drawText("${m.totalIncidents}", colTotalCenter, ry, cellBoldCenterPaint)

            // Gunakan StaticLayout (buildAutoFitStaticLayout) pada kolom kanan agar tidak pernah meluber/terpotong
            val jiwaLayout = buildAutoFitStaticLayout(
                text = "${m.casualtiesAffected} jw",
                maxWidth = wJiwa,
                paint = rightColPaint,
                maxLines = 1,
                minTextSize = 5.2f
            )
            canvas.save()
            canvas.translate(xJiwa + (xSelesai - xJiwa - jiwaLayout.getLineWidth(0)) / 2f, y + (rowH - jiwaLayout.height) / 2f)
            jiwaLayout.draw(canvas)
            canvas.restore()

            val selesaiLayout = buildAutoFitStaticLayout(
                text = "${m.resolvedCount}/${m.totalIncidents}",
                maxWidth = wSelesai,
                paint = rightColPaint,
                maxLines = 1,
                minTextSize = 5.2f
            )
            canvas.save()
            canvas.translate(xSelesai + (xKec - xSelesai - selesaiLayout.getLineWidth(0)) / 2f, y + (rowH - selesaiLayout.height) / 2f)
            selesaiLayout.draw(canvas)
            canvas.restore()

            val kecLayout = buildAutoFitStaticLayout(
                text = m.topDistrict,
                maxWidth = wKec,
                paint = kecCellPaint,
                maxLines = 1,
                minTextSize = 5.2f
            )
            canvas.save()
            canvas.translate(colKecText, y + (rowH - kecLayout.height) / 2f)
            kecLayout.draw(canvas)
            canvas.restore()

            val statusLayout = buildAutoFitStaticLayout(
                text = statusText,
                maxWidth = wStatus,
                paint = Paint(boldTextPaint).apply { color = statusColor; textSize = 5.9f },
                maxLines = 1,
                minTextSize = 5.0f
            )
            canvas.save()
            canvas.translate(xStatus + (tableRight - xStatus - statusLayout.getLineWidth(0)) / 2f, y + (rowH - statusLayout.height) / 2f)
            statusLayout.draw(canvas)
            canvas.restore()

            y += rowH
            canvas.drawLine(margin, y, tableRight, y, linePaint)
        }

        // Baris Total (Januari s/d Bulan Berjalan)
        val totalRowH = 19f
        canvas.drawRect(
            RectF(margin, y, tableRight, y + totalRowH),
            Paint().apply { color = Color.rgb(219, 234, 254) }
        )
        val totY = y + 13f
        val sumBanjir = activeMonthlyData.sumOf { it.countsByCategory[DisasterChartCategory.BANJIR] ?: 0 }
        val sumEkstrem = activeMonthlyData.sumOf { it.countsByCategory[DisasterChartCategory.CUACA_EKSTREM] ?: 0 }
        val sumLongsor = activeMonthlyData.sumOf { it.countsByCategory[DisasterChartCategory.LONGSOR] ?: 0 }
        val sumAbrasi = activeMonthlyData.sumOf { it.countsByCategory[DisasterChartCategory.ABRASI] ?: 0 }
        val sumKarhutla = activeMonthlyData.sumOf { it.countsByCategory[DisasterChartCategory.KEBAKARAN] ?: 0 }
        val sumLain = activeMonthlyData.sumOf { it.countsByCategory[DisasterChartCategory.GEMPA_LAINNYA] ?: 0 }

        canvas.drawText("TOTAL", colBulanText, totY, cellBoldPaint)
        canvas.drawText("$sumBanjir", colBanjirCenter, totY, cellBoldCenterPaint)
        canvas.drawText("$sumEkstrem", colEkstremCenter, totY, cellBoldCenterPaint)
        canvas.drawText("$sumLongsor", colLongsorCenter, totY, cellBoldCenterPaint)
        canvas.drawText("$sumAbrasi", colAbrasiCenter, totY, cellBoldCenterPaint)
        canvas.drawText("$sumKarhutla", colKarhutlaCenter, totY, cellBoldCenterPaint)
        canvas.drawText("$sumLain", colLainCenter, totY, cellBoldCenterPaint)
        canvas.drawText("$totalAnnual", colTotalCenter, totY, cellBoldCenterPaint)

        val totJiwaLayout = buildAutoFitStaticLayout(
            text = "$totalAffected jw",
            maxWidth = wJiwa,
            paint = Paint(boldTextPaint).apply { textSize = 6.1f },
            maxLines = 1,
            minTextSize = 5.2f
        )
        canvas.save()
        canvas.translate(xJiwa + (xSelesai - xJiwa - totJiwaLayout.getLineWidth(0)) / 2f, y + (totalRowH - totJiwaLayout.height) / 2f)
        totJiwaLayout.draw(canvas)
        canvas.restore()

        val totSelesaiLayout = buildAutoFitStaticLayout(
            text = "$totalResolved/$totalAnnual",
            maxWidth = wSelesai,
            paint = Paint(boldTextPaint).apply { textSize = 6.1f },
            maxLines = 1,
            minTextSize = 5.2f
        )
        canvas.save()
        canvas.translate(xSelesai + (xKec - xSelesai - totSelesaiLayout.getLineWidth(0)) / 2f, y + (totalRowH - totSelesaiLayout.height) / 2f)
        totSelesaiLayout.draw(canvas)
        canvas.restore()

        val totKecLayout = buildAutoFitStaticLayout(
            text = "15 Kecamatan",
            maxWidth = wKec,
            paint = Paint(boldTextPaint).apply { textSize = 6.1f },
            maxLines = 1,
            minTextSize = 5.2f
        )
        canvas.save()
        canvas.translate(colKecText, y + (totalRowH - totKecLayout.height) / 2f)
        totKecLayout.draw(canvas)
        canvas.restore()

        val totStatusLayout = buildAutoFitStaticLayout(
            text = "$resolvedPct% TUNTAS",
            maxWidth = wStatus,
            paint = Paint(boldTextPaint).apply { color = Color.BLACK; textSize = 5.9f },
            maxLines = 1,
            minTextSize = 5.0f
        )
        canvas.save()
        canvas.translate(xStatus + (tableRight - xStatus - totStatusLayout.getLineWidth(0)) / 2f, y + (totalRowH - totStatusLayout.height) / 2f)
        totStatusLayout.draw(canvas)
        canvas.restore()

        val tableBottomY = y + totalRowH
        // Garis pemisah vertikal (grid lines) dan bingkai luar tabel yang sejajar dengan batas kolom baru
        val verticalGridPaint = Paint(linePaint).apply { strokeWidth = 0.6f }
        val colSeparators = floatArrayOf(
            xBulan, xBanjir, xEkstrem, xLongsor, xAbrasi,
            xKarhutla, xLain, xTotal, xJiwa, xSelesai, xKec, xStatus
        )
        for (vx in colSeparators) {
            canvas.drawLine(vx, tableTopY, vx, tableBottomY, verticalGridPaint)
        }
        canvas.drawRect(
            RectF(margin, tableTopY, tableRight, tableBottomY),
            Paint(linePaint).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f }
        )

        y = tableBottomY + 14f

        // 6. Catatan Evaluasi Musiman & Tanda Tangan Pengesahan Pejabat (beserta QR TTE jika telah disetujui)
        val approvedAnalyticsTte = embeddedApprovedTte ?: try {
            val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
            val canonicalKey = com.example.model.TteDocumentCategory.buildStableKey(
                com.example.model.TteDocumentCategory.ANALISIS_TREN_BENCANA,
                "${selectedYear}_${scopeLabel}_${isHistoricalBaselineIncluded}"
            )
            repo.allRequests.value.firstOrNull { rec ->
                rec.isApproved &&
                    rec.docId.isNotBlank() &&
                    (rec.mailId.equals(canonicalKey, ignoreCase = true) ||
                        rec.mailType.equals(com.example.model.TteDocumentCategory.ANALISIS_TREN_BENCANA, ignoreCase = true))
            }
        } catch (_: Exception) {
            null
        }

        val totalAvailW = pageWidth - margin * 2f
        val leftNoteW = totalAvailW * 0.60f
        val rightSigW = totalAvailW - leftNoteW - 8f
        val rightSigLeft = margin + leftNoteW + 8f

        val notePaddingHorizontal = 10f
        val notePaddingTop = 8f
        val notePaddingBottom = 8f
        val noteHeaderHeight = 11f
        val noteGapAfterHeader = 4f
        val noteBodyPaint = Paint(cellPaint).apply {
            color = Color.BLACK
            textSize = 7.0f
        }
        val noteBodyLayout = buildAutoFitStaticLayout(
            text = "Dokumen statistik bulanan ini dihasilkan otomatis dari basis data terpadu SIPAGAR KITA BPBD Mukomuko sebagai lampiran resmi laporan harian Pusdalops-PB untuk evaluasi kesiapsiagaan personil TRC dan distribusi logistik kebencanaan.",
            maxWidth = (leftNoteW - notePaddingHorizontal * 2).toInt().coerceAtLeast(120),
            paint = noteBodyPaint,
            maxLines = 5,
            minTextSize = 6.2f,
            lineSpacingExtra = 2.0f,
            lineSpacingMultiplier = 1.2f
        )
        val rawNoteBoxHeight = notePaddingTop + noteHeaderHeight + noteGapAfterHeader + noteBodyLayout.height + notePaddingBottom
        val availBottomAnalyticsH = (pageHeight - 34f - y).coerceAtLeast(88f)
        val targetBottomSectionH = max(rawNoteBoxHeight, 104f).coerceAtMost(availBottomAnalyticsH)

        val noteBox = RectF(margin, y, margin + leftNoteW, y + targetBottomSectionH)
        canvas.drawRoundRect(noteBox, 5f, 5f, Paint().apply { color = Color.rgb(255, 251, 235) })
        canvas.drawRoundRect(noteBox, 5f, 5f, Paint().apply { color = Color.rgb(253, 230, 138); style = Paint.Style.STROKE; strokeWidth = 0.9f })
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "CATATAN LAMPIRAN LAPORAN HARIAN PUSDALOPS-PB BPBD:",
            x = margin + notePaddingHorizontal,
            y = y + notePaddingTop + 8.0f,
            maxWidth = leftNoteW - notePaddingHorizontal * 2,
            basePaint = Paint(boldTextPaint).apply { color = Color.BLACK; textSize = 7.2f },
            initialFontSize = 7.2f,
            minFontSize = 6.0f
        )
        canvas.save()
        canvas.translate(margin + notePaddingHorizontal, y + notePaddingTop + noteHeaderHeight + noteGapAfterHeader)
        noteBodyLayout.draw(canvas)
        canvas.restore()

        // Kotak Pengesahan Pejabat di sisi kanan (ruang tengah proporsional untuk dropdown/stempel QR TTE)
        val sigBox = RectF(rightSigLeft, y, pageWidth - margin, y + targetBottomSectionH)
        canvas.drawRoundRect(sigBox, 5f, 5f, Paint().apply { color = Color.rgb(248, 250, 252) })
        canvas.drawRoundRect(sigBox, 5f, 5f, Paint().apply { color = Color.rgb(203, 213, 225); style = Paint.Style.STROKE; strokeWidth = 0.9f })
        val sigCenterX = sigBox.centerX()
        val sigInnerMaxW = (rightSigW - 12f).coerceAtLeast(80f)
        val sigTitlePaint = Paint(boldTextPaint).apply {
            color = Color.BLACK
            textSize = 7.0f
            textAlign = Paint.Align.CENTER
        }
        val sigSubPaint = Paint(cellPaint).apply {
            color = Color.BLACK
            textSize = 6.5f
            textAlign = Paint.Align.CENTER
        }

        val analyticsSigState = resolveDocumentSignatureBoxState(
            context = context,
            defaultRoleTitle = defaultSignatoryRoleTitle?.takeIf { it.isNotBlank() }
                ?: "Manajer Pusdalops-PB BPBD Mukomuko",
            resolvedOfficer = resolvedBoxSignatory,
            approvedTte = approvedAnalyticsTte
        )

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = analyticsSigState.headerText,
            x = sigCenterX,
            y = sigBox.top + 11.5f,
            maxWidth = sigInnerMaxW,
            basePaint = sigTitlePaint,
            initialFontSize = 6.8f,
            minFontSize = 5.4f
        )

        val analyticsSlotTop = sigBox.top + 16f
        val analyticsSlotBottom = sigBox.bottom - 23f
        onSlotAnchors?.invoke(
            listOf(
                TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                    slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_BOX,
                    pageIndex = pageIndex,
                    centerXPt = sigCenterX,
                    topPt = analyticsSlotTop,
                    bottomPt = analyticsSlotBottom,
                    maxWidthPt = sigInnerMaxW,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
                )
            )
        )

        analyticsSigState.approvedTte?.let { tte ->
            TteSignaturePlacementStandard.drawQrCenteredInBounds(
                canvas = canvas,
                centerXPt = sigCenterX,
                topPt = analyticsSlotTop,
                bottomPt = analyticsSlotBottom,
                maxWidthPt = sigInnerMaxW,
                verifyUrl = tte.effectiveVerifyUrl,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
            )
        }

        val underlineSigNamePaint = Paint(sigTitlePaint).apply {
            isUnderlineText = analyticsSigState.showOfficerIdentity
        }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = analyticsSigState.primaryText,
            x = sigCenterX,
            y = sigBox.bottom - 14.5f,
            maxWidth = sigInnerMaxW,
            basePaint = underlineSigNamePaint,
            initialFontSize = 7.0f,
            minFontSize = 5.5f
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = analyticsSigState.secondaryText,
            x = sigCenterX,
            y = sigBox.bottom - 5.5f,
            maxWidth = sigInnerMaxW,
            basePaint = sigSubPaint,
            initialFontSize = 6.3f,
            minFontSize = 5.0f
        )

        y += targetBottomSectionH + 6f

        drawMonthlyFooterWithBpbdLogo(
            context = context,
            canvas = canvas,
            pageWidth = pageWidth,
            pageHeight = pageHeight,
            margin = margin,
            documentSettings = settings
        )
    }

    /**
     * Footer khusus PDF Statistik Bencana Bulanan: menambahkan Logo BPBD Mukomuko
     * (±10 mm, proporsional) di kiri bawah area footer tanpa mengubah kop, header, isi,
     * grafik, tabel, teks footer, maupun generator PDF lainnya.
     */
    private fun drawMonthlyFooterWithBpbdLogo(
        context: Context,
        canvas: Canvas,
        pageWidth: Int,
        pageHeight: Int,
        margin: Float,
        documentSettings: DocumentSettings
    ) {
        val bpbdLogo = getCleanTransparentLogo(context, isMukomukoShield = false)
        if (bpbdLogo == null) {
            drawFooterAtribusiResmi(canvas, pageWidth, pageHeight, margin, documentSettings = documentSettings)
            return
        }

        val maxLogoPt = 28.5f // ≈ 10 mm
        val ratio = if (bpbdLogo.height > 0) bpbdLogo.width.toFloat() / bpbdLogo.height.toFloat() else 1f
        val (logoW, logoH) = if (ratio >= 1f) {
            maxLogoPt to (maxLogoPt / ratio)
        } else {
            (maxLogoPt * ratio) to maxLogoPt
        }
        val logoBottom = pageHeight - 3f
        val logoTop = logoBottom - logoH
        val logoRect = RectF(margin, logoTop, margin + logoW, logoBottom)
        canvas.drawBitmap(bpbdLogo, null, logoRect, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))

        val lineStartX = margin + logoW + 8f
        val lineEndX = pageWidth - margin
        val footerLineY = pageHeight - 28f
        val footerTextY = pageHeight - 16f

        val linePaint = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.6f
            isAntiAlias = true
        }
        val isSandbox = com.example.training.SandboxTrainingManager.isSandboxModeActive()
        val footerPaint = Paint().apply {
            color = Color.BLACK
            textSize = 7.2f
            isFakeBoldText = isSandbox
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
        }
        val settings = documentSettings.clamped()
        val effectiveFooterText = if (isSandbox) {
            "${com.example.training.SandboxTrainingManager.WATERMARK_SHORT_BADGE} • ${settings.footerText}"
        } else {
            settings.footerText
        }

        canvas.drawLine(lineStartX, footerLineY, lineEndX, footerLineY, linePaint)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = effectiveFooterText,
            x = (lineStartX + lineEndX) / 2f,
            y = footerTextY,
            maxWidth = (lineEndX - lineStartX).coerceAtLeast(80f),
            basePaint = footerPaint,
            initialFontSize = 7.2f,
            minFontSize = settings.minFontSize
        )
    }

    /**
     * Mengambil data cuaca 15 Kecamatan dari Room Cache (`weather_cache`) untuk digunakan
     * sebagai lampiran Halaman 4 (Tabel Prakiraan Cuaca BMKG) pada PDF Laporan Harian Petugas.
     */
    suspend fun buildDefaultDistrictsForecastForAttachment(
        context: Context
    ): List<WeatherFullReport> {
        val cachedMap = try {
            AppDatabase.getDatabase(context).weatherDao().getAllCached().associateBy { it.districtId }
        } catch (_: Exception) {
            emptyMap()
        }
        return MukomukoDistricts.list.mapIndexed { idx, district ->
            val cached = cachedMap[district.id]
            WeatherFullReport(
                district = district,
                current = CurrentWeather(
                    temperature = cached?.temperature ?: (29.0 + (idx % 3)),
                    feelsLike = cached?.feelsLike ?: (31.0 + (idx % 3)),
                    humidity = cached?.humidity ?: (78 + (idx % 10)),
                    precipitation = cached?.precipitation ?: 0.0,
                    weatherCode = cached?.weatherCode ?: 2,
                    surfacePressure = cached?.surfacePressure ?: 1010.0,
                    windSpeed = cached?.windSpeed ?: (12.0 + (idx % 10)),
                    windDirection = cached?.windDirection ?: (210 + (idx * 15) % 90),
                    time = cached?.time ?: ""
                ),
                hourly = emptyList(),
                daily = emptyList(),
                marine = MarineWeather(
                    waveHeight = 1.2,
                    seaCondition = "Sedang",
                    windSpeedKnots = 10.0,
                    tideStatus = "Pasang Normal",
                    fishermanSafety = "Waspada Perahu Kecil",
                    fishermanAdvice = "Perhatikan angin barat daya"
                ),
                airQuality = AirQuality(
                    aqi = 32,
                    pm25 = 8.5,
                    pm10 = 18.0,
                    status = "Baik",
                    recommendation = "Udara bersih dan sehat"
                ),
                alert = null
            )
        }
    }

    /**
     * Menghasilkan dokumen PDF mandiri Tabel Prakiraan Cuaca BMKG 15 Kecamatan Kabupaten Mukomuko.
     */
    fun exportBmkgForecastToPdf(
        context: Context,
        allDistrictsSummary: List<WeatherFullReport>,
        shareAfterExport: Boolean = true
    ): File? {
        return try {
            val fileName = "Prakiraan_Cuaca_BMKG_15_Kecamatan_Mukomuko_${System.currentTimeMillis()}.pdf"
            val cachePdfFile = File(getExportCacheDir(context), fileName)

            val pdfDoc = PdfDocument()
            val capturedAnchors = mutableListOf<TteSignaturePlacementStandard.StandardSignatureSlotAnchor>()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(A4_PAGE_WIDTH, A4_PAGE_HEIGHT, 1).create()
                val page = pdfDoc.startPage(pageInfo)
                drawBmkgForecastPageToCanvas(
                    context = context,
                    canvas = page.canvas,
                    pageWidth = A4_PAGE_WIDTH,
                    pageHeight = A4_PAGE_HEIGHT,
                    allDistrictsSummary = allDistrictsSummary,
                    onSlotAnchors = { capturedAnchors.addAll(it) }
                )
                pdfDoc.finishPage(page)

                FileOutputStream(cachePdfFile).use { out ->
                    pdfDoc.writeTo(out)
                }
                TteSignaturePlacementStandard.appendAnchorsToPdfFile(cachePdfFile, capturedAnchors)
            } finally {
                try {
                    pdfDoc.close()
                } catch (_: Exception) {}
            }

            if (!shareAfterExport) {
                return cachePdfFile
            }

            var savedToDownloads = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    val resolver = context.contentResolver
                    val contentValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val downloadUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                    if (downloadUri != null) {
                        resolver.openOutputStream(downloadUri)?.use { outStream ->
                            cachePdfFile.inputStream().use { inStream ->
                                inStream.copyTo(outStream)
                            }
                        }
                        savedToDownloads = true
                    }
                } catch (_: Exception) {}
            }

            try {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cachePdfFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(
                        Intent.EXTRA_SUBJECT,
                        "Tabel Prakiraan Cuaca BMKG 15 Kecamatan Kabupaten Mukomuko"
                    )
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Terlampir dokumen PDF resmi Tabel Prakiraan Cuaca 15 Kecamatan Kabupaten Mukomuko (Pagi, Siang, Malam, Dini Hari, Suhu & Angin)."
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                val chooser = Intent.createChooser(shareIntent, "Unduh / Bagikan PDF Prakiraan Cuaca BMKG").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            } catch (_: Exception) {}

            val toastMsg = if (savedToDownloads) {
                "PDF Prakiraan Cuaca tersimpan di Downloads/$fileName!"
            } else {
                "PDF Prakiraan Cuaca berhasil dibuat & siap dibagikan!"
            }
            Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
            cachePdfFile
        } catch (e: Exception) {
            if (shareAfterExport) {
                Toast.makeText(context, "Gagal mengunduh PDF Prakiraan: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
            null
        }
    }

    /**
     * Menggambar Tabel Prakiraan Cuaca BMKG 15 Kecamatan (8 Kolom: No, Kecamatan, Pagi, Siang,
     * Malam, Dini Hari, Suhu, Angin) ke atas Canvas A4 Portrait.
     */
    fun drawBmkgForecastPageToCanvas(
        context: Context,
        canvas: Canvas,
        pageWidth: Int,
        pageHeight: Int,
        allDistrictsSummary: List<WeatherFullReport>,
        documentSettings: DocumentSettings? = null,
        pageIndex: Int = 0,
        onSlotAnchors: ((List<TteSignaturePlacementStandard.StandardSignatureSlotAnchor>) -> Unit)? = null,
        embeddedApprovedTte: com.example.model.SignatureRequestRecord? = null,
        defaultSignatoryRoleTitle: String? = null,
        signatoryOfficerOverride: com.example.data.repository.ResolvedDocumentOfficer? = null
    ) {
        val margin = STANDARD_MARGIN
        val tableLeft = margin
        val tableRight = pageWidth - margin
        val tableWidth = tableRight - tableLeft // 523pt pada A4

        val rows = buildBmkgForecastRows(allDistrictsSummary)
        val settings = (documentSettings ?: DocumentSettingsRepository.getCachedOrDefaultSettings(context)).clamped()
        val resolvedOfficer = DocumentSettingsRepository.resolveOfficerIdentity(
            context = context,
            settings = settings
        )
        val resolvedBoxSignatory = signatoryOfficerOverride ?: resolvedOfficer
        val rawOfficerName = "${resolvedOfficer.formattedName} (${resolvedOfficer.nipLine})"

        var y = drawKopSuratResmi(context, canvas, pageWidth, margin, documentSettings = settings)

        val bmkgDocKey = com.example.model.TteDocumentCategory.buildStableKey(
            com.example.model.TteDocumentCategory.BULETIN_CUACA_BMKG,
            "BMKG_15_KECAMATAN"
        )
        val officialBmkgNo = com.example.model.OfficialDocumentNumbering.resolveSequentialOfficialNumber(
            context = context,
            classification = com.example.model.ArchiveClassification.PENCEGAHAN_KESIAPSIAGAAN,
            subTag = "BMKG-CUACA",
            documentKey = bmkgDocKey
        )
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val docNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.5f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "TABEL PRAKIRAAN CUACA HARIAN BMKG 15 KECAMATAN KABUPATEN MUKOMUKO",
            x = pageWidth / 2f,
            y = y,
            maxWidth = tableWidth,
            basePaint = titlePaint,
            initialFontSize = 11f,
            minFontSize = 8.5f
        )
        y += 11f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Nomor : $officialBmkgNo",
            x = pageWidth / 2f,
            y = y,
            maxWidth = tableWidth,
            basePaint = docNumberPaint,
            initialFontSize = 8.5f,
            minFontSize = 6.8f
        )
        y += 11f

        val sdf = SimpleDateFormat("EEEE, dd MMMM yyyy - HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        val printDateStr = sdf.format(Date())
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8f
            textAlign = Paint.Align.CENTER
        }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Waktu Penerbitan: $printDateStr  |  Sumber: Stasiun Meteorologi BMKG & Pusdalops BPBD",
            x = pageWidth / 2f,
            y = y,
            maxWidth = tableWidth,
            basePaint = metaPaint,
            initialFontSize = settings.bodyFontSize,
            minFontSize = settings.minFontSize
        )
        y += 10.5f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = resolveOfficerMetaTextForMode(
                context = context,
                officialText = "Petugas: $rawOfficerName",
                publicModeText = "Akses Publik: Mode Warga  |  Pusdalops-PB BPBD Kab. Mukomuko"
            ),
            x = pageWidth / 2f,
            y = y,
            maxWidth = tableWidth,
            basePaint = metaPaint,
            initialFontSize = settings.bodyFontSize,
            minFontSize = settings.minFontSize
        )
        y += 14f

        // Pembagian 8 Kolom Presisi di dalam tableWidth (523pt):
        // 0: No (4.5%), 1: Kecamatan (21.5%), 2: Pagi (13%), 3: Siang (13%),
        // 4: Malam (13%), 5: Dini Hari (13%), 6: Suhu (10%), 7: Angin (12%)
        val colWeights = floatArrayOf(0.045f, 0.215f, 0.13f, 0.13f, 0.13f, 0.13f, 0.10f, 0.12f)
        val colBounds = FloatArray(colWeights.size + 1)
        colBounds[0] = tableLeft
        for (i in colWeights.indices) {
            colBounds[i + 1] = colBounds[i] + (tableWidth * colWeights[i])
        }
        colBounds[colWeights.size] = tableRight

        fun colStart(idx: Int) = colBounds[idx]
        fun colWidth(idx: Int) = colBounds[idx + 1] - colBounds[idx]
        fun colCenter(idx: Int) = (colBounds[idx] + colBounds[idx + 1]) / 2f

        val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            style = Paint.Style.FILL
        }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.4f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        val headerLeftPaint = Paint(headerTextPaint).apply {
            textAlign = Paint.Align.LEFT
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.8f
        }
        val cellBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.2f
            isFakeBoldText = true
        }
        val cellSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 6.3f
        }
        val cellTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.0f
        }
        val cellCenterPaint = Paint(cellTextPaint).apply {
            textAlign = Paint.Align.CENTER
        }

        val tableTopY = y
        val thHeight = 22f
        canvas.drawRect(RectF(tableLeft, y, tableRight, y + thHeight), headerBgPaint)
        canvas.drawLine(tableLeft, y, tableRight, y, linePaint)
        canvas.drawLine(tableLeft, y + thHeight, tableRight, y + thHeight, linePaint)

        val thBaseline = y + 14f
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "No", colCenter(0), thBaseline, headerTextPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Kecamatan", colStart(1) + 5f, thBaseline, headerLeftPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Pagi", colCenter(2), thBaseline, headerTextPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Siang", colCenter(3), thBaseline, headerTextPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Malam", colCenter(4), thBaseline, headerTextPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Dini Hari", colCenter(5), thBaseline, headerTextPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Suhu", colCenter(6), thBaseline, headerTextPaint)
        PdfTextAutoShrinkHelper.drawPdfText(canvas, "Angin", colCenter(7), thBaseline, headerTextPaint)
        y += thHeight

        val rowH = 31f
        rows.forEachIndexed { idx, row ->
            if (idx % 2 == 1) {
                canvas.drawRect(
                    RectF(tableLeft, y, tableRight, y + rowH),
                    Paint().apply { color = Color.rgb(248, 250, 252) }
                )
            }

            // Kolom 0: No
            PdfTextAutoShrinkHelper.drawPdfText(canvas, "${idx + 1}", colCenter(0), y + 18f, cellCenterPaint)

            // Kolom 1: Kecamatan + Kategori Wilayah
            val kecLayout = buildAutoFitStaticLayout(
                text = row.district.name,
                maxWidth = (colWidth(1) - 8f).toInt(),
                paint = cellBoldPaint,
                maxLines = 1,
                minTextSize = 5.8f
            )
            val catLayout = buildAutoFitStaticLayout(
                text = row.district.category,
                maxWidth = (colWidth(1) - 8f).toInt(),
                paint = cellSubPaint,
                maxLines = 1,
                minTextSize = 5.4f
            )
            val col1BlockH = kecLayout.height + 1.5f + catLayout.height
            val col1TopOffset = ((rowH - col1BlockH) / 2f).coerceAtLeast(2f)
            canvas.save()
            canvas.translate(colStart(1) + 5f, y + col1TopOffset)
            kecLayout.draw(canvas)
            canvas.translate(0f, kecLayout.height + 1.5f)
            catLayout.draw(canvas)
            canvas.restore()

            // Kolom 2-5: Pagi, Siang, Malam, Dini Hari
            val slots = listOf(
                row.pagiCondition to row.pagiCode,
                row.siangCondition to row.siangCode,
                row.malamCondition to row.malamCode,
                row.diniHariCondition to row.diniHariCode
            )
            slots.forEachIndexed { sIdx, (condText, code) ->
                val colIdx = 2 + sIdx
                val condLayout = buildAutoFitStaticLayout(
                    text = condText,
                    maxWidth = (colWidth(colIdx) - 4f).toInt(),
                    paint = Paint(cellBoldPaint).apply { color = Color.BLACK; textSize = 6.7f },
                    maxLines = 2,
                    minTextSize = 5.5f
                )
                canvas.save()
                val textWidth = (0 until condLayout.lineCount).maxOfOrNull { condLayout.getLineWidth(it) } ?: 0f
                canvas.translate(
                    colStart(colIdx) + (colWidth(colIdx) - textWidth) / 2f,
                    y + (rowH - condLayout.height) / 2f
                )
                condLayout.draw(canvas)
                canvas.restore()
            }

            // Kolom 6: Suhu & RH
            val tempLayout = buildAutoFitStaticLayout(
                text = "${row.tempMin} - ${row.tempMax} °C",
                maxWidth = (colWidth(6) - 4f).toInt(),
                paint = cellBoldPaint,
                maxLines = 1,
                minTextSize = 5.6f
            )
            val rhLayout = buildAutoFitStaticLayout(
                text = "RH ${row.humidityMin}-${row.humidityMax}%",
                maxWidth = (colWidth(6) - 4f).toInt(),
                paint = cellSubPaint,
                maxLines = 1,
                minTextSize = 5.2f
            )
            canvas.save()
            canvas.translate(colStart(6) + (colWidth(6) - tempLayout.getLineWidth(0)) / 2f, y + 6f)
            tempLayout.draw(canvas)
            canvas.restore()
            canvas.save()
            canvas.translate(colStart(6) + (colWidth(6) - rhLayout.getLineWidth(0)) / 2f, y + 6f + tempLayout.height + 2f)
            rhLayout.draw(canvas)
            canvas.restore()

            // Kolom 7: Angin (Arah + Kecepatan)
            val windDirLayout = buildAutoFitStaticLayout(
                text = "➤ ${row.windDirectionLabel}",
                maxWidth = (colWidth(7) - 4f).toInt(),
                paint = Paint(cellBoldPaint).apply { color = Color.BLACK; textSize = 6.6f },
                maxLines = 1,
                minTextSize = 5.4f
            )
            val windSpdLayout = buildAutoFitStaticLayout(
                text = "${row.windSpeedKmh} km/jam",
                maxWidth = (colWidth(7) - 4f).toInt(),
                paint = cellSubPaint,
                maxLines = 1,
                minTextSize = 5.2f
            )
            canvas.save()
            canvas.translate(colStart(7) + (colWidth(7) - windDirLayout.getLineWidth(0)) / 2f, y + 6f)
            windDirLayout.draw(canvas)
            canvas.restore()
            canvas.save()
            canvas.translate(colStart(7) + (colWidth(7) - windSpdLayout.getLineWidth(0)) / 2f, y + 6f + windDirLayout.height + 2f)
            windSpdLayout.draw(canvas)
            canvas.restore()

            y += rowH
            canvas.drawLine(tableLeft, y, tableRight, y, linePaint)
        }

        // Garis Vertikal & Bingkai Tabel
        for (boundX in colBounds) {
            canvas.drawLine(boundX, tableTopY, boundX, y, linePaint)
        }
        canvas.drawRect(
            RectF(tableLeft, tableTopY, tableRight, y),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
        )

        y += 12f

        // Kotak Catatan Kesiapsiagaan Hidrometeorologi BMKG & Blok Pengesahan Pejabat / Petugas (beserta QR TTE di tengah apabila disetujui)
        val approvedBmkgTte = embeddedApprovedTte ?: try {
            val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
            val canonicalKey = com.example.model.TteDocumentCategory.buildStableKey(
                com.example.model.TteDocumentCategory.BULETIN_CUACA_BMKG,
                "BMKG_15_KECAMATAN"
            )
            repo.allRequests.value.firstOrNull { rec ->
                rec.isApproved &&
                    rec.docId.isNotBlank() &&
                    (rec.mailId.equals(canonicalKey, ignoreCase = true) ||
                        rec.mailType.equals(com.example.model.TteDocumentCategory.BULETIN_CUACA_BMKG, ignoreCase = true))
            }
        } catch (_: Exception) {
            null
        }

        val leftNoteW = tableWidth * 0.58f
        val rightSigW = tableWidth - leftNoteW - 8f
        val rightSigLeft = tableLeft + leftNoteW + 8f

        val notePaddingH = 10f
        val notePaddingV = 8f
        val noteHeaderH = 11f
        val noteGap = 4f
        val noteBodyLayout = buildAutoFitStaticLayout(
            text = "Prakiraan cuaca harian 15 Kecamatan Kabupaten Mukomuko ini digunakan sebagai acuan kesiapsiagaan personil TRC Pusdalops-PB BPBD terhadap potensi hujan lebat, angin kencang pesisir Samudra Hindia, serta kenaikan muka air sungai.",
            maxWidth = (leftNoteW - notePaddingH * 2).toInt(),
            paint = Paint(cellTextPaint).apply {
                color = Color.BLACK
                textSize = 7.0f
            },
            maxLines = 5,
            minTextSize = 6.2f,
            lineSpacingExtra = 2.0f,
            lineSpacingMultiplier = 1.2f
        )
        val rawNoteBoxH = notePaddingV + noteHeaderH + noteGap + noteBodyLayout.height + notePaddingV
        val availBottomBmkgH = (pageHeight - 36f - y).coerceAtLeast(88f)
        val bottomBoxH = max(rawNoteBoxH, 108f).coerceAtMost(availBottomBmkgH)

        val noteRect = RectF(tableLeft, y, tableLeft + leftNoteW, y + bottomBoxH)
        canvas.drawRoundRect(noteRect, 6f, 6f, Paint().apply { color = Color.rgb(239, 246, 255) })
        canvas.drawRoundRect(noteRect, 6f, 6f, Paint().apply {
            color = Color.rgb(96, 165, 250)
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
        })
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "CATATAN LAMPIRAN PRAKIRAAN CUACA HARIAN BMKG:",
            x = tableLeft + notePaddingH,
            y = y + notePaddingV + 8.0f,
            maxWidth = leftNoteW - notePaddingH * 2,
            basePaint = Paint(cellBoldPaint).apply { color = Color.BLACK; textSize = 7.2f },
            initialFontSize = 7.2f,
            minFontSize = 6.0f
        )
        canvas.save()
        canvas.translate(tableLeft + notePaddingH, y + notePaddingV + noteHeaderH + noteGap)
        noteBodyLayout.draw(canvas)
        canvas.restore()

        val sigBox = RectF(rightSigLeft, y, tableRight, y + bottomBoxH)
        canvas.drawRoundRect(sigBox, 6f, 6f, Paint().apply { color = Color.rgb(248, 250, 252) })
        canvas.drawRoundRect(sigBox, 6f, 6f, Paint().apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        })
        val sigCenterX = sigBox.centerX()
        val sigInnerMaxW = (rightSigW - 10f).coerceAtLeast(80f)
        val bmkgSigState = resolveDocumentSignatureBoxState(
            context = context,
            defaultRoleTitle = defaultSignatoryRoleTitle?.takeIf { it.isNotBlank() }
                ?: "Petugas / Manajer Pusdalops-PB",
            resolvedOfficer = resolvedBoxSignatory,
            approvedTte = approvedBmkgTte
        )

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = bmkgSigState.headerText,
            x = sigCenterX,
            y = sigBox.top + 11.5f,
            maxWidth = sigInnerMaxW,
            basePaint = Paint(cellBoldPaint).apply { textAlign = Paint.Align.CENTER; textSize = 6.8f },
            initialFontSize = 6.8f,
            minFontSize = 5.4f
        )
        val bmkgSlotTop = sigBox.top + 16f
        val bmkgSlotBottom = sigBox.bottom - 23f
        onSlotAnchors?.invoke(
            listOf(
                TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                    slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_BOX,
                    pageIndex = pageIndex,
                    centerXPt = sigCenterX,
                    topPt = bmkgSlotTop,
                    bottomPt = bmkgSlotBottom,
                    maxWidthPt = sigInnerMaxW,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
                )
            )
        )

        bmkgSigState.approvedTte?.let { tte ->
            TteSignaturePlacementStandard.drawQrCenteredInBounds(
                canvas = canvas,
                centerXPt = sigCenterX,
                topPt = bmkgSlotTop,
                bottomPt = bmkgSlotBottom,
                maxWidthPt = sigInnerMaxW,
                verifyUrl = tte.effectiveVerifyUrl,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
            )
        }
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = bmkgSigState.primaryText,
            x = sigCenterX,
            y = sigBox.bottom - 14.5f,
            maxWidth = sigInnerMaxW,
            basePaint = Paint(cellBoldPaint).apply {
                textAlign = Paint.Align.CENTER
                isUnderlineText = bmkgSigState.showOfficerIdentity
                textSize = 6.8f
            },
            initialFontSize = 6.8f,
            minFontSize = 5.4f
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = bmkgSigState.secondaryText,
            x = sigCenterX,
            y = sigBox.bottom - 5.5f,
            maxWidth = sigInnerMaxW,
            basePaint = Paint(cellSubPaint).apply { textAlign = Paint.Align.CENTER; textSize = 6.2f },
            initialFontSize = 6.2f,
            minFontSize = 5.0f
        )

        drawFooterAtribusiResmi(canvas, pageWidth, pageHeight, margin, documentSettings = settings)
    }

    private fun getCategoryRgbColor(cat: DisasterChartCategory): Int {
        return when (cat) {
            DisasterChartCategory.BANJIR -> Color.rgb(37, 99, 235)
            DisasterChartCategory.CUACA_EKSTREM -> Color.rgb(245, 158, 11)
            DisasterChartCategory.LONGSOR -> Color.rgb(16, 185, 129)
            DisasterChartCategory.ABRASI -> Color.rgb(6, 182, 212)
            DisasterChartCategory.KEBAKARAN -> Color.rgb(239, 68, 68)
            DisasterChartCategory.GEMPA_LAINNYA -> Color.rgb(139, 92, 246)
        }
    }

    private fun getSliceRgbColor(shortLabel: String, fallbackIdx: Int): Int {
        val lower = shortLabel.lowercase(Locale.getDefault())
        return when {
            lower.contains("banjir") -> Color.rgb(37, 99, 235)
            lower.contains("ekstrem") -> Color.rgb(245, 158, 11)
            lower.contains("longsor") || lower.contains("tengah") -> Color.rgb(16, 185, 129)
            lower.contains("abrasi") || lower.contains("pesisir") -> Color.rgb(6, 182, 212)
            lower.contains("karhutla") -> Color.rgb(239, 68, 68)
            lower.contains("selesai") -> Color.rgb(22, 163, 74)
            lower.contains("proses") -> Color.rgb(37, 99, 235)
            lower.contains("verifikasi") -> Color.rgb(245, 158, 11)
            else -> {
                val palette = listOf(
                    Color.rgb(139, 92, 246),
                    Color.rgb(37, 99, 235),
                    Color.rgb(16, 185, 129),
                    Color.rgb(245, 158, 11),
                    Color.rgb(239, 68, 68),
                    Color.rgb(6, 182, 212)
                )
                palette[fallbackIdx % palette.size]
            }
        }
    }
}
