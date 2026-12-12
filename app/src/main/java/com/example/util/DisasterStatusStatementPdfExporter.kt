package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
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
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.TrcRapidAssessmentState
import com.example.model.ArchiveClassification
import com.example.model.OfficialDocumentNumbering
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Baris rincian kejadian bencana pada tabel Surat Pernyataan Penetapan Status Keadaan Darurat Bencana.
 */
data class DisasterStatusIncidentRow(
    val waktuKejadian: String,
    val lokasi: String,
    val jenisBencana: String,
    val dampakSingkat: String
)

/**
 * Draf lengkap **Surat Pernyataan Penetapan Status Keadaan Darurat Bencana** Kabupaten Mukomuko
 * yang disusun berdasarkan hasil Kaji Cepat TRC dan ditandatangani oleh Bupati Mukomuko.
 */
data class DisasterStatusStatementDraft(
    val regionName: String = DEFAULT_REGION_NAME,
    val letterNumber: String = defaultOfficialStatementNumber(),
    val headOfRegionName: String = IncidentCommandRecord.DEFAULT_BUPATI_IC_NAME,
    val headOfRegionTitle: String = DEFAULT_HEAD_TITLE,
    val incidentRows: List<DisasterStatusIncidentRow> = emptyList(),
    val statusType: String = STATUS_TANGGAP_DARURAT,
    val startDateIso: String = currentIsoDateWib(),
    val durationDays: Int = 14,
    val placeName: String = DEFAULT_PLACE_NAME,
    val issuedDateText: String = formatIndonesianDate(currentIsoDateWib()),
    val showMateraiPlaceholder: Boolean = false
) {
    val startDateText: String
        get() = formatIndonesianDate(startDateIso)

    val endDateIso: String
        get() = addDaysToIsoDate(startDateIso, (durationDays.coerceIn(1, 365)) - 1)

    val endDateText: String
        get() = formatIndonesianDate(endDateIso)

    val normalizedSignerName: String
        get() = SkpdbActivationPdfExporter.stripTitlesForDecree(
            headOfRegionName.ifBlank { IncidentCommandRecord.DEFAULT_BUPATI_IC_NAME }
        )

    /**
     * Menghasilkan naskah teks lengkap Surat Pernyataan Penetapan Status Keadaan Darurat Bencana
     * Kabupaten Mukomuko sesuai format resmi tata naskah dinas untuk pratinjau atau salin teks.
     */
    fun buildPlainTextDraft(): String {
        val rows = incidentRows.ifEmpty {
            listOf(
                DisasterStatusIncidentRow(
                    waktuKejadian = currentTimeLabelWib(),
                    lokasi = "Wilayah Kabupaten Mukomuko",
                    jenisBencana = "Bencana Hidrometeorologi",
                    dampakSingkat = "Berdampak pada permukiman dan infrastruktur masyarakat"
                )
            )
        }
        val cleanRegion = regionName.trim().ifBlank { DEFAULT_REGION_NAME }
        val cleanTitle = headOfRegionTitle.trim().ifBlank { DEFAULT_HEAD_TITLE }
        val cleanPlace = placeName.trim().ifBlank { DEFAULT_PLACE_NAME }
        val safeDays = durationDays.coerceIn(1, 365)

        return buildString {
            appendLine("BUPATI MUKOMUKO")
            appendLine("SURAT PERNYATAAN PENETAPAN STATUS KEADAAN DARURAT BENCANA")
            appendLine("NOMOR: ${letterNumber.trim()}")
            appendLine()
            appendLine("Yang bertanda tangan di bawah ini:")
            appendLine("Nama     : $normalizedSignerName")
            appendLine("Jabatan  : $cleanTitle")
            appendLine()
            appendLine(
                "Berdasarkan hasil kaji cepat dan rekomendasi instansi/BPBD terkait, dengan ini menyatakan bahwa telah terjadi bencana di wilayah $cleanRegion dengan rincian sebagai berikut:"
            )
            appendLine()
            appendLine("| No | Waktu Kejadian | Lokasi (Kecamatan/Desa) | Jenis Bencana | Dampak Singkat |")
            rows.forEachIndexed { idx, row ->
                appendLine(
                    "| ${idx + 1} | ${row.waktuKejadian.trim()} | ${row.lokasi.trim()} | ${row.jenisBencana.trim()} | ${row.dampakSingkat.trim()} |"
                )
            }
            appendLine()
            appendLine("Menimbang:")
            appendLine("a. Bahwa kejadian tersebut berdampak pada kehidupan, penghidupan, dan/atau infrastruktur masyarakat sehingga memerlukan penanganan segera.")
            appendLine("b. Mengingat UU No. 24 Tahun 2007 tentang Penanggulangan Bencana beserta aturan pelaksanaannya.")
            appendLine()
            appendLine(
                "Dengan ini menetapkan Status $statusType Bencana di wilayah $cleanRegion terhitung mulai tanggal $startDateText sampai dengan $endDateText ($safeDays hari)."
            )
            appendLine()
            appendLine("Demikian surat pernyataan ini dibuat untuk dipergunakan sebagaimana mestinya.")
            appendLine()
            appendLine("$cleanPlace, $issuedDateText")
            appendLine("${cleanTitle.uppercase(LOCALE_ID)},")
            if (showMateraiPlaceholder) {
                appendLine()
                appendLine("(Materai / TTD / Stempel Basah)")
            } else {
                appendLine()
                appendLine()
            }
            appendLine(normalizedSignerName)
        }
    }

    companion object {
        const val DEFAULT_REGION_NAME = "Kabupaten Mukomuko"
        const val DEFAULT_HEAD_TITLE = "Bupati Mukomuko"
        const val DEFAULT_PLACE_NAME = "Mukomuko"

        const val STATUS_SIAGA_DARURAT = "Siaga Darurat"
        const val STATUS_TANGGAP_DARURAT = "Tanggap Darurat"
        const val STATUS_TRANSISI_DARURAT = "Transisi Darurat ke Pemulihan"

        val VALID_STATEMENT_STATUSES = listOf(
            STATUS_SIAGA_DARURAT,
            STATUS_TANGGAP_DARURAT,
            STATUS_TRANSISI_DARURAT
        )

        private val WIB_TZ: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
        private val LOCALE_ID: Locale = Locale.forLanguageTag("id-ID")

        fun defaultOfficialStatementNumber(timestampMs: Long = System.currentTimeMillis()): String {
            return OfficialDocumentNumbering.formatOfficialNumber(
                classificationCode = ArchiveClassification.OPERASI_DARURAT.code,
                sequenceOrTag = "001-SPB",
                unitCode = OfficialDocumentNumbering.UNIT_CODE_BUPATI_MMK,
                timestampMs = timestampMs
            )
        }

        fun currentIsoDateWib(timestampMs: Long = System.currentTimeMillis()): String {
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = WIB_TZ
            }.format(Date(timestampMs))
        }

        fun currentTimeLabelWib(timestampMs: Long = System.currentTimeMillis()): String {
            return SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", LOCALE_ID).apply {
                timeZone = WIB_TZ
            }.format(Date(timestampMs))
        }

        fun formatIndonesianDate(isoDate: String): String {
            val clean = isoDate.trim()
            if (clean.isBlank()) return formatIndonesianDate(currentIsoDateWib())
            val parsed = runCatching {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    timeZone = WIB_TZ
                    isLenient = false
                }.parse(clean)
            }.getOrNull() ?: return clean
            return SimpleDateFormat("dd MMMM yyyy", LOCALE_ID).apply {
                timeZone = WIB_TZ
            }.format(parsed)
        }

        fun addDaysToIsoDate(isoDate: String, deltaDays: Int): String {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = WIB_TZ
                isLenient = false
            }
            val baseDate = runCatching { parser.parse(isoDate.trim()) }.getOrNull() ?: Date()
            val cal = Calendar.getInstance(WIB_TZ).apply {
                time = baseDate
                add(Calendar.DAY_OF_MONTH, deltaDays)
            }
            return parser.format(cal.time)
        }

        fun mapToStatementStatus(commandStatus: String, trcAlertLevel: String): String {
            val combined = "$commandStatus $trcAlertLevel".uppercase(Locale.ROOT)
            return when {
                combined.contains("PEMULIHAN") || combined.contains("TRANSISI") -> STATUS_TRANSISI_DARURAT
                combined.contains("SIAGA") && !combined.contains("TANGGAP") -> STATUS_SIAGA_DARURAT
                else -> STATUS_TANGGAP_DARURAT
            }
        }

        fun buildConciseImpactSummary(assessment: TrcRapidAssessmentState): String {
            val parts = mutableListOf<String>()
            val casualtyParts = mutableListOf<String>()
            if (assessment.dead > 0) casualtyParts.add("${assessment.dead} MD")
            if (assessment.missing > 0) casualtyParts.add("${assessment.missing} Hilang")
            if (assessment.heavyInjured > 0) casualtyParts.add("${assessment.heavyInjured} Luka Berat")
            if (assessment.lightInjured > 0) casualtyParts.add("${assessment.lightInjured} Luka Ringan")
            if (assessment.totalEvacuees > 0) casualtyParts.add("${assessment.totalEvacuees} Pengungsi")
            if (casualtyParts.isNotEmpty()) {
                parts.add("Korban/Pengungsi: ${casualtyParts.joinToString(", ")}")
            }

            if (assessment.totalHousesDamaged > 0) {
                parts.add(
                    "Rumah terdampak: ${assessment.totalHousesDamaged} unit (RB:${assessment.houseHeavy}, RS:${assessment.houseModerate}, RR:${assessment.houseLight})"
                )
            }
            val infraParts = mutableListOf<String>()
            if (assessment.schoolUnits > 0) infraParts.add("${assessment.schoolUnits} Sekolah")
            if (assessment.puskesmasUnits > 0) infraParts.add("${assessment.puskesmasUnits} Faskes")
            if (assessment.bridgeUnits > 0) infraParts.add("${assessment.bridgeUnits} Jembatan")
            if (assessment.roadMeters > 0) infraParts.add("Jalan ${assessment.roadMeters} m")
            if (infraParts.isNotEmpty()) {
                parts.add("Infrastruktur: ${infraParts.joinToString(", ")}")
            }
            if (parts.isEmpty()) {
                val narrative = assessment.fieldFindingsNarrative.trim()
                if (narrative.isNotBlank()) return narrative.take(160)
                return "Terdampak pada permukiman dan infrastruktur masyarakat (hasil kaji cepat TRC)"
            }
            return parts.joinToString("; ")
        }

        fun fromSources(
            commandRecord: IncidentCommandRecord,
            assessment: TrcRapidAssessmentState
        ): DisasterStatusStatementDraft {
            val lokasiDetail = buildString {
                val dist = assessment.district.trim()
                val village = assessment.villageLocation.trim()
                if (dist.isNotBlank()) append("Kec. $dist")
                if (village.isNotBlank()) {
                    if (isNotEmpty()) append(", ")
                    append(village)
                }
            }.ifBlank { commandRecord.location.ifBlank { DEFAULT_REGION_NAME } }

            val startIso = commandRecord.skpdbActivatedAt.trim()
                .takeIf { Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(it) }
                ?: currentIsoDateWib()

            val row = DisasterStatusIncidentRow(
                waktuKejadian = assessment.occurrenceTimeWib.trim().ifBlank { currentTimeLabelWib() },
                lokasi = lokasiDetail,
                jenisBencana = assessment.disasterType.trim().ifBlank {
                    commandRecord.incidentName.ifBlank { "Bencana Hidrometeorologi" }
                },
                dampakSingkat = buildConciseImpactSummary(assessment)
            )

            return DisasterStatusStatementDraft(
                regionName = DEFAULT_REGION_NAME,
                letterNumber = defaultOfficialStatementNumber(),
                headOfRegionName = IncidentCommandRecord.DEFAULT_BUPATI_IC_NAME,
                headOfRegionTitle = DEFAULT_HEAD_TITLE,
                incidentRows = listOf(row),
                statusType = mapToStatementStatus(commandRecord.status, assessment.alertLevel),
                startDateIso = startIso,
                durationDays = commandRecord.skSkpdbActiveDurationDays.coerceIn(1, 365),
                placeName = DEFAULT_PLACE_NAME,
                issuedDateText = formatIndonesianDate(currentIsoDateWib()),
                showMateraiPlaceholder = false
            )
        }
    }
}

/**
 * Generator & Eksportir PDF Resmi:
 * **SURAT PERNYATAAN PENETAPAN STATUS KEADAAN DARURAT BENCANA** (Pemerintah Kabupaten Mukomuko).
 * Seluruh teks dokumen dicetak menggunakan tinta hitam pekat (`Color.BLACK`) sesuai standar tata naskah dinas.
 */
object DisasterStatusStatementPdfExporter {

    private const val A4_WIDTH = ReportExporter.A4_PAGE_WIDTH
    private const val A4_HEIGHT = ReportExporter.A4_PAGE_HEIGHT
    // Selaras dengan SK SKPDB & Perbup Mukomuko No. 16 Tahun 2024 Pasal 34 ayat (2)
    private const val LEFT_MARGIN = 85f
    private const val RIGHT_MARGIN = 57f
    private const val TOP_MARGIN = 57f
    private const val BOTTOM_MARGIN = 71f
    private const val SIGNATURE_BOX_WIDTH_PT = 240f
    private const val SIGNATURE_GAP_PT = 82f
    private const val SIGNATURE_RESERVED_HEIGHT_PT = 175f

    fun generateAndShareStatementPdf(
        context: Context,
        draft: DisasterStatusStatementDraft,
        launchShareIntent: Boolean = true
    ): File {
        val dir = File(context.filesDir, "surat_pernyataan_status_bencana").apply {
            if (!exists()) mkdirs()
        }
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())
        val fileName = "Surat_Pernyataan_Status_Bencana_Mukomuko_${dateStamp}.pdf"
        val outFile = File(dir, fileName)

        val pdfBytes = buildStatementPdfBytes(context = context, draft = draft)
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
                        "Surat Pernyataan Status Bencana tersimpan di Downloads/SIPAGAR_KITA/$fileName"
                    } else {
                        "Surat Pernyataan Status Bencana PDF siap: $fileName"
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(
                        Intent.EXTRA_SUBJECT,
                        "Surat Pernyataan Penetapan Status ${draft.statusType} Bencana Kab. Mukomuko — ${draft.letterNumber}"
                    )
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Terlampir Surat Pernyataan Penetapan Status ${draft.statusType} Bencana ${draft.regionName} Nomor ${draft.letterNumber} (${draft.startDateText} s.d. ${draft.endDateText})."
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(shareIntent, "Unduh / Bagikan Surat Pernyataan Status Bencana").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }
        return outFile
    }

    fun printStatementPdf(
        context: Context,
        draft: DisasterStatusStatementDraft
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
            val pdfBytes = buildStatementPdfBytes(context = activity, draft = draft)
            val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager == null) {
                Toast.makeText(activity, "Layanan cetak Android tidak tersedia.", Toast.LENGTH_LONG).show()
                return
            }
            val jobName = "Surat_Pernyataan_Status_Bencana_Mukomuko"
            printManager.print(
                jobName,
                StatementPrintAdapter(jobName = jobName, pdfBytes = pdfBytes),
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
            )
        } catch (t: Throwable) {
            Toast.makeText(
                activity,
                "Gagal mencetak Surat Pernyataan Status Bencana: ${t.localizedMessage ?: "Kesalahan sistem cetak"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun buildStatementPdfBytes(
        context: Context?,
        draft: DisasterStatusStatementDraft
    ): ByteArray {
        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (isRobolectric) {
            var lastBmp: Bitmap? = null
            var renderedPages = 0
            renderStatementPages(
                context = context,
                draft = draft,
                startPage = {
                    renderedPages++
                    lastBmp = Bitmap.createBitmap(A4_WIDTH, A4_HEIGHT, Bitmap.Config.ARGB_8888)
                    Canvas(lastBmp!!).apply { drawColor(Color.WHITE) }
                },
                finishPage = {
                    lastBmp?.recycle()
                    lastBmp = null
                }
            )
            return "%PDF-1.4\n% SIPAGAR KITA Status Statement ($renderedPages pages)\n%%EOF\n".toByteArray(Charsets.US_ASCII)
        }

        val pdfDocument = PdfDocument()
        var activePage: PdfDocument.Page? = null
        try {
            renderStatementPages(
                context = context,
                draft = draft,
                startPage = { pageNo ->
                    activePage?.let { pdfDocument.finishPage(it) }
                    val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNo).create()
                    val newPage = pdfDocument.startPage(pageInfo)
                    activePage = newPage
                    newPage.canvas.apply { drawColor(Color.WHITE) }
                },
                finishPage = {
                    activePage?.let { pdfDocument.finishPage(it) }
                    activePage = null
                }
            )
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

    private fun renderStatementPages(
        context: Context?,
        draft: DisasterStatusStatementDraft,
        startPage: (Int) -> Canvas,
        finishPage: () -> Unit
    ) {
        val cleanRegion = draft.regionName.trim().ifBlank { DisasterStatusStatementDraft.DEFAULT_REGION_NAME }
        val cleanTitle = draft.headOfRegionTitle.trim().ifBlank { DisasterStatusStatementDraft.DEFAULT_HEAD_TITLE }
        val cleanPlace = draft.placeName.trim().ifBlank { DisasterStatusStatementDraft.DEFAULT_PLACE_NAME }
        val signerName = draft.normalizedSignerName
        val safeDays = draft.durationDays.coerceIn(1, 365)

        val contentWidth = A4_WIDTH - LEFT_MARGIN - RIGHT_MARGIN
        val centerX = LEFT_MARGIN + (contentWidth / 2f)
        val safeBottomY = A4_HEIGHT - BOTTOM_MARGIN
        var currentPageNumber = 1

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val nomorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.0f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.0f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.0f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val tableHeaderTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.4f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tableCellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.3f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val tableHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            style = Paint.Style.FILL
        }
        val zebraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val pageNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        fun buildLayout(
            text: String,
            paint: TextPaint,
            widthPx: Int,
            align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL
        ): StaticLayout {
            return StaticLayout.Builder
                .obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(30))
                .setAlignment(align)
                .setLineSpacing(2.2f, 1.0f)
                .setIncludePad(false)
                .build()
        }

        fun decoratePage(canvas: Canvas, pageNo: Int) {
            if (pageNo > 1) {
                canvas.drawText("- $pageNo -", centerX, 34f, pageNumPaint)
            }
            if (com.example.training.SandboxTrainingManager.isSandboxModeActive()) {
                ReportExporter.drawSandboxTrainingWatermark(canvas, A4_WIDTH, A4_HEIGHT, RIGHT_MARGIN)
            }
        }

        fun openNextPage(): Canvas {
            val pageNo = currentPageNumber++
            val c = startPage(pageNo)
            decoratePage(c, pageNo)
            return c
        }

        var canvas: Canvas = openNextPage()
        // 1. Kop Resmi Bupati Mukomuko dengan Lambang Negara Garuda Pancasila (seperti SK SKPDB)
        var y = SkpdbActivationPdfExporter.drawBupatiGarudaHeader(
            context = context,
            canvas = canvas,
            centerX = centerX
        )

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > safeBottomY) {
                canvas = openNextPage()
                y = TOP_MARGIN + 6f
            }
        }

        // 2. Judul & Nomor Surat
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "SURAT PERNYATAAN PENETAPAN STATUS KEADAAN DARURAT BENCANA",
            x = centerX,
            y = y,
            maxWidth = contentWidth,
            basePaint = titlePaint,
            initialFontSize = 11.2f,
            minFontSize = 8.4f
        )
        y += 15f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "NOMOR : ${draft.letterNumber.trim()}",
            x = centerX,
            y = y,
            maxWidth = contentWidth,
            basePaint = nomorPaint,
            initialFontSize = 10.0f,
            minFontSize = 7.8f
        )
        y += 24f

        // 3. Identitas Penanda Tangan
        canvas.drawText("Yang bertanda tangan di bawah ini:", LEFT_MARGIN, y, bodyPaint)
        y += 16f

        val labelX = LEFT_MARGIN + 12f
        val colonX = LEFT_MARGIN + 78f
        val valX = LEFT_MARGIN + 88f
        canvas.drawText("Nama", labelX, y, bodyPaint)
        canvas.drawText(":", colonX, y, bodyPaint)
        canvas.drawText(signerName, valX, y, boldBodyPaint)
        y += 15f

        canvas.drawText("Jabatan", labelX, y, bodyPaint)
        canvas.drawText(":", colonX, y, bodyPaint)
        canvas.drawText(cleanTitle, valX, y, bodyPaint)
        y += 22f

        // 4. Kalimat Pembuka
        val introText =
            "Berdasarkan hasil kaji cepat (Rapid Assessment) dan rekomendasi instansi/BPBD terkait, dengan ini menyatakan bahwa telah terjadi bencana di wilayah $cleanRegion dengan rincian sebagai berikut:"
        val introLayout = buildLayout(introText, bodyPaint, contentWidth.toInt())
        ensureSpace(introLayout.height + 12f)
        canvas.save()
        canvas.translate(LEFT_MARGIN, y)
        introLayout.draw(canvas)
        canvas.restore()
        y += introLayout.height + 12f

        // 5. Tabel Rincian Kejadian (No | Waktu Kejadian | Lokasi (Kecamatan/Desa) | Jenis Bencana | Dampak Singkat)
        val colNoW = 24f
        val colTimeW = 84f
        val colLocW = 104f
        val colTypeW = 82f
        val colImpactW = contentWidth - colNoW - colTimeW - colLocW - colTypeW

        val colStarts = floatArrayOf(
            LEFT_MARGIN,
            LEFT_MARGIN + colNoW,
            LEFT_MARGIN + colNoW + colTimeW,
            LEFT_MARGIN + colNoW + colTimeW + colLocW,
            LEFT_MARGIN + colNoW + colTimeW + colLocW + colTypeW
        )
        val colWidths = floatArrayOf(colNoW, colTimeW, colLocW, colTypeW, colImpactW)
        val headers = listOf("No", "Waktu Kejadian", "Lokasi (Kec./Desa)", "Jenis Bencana", "Dampak Singkat")

        fun drawTableHeader() {
            val hLayouts = headers.mapIndexed { idx, h ->
                buildLayout(
                    text = h,
                    paint = tableHeaderTextPaint,
                    widthPx = (colWidths[idx] - 8f).toInt(),
                    align = if (idx == 0) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL
                )
            }
            val headerH = (hLayouts.maxOf { it.height } + 10f).coerceAtLeast(22f)
            ensureSpace(headerH + 24f)
            canvas.drawRect(LEFT_MARGIN, y, LEFT_MARGIN + contentWidth, y + headerH, tableHeaderBgPaint)
            canvas.drawRect(LEFT_MARGIN, y, LEFT_MARGIN + contentWidth, y + headerH, borderPaint)
            for (i in 1 until colStarts.size) {
                canvas.drawLine(colStarts[i], y, colStarts[i], y + headerH, borderPaint)
            }
            hLayouts.forEachIndexed { idx, layout ->
                val topOffset = y + ((headerH - layout.height) / 2f)
                canvas.save()
                canvas.translate(colStarts[idx] + 4f, topOffset)
                layout.draw(canvas)
                canvas.restore()
            }
            y += headerH
        }

        drawTableHeader()
        val tableRows = draft.incidentRows.ifEmpty {
            listOf(
                DisasterStatusIncidentRow(
                    waktuKejadian = DisasterStatusStatementDraft.currentTimeLabelWib(),
                    lokasi = cleanRegion,
                    jenisBencana = "Bencana Hidrometeorologi",
                    dampakSingkat = "Berdampak pada permukiman dan infrastruktur masyarakat"
                )
            )
        }
        tableRows.forEachIndexed { idx, row ->
            val cellTexts = listOf(
                "${idx + 1}",
                row.waktuKejadian.trim().ifBlank { "-" },
                row.lokasi.trim().ifBlank { "-" },
                row.jenisBencana.trim().ifBlank { "-" },
                row.dampakSingkat.trim().ifBlank { "-" }
            )
            val cLayouts = cellTexts.mapIndexed { cIdx, txt ->
                buildLayout(
                    text = txt,
                    paint = tableCellPaint,
                    widthPx = (colWidths[cIdx] - 8f).toInt(),
                    align = if (cIdx == 0) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL
                )
            }
            val rowH = (cLayouts.maxOf { it.height } + 10f).coerceAtLeast(24f)
            if (y + rowH > safeBottomY) {
                canvas = openNextPage()
                y = TOP_MARGIN + 6f
                drawTableHeader()
            }
            if (idx % 2 == 1) {
                canvas.drawRect(LEFT_MARGIN, y, LEFT_MARGIN + contentWidth, y + rowH, zebraPaint)
            }
            canvas.drawRect(LEFT_MARGIN, y, LEFT_MARGIN + contentWidth, y + rowH, borderPaint)
            for (i in 1 until colStarts.size) {
                canvas.drawLine(colStarts[i], y, colStarts[i], y + rowH, borderPaint)
            }
            cLayouts.forEachIndexed { cIdx, layout ->
                canvas.save()
                canvas.translate(colStarts[cIdx] + 4f, y + 5f)
                layout.draw(canvas)
                canvas.restore()
            }
            y += rowH
        }
        y += 18f

        // 6. Menimbang
        ensureSpace(72f)
        canvas.drawText("Menimbang:", LEFT_MARGIN, y, boldBodyPaint)
        y += 15f

        val menimbangItems = listOf(
            "a." to "Bahwa kejadian tersebut berdampak pada kehidupan, penghidupan, dan/atau infrastruktur masyarakat sehingga memerlukan penanganan segera.",
            "b." to "Mengingat Undang-Undang Nomor 24 Tahun 2007 tentang Penanggulangan Bencana beserta aturan pelaksanaannya."
        )
        menimbangItems.forEach { (bullet, text) ->
            val itemLayout = buildLayout(text, bodyPaint, (contentWidth - 22f).toInt())
            ensureSpace(itemLayout.height + 8f)
            canvas.drawText(bullet, LEFT_MARGIN + 2f, y + 9.5f, bodyPaint)
            canvas.save()
            canvas.translate(LEFT_MARGIN + 20f, y)
            itemLayout.draw(canvas)
            canvas.restore()
            y += itemLayout.height + 6f
        }
        y += 10f

        // 7. Penetapan Status & Masa Berlaku
        val decisionText =
            "Dengan ini menetapkan Status ${draft.statusType} Bencana di wilayah $cleanRegion terhitung mulai tanggal ${draft.startDateText} sampai dengan ${draft.endDateText} ($safeDays hari)."
        val decisionLayout = buildLayout(decisionText, boldBodyPaint, contentWidth.toInt())
        ensureSpace(decisionLayout.height + 16f)
        canvas.save()
        canvas.translate(LEFT_MARGIN, y)
        decisionLayout.draw(canvas)
        canvas.restore()
        y += decisionLayout.height + 14f

        // 8. Penutup
        val closingText = "Demikian surat pernyataan ini dibuat untuk dipergunakan sebagaimana mestinya."
        val closingLayout = buildLayout(closingText, bodyPaint, contentWidth.toInt())
        ensureSpace(closingLayout.height + 18f)
        canvas.save()
        canvas.translate(LEFT_MARGIN, y)
        closingLayout.draw(canvas)
        canvas.restore()
        y += closingLayout.height + 24f

        // 9. Blok Tanda Tangan Bupati Mukomuko (Lega untuk Materai / TTD / Stempel Basah)
        ensureSpace(SIGNATURE_RESERVED_HEIGHT_PT)
        val sigBoxWidth = SIGNATURE_BOX_WIDTH_PT
        val sigCenterX = A4_WIDTH - RIGHT_MARGIN - (sigBoxWidth / 2f)
        val sigNormalCenter = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }
        val sigBoldCenter = Paint(boldBodyPaint).apply { textAlign = Paint.Align.CENTER }

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, "$cleanPlace, ${draft.issuedDateText}", sigCenterX, y, sigBoxWidth, sigNormalCenter, 10.0f, 8.0f
        )
        y += 15f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, "${cleanTitle.uppercase(Locale.forLanguageTag("id-ID"))},", sigCenterX, y, sigBoxWidth, sigBoldCenter, 10.2f, 8.0f
        )

        if (draft.showMateraiPlaceholder) {
            val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8.0f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("(Materai / TTD / Stempel Basah)", sigCenterX, y + (SIGNATURE_GAP_PT * 0.5f), guidePaint)
        }

        y += SIGNATURE_GAP_PT
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, signerName, sigCenterX, y, sigBoxWidth, sigBoldCenter, 10.8f, 8.2f
        )
        y += 14f

        finishPage()
    }

    private class StatementPrintAdapter(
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
                callback.onWriteFailed(e.localizedMessage ?: "Gagal mencetak Surat Pernyataan Status Bencana")
            }
        }
    }
}
