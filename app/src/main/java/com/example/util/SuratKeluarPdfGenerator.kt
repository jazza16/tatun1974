package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.repository.DocumentSettingsRepository
import com.example.model.DigitalSignatureRecord
import com.example.model.DocumentSettings
import com.example.model.EOfficeMailRecord
import com.example.model.TteWorkflowStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Generator, Eksportir, Penempel QR TTE, dan Pencetak PDF Resmi untuk **Surat Keluar**
 * pada modul Kesekretariatan (E-Office).
 *
 * Alur Keamanan Tanda Tangan Elektronik (TTE):
 * - Operator hanya dapat membuat Draf PDF **tanpa** QR Code TTE (`generateUnsignedDraftFileForUpload`).
 * - QR Code TTE (`https://sipagar-kita.web.app/verify/[doc_id]`) baru ditempelkan pada pojok kanan bawah
 *   halaman terakhir setelah ASN/Pejabat menandatangani dan menyetujui dokumen (`stampQrOnExistingPdfAndSave`).
 */
object SuratKeluarPdfGenerator {

    private const val A4_WIDTH = ReportExporter.A4_PAGE_WIDTH
    private const val A4_HEIGHT = ReportExporter.A4_PAGE_HEIGHT
    private const val MARGIN = ReportExporter.STANDARD_MARGIN

    private val pdfHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Membuat draf PDF Surat Keluar resmi **TANPA QR Code TTE** untuk diunggah oleh Operator
     * sebelum diajukan ke ASN/Pejabat melalui Alur Persetujuan TTE.
     */
    fun generateUnsignedDraftFileForUpload(
        context: Context,
        nomorSurat: String,
        tanggal: String,
        tujuan: String,
        perihal: String,
        ringkasanIsi: String,
        namaPejabat: String,
        jabatanPejabat: String,
        nipPejabat: String
    ): File {
        val dir = File(context.cacheDir, "surat_keluar_draft_no_qr").apply {
            if (!exists()) mkdirs()
        }
        val safeNomor = nomorSurat.replace(Regex("[^0-9A-Za-z_-]"), "_").ifBlank { "SuratKeluar" }.take(40)
        val outFile = File(dir, "Draf_Surat_Keluar_${safeNomor}_${System.currentTimeMillis() % 100000}.pdf")

        val draftMail = EOfficeMailRecord(
            id = "DRAFT_${System.currentTimeMillis()}",
            nomorSurat = nomorSurat,
            tanggal = tanggal,
            pengirimTujuan = tujuan,
            perihal = perihal,
            createdBy = if (nipPejabat.isNotBlank()) "$namaPejabat (NIP. $nipPejabat)" else namaPejabat,
            tteStatus = TteWorkflowStatus.NONE
        )

        val pdfBytes = buildOutgoingMailPdfBytes(
            context = context,
            mail = draftMail,
            signatureRecord = null,
            bodySummary = ringkasanIsi,
            includeTteQr = false,
            fallbackSignerName = namaPejabat,
            fallbackSignerTitle = jabatanPejabat,
            fallbackSignerNip = nipPejabat
        )
        FileOutputStream(outFile).use { fos ->
            fos.write(pdfBytes)
            fos.flush()
        }
        return outFile
    }

    fun generateDraftFileForUpload(
        context: Context,
        nomorSurat: String,
        tanggal: String,
        tujuan: String,
        perihal: String,
        ringkasanIsi: String,
        tteDocId: String,
        namaPejabat: String,
        jabatanPejabat: String,
        nipPejabat: String
    ): File {
        val dir = File(context.cacheDir, "surat_keluar_tte_draft").apply {
            if (!exists()) mkdirs()
        }
        val safeNomor = nomorSurat.replace(Regex("[^0-9A-Za-z_-]"), "_").ifBlank { "SuratKeluar" }.take(40)
        val outFile = File(dir, "Surat_Keluar_${safeNomor}_${tteDocId.take(8)}.pdf")

        val draftMail = EOfficeMailRecord(
            id = "DRAFT_${tteDocId.take(8)}",
            nomorSurat = nomorSurat,
            tanggal = tanggal,
            pengirimTujuan = tujuan,
            perihal = perihal,
            createdBy = "$namaPejabat (NIP. $nipPejabat)",
            tteDocId = tteDocId,
            tteVerifyUrl = QrCodeGenerator.buildVerifyUrl(tteDocId),
            tteStatus = TteWorkflowStatus.APPROVED
        )
        val sigRecord = DigitalSignatureRecord(
            docId = tteDocId,
            namaPejabat = namaPejabat,
            jabatan = jabatanPejabat,
            tanggalTtd = DigitalSignatureRecord.formatSignatureDateWib(),
            nipPejabat = nipPejabat,
            nomorSurat = nomorSurat,
            jenisDokumen = "Surat Keluar",
            perihal = perihal
        )

        val pdfBytes = buildOutgoingMailPdfBytes(
            context = context,
            mail = draftMail,
            signatureRecord = sigRecord,
            bodySummary = ringkasanIsi,
            includeTteQr = true
        )
        FileOutputStream(outFile).use { fos ->
            fos.write(pdfBytes)
            fos.flush()
        }
        return outFile
    }

    suspend fun downloadUrlToCachedFile(
        context: Context,
        sourceUrl: String,
        cacheSubDir: String = "tte_pdf_cache",
        filePrefix: String = "doc"
    ): Result<File> = withContext(Dispatchers.IO) {
        val cleanUrl = sourceUrl.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true) &&
            !cleanUrl.startsWith("http://", ignoreCase = true)
        ) {
            return@withContext Result.failure(IllegalArgumentException("URL dokumen PDF tidak valid."))
        }
        try {
            val cacheDir = File(context.cacheDir, cacheSubDir).apply {
                if (!exists()) mkdirs()
            }
            val urlHash = MessageDigest.getInstance("SHA-256")
                .digest(cleanUrl.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
                .take(16)
            val ext = if (cleanUrl.contains(".png", ignoreCase = true)) {
                "png"
            } else if (cleanUrl.contains(".jpg", ignoreCase = true) || cleanUrl.contains(".jpeg", ignoreCase = true)) {
                "jpg"
            } else {
                "pdf"
            }
            val cached = File(cacheDir, "${filePrefix}_${urlHash}.$ext")
            if (cached.exists() && cached.length() > 128L) {
                return@withContext Result.success(cached)
            }

            val req = Request.Builder().url(cleanUrl).get().build()
            var lastHttpCode = 0
            var downloadedBytes: ByteArray? = null
            pdfHttpClient.newCall(req).execute().use { resp ->
                lastHttpCode = resp.code
                if (resp.isSuccessful) {
                    downloadedBytes = resp.body?.bytes()
                }
            }

            // Fallback header Supabase Storage apabila URL berasal dari Supabase bucket privat
            if (downloadedBytes == null && cleanUrl.contains("/storage/v1/object/", ignoreCase = true)) {
                val sbKey = com.example.data.api.SupabaseClient.getEffectiveSupabaseKey()
                if (sbKey.isNotBlank()) {
                    val authReq = Request.Builder()
                        .url(cleanUrl)
                        .get()
                        .header("apikey", sbKey)
                        .header("Authorization", "Bearer $sbKey")
                        .build()
                    pdfHttpClient.newCall(authReq).execute().use { resp ->
                        lastHttpCode = resp.code
                        if (resp.isSuccessful) {
                            downloadedBytes = resp.body?.bytes()
                        }
                    }
                }
            }

            val bytes = downloadedBytes ?: return@withContext Result.failure(
                IllegalStateException("Gagal mengunduh dokumen (HTTP $lastHttpCode).")
            )
            if (bytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Berkas dokumen kosong (0 byte)."))
            }
            val detectedPdf = bytes.size >= 4 &&
                bytes[0] == '%'.code.toByte() &&
                bytes[1] == 'P'.code.toByte() &&
                bytes[2] == 'D'.code.toByte() &&
                bytes[3] == 'F'.code.toByte()
            val actualFile = if (detectedPdf) {
                File(cacheDir, "${filePrefix}_${urlHash}.pdf")
            } else {
                cached
            }
            FileOutputStream(actualFile).use { fos ->
                fos.write(bytes)
                fos.flush()
            }
            Result.success(actualFile)
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException("Gagal mengunduh berkas PDF: ${t.localizedMessage ?: "Periksa koneksi"}", t)
            )
        }
    }

    /**
     * Mengambil dokumen PDF asli (`sourcePdfUrl`), merender seluruh halaman ke `PdfDocument` baru,
     * dan menempelkan QR Code TTE resmi di pojok kanan bawah halaman terakhir beserta teks
     * `"Scan untuk verifikasi keaslian dokumen"`.
     */
    suspend fun stampQrOnExistingPdfAndSave(
        context: Context,
        sourcePdfUrl: String,
        tteDocId: String,
        signerName: String,
        signerJabatan: String,
        signerNip: String,
        signedDateLabel: String = DigitalSignatureRecord.formatSignatureDateWib(),
        fallbackMail: EOfficeMailRecord? = null,
        mailType: String = "",
        preferredColumn: String = ""
    ): Result<File> = withContext(Dispatchers.IO) {
        val verifyUrl = QrCodeGenerator.buildVerifyUrl(tteDocId)
        val outDir = File(context.cacheDir, "tte_signed_output").apply {
            if (!exists()) mkdirs()
        }
        val outFile = File(outDir, "TTE_SIGNED_${tteDocId.take(12)}_${System.currentTimeMillis() % 100000}.pdf")

        val downloadResult = downloadUrlToCachedFile(
            context = context,
            sourceUrl = sourcePdfUrl,
            cacheSubDir = "tte_source_cache",
            filePrefix = "src_${tteDocId.take(8)}"
        )
        val sourceFile = downloadResult.getOrNull()

        if (sourceFile == null && fallbackMail != null) {
            // Fallback bila PDF sumber belum terunduh saat offline/simulasi
            val sigRec = DigitalSignatureRecord(
                docId = tteDocId,
                namaPejabat = signerName,
                jabatan = signerJabatan,
                nipPejabat = signerNip,
                tanggalTtd = signedDateLabel,
                nomorSurat = fallbackMail.nomorSurat,
                perihal = fallbackMail.perihal
            )
            val fallbackBytes = buildOutgoingMailPdfBytes(
                context = context,
                mail = fallbackMail.copy(tteDocId = tteDocId, tteVerifyUrl = verifyUrl, tteStatus = TteWorkflowStatus.APPROVED),
                signatureRecord = sigRec,
                includeTteQr = true
            )
            FileOutputStream(outFile).use { it.write(fallbackBytes) }
            return@withContext Result.success(outFile)
        }
        if (sourceFile == null) {
            return@withContext Result.failure(
                downloadResult.exceptionOrNull() ?: IllegalStateException("File PDF sumber tidak ditemukan.")
            )
        }

        val header = ByteArray(5)
        runCatching {
            sourceFile.inputStream().use { it.read(header) }
        }
        val isPdfSource = header[0] == '%'.code.toByte() &&
            header[1] == 'P'.code.toByte() &&
            header[2] == 'D'.code.toByte() &&
            header[3] == 'F'.code.toByte()

        return@withContext try {
            val newPdf = PdfDocument()
            try {
                if (isPdfSource) {
                    ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            val count = renderer.pageCount.coerceAtLeast(1)
                            // Untuk Laporan Harian (4-5 halaman: Hal. 1 Kejadian, Hal. 2/3 Tanda Tangan,
                            // Hal. 3-4/4-5 Lampiran Statistik & Cuaca BMKG), stempel QR diarahkan ke halaman TTD.
                            val isLaporanHarian = mailType.equals(
                                com.example.model.TteDocumentCategory.LAPORAN_HARIAN,
                                ignoreCase = true
                            )
                            val targetStampPageIndex = when {
                                isLaporanHarian && count >= 5 -> 2
                                isLaporanHarian && count >= 3 -> 1
                                else -> count - 1
                            }
                            for (i in 0 until count) {
                                renderer.openPage(i).use { srcPage ->
                                    val pageW = A4_WIDTH
                                    val scaleRatio = pageW.toFloat() / srcPage.width.coerceAtLeast(1).toFloat()
                                    val pageH = (srcPage.height * scaleRatio).toInt().coerceIn(500, 1400)

                                    val renderScale = when {
                                        count >= 8 -> 1.15f
                                        count >= 4 -> 1.35f
                                        else -> 1.55f
                                    }
                                    val renderW = (pageW * renderScale).toInt().coerceAtLeast(1)
                                    val renderH = (pageH * renderScale).toInt().coerceAtLeast(1)
                                    val rawPageBitmap = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                                    rawPageBitmap.eraseColor(Color.WHITE)
                                    srcPage.render(rawPageBitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                                    val isTargetStampPage = (i == targetStampPageIndex)
                                    val detectedSlot = if (isTargetStampPage) {
                                        findSignatureColumnQrSlot(
                                            bitmap = rawPageBitmap,
                                            pageWidth = pageW,
                                            pageHeight = pageH,
                                            preferredColumn = preferredColumn
                                        )
                                    } else {
                                        null
                                    }
                                    val needsBottomExtension = isTargetStampPage && detectedSlot == null
                                    val outPageH = if (needsBottomExtension) pageH + 92 else pageH

                                    // Kompres halaman sumber via JPEG ringan agar PDF hasil TTE hemat kuota (< 2 MB)
                                    val jpegStream = ByteArrayOutputStream()
                                    rawPageBitmap.compress(
                                        Bitmap.CompressFormat.JPEG,
                                        if (count >= 5) 68 else 78,
                                        jpegStream
                                    )
                                    rawPageBitmap.recycle()
                                    val compressedBytes = jpegStream.toByteArray()
                                    val pageBitmap = BitmapFactory.decodeByteArray(
                                        compressedBytes,
                                        0,
                                        compressedBytes.size,
                                        BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                                    )

                                    val outPageInfo = PdfDocument.PageInfo.Builder(pageW, outPageH, i + 1).create()
                                    val outPage = newPdf.startPage(outPageInfo)
                                    val canvas = outPage.canvas
                                    canvas.drawColor(Color.WHITE)
                                    if (pageBitmap != null) {
                                        canvas.drawBitmap(
                                            pageBitmap,
                                            null,
                                            Rect(0, 0, pageW, pageH),
                                            Paint(Paint.FILTER_BITMAP_FLAG)
                                        )
                                        pageBitmap.recycle()
                                    }

                                    if (isTargetStampPage) {
                                        val fallbackCenterFrac = when (preferredColumn.trim().uppercase(Locale.ROOT)) {
                                            "LEFT" -> 0.21f
                                            "CENTER" -> 0.50f
                                            else -> 0.72f
                                        }
                                        val finalSlot = detectedSlot ?: SignatureQrSlot(
                                            centerX = pageW * fallbackCenterFrac,
                                            topPt = pageH.toFloat() + 6f,
                                            bottomPt = outPageH.toFloat() - 8f
                                        )
                                        drawCenteredQrInSignatureSlot(
                                            canvas = canvas,
                                            slot = finalSlot,
                                            verifyUrl = verifyUrl
                                        )
                                    }
                                    newPdf.finishPage(outPage)
                                }
                            }
                        }
                    }
                } else {
                    val bmp = BitmapFactory.decodeFile(sourceFile.absolutePath)
                        ?: return@withContext Result.failure(
                            IllegalStateException("File lampiran bukan PDF/gambar yang valid.")
                        )
                    val outPageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
                    val outPage = newPdf.startPage(outPageInfo)
                    val canvas = outPage.canvas
                    canvas.drawColor(Color.WHITE)

                    val availW = A4_WIDTH - 40f
                    val availH = A4_HEIGHT - 132f
                    val scale = minOf(availW / bmp.width.coerceAtLeast(1), availH / bmp.height.coerceAtLeast(1))
                    val drawW = bmp.width * scale
                    val drawH = bmp.height * scale
                    val left = (A4_WIDTH - drawW) / 2f
                    val top = 18f
                    canvas.drawBitmap(
                        bmp,
                        null,
                        RectF(left, top, left + drawW, top + drawH),
                        Paint(Paint.FILTER_BITMAP_FLAG)
                    )
                    bmp.recycle()

                    val imageFooterSlot = SignatureQrSlot(
                        centerX = A4_WIDTH * 0.72f,
                        topPt = (top + drawH + 10f).coerceAtMost(A4_HEIGHT - 92f),
                        bottomPt = A4_HEIGHT - 14f
                    )
                    drawCenteredQrInSignatureSlot(
                        canvas = canvas,
                        slot = imageFooterSlot,
                        verifyUrl = verifyUrl
                    )
                    newPdf.finishPage(outPage)
                }

                FileOutputStream(outFile).use { fos ->
                    newPdf.writeTo(fos)
                    fos.flush()
                }
                Result.success(outFile)
            } finally {
                runCatching { newPdf.close() }
            }
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException("Gagal menempelkan QR TTE ke PDF: ${t.localizedMessage ?: t.javaClass.simpleName}", t)
            )
        }
    }

    private data class SignatureQrSlot(
        val centerX: Float,
        val topPt: Float,
        val bottomPt: Float
    ) {
        val heightPt: Float get() = (bottomPt - topPt).coerceAtLeast(0f)
    }

    /**
     * Mendeteksi ruang kosong bersih di tengah kolom tanda tangan pada halaman terakhir PDF
     * (baik kolom tanda tangan kanan standar dinas maupun kolom tengah seperti Surat Jalan Kalaksa)
     * sehingga QR TTE selalu terpasang tepat di tengah kolom tanda tangan tanpa menimpa/ditimpa teks lain.
     */
    private fun findSignatureColumnQrSlot(
        bitmap: Bitmap,
        pageWidth: Int,
        pageHeight: Int,
        preferredColumn: String = ""
    ): SignatureQrSlot? {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 40 || h < 60) return null

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val scaleY = h.toFloat() / pageHeight.toFloat().coerceAtLeast(1f)
        val scaleX = w.toFloat() / pageWidth.toFloat().coerceAtLeast(1f)

        // Hindari area footer resmi di bagian paling bawah (~40 pt dari tepi bawah)
        val yStartPx = (h * 0.30f).toInt().coerceIn(0, h - 1)
        val yEndPx = (h - (42f * scaleY)).toInt().coerceIn(yStartPx + 1, h - 1)

        fun isInkPixel(px: Int): Boolean {
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            return (r < 226 || g < 226 || b < 226)
        }

        fun scanBand(xMinFrac: Float, xMaxFrac: Float, defaultCenterFrac: Float): Pair<SignatureQrSlot?, SignatureQrSlot?> {
            val x0 = (w * xMinFrac).toInt().coerceIn(0, w - 1)
            val x1 = (w * xMaxFrac).toInt().coerceIn(x0 + 1, w - 1)

            val rowHasInk = BooleanArray(h)
            val rowInkMinX = IntArray(h) { x1 }
            val rowInkMaxX = IntArray(h) { x0 }

            for (y in yStartPx..yEndPx) {
                var inkCount = 0
                var minX = x1
                var maxX = x0
                val rowBase = y * w
                var x = x0
                while (x <= x1) {
                    if (isInkPixel(pixels[rowBase + x])) {
                        inkCount++
                        if (x < minX) minX = x
                        if (x > maxX) maxX = x
                    }
                    x += 2
                }
                if (inkCount >= 2) {
                    rowHasInk[y] = true
                    rowInkMinX[y] = minX
                    rowInkMaxX[y] = maxX
                }
            }

            fun estimateTextCenterX(fromY: Int, toY: Int): Float? {
                var sumMid = 0.0
                var count = 0
                val yA = fromY.coerceIn(yStartPx, yEndPx)
                val yB = toY.coerceIn(yStartPx, yEndPx)
                for (y in yA..yB) {
                    if (rowHasInk[y] && rowInkMaxX[y] >= rowInkMinX[y]) {
                        sumMid += (rowInkMinX[y] + rowInkMaxX[y]) / 2.0
                        count++
                    }
                }
                if (count == 0) return null
                val avgPx = (sumMid / count).toFloat()
                return (avgPx / scaleX).coerceIn(
                    (x0 / scaleX) + 38f,
                    (x1 / scaleX) - 38f
                )
            }

            // Cari run baris putih kontinu di dalam band kolom tanda tangan
            var bestBracketed: SignatureQrSlot? = null
            var bestOpenBottom: SignatureQrSlot? = null
            var runStart = -1

            fun finalizeRun(startPx: Int, endPx: Int) {
                val gapPt = (endPx - startPx + 1) / scaleY
                if (gapPt < 40f) return

                val lookAbove = (38f * scaleY).toInt().coerceAtLeast(8)
                val lookBelow = (46f * scaleY).toInt().coerceAtLeast(8)
                var hasInkAbove = false
                for (y in (startPx - lookAbove).coerceAtLeast(yStartPx) until startPx) {
                    if (rowHasInk[y]) {
                        hasInkAbove = true
                        break
                    }
                }
                var hasInkBelow = false
                for (y in (endPx + 1)..(endPx + lookBelow).coerceAtMost(yEndPx)) {
                    if (rowHasInk[y]) {
                        hasInkBelow = true
                        break
                    }
                }

                val measuredCenterX = when {
                    hasInkBelow -> estimateTextCenterX(endPx + 1, endPx + (32f * scaleY).toInt())
                        ?: estimateTextCenterX(startPx - (32f * scaleY).toInt(), startPx - 1)
                    hasInkAbove -> estimateTextCenterX(startPx - (32f * scaleY).toInt(), startPx - 1)
                    else -> null
                } ?: (pageWidth * defaultCenterFrac)

                val topPt = startPx / scaleY
                val bottomPt = endPx / scaleY

                // Slot diapit judul jabatan di atas & nama pejabat di bawah (ideal untuk kolom TTE)
                if (hasInkAbove && hasInkBelow && gapPt in 44f..145f) {
                    if (bestBracketed == null || topPt > bestBracketed!!.topPt) {
                        bestBracketed = SignatureQrSlot(
                            centerX = measuredCenterX,
                            topPt = topPt,
                            bottomPt = bottomPt
                        )
                    }
                } else if (gapPt >= 72f) {
                    // Ruang putih terbuka di bagian bawah halaman (di atas footer)
                    val clampedTop = (bottomPt - 82f).coerceAtLeast(topPt + 6f)
                    if (bestOpenBottom == null || bottomPt > bestOpenBottom!!.bottomPt) {
                        bestOpenBottom = SignatureQrSlot(
                            centerX = measuredCenterX,
                            topPt = clampedTop,
                            bottomPt = bottomPt - 4f
                        )
                    }
                }
            }

            for (y in yStartPx..yEndPx) {
                if (!rowHasInk[y]) {
                    if (runStart < 0) runStart = y
                } else {
                    if (runStart >= 0) {
                        finalizeRun(runStart, y - 1)
                        runStart = -1
                    }
                }
            }
            if (runStart >= 0) {
                finalizeRun(runStart, yEndPx)
            }
            return bestBracketed to bestOpenBottom
        }

        // Jika kolom tanda tangan spesifik ditetapkan (misal blok piramida 3 kolom Laporan Harian atau Operator Hal. 1),
        // prioritaskan band kolom Pejabat penyetuju terlebih dahulu.
        when (preferredColumn.trim().uppercase(Locale.ROOT)) {
            "PAGE1_OPERATOR" -> {
                val (opBracketed, opOpen) = scanBand(0.54f, 0.93f, 0.74f)
                if (opBracketed != null) return opBracketed
                if (opOpen != null) return opOpen
            }
            "LEFT" -> {
                val (leftBracketed, _) = scanBand(0.05f, 0.39f, 0.21f)
                if (leftBracketed != null) return leftBracketed
            }
            "RIGHT" -> {
                val (rightTightBracketed, _) = scanBand(0.61f, 0.95f, 0.79f)
                if (rightTightBracketed != null) return rightTightBracketed
            }
            "CENTER", "MID" -> {
                val (centerTightBracketed, _) = scanBand(0.24f, 0.76f, 0.50f)
                if (centerTightBracketed != null) return centerTightBracketed
            }
        }

        // Prioritas 1: Kolom tanda tangan sisi kanan (standar surat dinas BPBD)
        val (rightBracketed, rightOpen) = scanBand(0.49f, 0.94f, 0.72f)
        if (rightBracketed != null) return rightBracketed

        // Prioritas 2: Kolom tanda tangan tengah halaman (misal Kalaksa pada Surat Jalan Logistik)
        val (centerBracketed, _) = scanBand(0.24f, 0.76f, 0.50f)
        if (centerBracketed != null) return centerBracketed

        // Prioritas 3: Ruang kosong terbuka di sisi kanan bawah halaman (di atas footer)
        if (rightOpen != null) return rightOpen

        // Jika halaman penuh teks hingga bawah, kembalikan null agar halaman ditambah ruang putih bersih di bawah
        return null
    }

    /**
     * Menggambar QR Code TTE secara presisi TEPAT DI TENGAH kolom tanda tangan,
     * tanpa kotak "TTE TERVERIFIKASI", sehingga rapi dan tidak menimpa tulisan di sekitarnya.
     */
    private fun drawCenteredQrInSignatureSlot(
        canvas: Canvas,
        slot: SignatureQrSlot,
        verifyUrl: String
    ) {
        val padVertical = 3f
        val availH = (slot.heightPt - padVertical * 2f).coerceAtLeast(38f)
        val showCaption = availH >= 60f
        val captionReserve = if (showCaption) 11f else 0f
        val qrSize = (availH - captionReserve).coerceIn(44f, 56f)
        val totalBlockH = qrSize + captionReserve
        val qrTop = slot.topPt + ((slot.heightPt - totalBlockH) / 2f).coerceAtLeast(padVertical)
        val qrLeft = slot.centerX - (qrSize / 2f)

        QrCodeGenerator.drawQrVectorOnCanvas(
            canvas = canvas,
            content = verifyUrl,
            left = qrLeft,
            top = qrTop,
            sizePt = qrSize
        )

        if (showCaption) {
            val captionPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(6, 95, 70)
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    textSize = 6.8f
                }
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Scan untuk verifikasi keaslian dokumen",
                x = slot.centerX,
                y = qrTop + qrSize + 9.0f,
                maxWidth = 190f,
                basePaint = captionPaint,
                initialFontSize = 6.8f,
                minFontSize = 5.4f
            )
        }
    }

    fun generateAndDownloadPdf(
        context: Context,
        mail: EOfficeMailRecord,
        signatureRecord: DigitalSignatureRecord? = null,
        launchShareIntent: Boolean = true
    ): File {
        val dir = File(context.filesDir, "surat_keluar_eoffice").apply {
            if (!exists()) mkdirs()
        }
        val safeNomor = mail.nomorSurat.replace(Regex("[^0-9A-Za-z_-]"), "_").ifBlank { mail.id }.take(40)
        val fileName = "Surat_Keluar_${safeNomor}.pdf"
        val outFile = File(dir, fileName)

        val pdfBytes = buildOutgoingMailPdfBytes(
            context = context,
            mail = mail,
            signatureRecord = signatureRecord
        )
        FileOutputStream(outFile).use { fos ->
            fos.write(pdfBytes)
            fos.flush()
        }

        val downloadName = "Surat_Keluar_BPBD_Mukomuko_${safeNomor}.pdf"
        var savedToDownloads = false
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, downloadName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/SIPAGAR_KITA")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        outFile.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    savedToDownloads = true
                }
            }
        } catch (_: Exception) {
        }

        if (launchShareIntent) {
            runCatching {
                Toast.makeText(
                    context,
                    if (savedToDownloads) {
                        "Surat Keluar PDF (TTE QR) tersimpan di Downloads/SIPAGAR_KITA/$downloadName"
                    } else {
                        "Surat Keluar PDF siap: $fileName"
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Surat Keluar BPBD Mukomuko — ${mail.nomorSurat}")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Terlampir Surat Keluar BPBD Kab. Mukomuko Nomor ${mail.nomorSurat} perihal \"${mail.perihal}\" dengan Tanda Tangan Elektronik (TTE) QR Code."
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(shareIntent, "Bagikan / Buka Surat Keluar PDF").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }
        return outFile
    }

    fun printOutgoingMailPdf(
        context: Context,
        mail: EOfficeMailRecord,
        signatureRecord: DigitalSignatureRecord? = null
    ) {
        val activity = DisplayScaleLockHelper.findActivity(context)
        if (activity == null) {
            Toast.makeText(
                context,
                "Gagal membuka dialog cetak: konteks Activity tidak ditemukan.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        try {
            val pdfBytes = buildOutgoingMailPdfBytes(
                context = activity,
                mail = mail,
                signatureRecord = signatureRecord
            )
            val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager == null) {
                Toast.makeText(activity, "Layanan cetak Android tidak tersedia.", Toast.LENGTH_LONG).show()
                return
            }
            val safeJob = mail.nomorSurat.replace(Regex("[^0-9A-Za-z_-]"), "_").ifBlank { "SuratKeluar" }
            val jobName = "Surat_Keluar_$safeJob"
            printManager.print(
                jobName,
                OutgoingPdfPrintAdapter(jobName = jobName, pdfBytes = pdfBytes),
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
            )
        } catch (t: Throwable) {
            Toast.makeText(
                activity,
                "Gagal mencetak Surat Keluar: ${t.localizedMessage ?: "Kesalahan sistem cetak"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun buildOutgoingMailPdfBytes(
        context: Context?,
        mail: EOfficeMailRecord,
        signatureRecord: DigitalSignatureRecord? = null,
        bodySummary: String = "",
        includeTteQr: Boolean = signatureRecord != null || mail.isTteApproved,
        fallbackSignerName: String = "",
        fallbackSignerTitle: String = "",
        fallbackSignerNip: String = ""
    ): ByteArray {
        val docSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
        val (kalaksaName, kalaksaNip) = TrcAssignmentPdfGenerator.resolveKalaksaIdentity(context)

        val resolvedDocId = signatureRecord?.docId?.takeIf { it.isNotBlank() }
            ?: mail.tteDocId.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString()
        val verifyUrl = QrCodeGenerator.buildVerifyUrl(resolvedDocId)
        val signerName = signatureRecord?.namaPejabat?.takeIf { it.isNotBlank() }
            ?: mail.tteTargetSignatoryName.takeIf { it.isNotBlank() }
            ?: fallbackSignerName.takeIf { it.isNotBlank() }
            ?: kalaksaName
        val signerTitle = signatureRecord?.jabatan?.takeIf { it.isNotBlank() }
            ?: fallbackSignerTitle.takeIf { it.isNotBlank() }
            ?: "Kepala Pelaksana BPBD Kabupaten Mukomuko"
        val signerNip = signatureRecord?.nipPejabat?.takeIf { it.isNotBlank() }
            ?: mail.tteTargetSignatory.takeIf { it.isNotBlank() }
            ?: fallbackSignerNip.takeIf { it.isNotBlank() }
            ?: kalaksaNip
        val ttdDateLabel = signatureRecord?.tanggalTtd?.takeIf { it.isNotBlank() }
            ?: mail.tanggal.ifBlank {
                SimpleDateFormat("dd MMMM yyyy", Locale.forLanguageTag("id-ID")).apply {
                    timeZone = TimeZone.getTimeZone("Asia/Jakarta")
                }.format(Date())
            }

        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (!isRobolectric && context != null) {
            try {
                val pdfDocument = PdfDocument()
                var activePage: PdfDocument.Page? = null
                try {
                    val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
                    val page = pdfDocument.startPage(pageInfo)
                    activePage = page
                    val canvas = page.canvas
                    canvas.drawColor(Color.WHITE)

                    val contentWidth = A4_WIDTH - (MARGIN * 2)

                    val bodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(30, 41, 59)
                            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                            textSize = 10.5f
                        }
                    )
                    val boldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(15, 23, 42)
                            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                            textSize = 10.5f
                        }
                    )
                    val sansSmallPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.rgb(51, 65, 85)
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                            textSize = 8.4f
                        }
                    )

                    fun buildLayout(text: String, paint: TextPaint, width: Int): StaticLayout {
                        val normalized = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(text)
                        val configured = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(paint), letterSpacingEm = 0.02f)
                        return StaticLayout.Builder
                            .obtain(normalized, 0, normalized.length, configured, width.coerceAtLeast(40))
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setLineSpacing(3f, 1f)
                            .build()
                    }

                    // 1. Kop Surat Resmi BPBD Kab. Mukomuko
                    var y = ReportExporter.drawKopSuratResmi(
                        context = context,
                        canvas = canvas,
                        pageWidth = A4_WIDTH,
                        margin = MARGIN,
                        pageNumber = 1,
                        documentSettings = docSettings,
                        spacingAfterLine = 18f
                    )

                    // 2. Baris Tanggal (Kanan) & Metadata Nomor/Sifat/Perihal (Kiri)
                    val dateRightPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
                    )
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = "Mukomuko, ${mail.tanggal.ifBlank { ttdDateLabel }}",
                        x = A4_WIDTH - MARGIN,
                        y = y,
                        maxWidth = contentWidth * 0.45f,
                        basePaint = dateRightPaint,
                        initialFontSize = 10.2f,
                        minFontSize = 8.0f
                    )

                    val labelW = 72f
                    val colonX = MARGIN + labelW
                    val valueX = colonX + 10f
                    val metaValueW = (contentWidth * 0.56f).toInt()

                    val metaRows = listOf(
                        "Nomor" to mail.nomorSurat.ifBlank { "-" },
                        "Sifat" to "Penting / Kedinasan",
                        "Lampiran" to (mail.fileName.takeIf { it.isNotBlank() } ?: "1 (Satu) Berkas Digital"),
                        "Perihal" to mail.perihal.ifBlank { "-" }
                    )
                    metaRows.forEach { (lbl, valTxt) ->
                        PdfTextAutoShrinkHelper.drawPdfText(canvas, lbl, MARGIN, y + 10f, boldPaint)
                        PdfTextAutoShrinkHelper.drawPdfText(canvas, ":", colonX, y + 10f, boldPaint)
                        val lyt = buildLayout(valTxt, if (lbl == "Perihal") boldPaint else bodyPaint, metaValueW)
                        canvas.save()
                        canvas.translate(valueX, y)
                        lyt.draw(canvas)
                        canvas.restore()
                        y += lyt.height + 4f
                    }

                    y += 14f
                    // 3. Tujuan Surat
                    PdfTextAutoShrinkHelper.drawPdfText(canvas, "Kepada Yth.", MARGIN, y + 10f, bodyPaint)
                    y += 14f
                    val destLayout = buildLayout(
                        "${mail.pengirimTujuan.ifBlank { "Pihak Terkait" }}\ndi -\n    Tempat",
                        boldPaint,
                        contentWidth.toInt()
                    )
                    canvas.save()
                    canvas.translate(MARGIN, y)
                    destLayout.draw(canvas)
                    canvas.restore()
                    y += destLayout.height + 18f

                    // 4. Isi Pokok Surat Keluar
                    val effectiveBody = bodySummary.trim().ifBlank {
                        buildString {
                            append("Dengan hormat,\n\n")
                            append("Sehubungan dengan agenda kedinasan Badan Penanggulangan Bencana Daerah (BPBD) Kabupaten Mukomuko ")
                            append("terkait perihal \"${mail.perihal}\", bersama ini kami sampaikan dokumen korespondensi resmi ")
                            append("dengan nomor registrasi arsip ${mail.nomorSurat} untuk menjadi perhatian dan ditindaklanjuti sesuai ketentuan.\n\n")
                            append("Dokumen surat keluar ini dicatat melalui Sistem Informasi Kesekretariatan (E-Office) SIPAGAR KITA ")
                            append("BPBD Kabupaten Mukomuko dan telah dilengkapi Tanda Tangan Elektronik (TTE) berbasis QR Code ")
                            append("untuk menjamin keaslian serta keabsahan dokumen.\n\n")
                            append("Demikian surat ini disampaikan. Atas perhatian dan kerja sama yang baik, kami ucapkan terima kasih.")
                        }
                    }
                    val bodyLayout = buildLayout(effectiveBody, bodyPaint, contentWidth.toInt())
                    canvas.save()
                    canvas.translate(MARGIN, y)
                    bodyLayout.draw(canvas)
                    canvas.restore()
                    y += bodyLayout.height + 24f

                    // 5. Area Tanda Tangan Pimpinan di Pojok Kanan Bawah + QR Code TTE
                    val sigBoxW = contentWidth * 0.48f
                    val sigLeft = A4_WIDTH - MARGIN - sigBoxW
                    val sigCenterX = sigLeft + (sigBoxW / 2f)
                    val sigMaxW = (sigBoxW - 8f).coerceAtLeast(150f)

                    // Pastikan blok tanda tangan & QR Code berada rapi di pojok kanan bawah halaman
                    val minSigStartY = A4_HEIGHT - 245f
                    if (y < minSigStartY) {
                        y = minSigStartY
                    }

                    val sigBoldCentered = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(boldPaint).apply {
                            textAlign = Paint.Align.CENTER
                            textSize = 9.5f
                        }
                    )
                    val sigNormalCentered = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(bodyPaint).apply {
                            textAlign = Paint.Align.CENTER
                            textSize = 9.2f
                        }
                    )

                    PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = signerTitle.uppercase(Locale.getDefault()),
                        x = sigCenterX,
                        y = y,
                        maxWidth = sigMaxW,
                        basePaint = sigBoldCentered,
                        initialFontSize = 9.5f,
                        minFontSize = 6.8f
                    )
                    y += 12f
                    if (includeTteQr) {
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = "Ditandatangani secara elektronik pada: $ttdDateLabel",
                            x = sigCenterX,
                            y = y,
                            maxWidth = sigMaxW,
                            basePaint = sigNormalCentered,
                            initialFontSize = 7.8f,
                            minFontSize = 6.0f
                        )
                        y += 8f

                        // QR Code Verifikasi TTE (pojok kanan bawah di area tanda tangan pimpinan)
                        val qrSizePt = 74f
                        val qrLeft = sigCenterX - (qrSizePt / 2f)
                        QrCodeGenerator.drawQrVectorOnCanvas(
                            canvas = canvas,
                            content = verifyUrl,
                            left = qrLeft,
                            top = y,
                            sizePt = qrSizePt
                        )
                        y += qrSizePt + 10f

                        val captionPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                            Paint(sansSmallPaint).apply {
                                textAlign = Paint.Align.CENTER
                                color = Color.rgb(6, 95, 70)
                                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                                textSize = 7.6f
                            }
                        )
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = "Scan untuk verifikasi keaslian dokumen",
                            x = sigCenterX,
                            y = y,
                            maxWidth = sigMaxW + 12f,
                            basePaint = captionPaint,
                            initialFontSize = 7.6f,
                            minFontSize = 5.8f
                        )
                        y += 16f
                    } else {
                        // Ruang kosong putih bersih di tengah kolom tanda tangan agar saat disetujui Pejabat,
                        // QR TTE tertempel tepat di tengah kolom tanpa menimpa teks apa pun.
                        y += 88f
                    }

                    val upperSignerName = signerName.uppercase(Locale.getDefault())
                    val fittedNameSize = PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = upperSignerName,
                        x = sigCenterX,
                        y = y,
                        maxWidth = sigMaxW,
                        basePaint = sigBoldCentered,
                        initialFontSize = 9.6f,
                        minFontSize = 6.8f
                    )
                    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.BLACK
                        strokeWidth = 0.9f
                    }
                    val underlineMeasure = Paint(sigBoldCentered).apply { textSize = fittedNameSize }
                    val nameHalfW = (underlineMeasure.measureText(
                        PdfTextAutoShrinkHelper.normalizePdfWordSpacing(upperSignerName)
                    ) / 2f).coerceIn(55f, sigMaxW / 2f)
                    canvas.drawLine(sigCenterX - nameHalfW, y + 3f, sigCenterX + nameHalfW, y + 3f, linePaint)
                    y += 13f

                    if (signerNip.isNotBlank() && signerNip != "-") {
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(
                            canvas = canvas,
                            text = "NIP. $signerNip",
                            x = sigCenterX,
                            y = y,
                            maxWidth = sigMaxW,
                            basePaint = sigNormalCentered,
                            initialFontSize = 9.0f,
                            minFontSize = 6.5f
                        )
                    }

                    // Kotak info arsip digital kecil di pojok kiri bawah sejajar blok tanda tangan
                    val infoRect = RectF(MARGIN, minSigStartY + 12f, sigLeft - 14f, minSigStartY + 104f)
                    val infoBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(248, 250, 252)
                        style = Paint.Style.FILL
                    }
                    val infoStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(203, 213, 225)
                        style = Paint.Style.STROKE
                        strokeWidth = 0.8f
                    }
                    canvas.drawRoundRect(infoRect, 5f, 5f, infoBg)
                    canvas.drawRoundRect(infoRect, 5f, 5f, infoStroke)
                    val noteText = if (includeTteQr) {
                        "VERIFIKASI TTE ELEKTRONIK\n" +
                            "ID Dokumen: ${resolvedDocId.take(18)}...\n" +
                            "URL: https://sipagar-kita.web.app/verify/...\n" +
                            "Diarsipkan: ${mail.createdBy.ifBlank { "Kesekretariatan BPBD" }}"
                    } else {
                        "DRAF DOKUMEN E-OFFICE\n" +
                            "Status: Menunggu Pengajuan / Persetujuan TTE\n" +
                            "Diarsipkan: ${mail.createdBy.ifBlank { "Kesekretariatan BPBD" }}"
                    }
                    val noteLayout = buildLayout(noteText, sansSmallPaint, (infoRect.width() - 14f).toInt())
                    canvas.save()
                    canvas.translate(infoRect.left + 7f, infoRect.top + 8f)
                    noteLayout.draw(canvas)
                    canvas.restore()

                    ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)

                    pdfDocument.finishPage(page)
                    activePage = null

                    val bos = ByteArrayOutputStream()
                    pdfDocument.writeTo(bos)
                    val bytes = bos.toByteArray()
                    if (bytes.size > 64) return bytes
                } finally {
                    try {
                        activePage?.let { pdfDocument.finishPage(it) }
                    } catch (_: Exception) {
                    }
                    try {
                        pdfDocument.close()
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }
        }

        // Fallback minimal PDF (Robolectric JVM)
        val fallbackStream = """
            BT
            /F1 11 Tf 40 800 Td (PEMERINTAH KABUPATEN MUKOMUKO - BPBD) Tj
            0 -16 Td (SURAT KELUAR NOMOR: ${mail.nomorSurat}) Tj
            0 -14 Td (Tujuan: ${mail.pengirimTujuan} | Perihal: ${mail.perihal}) Tj
            0 -14 Td ($signerName - NIP. $signerNip) Tj
            0 -14 Td (TTE Verify: $verifyUrl) Tj
            0 -14 Td (Scan untuk verifikasi keaslian dokumen) Tj
            ET
        """.trimIndent()
        return """
            %PDF-1.4
            1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj
            2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj
            3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >> endobj
            4 0 obj << /Length ${fallbackStream.length} >>
            stream
            $fallbackStream
            endstream
            endobj
            xref
            0 5
            0000000000 65535 f 
            trailer << /Size 5 /Root 1 0 R >>
            startxref
            0
            %%EOF
        """.trimIndent().toByteArray(Charsets.UTF_8)
    }

    private class OutgoingPdfPrintAdapter(
        private val jobName: String,
        private val pdfBytes: ByteArray
    ) : PrintDocumentAdapter() {

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder("$jobName.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
            }
            try {
                FileOutputStream(destination.fileDescriptor).use { out ->
                    out.write(pdfBytes)
                    out.flush()
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.localizedMessage ?: "Gagal mencetak dokumen Surat Keluar")
            }
        }
    }
}
