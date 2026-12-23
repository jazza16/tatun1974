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
                runCatching {
                    ReportExporter.healLegacyTruncatedWeatherMapPdfIfNeeded(context, cached, cleanUrl)
                }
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
            if (detectedPdf) {
                runCatching {
                    ReportExporter.healLegacyTruncatedWeatherMapPdfIfNeeded(context, actualFile, cleanUrl)
                }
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
     * Membubuhkan QR Code TTE bersih tanpa tulisan tambahan di bawahnya.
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

        val sourceSlotAnchors = TteSignaturePlacementStandard.extractAnchorsFromPdfFile(sourceFile)
        val matchingAnchor = TteSignaturePlacementStandard.resolveMatchingAnchor(sourceSlotAnchors, preferredColumn)

        return@withContext try {
            val newPdf = PdfDocument()
            try {
                if (isPdfSource) {
                    ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            val count = renderer.pageCount.coerceAtLeast(1)
                            // Untuk Laporan Harian (4-5 halaman: Hal. 1 Kejadian, Hal. 2/3 Tanda Tangan,
                            // Hal. 3-4/4-5 Lampiran Statistik & Cuaca BMKG), stempel QR diarahkan ke halaman TTD.
                            val normalizedPref = TteSignaturePlacementStandard.normalizeSlotTag(preferredColumn)
                            val isLaporanHarian = mailType.equals(
                                com.example.model.TteDocumentCategory.LAPORAN_HARIAN,
                                ignoreCase = true
                            )
                            val initialTargetStampPageIndex = when {
                                matchingAnchor != null && matchingAnchor.pageIndex in 0 until count -> matchingAnchor.pageIndex
                                isLaporanHarian && normalizedPref == TteSignaturePlacementStandard.SLOT_PAGE1_OPERATOR -> 0
                                isLaporanHarian && count >= 5 -> 2
                                isLaporanHarian && count >= 3 -> 1
                                else -> count - 1
                            }
                            var laporanHarianStamped = false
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

                                    val anchorSlotForPage = if (
                                        matchingAnchor != null &&
                                        matchingAnchor.pageIndex.coerceIn(0, count - 1) == i
                                    ) {
                                        SignatureQrSlot(
                                            centerX = matchingAnchor.centerXPt,
                                            topPt = matchingAnchor.topPt,
                                            bottomPt = matchingAnchor.bottomPt,
                                            maxWidthPt = matchingAnchor.maxWidthPt
                                        )
                                    } else {
                                        null
                                    }

                                    // Pada Laporan Harian 4 halaman tanpa data analitik bulanan, blok TTD pimpinan bisa berada di Hal. 3 (index 2).
                                    // Jika Hal. 2 (index 1) tidak memiliki kolom TTD yang valid, tunda stempel otomatis ke Hal. 3 (index 2).
                                    val isFlexibleLaporanHarian4Pages = anchorSlotForPage == null &&
                                        isLaporanHarian &&
                                        normalizedPref != TteSignaturePlacementStandard.SLOT_PAGE1_OPERATOR &&
                                        count == 4 &&
                                        !laporanHarianStamped
                                    val detectedSlot = anchorSlotForPage ?: if (
                                        i == initialTargetStampPageIndex ||
                                        (isFlexibleLaporanHarian4Pages && (i == 1 || i == 2))
                                    ) {
                                        findSignatureColumnQrSlot(
                                            bitmap = rawPageBitmap,
                                            pageWidth = pageW,
                                            pageHeight = pageH,
                                            preferredColumn = preferredColumn,
                                            allowOpenBottomFallback = !(isFlexibleLaporanHarian4Pages && i == 1)
                                        )
                                    } else {
                                        null
                                    }
                                    val isTargetStampPage = when {
                                        anchorSlotForPage != null -> true
                                        isFlexibleLaporanHarian4Pages && i == 1 -> detectedSlot != null
                                        isFlexibleLaporanHarian4Pages && i == 2 -> !laporanHarianStamped
                                        else -> i == initialTargetStampPageIndex
                                    }
                                    if (isTargetStampPage && isLaporanHarian) {
                                        laporanHarianStamped = true
                                    }
                                    val needsBottomExtension = isTargetStampPage && detectedSlot == null
                                    val outPageH = if (needsBottomExtension) pageH + 92 else pageH

                                    // Kompres halaman sumber via JPEG ringan agar PDF hasil TTE hemat kuota (< 5 MB)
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
                                        val fallbackCenterFrac = when (normalizedPref) {
                                            "LEFT", "TOP_LEFT" -> 0.25f
                                            "CENTER", "MID", "TOP_MID" -> 0.50f
                                            "RIGHT_BOX" -> 0.762f
                                            "RIGHT_PANEL" -> 0.742f
                                            "PAGE1_OPERATOR" -> 0.73f
                                            "RIGHT", "TOP_RIGHT", "RIGHT_STANDARD" -> 0.75f
                                            else -> 0.74f
                                        }
                                        val finalSlot = detectedSlot ?: SignatureQrSlot(
                                            centerX = pageW * fallbackCenterFrac,
                                            topPt = pageH.toFloat() + 6f,
                                            bottomPt = outPageH.toFloat() - 8f,
                                            maxWidthPt = 190f
                                        )
                                        drawCenteredQrInSignatureSlot(
                                            canvas = canvas,
                                            slot = finalSlot,
                                            verifyUrl = verifyUrl
                                        )
                                    }

                                    // Pada Laporan Harian, pengesahan Supervisor Pusdalops-PB (SLOT_RIGHT)
                                    // juga otomatis menempel QR pada kotak pengesahan halaman lampiran
                                    // (Statistik Bencana Bulanan Hal. 3 & Prakiraan Cuaca BMKG Hal. 4).
                                    if (
                                        isLaporanHarian &&
                                        normalizedPref == TteSignaturePlacementStandard.SLOT_RIGHT &&
                                        !isTargetStampPage
                                    ) {
                                        val attachmentBoxAnchor = sourceSlotAnchors.firstOrNull { a ->
                                            a.pageIndex == i &&
                                                a.slotTag.equals(TteSignaturePlacementStandard.SLOT_RIGHT_BOX, ignoreCase = true)
                                        }
                                        if (attachmentBoxAnchor != null) {
                                            drawCenteredQrInSignatureSlot(
                                                canvas = canvas,
                                                slot = SignatureQrSlot(
                                                    centerX = attachmentBoxAnchor.centerXPt,
                                                    topPt = attachmentBoxAnchor.topPt,
                                                    bottomPt = attachmentBoxAnchor.bottomPt,
                                                    maxWidthPt = attachmentBoxAnchor.maxWidthPt
                                                ),
                                                verifyUrl = verifyUrl
                                            )
                                        }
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
                        centerX = A4_WIDTH * 0.74f,
                        topPt = (top + drawH + 10f).coerceAtMost(A4_HEIGHT - 92f),
                        bottomPt = A4_HEIGHT - 14f,
                        maxWidthPt = 190f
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
                if (sourceSlotAnchors.isNotEmpty()) {
                    TteSignaturePlacementStandard.appendAnchorsToPdfFile(outFile, sourceSlotAnchors)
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

    internal data class SignatureQrSlot(
        val centerX: Float,
        val topPt: Float,
        val bottomPt: Float,
        val maxWidthPt: Float = 190f
    ) {
        val heightPt: Float get() = (bottomPt - topPt).coerceAtLeast(0f)
    }

    /**
     * Mendeteksi ruang kosong bersih di tengah kolom tanda tangan pada halaman target PDF —
     * mendukung baik kolom tanda tangan terbuka (J1–J4, Surat Keluar, SPT TRC, Laporan Harian Hal. 2/3,
     * DaLA, Rekap Bencana, Stock Opname, Surat Tugas/Direktori Relawan) maupun kolom tanda tangan berbingkai
     * (Tabel Cuaca BMKG, Peta Cuaca 15 Kecamatan, Statistik Bulanan, Dokumen Teknis, SOP, dan Operator Hal. 1)
     * sehingga QR TTE selalu terpasang tepat di tengah kolom tanda tangan tanpa menimpa teks atau bergeser keluar kotak.
     */
    internal fun findSignatureColumnQrSlot(
        bitmap: Bitmap,
        pageWidth: Int,
        pageHeight: Int,
        preferredColumn: String = "",
        allowOpenBottomFallback: Boolean = true
    ): SignatureQrSlot? {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 40 || h < 60) return null

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val scaleY = h.toFloat() / pageHeight.toFloat().coerceAtLeast(1f)
        val scaleX = w.toFloat() / pageWidth.toFloat().coerceAtLeast(1f)

        // Hindari area kop surat (~18%) dan footer resmi di paling bawah (~30 pt dari tepi bawah)
        val yStartPx = (h * 0.20f).toInt().coerceIn(0, h - 1)
        val yEndPx = (h - (30f * scaleY)).toInt().coerceIn(yStartPx + 1, h - 1)

        fun pixelLuma(px: Int): Int {
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            return (299 * r + 587 * g + 114 * b) / 1000
        }

        // Garis bingkai kotak tanda tangan (#CBD5E1 luma ~211, anti-aliased hingga ~236) lebih terang daripada teks,
        // sedangkan background kotak (#F8FAFC ~250, #EFF6FF ~245, #FFFBEB ~250) tetap >= 244.
        fun isWallBorderPixel(px: Int): Boolean = pixelLuma(px) < 242
        fun isTextInkPixel(px: Int): Boolean = pixelLuma(px) < 216

        // Deteksi garis bingkai vertikal (kotak tanda tangan / garis sel tabel >= 34 pt)
        // agar bingkai kotak tidak dianggap sebagai teks dan dapat digunakan untuk snap presisi ke tengah kotak.
        val minVerticalWallPx = (34f * scaleY).toInt().coerceAtLeast(24)
        val verticalWallMask = BooleanArray(w * h)
        data class VerticalWallSegment(val x: Int, val yTop: Int, val yBottom: Int)
        val verticalWalls = ArrayList<VerticalWallSegment>()

        for (x in 0 until w) {
            var runStart = -1
            var gapTolerance = 0
            for (y in yStartPx..yEndPx) {
                if (isWallBorderPixel(pixels[y * w + x])) {
                    if (runStart < 0) runStart = y
                    gapTolerance = 0
                } else if (runStart >= 0) {
                    gapTolerance++
                    if (gapTolerance > 2) {
                        val runEnd = y - gapTolerance
                        if (runEnd - runStart + 1 >= minVerticalWallPx) {
                            verticalWalls.add(VerticalWallSegment(x, runStart, runEnd))
                            val padX0 = (x - 4).coerceAtLeast(0)
                            val padX1 = (x + 4).coerceAtMost(w - 1)
                            for (wy in runStart..runEnd) {
                                val rowBase = wy * w
                                for (wx in padX0..padX1) {
                                    verticalWallMask[rowBase + wx] = true
                                }
                            }
                        }
                        runStart = -1
                        gapTolerance = 0
                    }
                }
            }
            if (runStart >= 0) {
                val runEnd = yEndPx
                if (runEnd - runStart + 1 >= minVerticalWallPx) {
                    verticalWalls.add(VerticalWallSegment(x, runStart, runEnd))
                    val padX0 = (x - 4).coerceAtLeast(0)
                    val padX1 = (x + 4).coerceAtMost(w - 1)
                    for (wy in runStart..runEnd) {
                        val rowBase = wy * w
                        for (wx in padX0..padX1) {
                            verticalWallMask[rowBase + wx] = true
                        }
                    }
                }
            }
        }

        // Gabungkan kolom garis vertikal yang berdekatan (ketebalan stroke 1–4 px) menjadi garis dinding unik
        data class MergedWall(val xCenter: Int, val yTop: Int, val yBottom: Int)
        val mergedWalls = ArrayList<MergedWall>()
        for (seg in verticalWalls.sortedWith(compareBy<VerticalWallSegment> { it.x }.thenBy { it.yTop })) {
            val prevIdx = mergedWalls.indexOfLast {
                kotlin.math.abs(it.xCenter - seg.x) <= 5 &&
                    kotlin.math.min(it.yBottom, seg.yBottom) - kotlin.math.max(it.yTop, seg.yTop) >= minVerticalWallPx / 2
            }
            if (prevIdx >= 0) {
                val prev = mergedWalls[prevIdx]
                mergedWalls[prevIdx] = MergedWall(
                    xCenter = (prev.xCenter + seg.x) / 2,
                    yTop = kotlin.math.min(prev.yTop, seg.yTop),
                    yBottom = kotlin.math.max(prev.yBottom, seg.yBottom)
                )
            } else {
                mergedWalls.add(MergedWall(seg.x, seg.yTop, seg.yBottom))
            }
        }

        // Identifikasi pita vertikal tabel data multi-kolom (>= 3 dinding vertikal sejajar pada Y yang sama)
        // agar sel kosong di dalam tabel laporan/logistik TIDAK pernah dikira sebagai slot tanda tangan terbuka.
        val tableBands = ArrayList<Pair<Int, Int>>()
        run {
            val significantWalls = mergedWalls.filter { (it.yBottom - it.yTop) >= (26f * scaleY).toInt() }
            if (significantWalls.size >= 3) {
                val bandStep = (8f * scaleY).toInt().coerceAtLeast(4)
                var activeBandStart = -1
                var yScan = yStartPx
                while (yScan <= yEndPx) {
                    val activeWallsAtY = significantWalls.count { yScan in it.yTop..it.yBottom }
                    if (activeWallsAtY >= 3) {
                        if (activeBandStart < 0) activeBandStart = yScan
                    } else if (activeBandStart >= 0) {
                        tableBands.add(activeBandStart to (yScan - 1))
                        activeBandStart = -1
                    }
                    yScan += bandStep
                }
                if (activeBandStart >= 0) {
                    tableBands.add(activeBandStart to yEndPx)
                }
            }
        }

        data class EnclosedBox(
            val leftPx: Int,
            val rightPx: Int,
            val topPx: Int,
            val bottomPx: Int
        )

        fun findEnclosedSignatureBox(xMinFrac: Float, xMaxFrac: Float, defaultCenterFrac: Float): EnclosedBox? {
            val bandX0 = (w * xMinFrac).toInt() - (16f * scaleX).toInt()
            val bandX1 = (w * xMaxFrac).toInt() + (16f * scaleX).toInt()
            val targetCenterPx = (w * defaultCenterFrac).toInt()
            val minBoxW = (110f * scaleX).toInt()
            val maxBoxW = (320f * scaleX).toInt()

            val candidates = mergedWalls.filter { it.xCenter in bandX0..bandX1 }
            var bestBox: EnclosedBox? = null
            var bestScore = Float.NEGATIVE_INFINITY
            for (i in candidates.indices) {
                for (j in i + 1 until candidates.size) {
                    val leftW = candidates[i]
                    val rightW = candidates[j]
                    val boxW = rightW.xCenter - leftW.xCenter
                    if (boxW !in minBoxW..maxBoxW) continue
                    val overlapTop = kotlin.math.max(leftW.yTop, rightW.yTop)
                    val overlapBottom = kotlin.math.min(leftW.yBottom, rightW.yBottom)
                    val overlapH = overlapBottom - overlapTop
                    if (overlapH < minVerticalWallPx) continue
                    // Pastikan tidak ada dinding vertikal lain di tengah kotak (menghindari gabung 2 sel)
                    val hasInteriorDivider = candidates.any { mid ->
                        mid.xCenter > leftW.xCenter + (14f * scaleX).toInt() &&
                            mid.xCenter < rightW.xCenter - (14f * scaleX).toInt() &&
                            kotlin.math.min(mid.yBottom, overlapBottom) - kotlin.math.max(mid.yTop, overlapTop) >= overlapH / 2
                    }
                    if (hasInteriorDivider) continue

                    // Tolak kotak yang menjadi bagian dari tabel data multi-kolom (>= 2 dinding vertikal lain di baris sama)
                    val siblingTableWallsCount = mergedWalls.count { other ->
                        other.xCenter !in (leftW.xCenter - 6)..(rightW.xCenter + 6) &&
                            kotlin.math.min(other.yBottom, overlapBottom) - kotlin.math.max(other.yTop, overlapTop) >= overlapH / 2
                    }
                    if (siblingTableWallsCount >= 2) continue

                    val boxCenterX = (leftW.xCenter + rightW.xCenter) / 2
                    val centerDist = kotlin.math.abs(boxCenterX - targetCenterPx).toFloat() / scaleX
                    if (centerDist > 95f) continue
                    // Prioritaskan kotak di bagian bawah halaman dan paling dekat dengan target kolom
                    val score = (overlapBottom / scaleY) * 2.0f - centerDist * 1.5f
                    if (score > bestScore) {
                        bestScore = score
                        bestBox = EnclosedBox(leftW.xCenter, rightW.xCenter, overlapTop, overlapBottom)
                    }
                }
            }
            return bestBox
        }

        val normPreferredCol = TteSignaturePlacementStandard.normalizeSlotTag(preferredColumn)
        val allowBoxedForPreferred = TteSignaturePlacementStandard.isBoxedSignatureLayout(normPreferredCol)

        fun scanBand(
            xMinFrac: Float,
            xMaxFrac: Float,
            defaultCenterFrac: Float,
            preferUpper: Boolean = false,
            allowBoxSearch: Boolean = allowBoxedForPreferred,
            minGapPtOverride: Float? = null,
            maxGapPtOverride: Float? = null
        ): Pair<SignatureQrSlot?, SignatureQrSlot?> {
            val enclosedBox = if (allowBoxSearch) {
                findEnclosedSignatureBox(xMinFrac, xMaxFrac, defaultCenterFrac)
            } else {
                null
            }
            val wallInsetPx = (8f * scaleX).toInt().coerceAtLeast(6)
            val x0 = if (enclosedBox != null) {
                (enclosedBox.leftPx + wallInsetPx).coerceIn(0, w - 2)
            } else {
                (w * xMinFrac).toInt().coerceIn(0, w - 2)
            }
            val x1 = if (enclosedBox != null) {
                (enclosedBox.rightPx - wallInsetPx).coerceIn(x0 + 1, w - 1)
            } else {
                (w * xMaxFrac).toInt().coerceIn(x0 + 1, w - 1)
            }
            val scanYStart = if (enclosedBox != null) {
                (enclosedBox.topPx - (12f * scaleY).toInt()).coerceAtLeast(yStartPx)
            } else {
                yStartPx
            }
            val scanYEnd = if (enclosedBox != null) {
                (enclosedBox.bottomPx + (12f * scaleY).toInt()).coerceAtMost(yEndPx)
            } else {
                yEndPx
            }
            val bandMaxWidthPt = (((x1 - x0) / scaleX) - 4f).coerceIn(110f, 215f)
            val enclosedCenterPt = enclosedBox?.let { ((it.leftPx + it.rightPx) / 2f) / scaleX }

            val rowHasInk = BooleanArray(h)
            val rowInkMinX = IntArray(h) { x1 }
            val rowInkMaxX = IntArray(h) { x0 }

            for (y in scanYStart..scanYEnd) {
                var inkCount = 0
                var minX = x1
                var maxX = x0
                val rowBase = y * w
                var x = x0
                while (x <= x1) {
                    if (!verticalWallMask[rowBase + x] && isTextInkPixel(pixels[rowBase + x])) {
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
                val yA = fromY.coerceIn(scanYStart, scanYEnd)
                val yB = toY.coerceIn(scanYStart, scanYEnd)
                for (y in yA..yB) {
                    if (rowHasInk[y] && rowInkMaxX[y] >= rowInkMinX[y]) {
                        sumMid += (rowInkMinX[y] + rowInkMaxX[y]) / 2.0
                        count++
                    }
                }
                if (count == 0) return null
                val avgPx = (sumMid / count).toFloat()
                return (avgPx / scaleX).coerceIn(
                    (x0 / scaleX) + 34f,
                    (x1 / scaleX) - 34f
                )
            }

            // Cari run baris putih kontinu di dalam band kolom tanda tangan
            var bestBracketed: SignatureQrSlot? = null
            var bestOpenBottom: SignatureQrSlot? = null
            var runStart = -1
            val minBracketGapPt = minGapPtOverride ?: if (enclosedBox != null) 28f else 42f
            val maxBracketGapPt = maxGapPtOverride ?: if (enclosedBox != null) 145f else 128f

            fun overlapsTableDataBand(startPx: Int, endPx: Int): Boolean {
                if (enclosedBox != null || tableBands.isEmpty()) return false
                val tol = (4f * scaleY).toInt()
                return tableBands.any { (tbTop, tbBot) ->
                    val ovTop = kotlin.math.max(startPx, tbTop + tol)
                    val ovBot = kotlin.math.min(endPx, tbBot - tol)
                    ovBot - ovTop >= (16f * scaleY).toInt()
                }
            }

            fun finalizeRun(startPx: Int, endPx: Int) {
                val gapPt = (endPx - startPx + 1) / scaleY
                if (gapPt < minBracketGapPt) return
                if (overlapsTableDataBand(startPx, endPx)) return

                val lookAbove = (36f * scaleY).toInt().coerceAtLeast(8)
                val lookBelow = (42f * scaleY).toInt().coerceAtLeast(8)
                val tableBorderPadPx = (6f * scaleY).toInt().coerceAtLeast(4)
                fun isTableBandRow(yPx: Int): Boolean {
                    return enclosedBox == null && tableBands.any { (tbTop, tbBot) ->
                        yPx in (tbTop - tableBorderPadPx)..(tbBot + tableBorderPadPx)
                    }
                }
                var hasInkAbove = false
                for (y in (startPx - lookAbove).coerceAtLeast(scanYStart) until startPx) {
                    if (rowHasInk[y] && !isTableBandRow(y)) {
                        hasInkAbove = true
                        break
                    }
                }
                var hasInkBelow = false
                for (y in (endPx + 1)..(endPx + lookBelow).coerceAtMost(scanYEnd)) {
                    if (rowHasInk[y]) {
                        hasInkBelow = true
                        break
                    }
                }

                val measuredCenterX = enclosedCenterPt ?: when {
                    hasInkBelow -> estimateTextCenterX(endPx + 1, endPx + (30f * scaleY).toInt())
                        ?: estimateTextCenterX(startPx - (30f * scaleY).toInt(), startPx - 1)
                    hasInkAbove -> estimateTextCenterX(startPx - (30f * scaleY).toInt(), startPx - 1)
                    else -> null
                } ?: (pageWidth * defaultCenterFrac)

                val topPt = startPx / scaleY
                val bottomPt = endPx / scaleY

                // Slot diapit judul jabatan di atas & nama pejabat di bawah (ideal untuk kolom TTE)
                if (hasInkAbove && hasInkBelow && gapPt in minBracketGapPt..maxBracketGapPt) {
                    val isBetter = if (bestBracketed == null) {
                        true
                    } else if (preferUpper) {
                        topPt < bestBracketed!!.topPt
                    } else {
                        topPt > bestBracketed!!.topPt
                    }
                    if (isBetter) {
                        bestBracketed = SignatureQrSlot(
                            centerX = measuredCenterX,
                            topPt = topPt,
                            bottomPt = bottomPt,
                            maxWidthPt = bandMaxWidthPt
                        )
                    }
                } else if (enclosedBox == null && gapPt >= 72f) {
                    // Ruang putih terbuka di bagian bawah halaman (di atas footer) — hanya bila bukan kotak berbingkai
                    val clampedTop = (bottomPt - 82f).coerceAtLeast(topPt + 6f)
                    if (bestOpenBottom == null || bottomPt > bestOpenBottom!!.bottomPt) {
                        bestOpenBottom = SignatureQrSlot(
                            centerX = measuredCenterX,
                            topPt = clampedTop,
                            bottomPt = bottomPt - 4f,
                            maxWidthPt = bandMaxWidthPt
                        )
                    }
                }
            }

            for (y in scanYStart..scanYEnd) {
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
                finalizeRun(runStart, scanYEnd)
            }

            // Jika kotak berbingkai tanda tangan ditemukan tetapi pengapitan teks gagal terdeteksi,
            // tetap kunci posisi QR di dalam area tengah kotak berbingkai (TIDAK pernah keluar kotak).
            if (bestBracketed == null && enclosedBox != null && enclosedCenterPt != null) {
                val boxTopPt = (enclosedBox.topPx / scaleY) + 15f
                val boxBottomPt = (enclosedBox.bottomPx / scaleY) - 22f
                if (boxBottomPt - boxTopPt >= 30f) {
                    bestBracketed = SignatureQrSlot(
                        centerX = enclosedCenterPt,
                        topPt = boxTopPt,
                        bottomPt = boxBottomPt,
                        maxWidthPt = bandMaxWidthPt
                    )
                }
            }
            return bestBracketed to bestOpenBottom
        }

        // Prioritaskan band kolom tanda tangan spesifik sesuai struktur dokumen & Pejabat penyetuju
        when (normPreferredCol) {
            "PAGE1_OPERATOR" -> {
                val (opBracketed, opOpen) = scanBand(0.518f, 0.945f, 0.728f, allowBoxSearch = true)
                if (opBracketed != null) return opBracketed
                if (allowOpenBottomFallback && opOpen != null) return opOpen
            }
            "RIGHT_BOX" -> {
                // Kotak pengesahan kanan berbingkai (Tabel Cuaca BMKG, Peta Cuaca 15 Kec., Statistik Bulanan)
                val (boxBracketed, _) = scanBand(0.578f, 0.945f, 0.762f, allowBoxSearch = true)
                if (boxBracketed != null) return boxBracketed
                // Fallback dalam batas dalam sigBox (melewati garis tepi kiri/kanan sigBox)
                val (innerBoxBracketed, _) = scanBand(0.60f, 0.92f, 0.762f, allowBoxSearch = false)
                if (innerBoxBracketed != null) return innerBoxBracketed
            }
            "RIGHT_PANEL" -> {
                // Kotak/kolom pengesahan kanan berdampingan dengan panel catatan kiri (Dokumen Teknis, SOP, Direktori Relawan)
                val (panelBracketed, _) = scanBand(0.515f, 0.945f, 0.742f, allowBoxSearch = true)
                if (panelBracketed != null) return panelBracketed
                val (innerPanelBracketed, _) = scanBand(0.545f, 0.925f, 0.742f, allowBoxSearch = false)
                if (innerPanelBracketed != null) return innerPanelBracketed
            }
            "RIGHT_STANDARD" -> {
                // Kolom tanda tangan kanan standar dinas (Surat Keluar, SPT TRC, Surat Tugas Relawan)
                val (stdBracketed, _) = scanBand(0.515f, 0.945f, 0.73f, allowBoxSearch = false)
                if (stdBracketed != null) return stdBracketed
            }
            "TOP_LEFT" -> {
                val (topLeftBracketed, _) = scanBand(0.05f, 0.35f, 0.205f, preferUpper = true, allowBoxSearch = false, maxGapPtOverride = 105f)
                if (topLeftBracketed != null) return topLeftBracketed
            }
            "TOP_MID" -> {
                val (topMidBracketed, _) = scanBand(0.35f, 0.65f, 0.50f, preferUpper = true, allowBoxSearch = false, maxGapPtOverride = 105f)
                if (topMidBracketed != null) return topMidBracketed
            }
            "TOP_RIGHT" -> {
                val (topRightBracketed, _) = scanBand(0.65f, 0.95f, 0.795f, preferUpper = true, allowBoxSearch = false, maxGapPtOverride = 105f)
                if (topRightBracketed != null) return topRightBracketed
            }
            "LEFT" -> {
                // Kolom kiri (Row 1 Piramida Terbalik / J1–J2 Kiri / Berita Acara Opname):
                // Hindari jangkauan x > 0.315 yang dapat menyentuh teks Row 2 Tengah pada Piramida Terbalik.
                val (leftStrictBracketed, _) = scanBand(0.05f, 0.315f, 0.235f, allowBoxSearch = false)
                if (leftStrictBracketed != null) return leftStrictBracketed
                val (leftBracketed, _) = scanBand(0.05f, 0.44f, 0.25f, allowBoxSearch = false)
                if (leftBracketed != null) return leftBracketed
            }
            "RIGHT" -> {
                // Kolom kanan (Row 1 Piramida Terbalik / J1–J4 Kanan / Berita Acara Opname):
                // Hindari jangkauan x < 0.685 yang dapat menyentuh teks Row 2 Tengah pada Piramida Terbalik.
                val (rightStrictBracketed, _) = scanBand(0.685f, 0.95f, 0.765f, allowBoxSearch = false)
                if (rightStrictBracketed != null) return rightStrictBracketed
                val (rightTightBracketed, _) = scanBand(0.56f, 0.95f, 0.75f, allowBoxSearch = false)
                if (rightTightBracketed != null) return rightTightBracketed
            }
            "CENTER", "MID" -> {
                // Fokuskan band tengah murni (menghindari QR & label Row 1 sisi kiri/kanan pada Piramida Terbalik)
                val (centerTightBracketed, _) = scanBand(0.36f, 0.64f, 0.50f, preferUpper = false, allowBoxSearch = false, maxGapPtOverride = 112f)
                if (centerTightBracketed != null) return centerTightBracketed
            }
        }

        // Fallback Cerdas Prioritas 1: Kotak pengesahan kanan sempit (hanya bila tata letak memang bertipe berbingkai)
        if (allowBoxedForPreferred) {
            val (rightBoxBracketed, _) = scanBand(0.578f, 0.945f, 0.762f, allowBoxSearch = true)
            if (rightBoxBracketed != null) return rightBoxBracketed
        }

        // Fallback Prioritas 2: Kolom tanda tangan sisi kanan standar surat dinas BPBD
        val (rightBracketed, rightOpen) = scanBand(0.515f, 0.945f, 0.73f, allowBoxSearch = false)
        if (rightBracketed != null) return rightBracketed

        // Fallback Prioritas 3: Kolom tanda tangan tengah halaman (misal Kalaksa pada Surat Jalan Logistik / Piramida)
        val (centerBracketed, _) = scanBand(0.36f, 0.64f, 0.50f, allowBoxSearch = false)
        if (centerBracketed != null) return centerBracketed

        // Fallback Prioritas 4: Ruang kosong terbuka di sisi kanan bawah halaman (di atas footer)
        if (allowOpenBottomFallback && rightOpen != null) return rightOpen

        // Jika halaman penuh teks hingga bawah, kembalikan null agar halaman ditambah ruang putih bersih di bawah
        return null
    }

    /**
     * Menggambar QR Code TTE secara presisi TEPAT DI TENGAH kolom tanda tangan (horizontal & vertikal),
     * tanpa kotak "TTE TERVERIFIKASI", sehingga rapi dan tidak menimpa tulisan di sekitarnya.
     */
    internal fun drawCenteredQrInSignatureSlot(
        canvas: Canvas,
        slot: SignatureQrSlot,
        verifyUrl: String
    ) {
        TteSignaturePlacementStandard.drawQrCenteredInBounds(
            canvas = canvas,
            centerXPt = slot.centerX,
            topPt = slot.topPt,
            bottomPt = slot.bottomPt,
            maxWidthPt = slot.maxWidthPt,
            verifyUrl = verifyUrl,
            preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_MULTI_COL_PT
        )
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
                PdfPrintCenteringHelper.createCenteredPrintAdapter(
                    context = activity,
                    jobName = jobName,
                    pdfBytes = pdfBytes,
                    pageCount = 1,
                    errorMessage = "Gagal mencetak dokumen Surat Keluar"
                ),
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
                            color = Color.BLACK
                            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                            textSize = 10.5f
                        }
                    )
                    val boldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.BLACK
                            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                            textSize = 10.5f
                        }
                    )
                    val sansSmallPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.BLACK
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
                    val sigBlockTopY = maxOf(y, minSigStartY)
                    y = sigBlockTopY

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
                    val slotTopPt = y + 2f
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

                        // QR Code Verifikasi TTE bersih (di tengah area tanda tangan pimpinan)
                        val qrSizePt = TteSignaturePlacementStandard.QR_SIZE_SINGLE_COL_PT
                        val qrLeft = sigCenterX - (qrSizePt / 2f)
                        QrCodeGenerator.drawQrVectorOnCanvas(
                            canvas = canvas,
                            content = verifyUrl,
                            left = qrLeft,
                            top = y + 4f,
                            sizePt = qrSizePt
                        )
                        y += qrSizePt + 18f
                    } else {
                        // Ruang kosong putih bersih di tengah kolom tanda tangan agar saat disetujui Pejabat,
                        // QR TTE tertempel tepat di tengah kolom tanpa menimpa teks apa pun.
                        y += TteSignaturePlacementStandard.STANDARD_SINGLE_COL_GAP_PT
                    }
                    val outgoingSlotAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                        slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_STANDARD,
                        pageIndex = 0,
                        centerXPt = sigCenterX,
                        topPt = slotTopPt,
                        bottomPt = y - 11f,
                        maxWidthPt = sigMaxW,
                        preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_SINGLE_COL_PT
                    )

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
                    val infoRect = RectF(MARGIN, sigBlockTopY + 12f, sigLeft - 14f, sigBlockTopY + 104f)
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
                    if (bytes.size > 64) {
                        return TteSignaturePlacementStandard.appendAnchorsToPdfBytes(
                            bytes,
                            listOf(outgoingSlotAnchor)
                        )
                    }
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
}
