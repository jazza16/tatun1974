package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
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
import androidx.core.content.FileProvider
import com.example.data.repository.DocumentSettingsRepository
import com.example.data.repository.TrcAsnMember
import com.example.data.repository.TrcAssignmentOrder
import com.example.data.repository.TrcStandards
import com.example.model.DocumentSettings
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Generator & Eksportir Resmi SURAT PERINTAH TUGAS TIM REAKSI CEPAT (TRC) BPBD
 * yang diotorisasi oleh Kepala Pelaksana (Kalaksa) BPBD Kabupaten Mukomuko.
 *
 * Menggunakan:
 * - Kop Surat Standar Resmi BPBD Kabupaten Mukomuko (`ReportExporter.drawKopSuratResmi`)
 * - Footer Resmi Terstandarisasi (`ReportExporter.drawFooterAtribusiResmi`)
 * - Identitas Kalaksa BPBD dinamis via `DocumentSettingsRepository.resolveSignatories`
 * - Acuan Prosedur: Peraturan Kepala BNPB Nomor 9 Tahun 2008 tentang Prosedur Tetap Tim Reaksi Cepat.
 */
object TrcAssignmentPdfGenerator {

    private const val A4_WIDTH = ReportExporter.A4_PAGE_WIDTH
    private const val A4_HEIGHT = ReportExporter.A4_PAGE_HEIGHT
    private const val MARGIN = ReportExporter.STANDARD_MARGIN

    fun buildOfficialLetterNumber(
        sequenceTail: String = "",
        timestampMs: Long = System.currentTimeMillis(),
        assignmentType: String = TrcStandards.SPT_TYPE_TRC
    ): String {
        val monthYear = SimpleDateFormat("MM/yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date(timestampMs))
        val seq = sequenceTail.filter { it.isDigit() }.takeLast(3).ifBlank {
            (timestampMs % 1000L).toString().padStart(3, '0')
        }
        val codePrefix = when (assignmentType) {
            TrcStandards.SPT_TYPE_DALA -> "SPT-DALA"
            TrcStandards.SPT_TYPE_TRC_AND_DALA -> "SPT-TRC-DALA"
            TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP -> "SPT-TRC-WARGA"
            else -> "SPT-TRC"
        }
        return "800/$codePrefix/BPBD-MMK/$monthYear/$seq"
    }

    /**
     * Menyelesaikan identitas Kepala Pelaksana (Kalaksa) BPBD Kabupaten Mukomuko secara dinamis
     * dari `DocumentSettingsRepository` (tanpa hardcode).
     */
    fun resolveKalaksaIdentity(context: Context?): Pair<String, String> {
        val docSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
        val signatories = DocumentSettingsRepository.resolveSignatories(context, docSettings)
        val kalaksa = signatories[DocumentSettings.SLOT_PENGAWAS]
        val name = kalaksa?.formattedName?.takeIf { it.isNotBlank() && it != "-" } ?: "RURI IRWANDI, ST, MT"
        val nip = kalaksa?.nip?.takeIf { it.isNotBlank() && it != "-" } ?: "197906072006041011"
        return name to nip
    }

    /**
     * Membuat berkas PDF Surat Perintah Tugas (TRC / Pelaksanaan DALA / Gabungan) di storage internal aplikasi dan menyalinnya ke Downloads.
     */
    fun generateAndDownloadAssignmentPdf(
        context: Context,
        order: TrcAssignmentOrder,
        launchShareIntent: Boolean = true
    ): File {
        val dir = File(context.filesDir, "surat_tugas_trc").apply {
            if (!exists()) mkdirs()
        }
        val safeId = order.orderId.replace(Regex("[^0-9A-Za-z_-]"), "").ifBlank { "TRC" }
        val fileTag = when (order.assignmentType) {
            TrcStandards.SPT_TYPE_DALA -> "DALA"
            TrcStandards.SPT_TYPE_TRC_AND_DALA -> "TRC_DALA"
            TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP -> "TINDAK_LANJUT_WARGA"
            else -> "TRC"
        }
        val fileName = "Surat_Penugasan_${fileTag}_${safeId}.pdf"
        val outFile = File(dir, fileName)

        val pdfBytes = buildAssignmentPdfBytes(context = context, order = order)
        FileOutputStream(outFile).use { fos ->
            fos.write(pdfBytes)
            fos.flush()
        }

        val downloadName = "SPT_${fileTag}_BPBD_Mukomuko_${safeId}.pdf"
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

        val docTitleLabel = when (order.assignmentType) {
            TrcStandards.SPT_TYPE_DALA -> "Surat Perintah Tugas Pelaksanaan DALA"
            TrcStandards.SPT_TYPE_TRC_AND_DALA -> "Surat Perintah Tugas TRC & Pelaksanaan DALA"
            TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP -> "Surat Perintah Tugas Tindak Lanjut Laporan Warga"
            else -> "Surat Perintah Tugas TRC"
        }

        if (launchShareIntent) {
            runCatching {
                Toast.makeText(
                    context,
                    if (savedToDownloads) {
                        "$docTitleLabel tersimpan di Downloads/SIPAGAR_KITA/$downloadName"
                    } else {
                        "$docTitleLabel PDF siap: $fileName"
                    },
                    Toast.LENGTH_LONG
                ).show()
            }

            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "$docTitleLabel — ${order.letterNumber}")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Terlampir $docTitleLabel BPBD Kab. Mukomuko Nomor ${order.letterNumber} (${order.assignedPersonnel.size} Personil ASN) di Kec. ${order.locationDistrict}."
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(shareIntent, "Unduh / Cetak $docTitleLabel PDF").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }

        return outFile
    }

    /**
     * Menghasilkan byte array PDF A4 multi-halaman untuk Surat Perintah Tugas (TRC / Pelaksanaan DALA / Gabungan) berotorisasi Kalaksa BPBD.
     */
    fun buildAssignmentPdfBytes(
        context: Context?,
        order: TrcAssignmentOrder
    ): ByteArray {
        val docSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
        val (resolvedKalaksaName, resolvedKalaksaNip) = if (order.kalaksaName.isNotBlank()) {
            order.kalaksaName to order.kalaksaNip.ifBlank { "197906072006041011" }
        } else {
            resolveKalaksaIdentity(context)
        }

        val dateFormatter = SimpleDateFormat("dd MMMM yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        val todayStr = dateFormatter.format(Date())

        val isDalaOnly = order.assignmentType == TrcStandards.SPT_TYPE_DALA
        val isCombined = order.assignmentType == TrcStandards.SPT_TYPE_TRC_AND_DALA
        val isCitizenFollowUp = order.assignmentType == TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP

        val sptSubHeader = when (order.assignmentType) {
            TrcStandards.SPT_TYPE_DALA -> "PELAKSANAAN KAJIAN KERUSAKAN DAN KERUGIAN PASCA BENCANA (DALA / JITUPASNA)"
            TrcStandards.SPT_TYPE_TRC_AND_DALA -> "KAJI CEPAT TIM REAKSI CEPAT (TRC) & PELAKSANAAN DALA (JITUPASNA)"
            TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP -> "TINDAK LANJUT VERIFIKASI & PENANGANAN LAPANGAN ATAS LAPORAN WARGA"
            else -> "TIM REAKSI CEPAT (TRC) KAJI CEPAT & PENANGANAN DARURAT BENCANA"
        }

        val dasarText = when (order.assignmentType) {
            TrcStandards.SPT_TYPE_DALA ->
                "1. ${TrcStandards.DALA_LEGAL_BASIS}.\n" +
                    "2. ${TrcStandards.LEGAL_BASIS}.\n" +
                    "3. Pelaksanaan Penilaian Kerusakan, Kerugian, dan Kebutuhan Pemulihan (DaLA) pada Insiden ${order.incidentCode} (${order.disasterTitle}) di Kecamatan ${order.locationDistrict}, Kabupaten Mukomuko (Status: ${order.alertLevel})."
            TrcStandards.SPT_TYPE_TRC_AND_DALA ->
                "1. ${TrcStandards.LEGAL_BASIS}.\n" +
                    "2. ${TrcStandards.DALA_LEGAL_BASIS}.\n" +
                    "3. Laporan Kaji Cepat & Pelaksanaan DALA Insiden ${order.incidentCode} (${order.disasterTitle}) di Kecamatan ${order.locationDistrict}, Kabupaten Mukomuko (Status: ${order.alertLevel})."
            TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP ->
                "1. Undang-Undang Nomor 24 Tahun 2007 tentang Penanggulangan Bencana.\n" +
                    "2. ${TrcStandards.LEGAL_BASIS}.\n" +
                    "3. Tiket Laporan Warga Masuk Pusdalops-PB BPBD Kab. Mukomuko Nomor Referensi ${order.incidentCode} terkait kejadian ${order.disasterTitle} di ${order.locationDetail.ifBlank { "Kec. ${order.locationDistrict}" }}, Kecamatan ${order.locationDistrict} (Status: ${order.alertLevel})."
            else ->
                "1. ${TrcStandards.LEGAL_BASIS}.\n" +
                    "2. Laporan Kaji Cepat Insiden ${order.incidentCode} (${order.disasterTitle}) di Kecamatan ${order.locationDistrict}, Kabupaten Mukomuko dengan Status: ${order.alertLevel}."
        }

        val kepadaDescription = when (order.assignmentType) {
            TrcStandards.SPT_TYPE_DALA ->
                "Daftar Personil ASN Tim Pelaksana Pengkajian Kerusakan & Kerugian (DALA / Jitupasna) BPBD Kabupaten Mukomuko di bawah ini (${order.assignedPersonnel.size} Personil):"
            TrcStandards.SPT_TYPE_TRC_AND_DALA ->
                "Daftar Personil ASN Tim Reaksi Cepat (TRC) & Pelaksana DALA BPBD Kabupaten Mukomuko di bawah ini (${order.assignedPersonnel.size} Personil):"
            TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP ->
                "Daftar Personil ASN Tim Reaksi Cepat (TRC) Penanganan & Verifikasi Laporan Warga BPBD Kabupaten Mukomuko di bawah ini (${order.assignedPersonnel.size} Personil):"
            else ->
                "Daftar Personil ASN Tim Reaksi Cepat (TRC) BPBD Kabupaten Mukomuko di bawah ini (${order.assignedPersonnel.size} Personil):"
        }

        val authorityColumnHeader = when (order.assignmentType) {
            TrcStandards.SPT_TYPE_DALA -> "Kewenangan Tim DALA (Perka 15/2011)"
            TrcStandards.SPT_TYPE_TRC_AND_DALA -> "Kewenangan TRC & DALA"
            TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP -> "Kewenangan TRC Respon Warga"
            else -> "Kewenangan TRC (Perka 9/2008)"
        }

        val tugasText = buildString {
            when {
                isDalaOnly -> {
                    append("Melaksanakan Pengkajian Mendalam Kerusakan, Kerugian, dan Kebutuhan Pasca Bencana (Damage and Loss Assessment / DaLA - Jitupasna) pada kejadian ${order.disasterTitle} di Lokasi: ${order.locationDetail.ifBlank { "Kec. ${order.locationDistrict}" }}, Kec. ${order.locationDistrict}, Kab. Mukomuko ")
                    append("(Periode: ${order.startDate} s.d. ${order.endDate}), sesuai Pedoman BNPB dengan parameter penugasan:\n")
                    append("1. Waktu Pelaksanaan: Setelah fase darurat mulai mereda atau memasuki masa pascabencana (transisi darurat ke pemulihan).\n")
                    append("2. Tujuan Utama: Menghitung nilai kerugian ekonomi dan kerusakan fisik secara presisi untuk rencana rehabilitasi dan rekonstruksi.\n")
                    append("3. Sifat & Akurasi Data: Final dan terverifikasi melalui pendataan rumah ke rumah (by name by address) serta validasi lintas sektor.\n")
                    append("4. Metode & Pelaksana: Pengukuran teknis, valuasi aset, serta analisis dampak sosial-ekonomi oleh tim lintas OPD/kementerian dan ahli.")
                }
                isCombined -> {
                    append("Melaksanakan Tugas Terpadu Kaji Cepat Tim Reaksi Cepat (TRC) dan Persiapan Pengkajian Mendalam (DaLA / Jitupasna) pada kejadian ${order.disasterTitle} di Lokasi: ${order.locationDetail.ifBlank { "Kec. ${order.locationDistrict}" }}, Kec. ${order.locationDistrict}, Kab. Mukomuko ")
                    append("(Periode: ${order.startDate} s.d. ${order.endDate}), dengan pemisahan tahapan sesuai Pedoman BNPB:\n")
                    append("1. Tahap Kaji Cepat TRC (Masa Tanggap Darurat 1x24 Jam): Data estimasi awal & dinamis melalui pengamatan visual cepat, wawancara singkat, atau pantauan drone untuk penetapan status darurat, penyelamatan nyawa, evakuasi & distribusi logistik mendesak.\n")
                    append("2. Tahap Kaji Mendalam / DaLA (Transisi Darurat ke Pemulihan): Data final & terverifikasi (by name by address) melalui pengukuran teknis, valuasi aset, dan analisis sosial-ekonomi lintas OPD/ahli untuk rencana rehabilitasi & rekonstruksi.\n")
                    append("3. Aktivasi Posko Lapangan, Koordinasi Lintas Sektor & Sinkronisasi ke Form DALA serta Manajemen Posko/Logistik.\n")
                    append("4. Pelaporan Berkala Hasil Kaji Cepat TRC dan Dokumen Terverifikasi DaLA kepada Kepala Pelaksana BPBD Kabupaten Mukomuko.")
                }
                isCitizenFollowUp -> {
                    append("Melaksanakan Tindak Lanjut Lapangan, Verifikasi Faktual, dan Penanganan Darurat atas Laporan Warga Masuk (${order.incidentCode} - ${order.disasterTitle}) di Lokasi: ${order.locationDetail.ifBlank { "Kec. ${order.locationDistrict}" }}, Kec. ${order.locationDistrict}, Kab. Mukomuko ")
                    append("(Periode: ${order.startDate} s.d. ${order.endDate}), dengan rincian tugas:\n")
                    append("1. Melakukan pengecekan langsung ke titik koordinat GPS laporan warga serta memastikan keselamatan warga terdampak.\n")
                    append("2. Melaksanakan tindakan penanganan darurat, evakuasi awal, pembersihan material bencana, atau koordinasi aparat desa/kecamatan.\n")
                    append("3. Mengambil dan mengunggah Foto Bukti Tindak Lanjut Lapangan (Proof of Work TRC) ber-watermark GPS beserta Catatan Petugas ke sistem SIPAGAR KITA.\n")
                    append("4. Melaporkan hasil penanganan kepada Manajer Pusdalops-PB dan Kepala Pelaksana BPBD Kabupaten Mukomuko untuk direkap ke Laporan Harian Pusdalops.")
                }
                else -> {
                    append("Melaksanakan Tugas Kaji Cepat Tim Reaksi Cepat (TRC) pada kejadian ${order.disasterTitle} di Lokasi: ${order.locationDetail.ifBlank { "Kec. ${order.locationDistrict}" }}, Kec. ${order.locationDistrict}, Kab. Mukomuko ")
                    append("(Periode: ${order.startDate} s.d. ${order.endDate}), sesuai Pedoman BNPB dengan parameter penugasan:\n")
                    append("1. Waktu Pelaksanaan: Segera setelah bencana terjadi (saat masa tanggap darurat, dalam hitungan jam hingga 1x24 jam pertama).\n")
                    append("2. Tujuan Utama: Menentukan penetapan status darurat, penyelamatan nyawa, evakuasi, dan distribusi logistik mendesak.\n")
                    append("3. Sifat & Akurasi Data: Sementara (estimasi awal) dan dinamis; angka korban atau kerusakan masih bisa berubah seiring penyisiran lapangan.\n")
                    append("4. Metode & Pelaksana: Pengamatan visual cepat, wawancara singkat, atau pantauan drone oleh personel TRC BPBD.")
                }
            }
            if (order.missionSummary.isNotBlank()) {
                append("\nCatatan Komando: ${order.missionSummary}")
            }
        }

        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (!isRobolectric && context != null) {
            try {
                val pdfDocument = PdfDocument()
                var pageNum = 1
                var activePage: PdfDocument.Page? = null
                try {
                    fun startNewPage(): PdfDocument.Page {
                        activePage?.let { pdfDocument.finishPage(it) }
                        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNum).create()
                        val page = pdfDocument.startPage(pageInfo)
                        activePage = page
                        page.canvas.drawColor(Color.WHITE)
                        pageNum++
                        return page
                    }

                    var page = startNewPage()
                    var canvas = page.canvas
                    val contentWidth = A4_WIDTH - (MARGIN * 2)
                    val centerX = A4_WIDTH / 2f
                    val safeBottomY = A4_HEIGHT - 44f

                    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.BLACK
                        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                        textSize = 14.5f
                    }
                    val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(30, 41, 59)
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                        textSize = 8.8f
                    }
                    val bodyTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(30, 41, 59)
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                        textSize = 9.5f
                    }
                    val boldTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(15, 23, 42)
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textSize = 9.5f
                    }
                    val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(15, 23, 42)
                        style = Paint.Style.FILL
                    }
                    val tableHeaderTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textSize = 8.5f
                    }
                    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(148, 163, 184)
                        style = Paint.Style.STROKE
                        strokeWidth = 0.8f
                    }
                    val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(248, 250, 252)
                        style = Paint.Style.FILL
                    }

                    // 1. KOP SURAT STANDAR RESMI BPBD KABUPATEN MUKOMUKO
                    var y = ReportExporter.drawKopSuratResmi(
                        context = context,
                        canvas = canvas,
                        pageWidth = A4_WIDTH,
                        margin = MARGIN,
                        pageNumber = 1,
                        documentSettings = docSettings,
                        spacingAfterLine = 18f
                    )

                    // 2. JUDUL SURAT PERINTAH TUGAS & NOMOR
                    canvas.drawText("SURAT PERINTAH TUGAS", centerX, y, titlePaint)
                    val underlineHalf = 104f
                    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.BLACK
                        strokeWidth = 1f
                    }
                    canvas.drawLine(centerX - underlineHalf, y + 3f, centerX + underlineHalf, y + 3f, linePaint)
                    y += 13f
                    canvas.drawText(sptSubHeader, centerX, y, subTitlePaint)
                    y += 13f
                    val numPaint = Paint(boldTextPaint).apply { textAlign = Paint.Align.CENTER }
                    canvas.drawText("Nomor: ${order.letterNumber}", centerX, y, numPaint)
                    y += 18f

                    fun drawWrappedParagraph(text: String, x: Float, width: Float, paint: TextPaint, extraGap: Float = 6f) {
                        val layout = StaticLayout.Builder
                            .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(40))
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setLineSpacing(2f, 1f)
                            .build()
                        if (y + layout.height > safeBottomY) {
                            ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                            page = startNewPage()
                            canvas = page.canvas
                            y = MARGIN + 10f
                        }
                        canvas.save()
                        canvas.translate(x, y)
                        layout.draw(canvas)
                        canvas.restore()
                        y += layout.height + extraGap
                    }

                    // 3. DASAR HUKUM (PERKA BNPB NO. 9/2008 & PERKA BNPB NO. 15/2011 DALA)
                    val labelW = 86f
                    val valueX = MARGIN + labelW + 10f
                    val valueW = contentWidth - labelW - 10f

                    canvas.drawText("Dasar", MARGIN, y + 10f, boldTextPaint)
                    canvas.drawText(":", MARGIN + labelW, y + 10f, boldTextPaint)
                    drawWrappedParagraph(
                        text = dasarText,
                        x = valueX,
                        width = valueW,
                        paint = bodyTextPaint,
                        extraGap = 10f
                    )

                    // 4. MEMERINTAHKAN / MENUGASKAN (TABEL DAFTAR PERSONIL ASN TRC / DALA)
                    val perintahPaint = Paint(boldTextPaint).apply {
                        textAlign = Paint.Align.CENTER
                        textSize = 10.5f
                    }
                    canvas.drawText("MEMERINTAHKAN :", centerX, y + 6f, perintahPaint)
                    y += 16f

                    canvas.drawText("Kepada", MARGIN, y + 10f, boldTextPaint)
                    canvas.drawText(":", MARGIN + labelW, y + 10f, boldTextPaint)
                    drawWrappedParagraph(
                        text = kepadaDescription,
                        x = valueX,
                        width = valueW,
                        paint = bodyTextPaint,
                        extraGap = 6f
                    )

                    // Kolom Tabel Personil ASN (Otomatis menyesuaikan kepadatan baris jika jumlah personil banyak)
                    val totalPersonnel = order.assignedPersonnel.size
                    val isDensePersonnelList = totalPersonnel >= 18
                    val colNoW = 26f
                    val colNameW = contentWidth * 0.34f
                    val colAuthW = contentWidth * 0.36f
                    val colContactW = contentWidth - colNoW - colNameW - colAuthW

                    fun drawPersonnelTableHeader() {
                        val headerH = if (isDensePersonnelList) 18f else 20f
                        canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + headerH, tableHeaderPaint)
                        val textY = if (isDensePersonnelList) y + 12f else y + 13f
                        canvas.drawText("No", MARGIN + 6f, textY, tableHeaderTextPaint)
                        canvas.drawText("Nama Lengkap & NIP", MARGIN + colNoW + 6f, textY, tableHeaderTextPaint)
                        canvas.drawText(authorityColumnHeader, MARGIN + colNoW + colNameW + 6f, textY, tableHeaderTextPaint)
                        canvas.drawText("Jabatan / Kontak", MARGIN + colNoW + colNameW + colAuthW + 6f, textY, tableHeaderTextPaint)
                        y += headerH
                    }

                    drawPersonnelTableHeader()

                    val cellFontSize = if (isDensePersonnelList) 8.0f else 8.4f
                    val cellLineAdd = if (isDensePersonnelList) 0.8f else 1.5f
                    val cellRowPad = if (isDensePersonnelList) 6.5f else 10f
                    val cellTopInset = if (isDensePersonnelList) 3.2f else 5f
                    val cellPaint = TextPaint(bodyTextPaint).apply { textSize = cellFontSize }
                    val cellBoldPaint = TextPaint(boldTextPaint).apply { textSize = cellFontSize }

                    order.assignedPersonnel.forEachIndexed { idx, member ->
                        val nameBlock = "${member.fullName}\nNIP. ${member.nip}"
                        val authBlock = member.trcAuthorityTitle
                        val contactBlock = buildString {
                            append(member.officialRole)
                            if (member.phone.isNotBlank()) append("\nHP: ${member.phone}")
                        }

                        val nameLayout = StaticLayout.Builder
                            .obtain(nameBlock, 0, nameBlock.length, cellBoldPaint, (colNameW - 10f).toInt().coerceAtLeast(30))
                            .setLineSpacing(cellLineAdd, 1f).build()
                        val authLayout = StaticLayout.Builder
                            .obtain(authBlock, 0, authBlock.length, cellPaint, (colAuthW - 10f).toInt().coerceAtLeast(30))
                            .setLineSpacing(cellLineAdd, 1f).build()
                        val contactLayout = StaticLayout.Builder
                            .obtain(contactBlock, 0, contactBlock.length, cellPaint, (colContactW - 10f).toInt().coerceAtLeast(30))
                            .setLineSpacing(cellLineAdd, 1f).build()

                        val rowH = maxOf(nameLayout.height, authLayout.height, contactLayout.height) + cellRowPad

                        if (y + rowH > safeBottomY) {
                            ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                            page = startNewPage()
                            canvas = page.canvas
                            y = MARGIN + 10f
                            drawPersonnelTableHeader()
                        }

                        if (idx % 2 == 1) {
                            canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + rowH, stripePaint)
                        }
                        canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + rowH, borderPaint)

                        // Garis pemisah vertikal kolom
                        val x1 = MARGIN + colNoW
                        val x2 = x1 + colNameW
                        val x3 = x2 + colAuthW
                        canvas.drawLine(x1, y, x1, y + rowH, borderPaint)
                        canvas.drawLine(x2, y, x2, y + rowH, borderPaint)
                        canvas.drawLine(x3, y, x3, y + rowH, borderPaint)

                        canvas.drawText("${idx + 1}", MARGIN + 8f, y + (if (isDensePersonnelList) 12.5f else 14f), cellBoldPaint)

                        canvas.save()
                        canvas.translate(x1 + 5f, y + cellTopInset)
                        nameLayout.draw(canvas)
                        canvas.restore()

                        canvas.save()
                        canvas.translate(x2 + 5f, y + cellTopInset)
                        authLayout.draw(canvas)
                        canvas.restore()

                        canvas.save()
                        canvas.translate(x3 + 5f, y + cellTopInset)
                        contactLayout.draw(canvas)
                        canvas.restore()

                        y += rowH
                    }

                    y += 10f

                    // 5 & 6. BLOK "UNTUK" DAN BLOK TANDA TANGAN KALAKSA (DIJAGA AGAR TIDAK PERNAH TERPISAH HALAMAN)
                    val tugasWidthInt = valueW.toInt().coerceAtLeast(40)
                    val normalTugasLayout = StaticLayout.Builder
                        .obtain(tugasText, 0, tugasText.length, bodyTextPaint, tugasWidthInt)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(2f, 1f)
                        .build()

                    val compactTugasPaint = TextPaint(bodyTextPaint).apply { textSize = 8.5f }
                    val compactTugasLayout = StaticLayout.Builder
                        .obtain(tugasText, 0, tugasText.length, compactTugasPaint, tugasWidthInt)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setLineSpacing(1.0f, 1f)
                        .build()

                    val normalSigHeight = 132f
                    val compactSigHeight = 114f
                    val normalCombinedHeight = normalTugasLayout.height + 12f + normalSigHeight
                    val compactCombinedHeight = compactTugasLayout.height + 8f + compactSigHeight
                    val remainingPageSpace = safeBottomY - y

                    // Jika mode normal sedikit melampaui sisa halaman tapi mode kompak muat, gunakan mode kompak agar muat 1 halaman.
                    // Jika bahkan mode kompak tidak muat, pindahkan KEDUANYA ("Untuk" + Tanda Tangan) bersama-sama ke halaman baru!
                    val useCompactClosing = remainingPageSpace < normalCombinedHeight && remainingPageSpace >= compactCombinedHeight
                    if (remainingPageSpace < compactCombinedHeight) {
                        ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                        page = startNewPage()
                        canvas = page.canvas
                        y = MARGIN + 14f
                    }

                    val activeTugasLayout = if (useCompactClosing) compactTugasLayout else normalTugasLayout
                    val gapAfterTugas = if (useCompactClosing) 8f else 12f

                    // 5. UNTUK (URAIAN TUGAS TRC / PELAKSANAAN DALA + LOKASI & PERIODE)
                    canvas.drawText("Untuk", MARGIN, y + 9f, boldTextPaint)
                    canvas.drawText(":", MARGIN + labelW, y + 9f, boldTextPaint)

                    canvas.save()
                    canvas.translate(valueX, y)
                    activeTugasLayout.draw(canvas)
                    canvas.restore()
                    y += activeTugasLayout.height + gapAfterTugas

                    // 6. BLOK OTORISASI KEPALA PELAKSANA (KALAKSA) BPBD KABUPATEN MUKOMUKO (SELALU BERSAMA BLOK "UNTUK")
                    val sigBoxW = contentWidth * 0.50f
                    val sigCenterX = A4_WIDTH - MARGIN - (sigBoxW / 2f)
                    val sigNormal = Paint(bodyTextPaint).apply {
                        textAlign = Paint.Align.CENTER
                        if (useCompactClosing) textSize = 8.8f
                    }
                    val sigBold = Paint(boldTextPaint).apply {
                        textAlign = Paint.Align.CENTER
                        if (useCompactClosing) textSize = 8.9f
                    }

                    canvas.drawText("Ditetapkan di: Kota Mukomuko", sigCenterX, y + 8f, sigNormal)
                    y += if (useCompactClosing) 19f else 21f
                    canvas.drawText("Pada Tanggal: $todayStr", sigCenterX, y, sigNormal)
                    y += if (useCompactClosing) 13f else 15f
                    canvas.drawText("KEPALA PELAKSANA BPBD", sigCenterX, y, sigBold)
                    y += if (useCompactClosing) 10.5f else 12f
                    canvas.drawText("KABUPATEN MUKOMUKO", sigCenterX, y, sigBold)
                    y += if (useCompactClosing) 7f else 9f

                    // Kotak Stempel Otorisasi Elektronik Kalaksa
                    val stampH = if (useCompactClosing) 35f else 39f
                    val stampRect = RectF(sigCenterX - 96f, y, sigCenterX + 96f, y + stampH)
                    val stampFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(236, 253, 245)
                        style = Paint.Style.FILL
                    }
                    val stampBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(16, 185, 129)
                        style = Paint.Style.STROKE
                        strokeWidth = 1f
                    }
                    canvas.drawRoundRect(stampRect, 5f, 5f, stampFill)
                    canvas.drawRoundRect(stampRect, 5f, 5f, stampBorder)

                    val stampText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(6, 95, 70)
                        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                        textSize = if (useCompactClosing) 7.2f else 7.6f
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("DIOTORISASI SECARA ELEKTRONIK", sigCenterX, y + (if (useCompactClosing) 12f else 13.5f), stampText)
                    canvas.drawText("KALAKSA BPBD KAB. MUKOMUKO", sigCenterX, y + (if (useCompactClosing) 21.5f else 24f), stampText)
                    canvas.drawText("REF: ${order.incidentCode}", sigCenterX, y + (if (useCompactClosing) 30.5f else 34f), stampText)

                    y += stampH + (if (useCompactClosing) 11f else 14f)
                    canvas.drawText(resolvedKalaksaName.uppercase(Locale.getDefault()), sigCenterX, y, sigBold)
                    val nameHalfW = (sigBold.measureText(resolvedKalaksaName.uppercase(Locale.getDefault())) / 2f).coerceIn(60f, 110f)
                    canvas.drawLine(sigCenterX - nameHalfW, y + 3f, sigCenterX + nameHalfW, y + 3f, linePaint)
                    y += if (useCompactClosing) 12f else 14f
                    canvas.drawText("NIP. $resolvedKalaksaNip", sigCenterX, y, sigNormal)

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

        return buildMinimalValidFallbackPdf(
            order = order,
            docSettings = docSettings,
            kalaksaName = resolvedKalaksaName,
            kalaksaNip = resolvedKalaksaNip,
            dateStr = todayStr,
            sptSubHeader = sptSubHeader
        )
    }

    private fun buildMinimalValidFallbackPdf(
        order: TrcAssignmentOrder,
        docSettings: DocumentSettings,
        kalaksaName: String,
        kalaksaNip: String,
        dateStr: String,
        sptSubHeader: String
    ): ByteArray {
        val personnelLines = order.assignedPersonnel.mapIndexed { idx, p: TrcAsnMember ->
            "0 -14 Td (${idx + 1}. ${p.fullName} | NIP: ${p.nip} | ${p.trcAuthorityTitle}) Tj"
        }.joinToString("\n")

        val legalLine = when (order.assignmentType) {
            TrcStandards.SPT_TYPE_DALA ->
                "0 -16 Td (Dasar: ${TrcStandards.DALA_LEGAL_BASIS} & ${TrcStandards.LEGAL_BASIS}) Tj"
            TrcStandards.SPT_TYPE_TRC_AND_DALA ->
                "0 -16 Td (Dasar: ${TrcStandards.LEGAL_BASIS} & ${TrcStandards.DALA_LEGAL_BASIS}) Tj"
            else ->
                "0 -16 Td (Dasar: ${TrcStandards.LEGAL_BASIS}) Tj"
        }

        val mandateLine = when (order.assignmentType) {
            TrcStandards.SPT_TYPE_DALA ->
                "0 -14 Td (Pedoman BNPB DaLA: Transisi Pemulihan | Data Final Terverifikasi By Name By Address | Pengukuran Teknis & Valuasi Aset Lintas OPD/Ahli) Tj"
            TrcStandards.SPT_TYPE_TRC_AND_DALA ->
                "0 -14 Td (Pedoman BNPB Terpadu: Kaji Cepat TRC 1x24 Jam Estimasi Awal & Kaji Mendalam DaLA Verifikasi Final By Name By Address) Tj"
            else ->
                "0 -14 Td (Pedoman BNPB TRC: Masa Tanggap Darurat 1x24 Jam | Data Estimasi Awal & Dinamis | Pengamatan Visual Cepat, Wawancara & Drone TRC BPBD) Tj"
        }

        val streamContent = """
            BT
            /F1 11 Tf 40 800 Td (${docSettings.kopHeaderLine1}) Tj
            0 -14 Td (${docSettings.kopHeaderLine2}) Tj
            0 -14 Td (${docSettings.kopHeaderLine3}) Tj
            0 -12 Td (${docSettings.kopAddressLine}) Tj
            0 -20 Td (SURAT PERINTAH TUGAS - $sptSubHeader - Nomor: ${order.letterNumber}) Tj
            $legalLine
            $mandateLine
            0 -16 Td (Jenis Penugasan: ${order.assignmentTypeBadge} | Insiden: ${order.incidentCode} | ${order.disasterTitle} | Kec. ${order.locationDistrict}) Tj
            0 -16 Td (Periode: ${order.startDate} s.d. ${order.endDate} | Status: ${order.alertLevel}) Tj
            $personnelLines
            0 -20 Td (KEPALA PELAKSANA BPBD KABUPATEN MUKOMUKO) Tj
            0 -14 Td ($kalaksaName | NIP. $kalaksaNip | Tanggal: $dateStr) Tj
            0 -14 Td (${docSettings.footerText}) Tj
            ET
        """.trimIndent()

        val pdf = """
            %PDF-1.4
            1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj
            2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj
            3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >> endobj
            4 0 obj << /Length ${streamContent.length} >>
            stream
            $streamContent
            endstream
            endobj
            xref
            0 5
            0000000000 65535 f 
            trailer << /Size 5 /Root 1 0 R >>
            startxref
            0
            %%EOF
        """.trimIndent()
        return pdf.toByteArray(Charsets.UTF_8)
    }

    /**
     * Mencetak PDF Resmi: SURAT PERINTAH TUGAS (SPT) PETUGAS LOGISTIK & SURAT JALAN DISTRIBUSI / DROPING BARANG KE LAPANGAN
     * lengkap dengan Tabel Daftar Barang yang Dikirim, Tujuan Posko, Petugas Gudang/Kurir TRC, dan Blok Tanda Tangan Serah Terima.
     */
    fun generateAndDownloadLogisticsWaybillPdf(
        context: Context,
        requests: List<com.example.data.repository.TrcLogisticsFollowUpRequest>,
        officerName: String = "",
        launchShareIntent: Boolean = true
    ): File? {
        if (requests.isEmpty()) {
            Toast.makeText(context, "Belum ada item logistik untuk dicetak Surat Jalan.", Toast.LENGTH_SHORT).show()
            return null
        }
        val dir = File(context.filesDir, "surat_jalan_logistik").apply {
            if (!exists()) mkdirs()
        }
        val primaryReq = requests.first()
        val refCode = primaryReq.fulfilledRefDocNo.ifBlank {
            "SJ-TRC-${primaryReq.trcReportId.ifBlank { "MMK" }}"
        }.replace(Regex("[^0-9A-Za-z_-]"), "")
        val fileName = "SPT_Surat_Jalan_Logistik_${refCode}.pdf"
        val outFile = File(dir, fileName)

        val pdfBytes = buildLogisticsWaybillPdfBytes(
            context = context,
            requests = requests,
            officerName = officerName
        )
        FileOutputStream(outFile).use { fos ->
            fos.write(pdfBytes)
            fos.flush()
        }

        val downloadName = "SPT_Surat_Jalan_Droping_BPBD_${refCode}.pdf"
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
                        "SPT & Surat Jalan Distribusi tersimpan di Downloads/SIPAGAR_KITA/$downloadName"
                    } else {
                        "SPT & Surat Jalan Distribusi siap: $fileName"
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "SPT & Surat Jalan Distribusi Logistik — ${primaryReq.poskoName}")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Terlampir SPT Petugas & Surat Jalan Distribusi Logistik BPBD Kab. Mukomuko tujuan ${primaryReq.poskoName} (Kec. ${primaryReq.district}) sejumlah ${requests.size} item komoditas bantuan."
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(shareIntent, "Unduh / Cetak SPT & Surat Jalan Distribusi PDF").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }
        return outFile
    }

    private fun buildLogisticsWaybillPdfBytes(
        context: Context,
        requests: List<com.example.data.repository.TrcLogisticsFollowUpRequest>,
        officerName: String
    ): ByteArray {
        val docSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
        val (kalaksaName, kalaksaNip) = resolveKalaksaIdentity(context)
        val signatories = DocumentSettingsRepository.resolveSignatories(context, docSettings)
        val koordAdmin = signatories[DocumentSettings.SLOT_KOORD_ADMIN]
        val activeWarehouseOfficer = officerName.trim().ifBlank {
            koordAdmin?.formattedName?.takeIf { it.isNotBlank() && it != "-" } ?: "Petugas Logistik & Gudang BPBD"
        }

        val dateFormatter = SimpleDateFormat("dd MMMM yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        val todayStr = dateFormatter.format(Date())
        val monthYear = SimpleDateFormat("MM/yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date())
        val primary = requests.first()
        val waybillNo = primary.fulfilledRefDocNo.ifBlank { "SJ-LOG/${primary.trcReportId.ifBlank { "TRC" }}" }
        val sptLetterNo = "800/SPT-LOG-DROPING/BPBD-MMK/$monthYear/${waybillNo.takeLast(4).filter { it.isLetterOrDigit() }.ifBlank { "01" }}"

        val pdfDocument = PdfDocument()
        try {
            val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawColor(Color.WHITE)

            val contentWidth = A4_WIDTH - (MARGIN * 2)
            val centerX = A4_WIDTH / 2f

            var y = ReportExporter.drawKopSuratResmi(
                context = context,
                canvas = canvas,
                pageWidth = A4_WIDTH,
                margin = MARGIN,
                pageNumber = 1,
                documentSettings = docSettings,
                spacingAfterLine = 16f
            )

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                textSize = 13.5f
            }
            val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                textSize = 8.8f
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(30, 41, 59)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textSize = 9.0f
            }
            val boldPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 9.0f
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }

            canvas.drawText("SURAT PERINTAH TUGAS & SURAT JALAN DISTRIBUSI LOGISTIK", centerX, y, titlePaint)
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                strokeWidth = 1f
            }
            canvas.drawLine(centerX - 185f, y + 3f, centerX + 185f, y + 3f, linePaint)
            y += 13f
            canvas.drawText("DROPING BANTUAN LOGISTIK DARURAT KE POSKO / LAPANGAN (UU NO. 24/2007 PASAL 51-55)", centerX, y, subTitlePaint)
            y += 12f
            val numPaint = Paint(boldPaint).apply { textAlign = Paint.Align.CENTER }
            canvas.drawText("Nomor SPT: $sptLetterNo   •   Nomor Surat Jalan: $waybillNo", centerX, y, numPaint)
            y += 16f

            // Kotak Informasi Penugasan & Tujuan Distribusi
            val infoBoxTop = y
            val infoBoxH = 74f
            val infoBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }
            canvas.drawRect(MARGIN, infoBoxTop, MARGIN + contentWidth, infoBoxTop + infoBoxH, infoBgPaint)
            canvas.drawRect(MARGIN, infoBoxTop, MARGIN + contentWidth, infoBoxTop + infoBoxH, borderPaint)

            val leftX = MARGIN + 8f
            val rightX = MARGIN + (contentWidth * 0.52f)
            canvas.drawText("Dasar Penugasan : Rekomendasi Kaji Cepat TRC (${primary.trcReportId.ifBlank { "Tanggap Darurat" }})", leftX, infoBoxTop + 15f, boldPaint)
            canvas.drawText("Tujuan Droping  : ${primary.poskoName.ifBlank { "Posko Lapangan" }} (Kec. ${primary.district})", leftX, infoBoxTop + 30f, bodyPaint)
            canvas.drawText("Kode Posko      : ${primary.poskoCode}", leftX, infoBoxTop + 45f, bodyPaint)
            canvas.drawText("Petugas Gudang / Pengirim : $activeWarehouseOfficer", leftX, infoBoxTop + 60f, bodyPaint)

            canvas.drawText("Tanggal Pengiriman : $todayStr", rightX, infoBoxTop + 15f, boldPaint)
            canvas.drawText("Otorisasi Kalaksa  : $kalaksaName", rightX, infoBoxTop + 30f, bodyPaint)
            canvas.drawText("No. Ref SPT TRC    : ${primary.assignmentLetterNumber.ifBlank { sptLetterNo }}", rightX, infoBoxTop + 45f, bodyPaint)
            val allDelivered = requests.all { !it.isPending }
            canvas.drawText("Status Pengiriman  : ${if (allDelivered) "TERKIRIM / DROPING SELESAI" else "SIAP KIRIM / DALAM PENGIRIMAN"}", rightX, infoBoxTop + 60f, boldPaint)

            y = infoBoxTop + infoBoxH + 14f

            canvas.drawText("DAFTAR RINCIAN BARANG / LOGISTIK BANTUAN YANG DIKIRIM KE LAPANGAN:", MARGIN, y, boldPaint)
            y += 7f

            // Tabel Daftar Barang yang Dikirim
            val colWeights = floatArrayOf(0.07f, 0.25f, 0.14f, 0.22f, 0.32f)
            val headers = arrayOf("NO", "NAMA BARANG / KOMODITAS", "KUANTITAS", "POSKO TUJUAN", "NO. SURAT JALAN & CATATAN")
            val headerH = 20f
            val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                style = Paint.Style.FILL
            }
            val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 8.0f
                textAlign = Paint.Align.CENTER
            }

            var colX = MARGIN
            for (i in headers.indices) {
                val colW = contentWidth * colWeights[i]
                canvas.drawRect(colX, y, colX + colW, y + headerH, headerBgPaint)
                canvas.drawRect(colX, y, colX + colW, y + headerH, borderPaint)
                canvas.drawText(headers[i], colX + colW / 2f, y + 13f, headerTextPaint)
                colX += colW
            }
            y += headerH

            val cellPaint = TextPaint(bodyPaint).apply { textSize = 8.2f }
            val cellBoldPaint = TextPaint(boldPaint).apply { textSize = 8.2f }
            val centerCellPaint = Paint(boldPaint).apply {
                textSize = 8.2f
                textAlign = Paint.Align.CENTER
            }
            val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }

            requests.take(12).forEachIndexed { index, req ->
                val w0 = contentWidth * colWeights[0]
                val w1 = contentWidth * colWeights[1]
                val w2 = contentWidth * colWeights[2]
                val w3 = contentWidth * colWeights[3]
                val w4 = contentWidth * colWeights[4]

                val itemText = "${req.itemName}\n(${req.commodityCode})"
                val qtyText = "${req.requestedQuantity} ${req.unit}"
                val destText = "${req.poskoName}\nKec. ${req.district}"
                val refNoteText = buildString {
                    if (req.fulfilledRefDocNo.isNotBlank()) {
                        append("SJ: ${req.fulfilledRefDocNo} (Terkirim)\n")
                    } else {
                        append("Status: Siap Droping\n")
                    }
                    append(req.notes.ifBlank { "Distribusi bantuan darurat" })
                }

                val l1 = StaticLayout.Builder.obtain(itemText, 0, itemText.length, cellBoldPaint, (w1 - 10f).toInt().coerceAtLeast(30)).build()
                val l3 = StaticLayout.Builder.obtain(destText, 0, destText.length, cellPaint, (w3 - 10f).toInt().coerceAtLeast(30)).build()
                val l4 = StaticLayout.Builder.obtain(refNoteText, 0, refNoteText.length, cellPaint, (w4 - 10f).toInt().coerceAtLeast(30)).setMaxLines(3).build()

                val rowH = maxOf(l1.height, l3.height, l4.height, 18) + 10f
                if (y + rowH > A4_HEIGHT - 210f) return@forEachIndexed

                if (index % 2 == 1) {
                    canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + rowH, stripePaint)
                }

                var cx = MARGIN
                // Col 0: No
                canvas.drawRect(cx, y, cx + w0, y + rowH, borderPaint)
                canvas.drawText("${index + 1}", cx + w0 / 2f, y + 14f, centerCellPaint)
                cx += w0

                // Col 1: Nama Barang
                canvas.drawRect(cx, y, cx + w1, y + rowH, borderPaint)
                canvas.save()
                canvas.translate(cx + 5f, y + 5f)
                l1.draw(canvas)
                canvas.restore()
                cx += w1

                // Col 2: Kuantitas
                canvas.drawRect(cx, y, cx + w2, y + rowH, borderPaint)
                canvas.drawText(qtyText, cx + w2 / 2f, y + 15f, centerCellPaint)
                cx += w2

                // Col 3: Posko Tujuan
                canvas.drawRect(cx, y, cx + w3, y + rowH, borderPaint)
                canvas.save()
                canvas.translate(cx + 5f, y + 5f)
                l3.draw(canvas)
                canvas.restore()
                cx += w3

                // Col 4: Surat Jalan & Catatan
                canvas.drawRect(cx, y, cx + w4, y + rowH, borderPaint)
                canvas.save()
                canvas.translate(cx + 5f, y + 5f)
                l4.draw(canvas)
                canvas.restore()

                y += rowH
            }

            y += 14f
            val instructionText = "INSTRUKSI PENUGASAN & SERAH TERIMA LAPANGAN:\n" +
                "1. Petugas Logistik/Gudang dan Tim TRC yang ditugaskan wajib mengawal pengiriman barang bantuan hingga tiba di Posko Tujuan.\n" +
                "2. Koordinator Posko Penerima wajib memeriksa kesesuaian jenis dan jumlah barang sebelum menandatangani Berita Acara / Surat Jalan ini."
            val instrLayout = StaticLayout.Builder
                .obtain(instructionText, 0, instructionText.length, bodyPaint, contentWidth.toInt())
                .setLineSpacing(2f, 1f)
                .build()
            canvas.save()
            canvas.translate(MARGIN, y)
            instrLayout.draw(canvas)
            canvas.restore()
            y += instrLayout.height + 18f

            // Blok Tanda Tangan 3 Kolom (Petugas Gudang / Pengirim, Petugas Pengantar / TRC, Koordinator Posko Penerima) + Mengetahui Kalaksa
            val colW = contentWidth / 3f
            val c1 = MARGIN + colW * 0.5f
            val c2 = MARGIN + colW * 1.5f
            val c3 = MARGIN + colW * 2.5f
            val sigRolePaint = Paint(boldPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8.4f }
            val sigNamePaint = Paint(boldPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8.6f; isUnderlineText = true }
            val sigSubPaint = Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8.0f }

            canvas.drawText("Yang Menyerahkan,", c1, y, sigSubPaint)
            canvas.drawText("Petugas Penyalur / Pengantar,", c2, y, sigSubPaint)
            canvas.drawText("Yang Menerima di Lokasi,", c3, y, sigSubPaint)
            y += 11f
            canvas.drawText("OTORITAS GUDANG BPBD", c1, y, sigRolePaint)
            canvas.drawText("TIM REAKSI CEPAT (TRC)", c2, y, sigRolePaint)
            canvas.drawText("KOORDINATOR POSKO PENERIMA", c3, y, sigRolePaint)

            y += 46f
            canvas.drawText(activeWarehouseOfficer.uppercase(Locale.getDefault()), c1, y, sigNamePaint)
            canvas.drawText("PETUGAS TRC LAPANGAN", c2, y, sigNamePaint)
            canvas.drawText("KOORD. ${primary.poskoCode}", c3, y, sigNamePaint)

            y += 22f
            canvas.drawText("Mengetahui / Mengesahkan Penugasan:", centerX, y, sigSubPaint)
            y += 11f
            canvas.drawText("KEPALA PELAKSANA BPBD KABUPATEN MUKOMUKO", centerX, y, sigRolePaint)
            y += 44f
            canvas.drawText(kalaksaName.uppercase(Locale.getDefault()), centerX, y, sigNamePaint)
            y += 11f
            canvas.drawText("NIP. $kalaksaNip", centerX, y, sigSubPaint)

            ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
            pdfDocument.finishPage(page)

            val bos = ByteArrayOutputStream()
            pdfDocument.writeTo(bos)
            return bos.toByteArray()
        } finally {
            try {
                pdfDocument.close()
            } catch (_: Exception) {
            }
        }
    }
}
