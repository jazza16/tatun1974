package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.example.data.local.EofficeArchiveCategories
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Helper kompresi gambar, PDF, dan pembuatan thumbnail untuk modul
 * "Arsip Surat Laporan Warga Terkompresi" E-Office.
 *
 * Menggunakan API bawaan Android (`Bitmap`, `PdfRenderer`, `PdfDocument`)
 * tanpa menambah dependency eksternal berat.
 */
object ArchiveCompressionHelper {

    private const val TAG = "ArchiveCompression"
    const val MAX_IMAGE_DIMENSION_PX = 1600
    const val IMAGE_JPEG_QUALITY = 75
    const val PDF_DIRECT_THRESHOLD_BYTES: Long = 5L * 1024L * 1024L // 5 MB (5_242_880 bytes)
    const val PDF_PAGE_MAX_PX = 1754 // ~150 DPI untuk halaman A4 (297 mm)
    const val PDF_PAGE_JPEG_QUALITY = 72
    const val THUMBNAIL_SIZE_PX = 200
    const val THUMBNAIL_JPEG_QUALITY = 60
    const val MAX_ARCHIVE_UPLOAD_BYTES: Long = 5L * 1024L * 1024L // Storage rule cap: < 5 MB (5_242_880 bytes)
    private const val TEMP_DIR_NAME = "archive_temp"

    data class CompressedFileResult(
        val file: File,
        val originalSize: Long,
        val compressedSize: Long,
        val mimeType: String,
        val wasCompressed: Boolean
    )

    private fun ensureTempDir(context: Context): File {
        return File(context.applicationContext.cacheDir, TEMP_DIR_NAME).apply { mkdirs() }
    }

    private fun copyUriToTempFile(context: Context, uri: Uri, extension: String): File? {
        return try {
            val dest = File(ensureTempDir(context), "src_${System.currentTimeMillis()}.$extension")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            } ?: return null
            if (dest.exists() && dest.length() > 0L) dest else null
        } catch (e: Exception) {
            Log.w(TAG, "Gagal menyalin sumber URI ke temp: ${e.message}")
            null
        }
    }

    /**
     * Kompres gambar: resize maksimal 1600px pada sisi terpanjang + JPEG quality 75%.
     */
    suspend fun compressImage(context: Context, uri: Uri): CompressedFileResult? = withContext(Dispatchers.IO) {
        val sourceTemp = copyUriToTempFile(context, uri, "img") ?: return@withContext null
        val originalSize = sourceTemp.length()
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceTemp.absolutePath, bounds)
            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, MAX_IMAGE_DIMENSION_PX)

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = BitmapFactory.decodeFile(sourceTemp.absolutePath, decodeOpts)
                ?: return@withContext null
            val rotated = applyExifOrientationIfAny(sourceTemp, rawBitmap)
            val scaled = scaleDownBitmap(rotated, MAX_IMAGE_DIMENSION_PX)

            val outFile = File(ensureTempDir(context), "cmp_img_${System.currentTimeMillis()}.jpg")
            var quality = IMAGE_JPEG_QUALITY
            do {
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, fos)
                }
                quality -= 10
            } while (outFile.length() >= MAX_ARCHIVE_UPLOAD_BYTES && quality >= 40)

            if (scaled !== rotated) scaled.recycle()
            if (rotated !== rawBitmap) rotated.recycle()
            rawBitmap.recycle()

            CompressedFileResult(
                file = outFile,
                originalSize = originalSize,
                compressedSize = outFile.length(),
                mimeType = "image/jpeg",
                wasCompressed = true
            )
        } catch (e: Exception) {
            Log.w(TAG, "Kompresi gambar gagal: ${e.message}")
            CompressedFileResult(
                file = sourceTemp,
                originalSize = originalSize,
                compressedSize = originalSize,
                mimeType = "image/jpeg",
                wasCompressed = false
            )
        } finally {
            if (sourceTemp.exists() && sourceTemp.name.startsWith("src_")) {
                runCatching { sourceTemp.delete() }
            }
        }
    }

    /**
     * Kompres PDF:
     * - Jika ukuran <= 5 MB, file dibiarkan asli (teks vektor tetap tajam & searchable, tanpa rasterisasi).
     * - Jika ukuran > 5 MB, halaman dirender ulang via [PdfRenderer] dan dikemas ulang
     *   ke [PdfDocument] dengan gambar JPEG ~150 DPI terkompresi (tanpa menambah dependency PdfBox/iText).
     */
    suspend fun compressPdf(context: Context, uri: Uri): CompressedFileResult? = withContext(Dispatchers.IO) {
        val sourceTemp = copyUriToTempFile(context, uri, "pdf") ?: return@withContext null
        val originalSize = sourceTemp.length()
        if (originalSize <= PDF_DIRECT_THRESHOLD_BYTES) {
            return@withContext CompressedFileResult(
                file = sourceTemp,
                originalSize = originalSize,
                compressedSize = originalSize,
                mimeType = "application/pdf",
                wasCompressed = false
            )
        }

        val outFile = File(ensureTempDir(context), "cmp_pdf_${System.currentTimeMillis()}.pdf")
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        val pdfDoc = PdfDocument()
        try {
            pfd = ParcelFileDescriptor.open(sourceTemp, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            val pageCount = renderer.pageCount.coerceAtLeast(0)
            if (pageCount == 0) {
                return@withContext CompressedFileResult(
                    file = sourceTemp,
                    originalSize = originalSize,
                    compressedSize = originalSize,
                    mimeType = "application/pdf",
                    wasCompressed = false
                )
            }

            // Turunkan skala sedikit jika dokumen sangat panjang agar total <= 5 MB
            val maxDim = when {
                pageCount > 12 -> 1000
                pageCount > 6 -> 1200
                else -> PDF_PAGE_MAX_PX
            }
            val jpegQuality = if (pageCount > 8) 60 else PDF_PAGE_JPEG_QUALITY
            val bitmapPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

            for (idx in 0 until pageCount) {
                renderer.openPage(idx).use { page ->
                    val ratio = minOf(
                        maxDim.toFloat() / page.width.coerceAtLeast(1),
                        maxDim.toFloat() / page.height.coerceAtLeast(1),
                        2.0f
                    )
                    val renderW = (page.width * ratio).toInt().coerceAtLeast(400)
                    val renderH = (page.height * ratio).toInt().coerceAtLeast(400)
                    val rawBmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                    rawBmp.eraseColor(Color.WHITE)
                    page.render(rawBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                    // Re-encode JPEG agar ukuran stream internal PDF jauh lebih kecil
                    val baos = ByteArrayOutputStream()
                    rawBmp.compress(Bitmap.CompressFormat.JPEG, jpegQuality, baos)
                    val jpegBytes = baos.toByteArray()
                    val compressedPageBmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
                    rawBmp.recycle()

                    val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, idx + 1).create()
                    val outPage = pdfDoc.startPage(pageInfo)
                    if (compressedPageBmp != null) {
                        outPage.canvas.drawBitmap(
                            compressedPageBmp,
                            null,
                            Rect(0, 0, page.width, page.height),
                            bitmapPaint
                        )
                        compressedPageBmp.recycle()
                    }
                    pdfDoc.finishPage(outPage)
                }
            }

            FileOutputStream(outFile).use { fos ->
                pdfDoc.writeTo(fos)
            }

            val compressedSize = outFile.length()
            if (compressedSize in 1L until originalSize) {
                runCatching { sourceTemp.delete() }
                CompressedFileResult(
                    file = outFile,
                    originalSize = originalSize,
                    compressedSize = compressedSize,
                    mimeType = "application/pdf",
                    wasCompressed = true
                )
            } else {
                runCatching { outFile.delete() }
                CompressedFileResult(
                    file = sourceTemp,
                    originalSize = originalSize,
                    compressedSize = originalSize,
                    mimeType = "application/pdf",
                    wasCompressed = false
                )
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Kompresi ulang PDF gagal, memakai file asli: ${e.message}")
            runCatching { outFile.delete() }
            CompressedFileResult(
                file = sourceTemp,
                originalSize = originalSize,
                compressedSize = originalSize,
                mimeType = "application/pdf",
                wasCompressed = false
            )
        } finally {
            runCatching { pdfDoc.close() }
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    /**
     * Membuat thumbnail JPEG (default 200x200 px, quality 60%) dari gambar atau halaman 1 PDF.
     */
    suspend fun generateThumbnail(
        context: Context,
        uri: Uri,
        mimeType: String? = null,
        sizePx: Int = THUMBNAIL_SIZE_PX,
        quality: Int = THUMBNAIL_JPEG_QUALITY
    ): File? = withContext(Dispatchers.IO) {
        val isPdf = mimeType?.contains("pdf", ignoreCase = true) == true ||
            uri.toString().endsWith(".pdf", ignoreCase = true)
        val tempFile = copyUriToTempFile(context, uri, if (isPdf) "pdf" else "img") ?: return@withContext null
        try {
            val sourceBitmap: Bitmap? = if (isPdf) {
                renderPdfFirstPage(tempFile, sizePx * 2)
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, sizePx * 2)
                }
                BitmapFactory.decodeFile(tempFile.absolutePath, opts)?.let {
                    applyExifOrientationIfAny(tempFile, it)
                }
            }
            val validBitmap = sourceBitmap ?: return@withContext null
            val thumbBitmap = createSquareThumbnail(validBitmap, sizePx)
            val outFile = File(ensureTempDir(context), "thumb_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                thumbBitmap.compress(Bitmap.CompressFormat.JPEG, quality, fos)
            }
            if (thumbBitmap !== validBitmap) thumbBitmap.recycle()
            validBitmap.recycle()
            if (outFile.exists() && outFile.length() > 0L) outFile else null
        } catch (e: Throwable) {
            Log.w(TAG, "Gagal membuat thumbnail arsip: ${e.message}")
            null
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    /**
     * Menentukan kategori arsip otomatis dari perihal surat atau jenis bencana.
     */
    fun inferKategoriArsip(perihalSurat: String?, disasterType: String?): String {
        val combined = "${perihalSurat.orEmpty()} ${disasterType.orEmpty()}".lowercase(Locale.ROOT)
        return when {
            combined.contains("logistik") || combined.contains("sembako") || combined.contains("pangan") ||
                combined.contains("tenda") -> EofficeArchiveCategories.LOGISTIK
            combined.contains("normalisasi") || combined.contains("sungai") || combined.contains("tanggul") ||
                combined.contains("drainase") || combined.contains("jembatan") || combined.contains("alat berat") ->
                EofficeArchiveCategories.NORMALISASI
            combined.contains("bantuan") || combined.contains("proposal") || combined.contains("hibah") ||
                combined.contains("rehab") || combined.contains("santunan") -> EofficeArchiveCategories.BANTUAN
            combined.contains("darurat") || combined.contains("evakuasi") || combined.contains("banjir") ||
                combined.contains("longsor") || combined.contains("karhutla") || combined.contains("gempa") ->
                EofficeArchiveCategories.DARURAT
            else -> EofficeArchiveCategories.UMUM
        }
    }

    private fun renderPdfFirstPage(pdfFile: File, targetSize: Int): Bitmap? {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        return try {
            pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)
            if (renderer.pageCount <= 0) return null
            renderer.openPage(0).use { page ->
                val ratio = minOf(
                    targetSize.toFloat() / page.width.coerceAtLeast(1),
                    targetSize.toFloat() / page.height.coerceAtLeast(1)
                )
                val w = (page.width * ratio).toInt().coerceAtLeast(120)
                val h = (page.height * ratio).toInt().coerceAtLeast(120)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    private fun computeInSampleSize(rawW: Int, rawH: Int, maxDim: Int): Int {
        var sample = 1
        val maxRaw = maxOf(rawW, rawH)
        while ((maxRaw / sample) > maxDim * 2) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun scaleDownBitmap(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        val longest = maxOf(w, h)
        if (longest <= maxDim || longest <= 0) return source
        val scale = maxDim.toFloat() / longest.toFloat()
        val newW = (w * scale).toInt().coerceAtLeast(1)
        val newH = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    private fun createSquareThumbnail(source: Bitmap, sizePx: Int): Bitmap {
        val w = source.width.coerceAtLeast(1)
        val h = source.height.coerceAtLeast(1)
        val cropSize = minOf(w, h)
        val x = ((w - cropSize) / 2).coerceAtLeast(0)
        val y = ((h - cropSize) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(source, x, y, cropSize, cropSize)
        val scaled = Bitmap.createScaledBitmap(cropped, sizePx, sizePx, true)
        if (cropped !== source && cropped !== scaled) cropped.recycle()
        return scaled
    }

    private fun applyExifOrientationIfAny(file: File, bitmap: Bitmap): Bitmap {
        return try {
            val exif = android.media.ExifInterface(file.absolutePath)
            val orientation = exif.getAttributeInt(
                android.media.ExifInterface.TAG_ORIENTATION,
                android.media.ExifInterface.ORIENTATION_NORMAL
            )
            val degrees = when (orientation) {
                android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) return bitmap
            val matrix = Matrix().apply { postRotate(degrees) }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Throwable) {
            bitmap
        }
    }
}
