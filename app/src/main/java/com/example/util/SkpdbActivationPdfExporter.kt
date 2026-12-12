package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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
import com.example.R
import com.example.data.repository.IcsOfficerOption
import com.example.data.repository.IncidentCommandRecord
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Generator & Eksportir PDF Resmi:
 * **KEPUTUSAN BUPATI MUKOMUKO TENTANG AKTIVASI SISTEM KOMANDO PENANGANAN DARURAT BENCANA (SKPDB)**
 * Mengacu pada **Perbup Mukomuko Nomor 16 Tahun 2024** tentang Tata Naskah Dinas,
 * **Permendagri Nomor 1 Tahun 2023**, **Permendagri Nomor 83 Tahun 2022**,
 * **Peraturan Kepala BNPB Nomor 3 Tahun 2016** (SKPDB), dan **UU Nomor 24 Tahun 2007**.
 */
object SkpdbActivationPdfExporter {

    const val IS_SK_SKPDB_ON_HOLD = false

    private const val A4_WIDTH = ReportExporter.A4_PAGE_WIDTH
    private const val A4_HEIGHT = ReportExporter.A4_PAGE_HEIGHT

    // Perbup Mukomuko No. 16 Tahun 2024 Pasal 34 ayat (2):
    // Kiri >= 3 cm (85 pt), Kanan >= 2 cm (57 pt), Atas >= 2 cm (57 pt), Bawah >= 2,5 cm (71 pt)
    private const val LEFT_MARGIN = 85f
    private const val RIGHT_MARGIN = 57f
    private const val TOP_MARGIN = 57f
    private const val BOTTOM_MARGIN = 71f

    // Ukuran Lambang Negara Garuda Pancasila pada Kop Kepala Daerah: 2,5 cm (~71 pt pada 72 DPI)
    private const val GARUDA_EMBLEM_SIZE_PT = 71f

    // Ukuran blok tanda tangan Bupati dibuat lega (~8,5 cm lebar & ~3,0 cm ruang tanda tangan/stempel resmi)
    internal const val SIGNATURE_BOX_WIDTH_PT = 240f
    internal const val SIGNATURE_GAP_PT = 84f
    internal const val SIGNATURE_BLOCK_RESERVED_HEIGHT_PT = 185f

    private val PREFIX_TITLES = setOf(
        "h", "h.", "hj", "hj.", "dr", "dr.", "drs", "drs.", "dra", "dra.",
        "ir", "ir.", "prof", "prof.", "kh", "kh.", "k.h", "k.h."
    )

    @Volatile
    private var cachedGarudaBitmap: Bitmap? = null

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
        val fileName = "SK_Aktivasi_SKPDB_Bupati_Mukomuko_${dateStamp}.pdf"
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
                val normalizedNo = IncidentCommandRecord.normalizeLegacySkSkpdbNumber(record.skSkpdbNumber)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Keputusan Bupati Mukomuko Aktivasi SKPDB — $normalizedNo")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Terlampir Keputusan Bupati Mukomuko tentang Aktivasi Sistem Komando Penanganan Darurat Bencana (SKPDB) Nomor $normalizedNo • Status: ${record.status} • IC: ${record.icName}."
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
            val jobName = "SK_Aktivasi_SKPDB_Bupati_Mukomuko"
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

        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (isRobolectric) {
            var lastBmp: Bitmap? = null
            var renderedPages = 0
            renderSkpdbPages(
                context = context,
                record = record,
                officersDirectory = officersDirectory,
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
            return "%PDF-1.4\n% SIPAGAR KITA SKPDB ($renderedPages pages)\n%%EOF\n".toByteArray(Charsets.US_ASCII)
        }

        val pdfDocument = PdfDocument()
        var activePage: PdfDocument.Page? = null
        try {
            renderSkpdbPages(
                context = context,
                record = record,
                officersDirectory = officersDirectory,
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

    private fun renderSkpdbPages(
        context: Context?,
        record: IncidentCommandRecord,
        officersDirectory: List<IcsOfficerOption>,
        startPage: (Int) -> Canvas,
        finishPage: () -> Unit
    ) {
        val bupatiSignerName = resolveBupatiSignerName(record)
        val normalizedSkSkpdbNumber = IncidentCommandRecord.normalizeLegacySkSkpdbNumber(record.skSkpdbNumber)
        val todayStr = SimpleDateFormat("dd MMMM yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())

        val contentWidth = A4_WIDTH - LEFT_MARGIN - RIGHT_MARGIN
        val bodyCenterX = LEFT_MARGIN + (contentWidth / 2f)
        val safeBottomY = A4_HEIGHT - BOTTOM_MARGIN
        var currentPageNumber = 1

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val subHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.0f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val decreeLegalPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.0f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val sectionHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val cellBoldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headerBannerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
        }
        val pageNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.0f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }

        fun buildLayout(text: String, paint: TextPaint, widthPx: Int): StaticLayout {
            return StaticLayout.Builder
                .obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(40))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(1.5f, 1.0f)
                .setIncludePad(false)
                .build()
        }

        fun decoratePage(canvas: Canvas, pageNum: Int) {
            // Pasal 35 Perbup Mukomuko 16/2024: nomor halaman angka Arab di tengah atas mulai halaman 2
            if (pageNum > 1) {
                canvas.drawText("- $pageNum -", bodyCenterX, 36f, pageNumberPaint)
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
        // Kop Naskah Dinas Penetapan Bupati Mukomuko (Perbup Mukomuko No. 16 Tahun 2024
        // Pasal 22-25 & Lampiran II.A): Lambang Garuda Pancasila 2,5 cm berwarna kuning emas
        // di tengah atas langsung diikuti teks BUPATI MUKOMUKO tanpa logo Daerah maupun logo BPBD.
        var y = drawBupatiGarudaHeader(
            context = context,
            canvas = canvas,
            centerX = bodyCenterX
        )

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > safeBottomY) {
                canvas = openNextPage()
                y = TOP_MARGIN + 6f
            }
        }

        fun drawSectionBar(title: String) {
            ensureSpace(34f)
            canvas.drawRect(LEFT_MARGIN, y, LEFT_MARGIN + contentWidth, y + 17f, headerBannerBg)
            canvas.drawRect(LEFT_MARGIN, y, LEFT_MARGIN + contentWidth, y + 17f, borderPaint)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = title,
                x = LEFT_MARGIN + 8f,
                y = y + 11.6f,
                maxWidth = contentWidth - 16f,
                basePaint = sectionHeaderPaint,
                initialFontSize = 8.6f,
                minFontSize = 6.8f
            )
            y += 21f
        }

        fun drawKeyValueTable(rows: List<Pair<String, String>>) {
            val col1W = 148f
            val col2W = contentWidth - col1W
            rows.forEachIndexed { idx, (label, value) ->
                val lLayout = buildLayout(label, cellBoldPaint, (col1W - 10f).toInt())
                val vLayout = buildLayout(value.ifBlank { "-" }, cellPaint, (col2W - 10f).toInt())
                val rowH = maxOf(lLayout.height, vLayout.height) + 7f
                ensureSpace(rowH + 4f)
                if (idx % 2 == 1) {
                    canvas.drawRect(LEFT_MARGIN, y, LEFT_MARGIN + contentWidth, y + rowH, stripePaint)
                }
                canvas.drawRect(LEFT_MARGIN, y, LEFT_MARGIN + contentWidth, y + rowH, borderPaint)
                canvas.drawLine(LEFT_MARGIN + col1W, y, LEFT_MARGIN + col1W, y + rowH, borderPaint)

                canvas.save()
                canvas.translate(LEFT_MARGIN + 5f, y + 3.5f)
                lLayout.draw(canvas)
                canvas.restore()

                canvas.save()
                canvas.translate(LEFT_MARGIN + col1W + 5f, y + 3.5f)
                vLayout.draw(canvas)
                canvas.restore()

                y += rowH
            }
            y += 7f
        }

        // Judul Resmi Naskah Dinas Penetapan (Perbup Mukomuko No. 16 Tahun 2024)
        val centeredTitle = Paint(titlePaint).apply { textAlign = Paint.Align.CENTER }
        val centeredSub = Paint(subHeaderPaint).apply { textAlign = Paint.Align.CENTER }
        val centeredNormal = Paint(decreeLegalPaint).apply { textAlign = Paint.Align.CENTER }

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "KEPUTUSAN BUPATI MUKOMUKO",
            x = bodyCenterX,
            y = y,
            maxWidth = contentWidth,
            basePaint = centeredTitle,
            initialFontSize = 11.5f,
            minFontSize = 9.0f
        )
        y += 14f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "NOMOR : $normalizedSkSkpdbNumber",
            x = bodyCenterX,
            y = y,
            maxWidth = contentWidth,
            basePaint = centeredSub,
            initialFontSize = 10.0f,
            minFontSize = 7.6f
        )
        y += 15f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "TENTANG",
            x = bodyCenterX,
            y = y,
            maxWidth = contentWidth,
            basePaint = centeredTitle,
            initialFontSize = 10.8f,
            minFontSize = 8.5f
        )
        y += 14f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "AKTIVASI SISTEM KOMANDO PENANGANAN DARURAT BENCANA (SKPDB)",
            x = bodyCenterX,
            y = y,
            maxWidth = contentWidth,
            basePaint = centeredTitle,
            initialFontSize = 10.5f,
            minFontSize = 8.0f
        )
        y += 13f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "KABUPATEN MUKOMUKO",
            x = bodyCenterX,
            y = y,
            maxWidth = contentWidth,
            basePaint = centeredTitle,
            initialFontSize = 10.5f,
            minFontSize = 8.0f
        )
        y += 13f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Dasar: UU No. 24/2007 • Perka BNPB No. 3/2016 • Permendagri No. 1/2023 & 83/2022 • Perbup Mukomuko No. 16/2024",
            x = bodyCenterX,
            y = y,
            maxWidth = contentWidth,
            basePaint = centeredNormal,
            initialFontSize = 7.8f,
            minFontSize = 6.4f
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
            canvas.translate(LEFT_MARGIN, y)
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

        // VI. BLOK PENGESAHAN (Perbup Mukomuko No. 16 Tahun 2024 Pasal 44 ayat (1) & Lampiran Keputusan Bupati):
        // Penulisan nama pejabat penanda tangan Naskah Dinas Penetapan TIDAK menggunakan gelar dan TANPA NIP.
        // Ruang blok tanda tangan dibuat lega (~3,0 cm ruang tanda tangan basah/TTE + stempel resmi Bupati).
        ensureSpace(SIGNATURE_BLOCK_RESERVED_HEIGHT_PT)
        y += 18f
        val sigBoxWidth = SIGNATURE_BOX_WIDTH_PT
        val sigCenterX = A4_WIDTH - RIGHT_MARGIN - (sigBoxWidth / 2f)
        val sigPaint = Paint(boldBodyPaint).apply { textAlign = Paint.Align.CENTER }
        val sigNormal = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER }

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, "Ditetapkan di Mukomuko", sigCenterX, y, sigBoxWidth, sigNormal, 10.0f, 7.5f
        )
        y += 15f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, "pada tanggal $todayStr", sigCenterX, y, sigBoxWidth, sigNormal, 10.0f, 7.5f
        )
        y += 22f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, "BUPATI MUKOMUKO,", sigCenterX, y, sigBoxWidth, sigPaint, 10.5f, 8.0f
        )
        y += SIGNATURE_GAP_PT
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, bupatiSignerName, sigCenterX, y, sigBoxWidth, sigPaint, 10.8f, 8.0f
        )
        y += 14f

        finishPage()
    }

    /**
     * Menghapus gelar depan/belakang dan memformat nama Bupati dalam huruf kapital
     * sesuai Pasal 44 ayat (1) Perbup Mukomuko No. 16 Tahun 2024 untuk Naskah Dinas Penetapan.
     */
    internal fun stripTitlesForDecree(rawName: String): String {
        val cleaned = rawName.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return "CHOIRUL HUDA"
        val mainWithoutDegrees = OfficerNameFormatter.splitNameAndDegrees(cleaned).mainName.trim()
        val tokens = mainWithoutDegrees.split(Regex("\\s+")).filter { it.isNotBlank() }
        var startIdx = 0
        while (startIdx < tokens.size - 1 && tokens[startIdx].lowercase(Locale.ROOT) in PREFIX_TITLES) {
            startIdx++
        }
        val bareName = tokens.subList(startIdx, tokens.size).joinToString(" ").trim()
        return bareName.ifBlank { mainWithoutDegrees }.uppercase(Locale.forLanguageTag("id-ID"))
    }

    /**
     * Menentukan nama Bupati Mukomuko sebagai penanda tangan sah SK Aktivasi SKPDB
     * (tanpa gelar & tanpa NIP sesuai Perbup Mukomuko No. 16 Tahun 2024 Pasal 44 ayat (1)
     * dan Perka BNPB No. 3 Tahun 2016).
     */
    internal fun resolveBupatiSignerName(record: IncidentCommandRecord): String {
        val cleanTitle = record.icTitleAgency.trim()
        val cleanIcName = record.icName.trim()
        val isBupatiDirectIc = cleanTitle.contains("Bupati", ignoreCase = true) &&
            !cleanTitle.contains("Wakil Bupati", ignoreCase = true) &&
            cleanIcName.isNotBlank() &&
            !cleanIcName.equals("Belum Ditunjuk", ignoreCase = true)
        val rawBupati = if (isBupatiDirectIc) {
            cleanIcName
        } else {
            IncidentCommandRecord.DEFAULT_BUPATI_IC_NAME
        }
        return stripTitlesForDecree(rawBupati)
    }

    private fun loadGarudaBitmap(context: Context?): Bitmap? {
        cachedGarudaBitmap?.let { return it }
        if (context == null) return null
        return try {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeResource(context.resources, R.drawable.ic_garuda_pancasila, opts)?.also {
                cachedGarudaBitmap = it
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Header resmi Naskah Dinas Penetapan Bupati Mukomuko
     * (Perbup Mukomuko No. 16 Tahun 2024 Pasal 22-25 & Lampiran II.A):
     * Lambang Negara Garuda Pancasila (2,5 cm) di tengah atas diikuti teks BUPATI MUKOMUKO,
     * tanpa logo Pemerintah Daerah maupun logo BPBD.
     */
    internal fun drawBupatiGarudaHeader(
        context: Context?,
        canvas: Canvas,
        centerX: Float
    ): Float {
        val garudaTop = 44f
        val garudaBmp = loadGarudaBitmap(context)
        val garudaHeight = if (garudaBmp != null && garudaBmp.width > 0 && garudaBmp.height > 0) {
            val aspect = garudaBmp.width.toFloat() / garudaBmp.height.toFloat()
            val targetH = GARUDA_EMBLEM_SIZE_PT
            val targetW = targetH * aspect
            val dst = RectF(
                centerX - (targetW / 2f),
                garudaTop,
                centerX + (targetW / 2f),
                garudaTop + targetH
            )
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                isDither = true
            }
            canvas.drawBitmap(garudaBmp, null, dst, bitmapPaint)
            targetH
        } else {
            42f
        }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 12.0f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bupatiTitleY = garudaTop + garudaHeight + 16f
        canvas.drawText("BUPATI MUKOMUKO", centerX, bupatiTitleY, titlePaint)
        return bupatiTitleY + 20f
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
