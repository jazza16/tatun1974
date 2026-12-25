package com.example.util

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.model.IadiWorkingPaperCatalog
import com.example.model.IadiWorkingPaperCatalog.PaperBlock
import com.example.ui.components.BalancedModalDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/**
 * Generator & Pratinjau PDF Dokumen ke-6 (Khusus Sesi Login Administrator):
 * "Working Paper IADI v1.0 — Indeks Aksi Dini Inklusif (WP/IADI/001/2026)"
 *
 * Menggunakan android.graphics.pdf.PdfDocument bawaan Android (A4 595x842 pt),
 * StaticLayout, FileProvider, dan MediaStore tanpa ketergantungan eksternal tambahan.
 * Dilengkapi dua fase layout (hitung total halaman terlebih dahulu) agar penomoran
 * "Halaman X dari Y" selalu akurat di setiap halaman.
 */
object IadiWorkingPaperPdfExporter {

    const val DOCUMENT_NUMBER = IadiWorkingPaperCatalog.DOCUMENT_CODE
    const val FILE_NAME = "Working_Paper_IADI_v1.0_WP_IADI_001_2026.pdf"

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_LEFT = 40f
    private const val MARGIN_RIGHT = 40f
    private const val MARGIN_TOP = 50f
    private const val MARGIN_BOTTOM = 46f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_LEFT - MARGIN_RIGHT
    private const val BODY_MAX_Y = PAGE_HEIGHT - MARGIN_BOTTOM

    // Palet akademik formal (terpisah dari Naskah Dinas BPBD)
    private val COLOR_NAVY = Color.parseColor("#0F172A")
    private val COLOR_NAVY_SOFT = Color.parseColor("#1E293B")
    private val COLOR_TEAL = Color.parseColor("#0D9488")
    private val COLOR_TEAL_DARK = Color.parseColor("#0F766E")
    private val COLOR_TEAL_BG = Color.parseColor("#F0FDFA")
    private val COLOR_TEAL_BORDER = Color.parseColor("#99F6E4")
    private val COLOR_TEXT_MAIN = Color.parseColor("#1E293B")
    private val COLOR_TEXT_MUTED = Color.parseColor("#475569")
    private val COLOR_BORDER = Color.parseColor("#CBD5E1")
    private val COLOR_ZEBRA = Color.parseColor("#F8FAFC")
    private val COLOR_CALLOUT_BG = Color.parseColor("#EFF6FF")
    private val COLOR_CALLOUT_BAR = Color.parseColor("#1D4ED8")
    private val COLOR_AMBER_BG = Color.parseColor("#FFFBEB")
    private val COLOR_AMBER_BORDER = Color.parseColor("#F59E0B")
    private val COLOR_AMBER_TEXT = Color.parseColor("#92400E")

    private class PdfCursor(
        private val pdfDoc: PdfDocument?,
        private val totalPages: Int
    ) {
        var pageNumber: Int = 0
            private set
        var page: PdfDocument.Page? = null
            private set
        var canvas: Canvas? = null
            private set
        var y: Float = MARGIN_TOP

        private val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 7.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 7.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            strokeWidth = 0.6f
        }

        fun startNewPage(isCover: Boolean = false) {
            finishCurrentPage()
            pageNumber += 1
            if (pdfDoc != null) {
                val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = pdfDoc.startPage(info)
                canvas = page?.canvas
                canvas?.drawColor(Color.WHITE)
                if (!isCover) {
                    drawRunningHeader()
                }
                drawRunningFooter()
            }
            y = if (isCover) 28f else MARGIN_TOP
        }

        fun ensureSpace(neededHeight: Float) {
            if (pageNumber == 0 || y + neededHeight > BODY_MAX_Y) {
                startNewPage(isCover = false)
            }
        }

        fun finishCurrentPage() {
            val activeDoc = pdfDoc
            val activePage = page
            if (activeDoc != null && activePage != null) {
                activeDoc.finishPage(activePage)
            }
            page = null
            canvas = null
        }

        private fun drawRunningHeader() {
            val c = canvas ?: return
            val leftText = "WORKING PAPER IADI v1.0  •  ${IadiWorkingPaperCatalog.DOCUMENT_CODE}"
            val rightText = "Indeks Aksi Dini Inklusif"
            c.drawText(leftText, MARGIN_LEFT, 29f, headerPaint)
            val rightW = headerPaint.measureText(rightText)
            c.drawText(rightText, PAGE_WIDTH - MARGIN_RIGHT - rightW, 29f, headerPaint)
            c.drawLine(MARGIN_LEFT, 35f, PAGE_WIDTH - MARGIN_RIGHT, 35f, rulePaint)
        }

        private fun drawRunningFooter() {
            val c = canvas ?: return
            val fy = PAGE_HEIGHT - 22f
            val logoW = ReportExporter.drawFooterBpbdLogoOnly(
                canvas = c,
                pageHeight = PAGE_HEIGHT,
                margin = MARGIN_LEFT
            )
            val textStartX = if (logoW > 0f) MARGIN_LEFT + logoW + 8f else MARGIN_LEFT
            rulePaint.strokeWidth = 0.5f
            c.drawLine(textStartX, fy - 12f, PAGE_WIDTH - MARGIN_RIGHT, fy - 12f, rulePaint)
            val leftText = "Draft untuk Konsultasi Terbatas  •  Pusdalops-PB BPBD Kab. Mukomuko"
            c.drawText(leftText, textStartX, fy, footerPaint)
            val pageText = if (totalPages > 0) "Halaman $pageNumber dari $totalPages" else "Halaman $pageNumber"
            val pw = footerPaint.measureText(pageText)
            c.drawText(pageText, PAGE_WIDTH - MARGIN_RIGHT - pw, fy, footerPaint)
        }
    }

    private fun makeLayout(
        text: CharSequence,
        paint: TextPaint,
        width: Float,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        lineMult: Float = 1.24f,
        lineExtra: Float = 0.5f
    ): StaticLayout {
        val w = width.toInt().coerceAtLeast(16)
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, w)
            .setAlignment(align)
            .setLineSpacing(lineExtra, lineMult)
            .setIncludePad(false)
            .build()
    }

    private fun drawLayout(canvas: Canvas?, layout: StaticLayout, x: Float, y: Float) {
        val c = canvas ?: return
        c.save()
        c.translate(x, y)
        layout.draw(c)
        c.restore()
    }

    private fun renderDocument(pdfDoc: PdfDocument?, totalPages: Int): Int {
        val cursor = PdfCursor(pdfDoc, totalPages)

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MAIN
            textSize = 9.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 9.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subHeadingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEAL_DARK
            textSize = 10.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val sectionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 11.4f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val smallMutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val quoteLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CALLOUT_BAR
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val quoteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        val formulaTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 12.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tableTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val thPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tdPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MAIN
            textSize = 7.7f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val tdBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NAVY
            textSize = 7.7f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }

        // ---------- HALAMAN 1: COVER HEADER + METADATA + ABSTRAK ----------
        cursor.startNewPage(isCover = true)
        drawCoverHeader(cursor, fillPaint, strokePaint)
        drawMetadataTable(cursor, bodyBoldPaint, bodyPaint, fillPaint, strokePaint)
        drawAbstractCard(cursor, sectionTitlePaint, bodyPaint, smallMutedPaint, fillPaint, strokePaint)

        // ---------- BAGIAN 1–10 ----------
        IadiWorkingPaperCatalog.sections.forEach { section ->
            drawSectionHeader(cursor, "${section.code}. ${section.title}", sectionTitlePaint, fillPaint)
            section.blocks.forEach { block ->
                when (block) {
                    is PaperBlock.SubHeading -> {
                        val layout = makeLayout(block.text, subHeadingPaint, CONTENT_WIDTH, lineMult = 1.15f)
                        cursor.ensureSpace(layout.height + 24f)
                        cursor.y += 6f
                        drawLayout(cursor.canvas, layout, MARGIN_LEFT, cursor.y)
                        cursor.y += layout.height + 4f
                    }

                    is PaperBlock.Paragraph -> {
                        val layout = makeLayout(block.text, bodyPaint, CONTENT_WIDTH)
                        cursor.ensureSpace(layout.height + 6f)
                        drawLayout(cursor.canvas, layout, MARGIN_LEFT, cursor.y)
                        cursor.y += layout.height + 6f
                    }

                    is PaperBlock.BulletList -> {
                        block.items.forEach { item ->
                            val indent = 13f
                            val layout = makeLayout(item, bodyPaint, CONTENT_WIDTH - indent)
                            cursor.ensureSpace(layout.height + 4f)
                            cursor.canvas?.let { c ->
                                fillPaint.color = COLOR_TEAL
                                c.drawCircle(MARGIN_LEFT + 4f, cursor.y + 5.2f, 2.0f, fillPaint)
                            }
                            drawLayout(cursor.canvas, layout, MARGIN_LEFT + indent, cursor.y)
                            cursor.y += layout.height + 3.5f
                        }
                        cursor.y += 3f
                    }

                    is PaperBlock.KeyQuote -> {
                        drawQuoteBox(
                            cursor = cursor,
                            label = block.label.uppercase(),
                            quote = block.quote,
                            labelPaint = quoteLabelPaint,
                            quotePaint = quoteTextPaint,
                            fillPaint = fillPaint,
                            strokePaint = strokePaint
                        )
                    }

                    is PaperBlock.FormulaBox -> {
                        drawFormulaBox(
                            cursor = cursor,
                            title = block.title,
                            formula = block.formula,
                            explanation = block.explanation,
                            titlePaint = subHeadingPaint,
                            formulaPaint = formulaTextPaint,
                            expPaint = smallMutedPaint,
                            fillPaint = fillPaint,
                            strokePaint = strokePaint
                        )
                    }

                    is PaperBlock.TableBlock -> {
                        drawStyledTable(
                            cursor = cursor,
                            title = block.title,
                            headers = block.headers,
                            colWeights = block.colWeights,
                            rows = block.rows,
                            minRowHeight = 0f,
                            titlePaint = tableTitlePaint,
                            thPaint = thPaint,
                            tdPaint = tdPaint,
                            tdBoldPaint = tdBoldPaint,
                            fillPaint = fillPaint,
                            strokePaint = strokePaint
                        )
                    }
                }
            }
        }

        // ---------- DAFTAR PUSTAKA ----------
        drawSectionHeader(cursor, "DAFTAR PUSTAKA", sectionTitlePaint, fillPaint)
        val refPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MAIN
            textSize = 8.1f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        IadiWorkingPaperCatalog.bibliography.forEachIndexed { idx, ref ->
            val prefix = "${idx + 1}."
            val layout = makeLayout(ref, refPaint, CONTENT_WIDTH - 20f, lineMult = 1.2f)
            cursor.ensureSpace(layout.height + 4f)
            cursor.canvas?.drawText(prefix, MARGIN_LEFT, cursor.y + 8.5f, tdBoldPaint)
            drawLayout(cursor.canvas, layout, MARGIN_LEFT + 20f, cursor.y)
            cursor.y += layout.height + 3.5f
        }

        // ---------- LAMPIRAN A: FORMULIR PENILAIAN RINGKAS ----------
        cursor.startNewPage(isCover = false)
        drawSectionHeader(cursor, "LAMPIRAN A — FORMULIR PENILAIAN IADI (RINGKAS)", sectionTitlePaint, fillPaint)
        val introA = makeLayout(
            "Formulir ini digunakan pada evaluasi tingkat kabupaten/kota maupun pusdalops. " +
                "Isi kolom Capaian dengan skor ter-normalisasi 0–100, lampirkan bukti log/dokumen, " +
                "dan hitung rata-rata terbobot pada kotak rumus di bawah tabel.",
            smallMutedPaint,
            CONTENT_WIDTH
        )
        drawLayout(cursor.canvas, introA, MARGIN_LEFT, cursor.y)
        cursor.y += introA.height + 7f

        drawStyledTable(
            cursor = cursor,
            title = null,
            headers = listOf("Kode", "Sub-Indikator", "Capaian (0–100)", "Bukti", "Catatan"),
            colWeights = listOf(0.08f, 0.42f, 0.14f, 0.18f, 0.18f),
            rows = IadiWorkingPaperCatalog.appendixAFormRows,
            minRowHeight = 20f,
            titlePaint = tableTitlePaint,
            thPaint = thPaint,
            tdPaint = tdPaint,
            tdBoldPaint = tdBoldPaint,
            fillPaint = fillPaint,
            strokePaint = strokePaint
        )

        val scoringHeight = IadiWorkingPaperCatalog.appendixAScoringNotes.size * 13f + 26f
        cursor.ensureSpace(scoringHeight + 6f)
        cursor.canvas?.let { c ->
            val rect = RectF(MARGIN_LEFT, cursor.y, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + scoringHeight)
            fillPaint.color = COLOR_TEAL_BG
            c.drawRoundRect(rect, 5f, 5f, fillPaint)
            strokePaint.color = COLOR_TEAL_BORDER
            c.drawRoundRect(rect, 5f, 5f, strokePaint)
            var ty = cursor.y + 13f
            c.drawText("Perhitungan Skor Total IADI:", MARGIN_LEFT + 10f, ty, tdBoldPaint)
            ty += 12f
            IadiWorkingPaperCatalog.appendixAScoringNotes.forEach { note ->
                c.drawText("•  $note", MARGIN_LEFT + 12f, ty, tdPaint)
                ty += 12.5f
            }
        }
        cursor.y += scoringHeight + 10f

        // ---------- LAMPIRAN B: GLOSARIUM ----------
        drawSectionHeader(cursor, "LAMPIRAN B — GLOSARIUM", sectionTitlePaint, fillPaint)
        drawStyledTable(
            cursor = cursor,
            title = null,
            headers = listOf("Istilah / Singkatan", "Definisi"),
            colWeights = listOf(0.30f, 0.70f),
            rows = IadiWorkingPaperCatalog.glossaryItems.map { listOf(it.first, it.second) },
            minRowHeight = 0f,
            titlePaint = tableTitlePaint,
            thPaint = thPaint,
            tdPaint = tdPaint,
            tdBoldPaint = tdBoldPaint,
            fillPaint = fillPaint,
            strokePaint = strokePaint
        )

        // ---------- LAMPIRAN C: CARA MENGUTIP ----------
        drawSectionHeader(cursor, "LAMPIRAN C — CARA MENGUTIP DOKUMEN INI", sectionTitlePaint, fillPaint)
        drawQuoteBox(
            cursor = cursor,
            label = "SITASI RESMI (GAYA APA)",
            quote = IadiWorkingPaperCatalog.CITATION_TEXT,
            labelPaint = quoteLabelPaint,
            quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_NAVY
                textSize = 8.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            },
            fillPaint = fillPaint,
            strokePaint = strokePaint
        )

        val disclaimerLayout = makeLayout(
            "Catatan: Dokumen ini adalah Working Paper akademik/konsultasi (bukan naskah kebijakan resmi) " +
                "yang hanya dapat diakses melalui sesi login Administrator di sistem aplikasi SIPAGAR KITA. " +
                "Seluruh data operasional yang dirujuk mematuhi UU No. 27/2022 tentang Pelindungan Data Pribadi.",
            smallMutedPaint,
            CONTENT_WIDTH
        )
        cursor.ensureSpace(disclaimerLayout.height + 10f)
        cursor.y += 6f
        drawLayout(cursor.canvas, disclaimerLayout, MARGIN_LEFT, cursor.y)
        cursor.y += disclaimerLayout.height + 4f

        val finalPages = cursor.pageNumber
        cursor.finishCurrentPage()
        return finalPages
    }

    private fun drawCoverHeader(
        cursor: PdfCursor,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        val badgePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CCFBF1")
            textSize = 10.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val subLayout = makeLayout(IadiWorkingPaperCatalog.FULL_TITLE, subtitlePaint, CONTENT_WIDTH - 32f, lineMult = 1.28f)
        val bannerHeight = 76f + subLayout.height + 22f

        cursor.canvas?.let { c ->
            val rect = RectF(MARGIN_LEFT, cursor.y, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + bannerHeight)
            fillPaint.color = COLOR_NAVY
            c.drawRoundRect(rect, 8f, 8f, fillPaint)

            // Garis aksen teal di sisi atas
            val accentRect = RectF(MARGIN_LEFT, cursor.y, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + 6f)
            fillPaint.color = COLOR_TEAL
            c.drawRoundRect(accentRect, 4f, 4f, fillPaint)

            // Pil nomor dokumen & status
            val codeText = "DOKUMEN  ${IadiWorkingPaperCatalog.DOCUMENT_CODE}"
            val codeW = badgePaint.measureText(codeText) + 16f
            val pillRect = RectF(MARGIN_LEFT + 16f, cursor.y + 18f, MARGIN_LEFT + 16f + codeW, cursor.y + 34f)
            fillPaint.color = COLOR_TEAL_DARK
            c.drawRoundRect(pillRect, 4f, 4f, fillPaint)
            c.drawText(codeText, pillRect.left + 8f, pillRect.bottom - 5.2f, badgePaint)

            val draftText = "DRAFT v1.0 • KONSULTASI TERBATAS"
            val draftW = badgePaint.measureText(draftText) + 14f
            val draftRect = RectF(pillRect.right + 8f, cursor.y + 18f, pillRect.right + 8f + draftW, cursor.y + 34f)
            fillPaint.color = COLOR_NAVY_SOFT
            c.drawRoundRect(draftRect, 4f, 4f, fillPaint)
            strokePaint.color = COLOR_TEAL
            c.drawRoundRect(draftRect, 4f, 4f, strokePaint)
            c.drawText(draftText, draftRect.left + 7f, draftRect.bottom - 5.2f, badgePaint)

            // Judul Utama
            c.drawText(IadiWorkingPaperCatalog.SHORT_TITLE, MARGIN_LEFT + 16f, cursor.y + 60f, titlePaint)

            // Subjudul lengkap
            drawLayout(c, subLayout, MARGIN_LEFT + 16f, cursor.y + 72f)
        }
        cursor.y += bannerHeight + 12f
    }

    private fun drawMetadataTable(
        cursor: PdfCursor,
        labelPaint: TextPaint,
        valuePaint: TextPaint,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        val labelW = 112f
        val valueW = CONTENT_WIDTH - labelW
        val rows = IadiWorkingPaperCatalog.metadataRows
        val measured = rows.map { (k, v) ->
            val lL = makeLayout(k, labelPaint, labelW - 14f, lineMult = 1.15f)
            val vL = makeLayout(v, valuePaint, valueW - 14f, lineMult = 1.15f)
            Triple(lL, vL, maxOf(lL.height, vL.height) + 8f)
        }
        val totalH = measured.sumOf { it.third.toDouble() }.toFloat()
        cursor.ensureSpace(totalH + 8f)
        cursor.canvas?.let { c ->
            val outer = RectF(MARGIN_LEFT, cursor.y, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + totalH)
            fillPaint.color = COLOR_ZEBRA
            c.drawRect(outer, fillPaint)
            strokePaint.color = COLOR_BORDER
            c.drawRect(outer, strokePaint)

            var ry = cursor.y
            measured.forEachIndexed { idx, (lL, vL, rh) ->
                if (idx % 2 == 1) {
                    fillPaint.color = Color.WHITE
                    c.drawRect(MARGIN_LEFT, ry, PAGE_WIDTH - MARGIN_RIGHT, ry + rh, fillPaint)
                }
                strokePaint.color = COLOR_BORDER
                c.drawLine(MARGIN_LEFT, ry + rh, PAGE_WIDTH - MARGIN_RIGHT, ry + rh, strokePaint)
                c.drawLine(MARGIN_LEFT + labelW, ry, MARGIN_LEFT + labelW, ry + rh, strokePaint)
                drawLayout(c, lL, MARGIN_LEFT + 7f, ry + 4f)
                drawLayout(c, vL, MARGIN_LEFT + labelW + 7f, ry + 4f)
                ry += rh
            }
        }
        cursor.y += totalH + 12f
    }

    private fun drawAbstractCard(
        cursor: PdfCursor,
        titlePaint: TextPaint,
        bodyPaint: TextPaint,
        keywordPaint: TextPaint,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        val innerW = CONTENT_WIDTH - 24f
        val paraLayouts = IadiWorkingPaperCatalog.abstractParagraphs.map {
            makeLayout(it, bodyPaint, innerW, lineMult = 1.24f)
        }
        val kwLayout = makeLayout("Kata kunci: ${IadiWorkingPaperCatalog.KEYWORDS}", keywordPaint, innerW, lineMult = 1.2f)
        val totalH = 26f + paraLayouts.sumOf { it.height + 6 } + kwLayout.height + 14f

        cursor.ensureSpace(totalH + 6f)
        cursor.canvas?.let { c ->
            val rect = RectF(MARGIN_LEFT, cursor.y, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + totalH)
            fillPaint.color = COLOR_TEAL_BG
            c.drawRoundRect(rect, 6f, 6f, fillPaint)
            strokePaint.color = COLOR_TEAL_BORDER
            c.drawRoundRect(rect, 6f, 6f, strokePaint)

            // Bar kiri
            fillPaint.color = COLOR_TEAL
            c.drawRect(MARGIN_LEFT, cursor.y + 1f, MARGIN_LEFT + 3.5f, cursor.y + totalH - 1f, fillPaint)

            c.drawText("ABSTRAK", MARGIN_LEFT + 12f, cursor.y + 18f, titlePaint)
            var ty = cursor.y + 26f
            paraLayouts.forEach { layout ->
                drawLayout(c, layout, MARGIN_LEFT + 12f, ty)
                ty += layout.height + 6f
            }
            strokePaint.color = COLOR_TEAL_BORDER
            c.drawLine(MARGIN_LEFT + 12f, ty, PAGE_WIDTH - MARGIN_RIGHT - 12f, ty, strokePaint)
            ty += 5f
            drawLayout(c, kwLayout, MARGIN_LEFT + 12f, ty)
        }
        cursor.y += totalH + 10f
    }

    private fun drawSectionHeader(
        cursor: PdfCursor,
        title: String,
        titlePaint: TextPaint,
        fillPaint: Paint
    ) {
        val layout = makeLayout(title, titlePaint, CONTENT_WIDTH - 12f, lineMult = 1.15f)
        cursor.ensureSpace(layout.height + 46f)
        cursor.y += 10f
        cursor.canvas?.let { c ->
            fillPaint.color = COLOR_TEAL
            c.drawRect(MARGIN_LEFT, cursor.y, MARGIN_LEFT + 4f, cursor.y + layout.height + 3f, fillPaint)
            drawLayout(c, layout, MARGIN_LEFT + 10f, cursor.y + 1f)
            fillPaint.color = COLOR_BORDER
            c.drawRect(MARGIN_LEFT, cursor.y + layout.height + 6f, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + layout.height + 7f, fillPaint)
        }
        cursor.y += layout.height + 12f
    }

    private fun drawQuoteBox(
        cursor: PdfCursor,
        label: String,
        quote: String,
        labelPaint: TextPaint,
        quotePaint: TextPaint,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        val innerW = CONTENT_WIDTH - 24f
        val qLayout = makeLayout(quote, quotePaint, innerW, lineMult = 1.28f)
        val totalH = 18f + qLayout.height + 12f
        cursor.ensureSpace(totalH + 6f)
        cursor.canvas?.let { c ->
            val rect = RectF(MARGIN_LEFT, cursor.y, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + totalH)
            fillPaint.color = COLOR_CALLOUT_BG
            c.drawRoundRect(rect, 5f, 5f, fillPaint)
            strokePaint.color = Color.parseColor("#BFDBFE")
            c.drawRoundRect(rect, 5f, 5f, strokePaint)

            fillPaint.color = COLOR_CALLOUT_BAR
            c.drawRect(MARGIN_LEFT, cursor.y + 1f, MARGIN_LEFT + 4f, cursor.y + totalH - 1f, fillPaint)

            c.drawText(label, MARGIN_LEFT + 13f, cursor.y + 13f, labelPaint)
            drawLayout(c, qLayout, MARGIN_LEFT + 13f, cursor.y + 18f)
        }
        cursor.y += totalH + 8f
    }

    private fun drawFormulaBox(
        cursor: PdfCursor,
        title: String,
        formula: String,
        explanation: String,
        titlePaint: TextPaint,
        formulaPaint: TextPaint,
        expPaint: TextPaint,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        val innerW = CONTENT_WIDTH - 24f
        val fLayout = makeLayout(formula, formulaPaint, innerW, align = Layout.Alignment.ALIGN_CENTER, lineMult = 1.2f)
        val eLayout = makeLayout(explanation, expPaint, innerW, align = Layout.Alignment.ALIGN_CENTER, lineMult = 1.22f)
        val totalH = 22f + fLayout.height + 8f + eLayout.height + 12f
        cursor.ensureSpace(totalH + 6f)
        cursor.canvas?.let { c ->
            val rect = RectF(MARGIN_LEFT, cursor.y, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + totalH)
            fillPaint.color = COLOR_AMBER_BG
            c.drawRoundRect(rect, 6f, 6f, fillPaint)
            strokePaint.color = COLOR_AMBER_BORDER
            strokePaint.strokeWidth = 1.0f
            c.drawRoundRect(rect, 6f, 6f, strokePaint)
            strokePaint.strokeWidth = 0.6f

            val titleCentered = Paint(titlePaint).apply { color = COLOR_AMBER_TEXT; textSize = 8.4f }
            val tw = titleCentered.measureText(title)
            c.drawText(title, MARGIN_LEFT + (CONTENT_WIDTH - tw) / 2f, cursor.y + 15f, titleCentered)
            drawLayout(c, fLayout, MARGIN_LEFT + 12f, cursor.y + 22f)
            drawLayout(c, eLayout, MARGIN_LEFT + 12f, cursor.y + 28f + fLayout.height)
        }
        cursor.y += totalH + 9f
    }

    private fun drawStyledTable(
        cursor: PdfCursor,
        title: String?,
        headers: List<String>,
        colWeights: List<Float>,
        rows: List<List<String>>,
        minRowHeight: Float,
        titlePaint: TextPaint,
        thPaint: TextPaint,
        tdPaint: TextPaint,
        tdBoldPaint: TextPaint,
        fillPaint: Paint,
        strokePaint: Paint
    ) {
        val weightSum = colWeights.sum().takeIf { it > 0f } ?: headers.size.toFloat()
        val colWidths = colWeights.map { (it / weightSum) * CONTENT_WIDTH }

        val headerLayouts = headers.mapIndexed { idx, h ->
            makeLayout(h, thPaint, colWidths[idx] - 8f, lineMult = 1.12f)
        }
        val headerHeight = maxOf(18f, headerLayouts.maxOf { it.height } + 8f)

        val firstRowHeight = rows.firstOrNull()?.let { row ->
            val h = row.mapIndexed { idx, cell ->
                val p = if (idx == 0) tdBoldPaint else tdPaint
                makeLayout(cell, p, colWidths.getOrElse(idx) { 40f } - 8f, lineMult = 1.14f).height + 7f
            }.maxOrNull() ?: 16f
            maxOf(minRowHeight, h)
        } ?: 16f

        val titleHeight = if (!title.isNullOrBlank()) {
            makeLayout(title, titlePaint, CONTENT_WIDTH, lineMult = 1.15f).height + 5f
        } else 0f

        // Pastikan judul tabel + header + minimal 1 baris muat di halaman yang sama
        cursor.ensureSpace(titleHeight + headerHeight + firstRowHeight + 6f)

        if (!title.isNullOrBlank()) {
            cursor.y += 3f
            val tLayout = makeLayout(title, titlePaint, CONTENT_WIDTH, lineMult = 1.15f)
            drawLayout(cursor.canvas, tLayout, MARGIN_LEFT, cursor.y)
            cursor.y += tLayout.height + 4f
        }

        fun drawHeaderRow() {
            cursor.canvas?.let { c ->
                fillPaint.color = COLOR_NAVY_SOFT
                c.drawRect(MARGIN_LEFT, cursor.y, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + headerHeight, fillPaint)
                strokePaint.color = COLOR_NAVY
                c.drawRect(MARGIN_LEFT, cursor.y, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + headerHeight, strokePaint)
                var cx = MARGIN_LEFT
                headerLayouts.forEachIndexed { idx, layout ->
                    val cw = colWidths[idx]
                    val topOffset = (headerHeight - layout.height) / 2f
                    drawLayout(c, layout, cx + 4f, cursor.y + topOffset)
                    if (idx < headerLayouts.lastIndex) {
                        strokePaint.color = Color.parseColor("#334155")
                        c.drawLine(cx + cw, cursor.y, cx + cw, cursor.y + headerHeight, strokePaint)
                    }
                    cx += cw
                }
            }
            cursor.y += headerHeight
        }

        drawHeaderRow()

        rows.forEachIndexed { rowIdx, row ->
            val cellLayouts = row.mapIndexed { idx, cell ->
                val p = if (idx == 0) tdBoldPaint else tdPaint
                makeLayout(cell, p, colWidths.getOrElse(idx) { 40f } - 8f, lineMult = 1.15f)
            }
            val rowH = maxOf(minRowHeight, (cellLayouts.maxOfOrNull { it.height } ?: 10) + 7f)

            if (cursor.y + rowH > BODY_MAX_Y) {
                cursor.startNewPage(isCover = false)
                drawHeaderRow()
            }

            cursor.canvas?.let { c ->
                fillPaint.color = if (rowIdx % 2 == 1) COLOR_ZEBRA else Color.WHITE
                c.drawRect(MARGIN_LEFT, cursor.y, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + rowH, fillPaint)
                strokePaint.color = COLOR_BORDER
                c.drawRect(MARGIN_LEFT, cursor.y, PAGE_WIDTH - MARGIN_RIGHT, cursor.y + rowH, strokePaint)
                var cx = MARGIN_LEFT
                cellLayouts.forEachIndexed { idx, layout ->
                    val cw = colWidths.getOrElse(idx) { 40f }
                    drawLayout(c, layout, cx + 4f, cursor.y + 3.5f)
                    if (idx < cellLayouts.lastIndex) {
                        c.drawLine(cx + cw, cursor.y, cx + cw, cursor.y + rowH, strokePaint)
                    }
                    cx += cw
                }
            }
            cursor.y += rowH
        }
        cursor.y += 9f
    }

    fun generatePdfBytes(): ByteArray {
        val totalPages = renderDocument(pdfDoc = null, totalPages = 0)
        val pdfDoc = PdfDocument()
        return try {
            renderDocument(pdfDoc = pdfDoc, totalPages = totalPages)
            ByteArrayOutputStream().use { out ->
                pdfDoc.writeTo(out)
                out.toByteArray()
            }
        } finally {
            try {
                pdfDoc.close()
            } catch (_: Exception) {
            }
        }
    }

    data class SavedPdfResult(
        val file: File,
        val savedToDownloads: Boolean
    )

    fun generateAndSavePdf(context: Context): SavedPdfResult {
        val exportDir = File(context.cacheDir, "exported_reports").apply { mkdirs() }
        val pdfFile = File(exportDir, FILE_NAME)
        val bytes = generatePdfBytes()
        FileOutputStream(pdfFile).use { it.write(bytes) }
        val savedToDownloads = savePdfToPublicDownloads(context, pdfFile, FILE_NAME)
        return SavedPdfResult(file = pdfFile, savedToDownloads = savedToDownloads)
    }

    fun openOrShareSavedPdf(
        context: Context,
        result: SavedPdfResult,
        preferDirectView: Boolean = true
    ): File? {
        return try {
            val pdfFile = result.file
            val savedToDownloads = result.savedToDownloads
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)

            if (preferDirectView) {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    clipData = ClipData.newRawUri("Working Paper IADI v1.0", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(viewIntent)
                    val msg = if (savedToDownloads) {
                        "PDF Working Paper IADI v1.0 disimpan di Downloads/$FILE_NAME & dibuka."
                    } else {
                        "PDF Working Paper IADI v1.0 siap & dibuka."
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    return pdfFile
                } catch (_: Exception) {
                    // Fallback ke Share Chooser jika perangkat belum memiliki PDF viewer default
                }
            }

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_SUBJECT,
                    "Working Paper IADI v1.0 (${IadiWorkingPaperCatalog.DOCUMENT_CODE})"
                )
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Terlampir Working Paper IADI v1.0 — Indeks Aksi Dini Inklusif " +
                        "(${IadiWorkingPaperCatalog.DOCUMENT_CODE}), disusun oleh " +
                        "${IadiWorkingPaperCatalog.AUTHOR_LABEL}."
                )
                clipData = ClipData.newRawUri("Working Paper IADI v1.0", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, "Buka / Bagikan PDF Working Paper IADI").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            val toastMsg = if (savedToDownloads) {
                "PDF Working Paper IADI v1.0 tersimpan di Downloads/$FILE_NAME."
            } else {
                "PDF Working Paper IADI v1.0 siap dibagikan."
            }
            Toast.makeText(context, toastMsg, Toast.LENGTH_LONG).show()
            pdfFile
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Gagal membuka/membagikan PDF Working Paper IADI: ${e.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()
            null
        }
    }

    fun exportToPdf(
        context: Context,
        preferDirectView: Boolean = true
    ): File? {
        return try {
            val saved = generateAndSavePdf(context)
            openOrShareSavedPdf(context, saved, preferDirectView)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Gagal membuat PDF Working Paper IADI: ${e.localizedMessage}",
                Toast.LENGTH_LONG
            ).show()
            null
        }
    }

    private fun savePdfToPublicDownloads(context: Context, sourceFile: File, fileName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (itemUri != null) {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        sourceFile.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                    true
                } else {
                    false
                }
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    @Composable
    fun IadiWorkingPaperPreviewDialog(
        onDismiss: () -> Unit
    ) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var isExporting by remember { mutableStateOf(false) }

        BalancedModalDialog(
            onDismissRequest = onDismiss,
            horizontalMargin = 10.dp,
            extraVerticalMargin = 8.dp,
            maxWidth = 660.dp
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ComposeColor(0xFF0F172A),
                border = BorderStroke(1.5.dp, ComposeColor(0xFF14B8A6)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 780.dp)
                    .testTag("iadi_working_paper_preview_dialog")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header Dialog
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ComposeColor(0xFF111C2D))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Description,
                            contentDescription = "Dokumen Working Paper IADI",
                            tint = ComposeColor(0xFF2DD4BF),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = IadiWorkingPaperCatalog.SHORT_TITLE,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ComposeColor.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${IadiWorkingPaperCatalog.DOCUMENT_CODE} • Khusus Sesi Admin",
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = ComposeColor(0xFF5EEAD4),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("btn_close_iadi_preview")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Pratinjau Working Paper IADI",
                                tint = ComposeColor(0xFFE2E8F0)
                            )
                        }
                    }

                    // Bar Aksi Simpan / Bagikan PDF
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ComposeColor(0xFF162235))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !isExporting,
                            onClick = {
                                isExporting = true
                                scope.launch {
                                    val saved = try {
                                        withContext(Dispatchers.IO) { generateAndSavePdf(context) }
                                    } catch (e: Exception) {
                                        Toast.makeText(
                                            context,
                                            "Gagal membuat PDF Working Paper IADI: ${e.localizedMessage}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        null
                                    }
                                    if (saved != null) {
                                        openOrShareSavedPdf(context, saved, preferDirectView = true)
                                    }
                                    isExporting = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ComposeColor(0xFF0D9488)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_iadi_save_open_pdf")
                        ) {
                            if (isExporting) {
                                CircularProgressIndicator(
                                    color = ComposeColor.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "Simpan & Buka PDF IADI",
                                    tint = ComposeColor.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Simpan & Buka PDF",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ComposeColor.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            enabled = !isExporting,
                            onClick = {
                                isExporting = true
                                scope.launch {
                                    val saved = try {
                                        withContext(Dispatchers.IO) { generateAndSavePdf(context) }
                                    } catch (e: Exception) {
                                        Toast.makeText(
                                            context,
                                            "Gagal membuat PDF Working Paper IADI: ${e.localizedMessage}",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        null
                                    }
                                    if (saved != null) {
                                        openOrShareSavedPdf(context, saved, preferDirectView = false)
                                    }
                                    isExporting = false
                                }
                            },
                            border = BorderStroke(1.dp, ComposeColor(0xFF2DD4BF)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_iadi_share_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Bagikan PDF IADI",
                                tint = ComposeColor(0xFF2DD4BF),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Bagikan PDF",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = ComposeColor(0xFFCCFBF1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HorizontalDivider(color = ComposeColor(0xFF1E293B))

                    // Isi Pratinjau Working Paper
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Cover / Metadata
                        item {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ComposeColor(0xFF112A2E),
                                border = BorderStroke(1.dp, ComposeColor(0xFF14B8A6)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = IadiWorkingPaperCatalog.FULL_TITLE,
                                        fontSize = 12.5.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ComposeColor.White
                                    )
                                    HorizontalDivider(color = ComposeColor(0xFF1F4E4B))
                                    IadiWorkingPaperCatalog.metadataRows.forEach { (k, v) ->
                                        Text(
                                            text = "$k: $v",
                                            fontSize = 10.5.sp,
                                            lineHeight = 14.5.sp,
                                            color = ComposeColor(0xFFCCFBF1)
                                        )
                                    }
                                }
                            }
                        }

                        // Abstrak
                        item {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ComposeColor(0xFF162032),
                                border = BorderStroke(1.dp, ComposeColor(0xFF334155)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "ABSTRAK",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ComposeColor(0xFF5EEAD4)
                                    )
                                    IadiWorkingPaperCatalog.abstractParagraphs.forEach { p ->
                                        Text(
                                            text = p,
                                            fontSize = 11.sp,
                                            lineHeight = 16.sp,
                                            color = ComposeColor(0xFFE2E8F0)
                                        )
                                    }
                                    Text(
                                        text = "Kata kunci: ${IadiWorkingPaperCatalog.KEYWORDS}",
                                        fontSize = 10.sp,
                                        fontStyle = FontStyle.Italic,
                                        color = ComposeColor(0xFF94A3B8)
                                    )
                                }
                            }
                        }

                        // Sections 1–10
                        items(IadiWorkingPaperCatalog.sections) { section ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ComposeColor(0xFF162032),
                                border = BorderStroke(1.dp, ComposeColor(0xFF2B3A52)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${section.code}. ${section.title}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ComposeColor(0xFF2DD4BF)
                                    )
                                    section.blocks.forEach { block ->
                                        when (block) {
                                            is PaperBlock.SubHeading -> Text(
                                                text = block.text,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ComposeColor(0xFF7DD3FC),
                                                modifier = Modifier.padding(top = 4.dp)
                                            )

                                            is PaperBlock.Paragraph -> Text(
                                                text = block.text,
                                                fontSize = 10.8.sp,
                                                lineHeight = 15.5.sp,
                                                color = ComposeColor(0xFFE2E8F0)
                                            )

                                            is PaperBlock.BulletList -> Column(
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                block.items.forEach { item ->
                                                    Text(
                                                        text = "• $item",
                                                        fontSize = 10.5.sp,
                                                        lineHeight = 15.sp,
                                                        color = ComposeColor(0xFFCBD5E1)
                                                    )
                                                }
                                            }

                                            is PaperBlock.KeyQuote -> Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = ComposeColor(0xFF10243E),
                                                border = BorderStroke(1.dp, ComposeColor(0xFF3B82F6)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(9.dp)) {
                                                    Text(
                                                        text = block.label.uppercase(),
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = ComposeColor(0xFF93C5FD)
                                                    )
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = block.quote,
                                                        fontSize = 10.8.sp,
                                                        fontStyle = FontStyle.Italic,
                                                        lineHeight = 15.5.sp,
                                                        color = ComposeColor.White
                                                    )
                                                }
                                            }

                                            is PaperBlock.FormulaBox -> Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = ComposeColor(0xFF281F0B),
                                                border = BorderStroke(1.dp, ComposeColor(0xFFF59E0B)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text(
                                                        text = block.title,
                                                        fontSize = 9.8.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = ComposeColor(0xFFFCD34D)
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = block.formula,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = ComposeColor.White
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = block.explanation,
                                                        fontSize = 9.8.sp,
                                                        lineHeight = 13.5.sp,
                                                        color = ComposeColor(0xFFFDE68A)
                                                    )
                                                }
                                            }

                                            is PaperBlock.TableBlock -> Column(
                                                verticalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                if (!block.title.isNullOrBlank()) {
                                                    Text(
                                                        text = block.title,
                                                        fontSize = 10.2.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = ComposeColor(0xFF99F6E4),
                                                        modifier = Modifier.padding(top = 3.dp)
                                                    )
                                                }
                                                block.rows.forEach { row ->
                                                    Surface(
                                                        shape = RoundedCornerShape(5.dp),
                                                        color = ComposeColor(0xFF0F172A),
                                                        border = BorderStroke(0.6.dp, ComposeColor(0xFF334155)),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = row.joinToString("  •  "),
                                                            fontSize = 9.8.sp,
                                                            lineHeight = 13.5.sp,
                                                            color = ComposeColor(0xFFE2E8F0),
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Daftar Pustaka & Lampiran Ringkas
                        item {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ComposeColor(0xFF162032),
                                border = BorderStroke(1.dp, ComposeColor(0xFF2B3A52)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "DAFTAR PUSTAKA (${IadiWorkingPaperCatalog.bibliography.size} Referensi)",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ComposeColor(0xFF2DD4BF)
                                    )
                                    IadiWorkingPaperCatalog.bibliography.forEachIndexed { i, ref ->
                                        Text(
                                            text = "${i + 1}. $ref",
                                            fontSize = 9.8.sp,
                                            lineHeight = 13.8.sp,
                                            color = ComposeColor(0xFFCBD5E1)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "LAMPIRAN A–C (Tersedia Lengkap di PDF)",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ComposeColor(0xFF7DD3FC)
                                    )
                                    Text(
                                        text = "• Lampiran A: Formulir Penilaian IADI Ringkas (20 baris lengkap 1.1–5.4 + rumus skor)\n" +
                                            "• Lampiran B: Glosarium (${IadiWorkingPaperCatalog.glossaryItems.size} istilah)\n" +
                                            "• Lampiran C: ${IadiWorkingPaperCatalog.CITATION_TEXT}",
                                        fontSize = 9.8.sp,
                                        lineHeight = 14.sp,
                                        color = ComposeColor(0xFFCBD5E1)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
