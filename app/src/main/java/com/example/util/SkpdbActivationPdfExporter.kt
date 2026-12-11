package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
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
import com.example.data.repository.IcsOfficerOption
import com.example.data.repository.IncidentCommandRecord
import com.example.model.DocumentSettings
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Generator & Eksportir PDF Resmi:
 * **SURAT KEPUTUSAN AKTIVASI SISTEM KOMANDO PENANGANAN DARURAT BENCANA (SKPDB)**
 * BPBD Kabupaten Mukomuko — mengacu pada Peraturan Kepala BNPB Nomor 3 Tahun 2016,
 * UU Nomor 24 Tahun 2007, Permendagri Nomor 1 Tahun 2023, Permendagri Nomor 83 Tahun 2022 (`300.2.6`),
 * dan Peraturan BNPB Nomor 7 Tahun 2020.
 */
object SkpdbActivationPdfExporter {

    private const val A4_WIDTH = ReportExporter.A4_PAGE_WIDTH
    private const val A4_HEIGHT = ReportExporter.A4_PAGE_HEIGHT
    private const val MARGIN = ReportExporter.STANDARD_MARGIN

    fun generateAndShareSkpdbPdf(
        context: Context,
        record: IncidentCommandRecord,
        officersDirectory: List<IcsOfficerOption>,
        launchShareIntent: Boolean = true
    ): File {
        val dir = File(context.filesDir, "sk_aktivasi_skpdb").apply {
            if (!exists()) mkdirs()
        }
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())
        val fileName = "SK_Aktivasi_SKPDB_BPBD_Mukomuko_${dateStamp}.pdf"
        val outFile = File(dir, fileName)

        val pdfBytes = buildSkpdbActivationPdfBytes(
            context = context,
            record = record,
            officersDirectory = officersDirectory
        )
        FileOutputStream(outFile).use { fos ->
            fos.write(pdfBytes)
            fos.flush()
        }

        var savedToDownloads = false
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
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
                        "SK Aktivasi SKPDB tersimpan di Downloads/SIPAGAR_KITA/$fileName"
                    } else {
                        "SK Aktivasi SKPDB PDF siap: $fileName"
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "SK Aktivasi SKPDB — ${record.skSkpdbNumber}")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Terlampir SK Aktivasi Sistem Komando Penanganan Darurat Bencana (SKPDB) BPBD Kab. Mukomuko Nomor ${record.skSkpdbNumber} • Status: ${record.status} • IC: ${record.icName}."
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(shareIntent, "Unduh / Bagikan SK Aktivasi SKPDB").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }
        return outFile
    }

    fun printSkpdbPdf(
        context: Context,
        record: IncidentCommandRecord,
        officersDirectory: List<IcsOfficerOption>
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
            val pdfBytes = buildSkpdbActivationPdfBytes(
                context = activity,
                record = record,
                officersDirectory = officersDirectory
            )
            val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager == null) {
                Toast.makeText(activity, "Layanan cetak Android tidak tersedia.", Toast.LENGTH_LONG).show()
                return
            }
            val jobName = "SK_Aktivasi_SKPDB_BPBD_Mukomuko"
            printManager.print(
                jobName,
                SkpdbPrintAdapter(jobName = jobName, pdfBytes = pdfBytes),
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
            )
        } catch (t: Throwable) {
            Toast.makeText(
                activity,
                "Gagal mencetak SK Aktivasi SKPDB: ${t.localizedMessage ?: "Kesalahan sistem cetak"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun buildSkpdbActivationPdfBytes(
        context: Context?,
        record: IncidentCommandRecord,
        officersDirectory: List<IcsOfficerOption>
    ): ByteArray {
        val skpdbValidation = record.validateMandatorySkpdbRules(officersDirectory)
        if (!skpdbValidation.isCompliant) {
            throw IllegalStateException(
                "ATURAN MUTLAK SKPDB (Perka BNPB 3/2016): SK Aktivasi SKPDB ditolak karena ${skpdbValidation.violations.first()}"
            )
        }
        val docSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
        val (kalaksaName, kalaksaNip) = TrcAssignmentPdfGenerator.resolveKalaksaIdentity(context)
        val todayStr = SimpleDateFormat("dd MMMM yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())

        val pdfDocument = PdfDocument()
        var activePage: PdfDocument.Page? = null
        try {
            val contentWidth = A4_WIDTH - (MARGIN * 2f)
            val safeBottomY = A4_HEIGHT - 44f
            var pageNumber = 1

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            }
            val subHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(180, 83, 9)
                textSize = 9.2f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val sectionHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 9.0f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 8.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 8.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                textSize = 8.3f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val cellBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 8.3f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val headerBannerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = 0.7f
            }
            val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(248, 250, 252)
            }

            fun buildLayout(text: String, paint: TextPaint, widthPx: Int): StaticLayout {
                return StaticLayout.Builder
                    .obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(40))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(1.5f, 1.0f)
                    .setIncludePad(false)
                    .build()
            }

            fun startPage(): PdfDocument.Page {
                activePage?.let { pdfDocument.finishPage(it) }
                val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNumber++).create()
                val newPage = pdfDocument.startPage(pageInfo)
                activePage = newPage
                return newPage
            }

            var page = startPage()
            var canvas: Canvas = page.canvas
            var y = if (context != null) {
                ReportExporter.drawKopSuratResmi(
                    context = context,
                    canvas = canvas,
                    pageWidth = A4_WIDTH,
                    margin = MARGIN,
                    pageNumber = 1,
                    documentSettings = docSettings,
                    spacingAfterLine = 12f
                )
            } else {
                MARGIN + 16f
            }

            fun ensureSpace(neededHeight: Float) {
                if (y + neededHeight > safeBottomY) {
                    ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                    page = startPage()
                    canvas = page.canvas
                    y = MARGIN + 8f
                }
            }

            fun drawSectionBar(title: String) {
                ensureSpace(34f)
                canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + 18f, headerBannerBg)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = title,
                    x = MARGIN + 8f,
                    y = y + 12.2f,
                    maxWidth = contentWidth - 16f,
                    basePaint = sectionHeaderPaint,
                    initialFontSize = 9.0f,
                    minFontSize = 7.0f
                )
                y += 22f
            }

            fun drawKeyValueTable(rows: List<Pair<String, String>>) {
                val col1W = 165f
                val col2W = contentWidth - col1W
                rows.forEachIndexed { idx, (label, value) ->
                    val lLayout = buildLayout(label, cellBoldPaint, (col1W - 10f).toInt())
                    val vLayout = buildLayout(value.ifBlank { "-" }, cellPaint, (col2W - 10f).toInt())
                    val rowH = maxOf(lLayout.height, vLayout.height) + 8f
                    ensureSpace(rowH + 4f)
                    if (idx % 2 == 1) {
                        canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + rowH, stripePaint)
                    }
                    canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + rowH, borderPaint)
                    canvas.drawLine(MARGIN + col1W, y, MARGIN + col1W, y + rowH, borderPaint)

                    canvas.save()
                    canvas.translate(MARGIN + 5f, y + 4f)
                    lLayout.draw(canvas)
                    canvas.restore()

                    canvas.save()
                    canvas.translate(MARGIN + col1W + 5f, y + 4f)
                    vLayout.draw(canvas)
                    canvas.restore()

                    y += rowH
                }
                y += 8f
            }

            // Judul Surat Keputusan / Aktivasi SKPDB
            val centeredTitle = Paint(titlePaint).apply { textAlign = Paint.Align.CENTER }
            val centeredSub = Paint(subHeaderPaint).apply { textAlign = Paint.Align.CENTER }
            val centeredNormal = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }

            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "SURAT KEPUTUSAN AKTIVASI",
                x = A4_WIDTH / 2f,
                y = y + 6f,
                maxWidth = contentWidth,
                basePaint = centeredTitle,
                initialFontSize = 11.5f,
                minFontSize = 9.0f
            )
            y += 19f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "SISTEM KOMANDO PENANGANAN DARURAT BENCANA (SKPDB)",
                x = A4_WIDTH / 2f,
                y = y,
                maxWidth = contentWidth,
                basePaint = centeredTitle,
                initialFontSize = 10.8f,
                minFontSize = 8.2f
            )
            y += 14f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "NOMOR: ${record.skSkpdbNumber.ifBlank { IncidentCommandRecord.DEFAULT_SK_SKPDB_NUMBER }}",
                x = A4_WIDTH / 2f,
                y = y,
                maxWidth = contentWidth,
                basePaint = centeredSub,
                initialFontSize = 9.2f,
                minFontSize = 7.4f
            )
            y += 13f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Landasan: UU No. 24/2007 • Perka BNPB No. 3/2016 (SKPDB) • Permendagri No. 1/2023 & 83/2022",
                x = A4_WIDTH / 2f,
                y = y,
                maxWidth = contentWidth,
                basePaint = centeredNormal,
                initialFontSize = 8.0f,
                minFontSize = 6.5f
            )
            y += 14f

            // I. IDENTITAS INSIDEN & POS KOMANDO
            drawSectionBar("I. PENETAPAN STATUS DARURAT & POS KOMANDO SKPDB")
            drawKeyValueTable(
                listOf(
                    "Nama Kejadian / Insiden" to record.incidentName,
                    "Cakupan Wilayah Terdampak" to record.location,
                    "Status Komando Bencana" to "${record.status.uppercase(Locale.ROOT)} (Aktif sejak ${record.skpdbActivatedAt}, masa berlaku ${record.skSkpdbActiveDurationDays} hari)",
                    "Pos Komando Utama (Posko)" to record.poskoUtamaName,
                    "Lokasi / Alamat Posko Utama" to record.poskoUtamaLocation,
                    "Pos Lapangan & Sektor" to record.poskoLapanganSummary
                )
            )

            // II. KOMANDO UTAMA & STAF KOMANDO SKPDB
            drawSectionBar("II. KOMANDAN PENANGANAN DARURAT (IC) & STAF KOMANDO SKPDB")
            drawKeyValueTable(
                listOf(
                    "Komandan Penanganan Darurat (IC)" to "${record.icName} — ${record.icTitleAgency}",
                    "Dasar SK Penunjukan IC" to "Nomor ${record.skNumber} (Tanggal ${record.skDate})",
                    "Wakil Komandan (Wadan SKPDB)" to record.deputyCommander,
                    "Perwira Keselamatan & Keamanan" to record.commandStaffSafety,
                    "Staf Humas & Informasi Publik" to record.commandStaffHumas,
                    "Perwira Penghubung (LO Lintas Sektor)" to record.commandStaffLiaison
                )
            )

            // III. STAF UMUM (4 SEKSI KOMANDO SKPDB)
            drawSectionBar("III. STAF UMUM — 4 SEKSI OPERASIONAL SKPDB")
            drawKeyValueTable(
                listOf(
                    "1. Seksi Operasi (TRC / SAR / Evakuasi)" to record.sectionOperationsOfficer,
                    "2. Seksi Perencanaan (Kaji Cepat & DALA)" to record.sectionPlanningOfficer,
                    "3. Seksi Logistik & Peralatan" to record.sectionLogisticsOfficer,
                    "4. Seksi Administrasi & Keuangan" to record.sectionAdminOfficer
                )
            )

            // IV. PERSONIL ASN/TRC YANG DITUGASKAN KHUSUS IC / SKPDB
            val emergencyAssigned = officersDirectory.filter { it.isEmergencyCommandAssigned }
            drawSectionBar("IV. PERSONIL ASN/TRC BERSTATUS PENUGASAN KHUSUS IC & SKPDB (${emergencyAssigned.size} PERSONIL)")
            if (emergencyAssigned.isEmpty()) {
                val noteLayout = buildLayout(
                    "Seluruh personil aktif menggunakan struktur jabatan reguler BPBD Kab. Mukomuko. Penugasan khusus 'IC' atau 'SKPDB' dapat ditambahkan sewaktu-waktu melalui Direktori Personil Pusdalops & TRC.",
                    bodyPaint,
                    contentWidth.toInt()
                )
                ensureSpace(noteLayout.height + 10f)
                canvas.save()
                canvas.translate(MARGIN, y)
                noteLayout.draw(canvas)
                canvas.restore()
                y += noteLayout.height + 8f
            } else {
                drawKeyValueTable(
                    emergencyAssigned.mapIndexed { i, opt ->
                        val roleLabel = if (opt.isIcAssigned) "IC TANGGAP DARURAT" else "TIM SKPDB"
                        "${i + 1}. $roleLabel" to "${opt.fullName} (NIP: ${opt.nip.ifBlank { "-" }} • ${opt.roleTitle})"
                    }
                )
            }

            // V. RINGKASAN PAPAN STATUS & INSTRUKSI IC TERKINI
            drawSectionBar("V. RINGKASAN SITUASI & MANDAT KOMANDO IC TERKINI")
            val latestInstruction = record.icInstructions.firstOrNull()
            drawKeyValueTable(
                buildList {
                    add("Korban & Pengungsi" to record.casualtiesSummary)
                    add("Posko, Personil & Unsur Gabungan" to record.volunteersSummary)
                    add("Logistik & Kerusakan" to record.logisticsSummary)
                    if (latestInstruction != null) {
                        add(
                            "Instruksi Komando Terakhir (${latestInstruction.timestampWib})" to
                                "[${latestInstruction.priority}] ${latestInstruction.instructionText}"
                        )
                    }
                }
            )

            // VI. BLOK PENGESAHAN
            ensureSpace(125f)
            y += 6f
            val sigCenterX = A4_WIDTH - MARGIN - 115f
            val sigPaint = Paint(boldBodyPaint).apply { textAlign = Paint.Align.CENTER }
            val sigNormal = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }

            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas, "Ditetapkan di: Kabupaten Mukomuko", sigCenterX, y, 220f, sigNormal, 8.6f, 6.8f
            )
            y += 12f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas, "Pada Tanggal: $todayStr", sigCenterX, y, 220f, sigNormal, 8.6f, 6.8f
            )
            y += 14f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas, "KEPALA PELAKSANA BPBD", sigCenterX, y, 220f, sigPaint, 8.8f, 6.8f
            )
            y += 11f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas, "KABUPATEN MUKOMUKO", sigCenterX, y, 220f, sigPaint, 8.8f, 6.8f
            )
            y += 42f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas, kalaksaName.uppercase(Locale.getDefault()), sigCenterX, y, 220f, sigPaint, 9.0f, 6.8f
            )
            y += 12f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas, "NIP. $kalaksaNip", sigCenterX, y, 220f, sigNormal, 8.5f, 6.8f
            )

            ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)

            pdfDocument.finishPage(page)
            activePage = null

            val bos = ByteArrayOutputStream()
            pdfDocument.writeTo(bos)
            return bos.toByteArray()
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
    }

    private class SkpdbPrintAdapter(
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
                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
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
                callback.onWriteFailed(e.localizedMessage ?: "Gagal mencetak SK Aktivasi SKPDB")
            }
        }
    }
}
