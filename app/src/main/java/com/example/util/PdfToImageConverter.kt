package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.model.CitizenDisasterReport
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Utilitas konversi dokumen PDF resmi SIPAGAR KITA menjadi berkas gambar resolusi tinggi (.jpg)
 * menggunakan [PdfRenderer] bawaan Android tanpa menambahkan watermark baru
 * (karena dokumen PDF telah memuat Kop Surat, Nomor Naskah, serta Footer Atribusi Resmi).
 */
object PdfToImageConverter {

    private const val DEFAULT_RENDER_SCALE = 2.5f
    private const val DEFAULT_JPEG_QUALITY = 94

    private fun getExportedReportsDir(context: Context): File {
        return File(context.cacheDir, "exported_reports").apply {
            if (!exists()) mkdirs()
        }
    }

    /**
     * Mencari file PDF laporan resmi terbaru dari direktori cache ekspor maupun TTE
     * (`exported_reports`, `tte_signed_output`, `tte_open_cache`, `tte_preview_cache`, dan root `cacheDir`).
     */
    fun findLatestAvailableReportPdf(context: Context): File? {
        val candidateDirs = listOf(
            getExportedReportsDir(context),
            File(context.cacheDir, "tte_signed_output"),
            File(context.cacheDir, "tte_open_cache"),
            File(context.cacheDir, "tte_preview_cache"),
            context.cacheDir
        )
        return candidateDirs
            .filter { it.exists() && it.isDirectory }
            .flatMap { dir ->
                dir.listFiles { file ->
                    file.isFile &&
                        file.extension.equals("pdf", ignoreCase = true) &&
                        file.length() > 256L
                }?.toList().orEmpty()
            }
            .maxByOrNull { it.lastModified() }
    }

    /**
     * Mengambil file PDF Laporan terakhir yang tersedia pada perangkat (baik dari `exported_reports`
     * maupun dokumen TTE/Laporan Harian terakhir), atau membuat ulang PDF Rekapitulasi terbaru
     * apabila belum ada file PDF yang tersimpan.
     */
    fun resolveLatestOrGenerateReportPdf(
        context: Context,
        reports: List<CitizenDisasterReport>,
        officerName: String,
        officerNip: String
    ): File? {
        val latestExistingPdf = findLatestAvailableReportPdf(context)
        if (latestExistingPdf != null && latestExistingPdf.exists()) {
            return latestExistingPdf
        }

        if (reports.isEmpty()) return null

        val validatedOrDone = reports.filter {
            it.status.equals("Divalidasi", ignoreCase = true) ||
                it.status.equals("Selesai", ignoreCase = true)
        }
        val targetReports = if (validatedOrDone.isNotEmpty()) validatedOrDone else reports
        return ReportExporter.exportToPdf(
            context = context,
            reports = targetReports,
            officerName = officerName,
            officerNip = officerNip,
            shareAfterExport = false
        )
    }

    /**
     * Membaca jumlah halaman dari berkas PDF menggunakan [PdfRenderer].
     */
    fun getPdfPageCount(pdfFile: File): Int {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return 0
        return try {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun renderRendererPageToJpgFile(
        renderer: PdfRenderer,
        pageIndex: Int,
        outFile: File,
        safeScale: Float,
        safeQuality: Int
    ): File? {
        renderer.openPage(pageIndex).use { page ->
            val widthPx = (page.width * safeScale).roundToInt().coerceAtLeast(1080)
            val heightPx = (page.height * safeScale).roundToInt().coerceAtLeast(1527)
            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            try {
                // Latar kertas putih bersih tanpa tambahan watermark baru
                Canvas(bitmap).drawColor(Color.WHITE)
                page.render(
                    bitmap,
                    null,
                    null,
                    PdfRenderer.Page.RENDER_MODE_FOR_PRINT
                )
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, safeQuality, fos)
                    fos.flush()
                }
                return outFile
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    /**
     * Mengonversi satu halaman tertentu ([pageIndex], default 0 = Halaman 1) dari [pdfFile]
     * menjadi file `.jpg` resolusi tinggi (skala [scaleFactor]x, default 2.5x ~ 1488x2105 px untuk A4)
     * agar seluruh teks tabel, kop surat, QR TTE, dan footer resmi tetap tajam saat dikirim ke WhatsApp.
     */
    fun convertPdfPageToJpg(
        context: Context,
        pdfFile: File,
        pageIndex: Int = 0,
        scaleFactor: Float = DEFAULT_RENDER_SCALE,
        jpegQuality: Int = DEFAULT_JPEG_QUALITY
    ): File? {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return null
        val safeScale = scaleFactor.coerceIn(2.0f, 3.5f)
        val safeQuality = jpegQuality.coerceIn(85, 100)
        val outDir = getExportedReportsDir(context)
        val baseName = pdfFile.nameWithoutExtension
            .replace(Regex("[^A-Za-z0-9_.-]"), "_")
            .take(48)
            .ifBlank { "Laporan_SIPAGAR_KITA" }

        return try {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    if (renderer.pageCount <= 0) return null
                    val targetIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    val outFile = File(outDir, "${baseName}_Hal_${targetIdx + 1}.jpg")
                    renderRendererPageToJpgFile(
                        renderer = renderer,
                        pageIndex = targetIdx,
                        outFile = outFile,
                        safeScale = safeScale,
                        safeQuality = safeQuality
                    )
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Mengonversi seluruh halaman (0 hingga renderer.pageCount - 1) di dalam [pdfFile]
     * menjadi daftar berkas `.jpg` resolusi tinggi.
     */
    fun convertAllPdfPagesToJpg(
        context: Context,
        pdfFile: File,
        scaleFactor: Float = DEFAULT_RENDER_SCALE,
        jpegQuality: Int = DEFAULT_JPEG_QUALITY
    ): List<File> {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return emptyList()
        val safeScale = scaleFactor.coerceIn(2.0f, 3.5f)
        val safeQuality = jpegQuality.coerceIn(85, 100)
        val outDir = getExportedReportsDir(context)
        val baseName = pdfFile.nameWithoutExtension
            .replace(Regex("[^A-Za-z0-9_.-]"), "_")
            .take(48)
            .ifBlank { "Laporan_SIPAGAR_KITA" }

        val generatedFiles = mutableListOf<File>()
        try {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val total = renderer.pageCount
                    for (idx in 0 until total) {
                        val outFile = File(
                            outDir,
                            "${baseName}_Hal_${idx + 1}_dari_$total.jpg"
                        )
                        val rendered = renderRendererPageToJpgFile(
                            renderer = renderer,
                            pageIndex = idx,
                            outFile = outFile,
                            safeScale = safeScale,
                            safeQuality = safeQuality
                        )
                        if (rendered != null && rendered.exists()) {
                            generatedFiles.add(rendered)
                        }
                    }
                }
            }
        } catch (_: Exception) {
            // Kembalikan daftar halaman yang telah berhasil dikonversi
        }
        return generatedFiles
    }

    /**
     * Membagikan satu atau beberapa berkas `.jpg` hasil konversi melalui `Intent.ACTION_SEND`
     * (atau `Intent.ACTION_SEND_MULTIPLE` untuk laporan multi-halaman) dengan MIME type `image/jpeg`
     * agar Petugas Pusdalops dapat langsung mengirimkannya ke grup WhatsApp Pimpinan / Masyarakat.
     */
    fun shareJpgFiles(
        context: Context,
        jpgFiles: List<File>,
        shareTitle: String = "Bagikan Gambar Laporan Resmi (JPG)"
    ) {
        val validFiles = jpgFiles.filter { it.exists() && it.length() > 0L }
        if (validFiles.isEmpty()) {
            Toast.makeText(
                context,
                "Gagal mengonversi halaman PDF menjadi gambar JPG.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        try {
            val authority = "${context.packageName}.fileprovider"
            val uris = ArrayList<Uri>(
                validFiles.map { file ->
                    FileProvider.getUriForFile(context, authority, file)
                }
            )

            val shareIntent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Laporan Resmi Pusdalops-PB BPBD Kabupaten Mukomuko (Halaman 1)"
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "image/jpeg"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Laporan Lengkap Pusdalops-PB BPBD Kabupaten Mukomuko (${uris.size} Halaman)"
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }

            val chooser = Intent.createChooser(shareIntent, shareTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Tidak dapat membuka menu bagikan gambar: ${e.localizedMessage}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
