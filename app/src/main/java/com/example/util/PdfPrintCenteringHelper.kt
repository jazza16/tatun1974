package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Helper cetak sistem Android (`PrintManager`) yang memastikan seluruh dokumen PDF A4 (595 x 842 pt)
 * selalu tampil **simetris & tepat di tengah kertas (centered)** pada dialog Pratinjau Cetak Android,
 * termasuk ketika printer default atau pilihan pengguna menggunakan ukuran kertas non-A4 seperti
 * **US Letter (612 x 792 pt)**.
 *
 * - Apabila ukuran kertas target sama dengan ukuran halaman PDF asli (selisih <= 3 pt, mis. ISO A4),
 *   berkas `pdfBytes` vektor asli langsung ditulis apa adanya tanpa rasterisasi.
 * - Apabila ukuran kertas target berbeda (mis. Letter / Legal / F4), setiap halaman dirender pada
 *   resolusi tinggi (~300 DPI) lalu diskalakan proporsional dan dipusatkan persis di tengah kanvas
 *   kertas target sehingga margin kiri–kanan dan atas–bawah tetap seimbang sempurna.
 */
object PdfPrintCenteringHelper {

    fun createCenteredPrintAdapter(
        context: Context,
        jobName: String,
        pdfBytes: ByteArray,
        pageCount: Int = PrintDocumentInfo.PAGE_COUNT_UNKNOWN,
        errorMessage: String = "Gagal mencetak dokumen PDF"
    ): PrintDocumentAdapter {
        val appContext = context.applicationContext
        return object : PrintDocumentAdapter() {
            @Volatile
            private var activeAttributes: PrintAttributes? = null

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
                activeAttributes = newAttributes
                val info = PrintDocumentInfo.Builder("$jobName.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(pageCount)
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
                    val completed = writeCenteredPdfBytes(
                        context = appContext,
                        sourcePdfBytes = pdfBytes,
                        printAttributes = activeAttributes,
                        destination = destination,
                        cancellationSignal = cancellationSignal
                    )
                    if (!completed || cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                    } else {
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage ?: errorMessage)
                }
            }
        }
    }

    fun writeCenteredPdfBytes(
        context: Context,
        sourcePdfBytes: ByteArray,
        printAttributes: PrintAttributes?,
        destination: ParcelFileDescriptor,
        cancellationSignal: CancellationSignal? = null
    ): Boolean {
        val mediaSize = printAttributes?.mediaSize
        if (mediaSize == null) {
            FileOutputStream(destination.fileDescriptor).use { out ->
                out.write(sourcePdfBytes)
                out.flush()
            }
            return true
        }

        val targetWidthPt = ((mediaSize.widthMils * 72f) / 1000f).roundToInt().coerceAtLeast(100)
        val targetHeightPt = ((mediaSize.heightMils * 72f) / 1000f).roundToInt().coerceAtLeast(100)

        var tempFile: File? = null
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        var outPdfDoc: PdfDocument? = null

        try {
            tempFile = File.createTempFile("bpbd_print_center_", ".pdf", context.cacheDir)
            FileOutputStream(tempFile).use { out ->
                out.write(sourcePdfBytes)
                out.flush()
            }
            pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            renderer = PdfRenderer(pfd)

            val totalPages = renderer.pageCount
            if (totalPages <= 0) {
                FileOutputStream(destination.fileDescriptor).use { out ->
                    out.write(sourcePdfBytes)
                    out.flush()
                }
                return true
            }

            val firstPage = renderer.openPage(0)
            val firstSrcW = firstPage.width
            val firstSrcH = firstPage.height
            firstPage.close()

            // Jika media cetak sudah sesuai (mis. ISO A4 595 x 842 pt), pertahankan PDF vektor asli
            if (abs(targetWidthPt - firstSrcW) <= 3 && abs(targetHeightPt - firstSrcH) <= 3) {
                FileOutputStream(destination.fileDescriptor).use { out ->
                    out.write(sourcePdfBytes)
                    out.flush()
                }
                return true
            }

            outPdfDoc = PdfDocument()
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                isDither = true
            }

            for (idx in 0 until totalPages) {
                if (cancellationSignal?.isCanceled == true) {
                    return false
                }
                val srcPage = renderer.openPage(idx)
                var pageBmp: Bitmap? = null
                try {
                    val srcW = srcPage.width.coerceAtLeast(1)
                    val srcH = srcPage.height.coerceAtLeast(1)
                    val maxEdge = maxOf(srcW, srcH)
                    val renderScale = minOf(300f / 72f, 2480f / maxEdge.toFloat()).coerceAtLeast(1.5f)
                    val bmpW = (srcW * renderScale).roundToInt().coerceAtLeast(1)
                    val bmpH = (srcH * renderScale).roundToInt().coerceAtLeast(1)

                    pageBmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888).apply {
                        eraseColor(Color.WHITE)
                    }
                    srcPage.render(pageBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)

                    val pageInfo = PdfDocument.PageInfo.Builder(targetWidthPt, targetHeightPt, idx + 1).create()
                    val outPage = outPdfDoc.startPage(pageInfo)
                    outPage.canvas.drawColor(Color.WHITE)

                    val fitScale = minOf(
                        targetWidthPt.toFloat() / srcW.toFloat(),
                        targetHeightPt.toFloat() / srcH.toFloat()
                    )
                    val drawW = srcW * fitScale
                    val drawH = srcH * fitScale
                    val dx = (targetWidthPt - drawW) / 2f
                    val dy = (targetHeightPt - drawH) / 2f

                    outPage.canvas.drawBitmap(
                        pageBmp,
                        null,
                        RectF(dx, dy, dx + drawW, dy + drawH),
                        bitmapPaint
                    )
                    outPdfDoc.finishPage(outPage)
                } finally {
                    try {
                        pageBmp?.recycle()
                    } catch (_: Exception) {}
                    try {
                        srcPage.close()
                    } catch (_: Exception) {}
                }
            }

            if (cancellationSignal?.isCanceled == true) {
                return false
            }

            FileOutputStream(destination.fileDescriptor).use { out ->
                outPdfDoc.writeTo(out)
                out.flush()
            }
            return true
        } finally {
            try {
                outPdfDoc?.close()
            } catch (_: Exception) {}
            try {
                renderer?.close()
            } catch (_: Exception) {}
            try {
                pfd?.close()
            } catch (_: Exception) {}
            try {
                tempFile?.delete()
            } catch (_: Exception) {}
        }
    }
}
