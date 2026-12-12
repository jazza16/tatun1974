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
import com.example.data.repository.DigitalSignatureRepository
import com.example.data.repository.DocumentSettingsRepository
import com.example.data.repository.TrcAsnMember
import com.example.data.repository.TrcAssignmentOrder
import com.example.data.repository.TrcStandards
import com.example.model.DigitalSignatureRecord
import com.example.model.DocumentSettings
import com.example.training.SandboxTrainingManager
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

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
        val codePrefix = when (assignmentType) {
            TrcStandards.SPT_TYPE_DALA -> "SPT-DALA"
            TrcStandards.SPT_TYPE_TRC_AND_DALA -> "SPT-TRC-DALA"
            TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP -> "SPT-TRC-WARGA"
            else -> "SPT-TRC"
        }
        return com.example.model.OfficialDocumentNumbering.buildSptLetterNumber(
            sptTag = codePrefix,
            sequenceTail = sequenceTail,
            timestampMs = timestampMs
        )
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
                        "Terlampir $docTitleLabel BPBD Kab. Mukomuko Nomor ${order.letterNumber} (${order.assignedPersonnel.size} Personil ASN${if (order.assignedVolunteers.isNotEmpty()) " + ${order.assignedVolunteers.size} Relawan" else ""}) di Kec. ${order.locationDistrict}."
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

    fun printAssignmentPdf(
        context: Context,
        order: TrcAssignmentOrder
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
            val pdfBytes = buildAssignmentPdfBytes(context = activity, order = order)
            val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager == null) {
                Toast.makeText(activity, "Layanan cetak Android tidak tersedia.", Toast.LENGTH_LONG).show()
                return
            }
            val safeJob = order.orderId.replace(Regex("[^0-9A-Za-z_-]"), "").ifBlank { "SPT_TRC" }
            val jobName = "Surat_Tugas_$safeJob"
            printManager.print(
                jobName,
                SptPdfPrintAdapter(jobName = jobName, pdfBytes = pdfBytes),
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
            )
        } catch (t: Throwable) {
            Toast.makeText(
                activity,
                "Gagal mencetak Surat Tugas: ${t.localizedMessage ?: "Kesalahan sistem cetak"}",
                Toast.LENGTH_LONG
            ).show()
        }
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

        val sptDocKey = com.example.model.TteDocumentCategory.buildStableKey(
            com.example.model.TteDocumentCategory.SPT_TRC,
            order.orderId.ifBlank { order.letterNumber }
        )
        val sptLetterDocKey = com.example.model.TteDocumentCategory.buildStableKey(
            com.example.model.TteDocumentCategory.SPT_TRC,
            order.letterNumber.ifBlank { order.orderId }
        )
        val approvedTte = if (context != null) {
            runCatching {
                val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
                repo.findApprovedRequestForDocument(sptDocKey)
                    ?: repo.findApprovedRequestForDocument(sptLetterDocKey)
                    ?: repo.allRequests.value.firstOrNull { rec ->
                        rec.isApproved &&
                            rec.docId.isNotBlank() &&
                            rec.nomorSurat.equals(order.letterNumber, ignoreCase = true)
                    }
            }.getOrNull()
        } else {
            null
        }
        val approvedTteDocId = approvedTte?.docId?.trim().orEmpty()
        val isTteOfficiallyApproved = approvedTte != null && approvedTteDocId.isNotBlank()
        val verifyUrl = if (isTteOfficiallyApproved) QrCodeGenerator.buildVerifyUrl(approvedTteDocId) else ""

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
            if (order.assignmentBasisSummary.isNotBlank()) {
                append("\nDasar Pertimbangan & Pembagian Tugas: ${order.assignmentBasisSummary}")
            }
            if (order.missionSummary.isNotBlank()) {
                append("\nCatatan Komando: ${order.missionSummary}")
            }
        }

        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (!isRobolectric && context != null) {
            try {
                val isSandbox = SandboxTrainingManager.isSandboxModeActive()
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
                        if (pageNum > 1 && isSandbox) {
                            ReportExporter.drawSandboxTrainingWatermark(page.canvas, A4_WIDTH, A4_HEIGHT, MARGIN)
                        }
                        pageNum++
                        return page
                    }

                    fun buildPdfLayout(text: String, paint: TextPaint, widthInt: Int, lineAdd: Float = 2f): StaticLayout {
                        val normalized = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(text)
                        val configured = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(paint), letterSpacingEm = 0.03f)
                        return StaticLayout.Builder
                            .obtain(normalized, 0, normalized.length, configured, widthInt.coerceAtLeast(30))
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setLineSpacing(lineAdd, 1f)
                            .build()
                    }

                    var page = startNewPage()
                    var canvas = page.canvas
                    val contentWidth = A4_WIDTH - (MARGIN * 2)
                    val centerX = A4_WIDTH / 2f
                    val safeBottomY = A4_HEIGHT - 44f
                    val nextPageTopY = if (isSandbox) 42f else MARGIN + 10f

                    val titlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.BLACK
                            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                            textAlign = Paint.Align.CENTER
                            textSize = 14.5f
                        }
                    )
                    val subTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.BLACK
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            textAlign = Paint.Align.CENTER
                            textSize = 8.8f
                        }
                    )
                    val bodyTextPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.BLACK
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                            textSize = 9.5f
                        }
                    )
                    val boldTextPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.BLACK
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            textSize = 9.5f
                        }
                    )
                    val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.rgb(226, 232, 240)
                        style = Paint.Style.FILL
                    }
                    val tableHeaderTextPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.BLACK
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            textSize = 8.5f
                        }
                    )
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
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = "SURAT PERINTAH TUGAS",
                        x = centerX,
                        y = y,
                        maxWidth = contentWidth,
                        basePaint = titlePaint,
                        initialFontSize = 14.5f,
                        minFontSize = 11.0f
                    )
                    val underlineHalf = 104f
                    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.BLACK
                        strokeWidth = 1f
                    }
                    canvas.drawLine(centerX - underlineHalf, y + 3f, centerX + underlineHalf, y + 3f, linePaint)
                    y += 13f
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = sptSubHeader,
                        x = centerX,
                        y = y,
                        maxWidth = contentWidth,
                        basePaint = subTitlePaint,
                        initialFontSize = 8.8f,
                        minFontSize = 6.5f
                    )
                    y += 13f
                    val numPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(boldTextPaint).apply { textAlign = Paint.Align.CENTER }
                    )
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = "Nomor: ${order.letterNumber}",
                        x = centerX,
                        y = y,
                        maxWidth = contentWidth,
                        basePaint = numPaint,
                        initialFontSize = 9.5f,
                        minFontSize = 7.0f
                    )
                    y += 18f

                    fun drawWrappedParagraph(text: String, x: Float, width: Float, paint: TextPaint, extraGap: Float = 6f) {
                        val layout = buildPdfLayout(text, paint, width.toInt().coerceAtLeast(40), lineAdd = 2f)
                        if (y + layout.height > safeBottomY) {
                            ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                            page = startNewPage()
                            canvas = page.canvas
                            y = nextPageTopY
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

                    PdfTextAutoShrinkHelper.drawPdfText(canvas, "Dasar", MARGIN, y + 10f, boldTextPaint)
                    PdfTextAutoShrinkHelper.drawPdfText(canvas, ":", MARGIN + labelW, y + 10f, boldTextPaint)
                    drawWrappedParagraph(
                        text = dasarText,
                        x = valueX,
                        width = valueW,
                        paint = bodyTextPaint,
                        extraGap = 10f
                    )

                    // 4. MEMERINTAHKAN / MENUGASKAN (TABEL DAFTAR PERSONIL ASN TRC / DALA)
                    val perintahPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(boldTextPaint).apply {
                            textAlign = Paint.Align.CENTER
                            textSize = 10.5f
                        }
                    )
                    PdfTextAutoShrinkHelper.drawPdfText(canvas, "MEMERINTAHKAN :", centerX, y + 6f, perintahPaint)
                    y += 16f

                    PdfTextAutoShrinkHelper.drawPdfText(canvas, "Kepada", MARGIN, y + 10f, boldTextPaint)
                    PdfTextAutoShrinkHelper.drawPdfText(canvas, ":", MARGIN + labelW, y + 10f, boldTextPaint)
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
                        canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + headerH, borderPaint)
                        val textY = if (isDensePersonnelList) y + 12f else y + 13f
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "No", MARGIN + 5f, textY, colNoW - 8f, tableHeaderTextPaint, 8.5f, 6.2f)
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Nama Lengkap & NIP", MARGIN + colNoW + 5f, textY, colNameW - 10f, tableHeaderTextPaint, 8.5f, 6.2f)
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, authorityColumnHeader, MARGIN + colNoW + colNameW + 5f, textY, colAuthW - 10f, tableHeaderTextPaint, 8.5f, 6.0f)
                        PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Jabatan / Kontak", MARGIN + colNoW + colNameW + colAuthW + 5f, textY, colContactW - 10f, tableHeaderTextPaint, 8.5f, 6.0f)
                        y += headerH
                    }

                    drawPersonnelTableHeader()

                    val cellFontSize = if (isDensePersonnelList) 8.0f else 8.4f
                    val cellLineAdd = if (isDensePersonnelList) 0.8f else 1.5f
                    val cellRowPad = if (isDensePersonnelList) 6.5f else 10f
                    val cellTopInset = if (isDensePersonnelList) 3.2f else 5f
                    val cellPaint = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(bodyTextPaint).apply { textSize = cellFontSize })
                    val cellBoldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(boldTextPaint).apply { textSize = cellFontSize })

                    order.assignedPersonnel.forEachIndexed { idx, member ->
                        val nameBlock = "${member.fullName}\nNIP. ${member.nip}"
                        val authBlock = member.trcAuthorityTitle
                        val contactBlock = buildString {
                            append(member.officialRole)
                            if (member.phone.isNotBlank()) append("\nHP: ${member.phone}")
                        }

                        val nameLayout = buildPdfLayout(nameBlock, cellBoldPaint, (colNameW - 10f).toInt().coerceAtLeast(30), cellLineAdd)
                        val authLayout = buildPdfLayout(authBlock, cellPaint, (colAuthW - 10f).toInt().coerceAtLeast(30), cellLineAdd)
                        val contactLayout = buildPdfLayout(contactBlock, cellPaint, (colContactW - 10f).toInt().coerceAtLeast(30), cellLineAdd)

                        val rowH = maxOf(nameLayout.height, authLayout.height, contactLayout.height) + cellRowPad

                        if (y + rowH > safeBottomY) {
                            ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                            page = startNewPage()
                            canvas = page.canvas
                            y = nextPageTopY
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

                        PdfTextAutoShrinkHelper.drawPdfText(canvas, "${idx + 1}", MARGIN + 7f, y + (if (isDensePersonnelList) 12.5f else 14f), cellBoldPaint)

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

                    // 4B. TABEL RELAWAN PENDAMPING (APABILA DITUNJUK BERDASARKAN KEAHLIAN & PERTIMBANGAN LAPANGAN)
                    if (order.assignedVolunteers.isNotEmpty()) {
                        y += 10f
                        val volHeaderLabel = "Unsur Relawan Pendamping yang Ditunjuk Berdasarkan Keahlian & Pertimbangan Lapangan (${order.assignedVolunteers.size} Relawan):"
                        val volIntroLayout = buildPdfLayout(volHeaderLabel, boldTextPaint, contentWidth.toInt().coerceAtLeast(120), lineAdd = 1.5f)
                        if (y + volIntroLayout.height + 42f > safeBottomY) {
                            ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                            page = startNewPage()
                            canvas = page.canvas
                            y = nextPageTopY
                        }
                        canvas.save()
                        canvas.translate(MARGIN, y)
                        volIntroLayout.draw(canvas)
                        canvas.restore()
                        y += volIntroLayout.height + 5f

                        fun drawVolunteerTableHeader() {
                            val headerH = 19f
                            canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + headerH, tableHeaderPaint)
                            canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + headerH, borderPaint)
                            val textY = y + 12.5f
                            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "No", MARGIN + 5f, textY, colNoW - 8f, tableHeaderTextPaint, 8.3f, 6.0f)
                            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Nama & ID Relawan", MARGIN + colNoW + 5f, textY, colNameW - 10f, tableHeaderTextPaint, 8.3f, 6.0f)
                            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Keahlian & Tugas", MARGIN + colNoW + colNameW + 5f, textY, colAuthW - 10f, tableHeaderTextPaint, 8.3f, 6.0f)
                            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Posko / Pertimbangan", MARGIN + colNoW + colNameW + colAuthW + 5f, textY, colContactW - 10f, tableHeaderTextPaint, 8.3f, 6.0f)
                            y += headerH
                        }
                        drawVolunteerTableHeader()

                        order.assignedVolunteers.forEachIndexed { vIdx, vol ->
                            val vNameBlock = "${vol.fullName}\nID Relawan: ${vol.volunteerId}"
                            val vSkillBlock = "${vol.assignmentRole}\nKeahlian: ${vol.skillsLabel()}"
                            val vPoskoBlock = buildString {
                                append(vol.assignedPosko.ifBlank { vol.organization })
                                if (vol.appointmentReason.isNotBlank()) {
                                    append("\n${vol.appointmentReason}")
                                }
                            }
                            val lName = buildPdfLayout(vNameBlock, cellBoldPaint, (colNameW - 10f).toInt().coerceAtLeast(30), 1.2f)
                            val lSkill = buildPdfLayout(vSkillBlock, cellPaint, (colAuthW - 10f).toInt().coerceAtLeast(30), 1.2f)
                            val lPosko = buildPdfLayout(vPoskoBlock, cellPaint, (colContactW - 10f).toInt().coerceAtLeast(30), 1.2f)
                            val vRowH = maxOf(lName.height, lSkill.height, lPosko.height) + 8f
                            if (y + vRowH > safeBottomY) {
                                ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                                page = startNewPage()
                                canvas = page.canvas
                                y = nextPageTopY
                                drawVolunteerTableHeader()
                            }
                            if (vIdx % 2 == 1) {
                                canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + vRowH, stripePaint)
                            }
                            canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + vRowH, borderPaint)
                            val x1 = MARGIN + colNoW
                            val x2 = x1 + colNameW
                            val x3 = x2 + colAuthW
                            canvas.drawLine(x1, y, x1, y + vRowH, borderPaint)
                            canvas.drawLine(x2, y, x2, y + vRowH, borderPaint)
                            canvas.drawLine(x3, y, x3, y + vRowH, borderPaint)

                            PdfTextAutoShrinkHelper.drawPdfText(canvas, "${vIdx + 1}", MARGIN + 7f, y + 13f, cellBoldPaint)
                            canvas.save(); canvas.translate(x1 + 5f, y + 4f); lName.draw(canvas); canvas.restore()
                            canvas.save(); canvas.translate(x2 + 5f, y + 4f); lSkill.draw(canvas); canvas.restore()
                            canvas.save(); canvas.translate(x3 + 5f, y + 4f); lPosko.draw(canvas); canvas.restore()
                            y += vRowH
                        }
                    }

                    y += 10f

                    // 5 & 6. BLOK "UNTUK" DAN BLOK TANDA TANGAN KALAKSA (DIJAGA AGAR TIDAK PERNAH TERPISAH HALAMAN)
                    val tugasWidthInt = valueW.toInt().coerceAtLeast(40)
                    val normalTugasLayout = buildPdfLayout(tugasText, bodyTextPaint, tugasWidthInt, lineAdd = 2f)

                    val compactTugasPaint = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(bodyTextPaint).apply { textSize = 8.5f })
                    val compactTugasLayout = buildPdfLayout(tugasText, compactTugasPaint, tugasWidthInt, lineAdd = 1.0f)

                    val normalSigHeight = 166f
                    val compactSigHeight = 144f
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
                        y = nextPageTopY + 4f
                    }

                    val activeTugasLayout = if (useCompactClosing) compactTugasLayout else normalTugasLayout
                    val gapAfterTugas = if (useCompactClosing) 8f else 12f

                    // 5. UNTUK (URAIAN TUGAS TRC / PELAKSANAAN DALA + LOKASI & PERIODE)
                    PdfTextAutoShrinkHelper.drawPdfText(canvas, "Untuk", MARGIN, y + 9f, boldTextPaint)
                    PdfTextAutoShrinkHelper.drawPdfText(canvas, ":", MARGIN + labelW, y + 9f, boldTextPaint)

                    canvas.save()
                    canvas.translate(valueX, y)
                    activeTugasLayout.draw(canvas)
                    canvas.restore()
                    y += activeTugasLayout.height + gapAfterTugas

                    // 6. BLOK OTORISASI KEPALA PELAKSANA (KALAKSA) BPBD KABUPATEN MUKOMUKO + QR CODE TTE (POJOK KANAN BAWAH)
                    val sigBoxW = contentWidth * 0.52f
                    val sigBoxLeft = A4_WIDTH - MARGIN - sigBoxW
                    val sigMaxW = (sigBoxW - 10f).coerceAtLeast(160f)
                    val sigCenterX = sigBoxLeft + (sigBoxW / 2f)
                    val sigNormalSize = if (useCompactClosing) 8.6f else 9.2f
                    val sigBoldSize = if (useCompactClosing) 8.8f else 9.4f
                    val sigNormal = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(bodyTextPaint).apply {
                            textAlign = Paint.Align.CENTER
                            textSize = sigNormalSize
                        }
                    )
                    val sigBold = PdfTextAutoShrinkHelper.configurePdfPaint(
                        Paint(boldTextPaint).apply {
                            textAlign = Paint.Align.CENTER
                            textSize = sigBoldSize
                        }
                    )

                    PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Ditetapkan di: Kota Mukomuko", sigCenterX, y + 8f, sigMaxW, sigNormal, sigNormalSize, 6.8f)
                    y += if (useCompactClosing) 18f else 20f
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Pada Tanggal: $todayStr", sigCenterX, y, sigMaxW, sigNormal, sigNormalSize, 6.8f)
                    y += if (useCompactClosing) 12.5f else 14f
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "KEPALA PELAKSANA BPBD", sigCenterX, y, sigMaxW, sigBold, sigBoldSize, 6.8f)
                    y += if (useCompactClosing) 10.5f else 12f
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "KABUPATEN MUKOMUKO", sigCenterX, y, sigMaxW, sigBold, sigBoldSize, 6.8f)
                    y += if (useCompactClosing) 6f else 8f

                    // QR Code TTE hanya ditempel jika sudah disetujui resmi oleh Pejabat via Kotak Masuk TTE (2FA)
                    // Posisi QR TTE tepat di tengah kolom tanda tangan tanpa kotak "TTE TERVERIFIKASI"
                    // agar bersih dan tidak menimpa/ditimpa tulisan di atas maupun di bawahnya.
                    val qrSizePt = if (useCompactClosing) 58f else TteSignaturePlacementStandard.QR_SIZE_SINGLE_COL_PT
                    val qrTop = y + (if (useCompactClosing) 6f else 8f)
                    val sptSlotAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                        slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_STANDARD,
                        pageIndex = (pageNum - 2).coerceAtLeast(0),
                        centerXPt = sigCenterX,
                        topPt = qrTop - 2f,
                        bottomPt = qrTop + qrSizePt + 2f,
                        maxWidthPt = sigMaxW,
                        preferredQrSizePt = qrSizePt
                    )
                    if (isTteOfficiallyApproved) {
                        TteSignaturePlacementStandard.drawQrCenteredInBounds(
                            canvas = canvas,
                            centerXPt = sigCenterX,
                            topPt = sptSlotAnchor.topPt,
                            bottomPt = sptSlotAnchor.bottomPt,
                            maxWidthPt = sigMaxW,
                            verifyUrl = verifyUrl,
                            preferredQrSizePt = qrSizePt
                        )
                    }
                    // Ruang kosong putih bersih pada draf maupun setelah TTE disetujui Pejabat
                    // agar QR TTE tetap presisi di tengah kolom tanda tangan tanpa menimpa teks.
                    y = qrTop + qrSizePt + (if (useCompactClosing) 4f else 6f)

                    y += if (useCompactClosing) 13f else 15f
                    val upperKalaksaName = resolvedKalaksaName.uppercase(Locale.getDefault())
                    val fittedNameSize = PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = upperKalaksaName,
                        x = sigCenterX,
                        y = y,
                        maxWidth = sigMaxW,
                        basePaint = sigBold,
                        initialFontSize = sigBoldSize,
                        minFontSize = 6.5f
                    )
                    val underlinePaint = Paint(sigBold).apply { textSize = fittedNameSize }
                    val spacedUpperName = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(upperKalaksaName)
                    val nameHalfW = (underlinePaint.measureText(spacedUpperName) / 2f).coerceIn(60f, sigMaxW / 2f)
                    canvas.drawLine(sigCenterX - nameHalfW, y + 3f, sigCenterX + nameHalfW, y + 3f, linePaint)
                    y += if (useCompactClosing) 11.5f else 13.5f
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "NIP. $resolvedKalaksaNip", sigCenterX, y, sigMaxW, sigNormal, sigNormalSize, 6.5f)

                    ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)

                    pdfDocument.finishPage(page)
                    activePage = null

                    val bos = ByteArrayOutputStream()
                    pdfDocument.writeTo(bos)
                    val bytes = bos.toByteArray()
                    if (bytes.size > 64) {
                        return TteSignaturePlacementStandard.appendAnchorsToPdfBytes(bytes, listOf(sptSlotAnchor))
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
        val volunteerLines = order.assignedVolunteers.mapIndexed { idx, v ->
            "0 -14 Td (Relawan ${idx + 1}. ${v.fullName} | ID Relawan: ${v.volunteerId} | Keahlian: ${v.skillsLabel()} | ${v.assignmentRole}) Tj"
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

        val streamContent = buildString {
            appendLine("BT")
            appendLine("/F1 11 Tf 40 800 Td (${docSettings.kopHeaderLine1}) Tj")
            appendLine("0 -14 Td (${docSettings.kopHeaderLine2}) Tj")
            appendLine("0 -14 Td (${docSettings.kopHeaderLine3}) Tj")
            appendLine("0 -12 Td (${docSettings.kopAddressLine}) Tj")
            appendLine("0 -20 Td (SURAT PERINTAH TUGAS - $sptSubHeader - Nomor: ${order.letterNumber}) Tj")
            appendLine(legalLine)
            appendLine(mandateLine)
            appendLine("0 -16 Td (Jenis Penugasan: ${order.assignmentTypeBadge} | Insiden: ${order.incidentCode} | ${order.disasterTitle} | Kec. ${order.locationDistrict}) Tj")
            appendLine("0 -16 Td (Periode: ${order.startDate} s.d. ${order.endDate} | Status: ${order.alertLevel}) Tj")
            if (personnelLines.isNotBlank()) appendLine(personnelLines)
            if (volunteerLines.isNotBlank()) appendLine(volunteerLines)
            if (order.assignmentBasisSummary.isNotBlank()) appendLine("0 -14 Td (Pertimbangan: ${order.assignmentBasisSummary}) Tj")
            appendLine("0 -20 Td (KEPALA PELAKSANA BPBD KABUPATEN MUKOMUKO) Tj")
            appendLine("0 -14 Td ($kalaksaName | NIP. $kalaksaNip | Tanggal: $dateStr) Tj")
            appendLine("0 -14 Td (TTE Verify URL: ${QrCodeGenerator.buildVerifyUrl(order.tteDocId.ifBlank { order.orderId })}) Tj")
            appendLine("0 -14 Td (${docSettings.footerText}) Tj")
            append("ET")
        }

        val pdf = buildString {
            appendLine("%PDF-1.4")
            appendLine("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj")
            appendLine("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj")
            appendLine("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >> endobj")
            appendLine("4 0 obj << /Length ${streamContent.length} >>")
            appendLine("stream")
            appendLine(streamContent)
            appendLine("endstream")
            appendLine("endobj")
            appendLine("xref")
            appendLine("0 5")
            appendLine("0000000000 65535 f ")
            appendLine("trailer << /Size 5 /Root 1 0 R >>")
            appendLine("startxref")
            appendLine("0")
            append("%%EOF")
        }
        val fallbackAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
            slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_STANDARD,
            pageIndex = 0,
            centerXPt = 423f,
            topPt = 580f,
            bottomPt = 660f,
            maxWidthPt = 240f,
            preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_SINGLE_COL_PT
        )
        return TteSignaturePlacementStandard.appendAnchorsToPdfBytes(
            pdfBytes = pdf.toByteArray(Charsets.UTF_8),
            anchors = listOf(fallbackAnchor)
        )
    }

    /**
     * Mencetak PDF Resmi: SURAT PERINTAH TUGAS (SPT) PETUGAS LOGISTIK & SURAT JALAN DISTRIBUSI / DROPING BARANG KE LAPANGAN
     * lengkap dengan Tabel Daftar Barang yang Dikirim, Tujuan Posko, Petugas Gudang/Kurir TRC, dan Blok Tanda Tangan Serah Terima.
     */
    fun generateAndDownloadLogisticsWaybillPdf(
        context: Context,
        requests: List<com.example.data.repository.TrcLogisticsFollowUpRequest>,
        officerName: String = "",
        resolvedTeam: LogisticsDistributionTeam? = null,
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
            officerName = officerName,
            resolvedTeam = resolvedTeam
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

    fun buildLogisticsWaybillPdfBytes(
        context: Context,
        requests: List<com.example.data.repository.TrcLogisticsFollowUpRequest>,
        officerName: String = "",
        resolvedTeam: LogisticsDistributionTeam? = null
    ): ByteArray {
        val docSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
        val team = resolvedTeam ?: PersonnelAutoSyncResolver.resolveLogisticsTeamFromContext(
            context = context,
            requests = requests,
            rawOfficerName = officerName
        )
        val kalaksaName = team.kalaksaName
        val kalaksaNip = team.kalaksaNip

        val dateFormatter = SimpleDateFormat("dd MMMM yyyy", Locale.forLanguageTag("id-ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        val todayStr = dateFormatter.format(Date())
        val primary = requests.first()
        val waybillNo = primary.fulfilledRefDocNo.ifBlank {
            com.example.model.OfficialDocumentNumbering.buildLogisticsDocumentNumber(
                docTag = "SJ-LOG-${primary.trcReportId.ifBlank { "TRC" }}"
            )
        }
        val waybillTail = waybillNo.filter { it.isDigit() }.takeLast(3).ifBlank { "001" }
        val sptLetterNo = com.example.model.OfficialDocumentNumbering.buildSptLetterNumber(
            sptTag = "SPT-LOG-DROPING",
            sequenceTail = waybillTail
        )

        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (!isRobolectric) {
            try {
                val isSandbox = SandboxTrainingManager.isSandboxModeActive()
                val pdfDocument = PdfDocument()
                var activePage: PdfDocument.Page? = null
                try {
            var pageNo = 1
            fun startWaybillPage(): PdfDocument.Page {
                activePage?.let { pdfDocument.finishPage(it) }
                val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNo).create()
                val p = pdfDocument.startPage(pageInfo)
                activePage = p
                p.canvas.drawColor(Color.WHITE)
                if (pageNo > 1 && isSandbox) {
                    ReportExporter.drawSandboxTrainingWatermark(p.canvas, A4_WIDTH, A4_HEIGHT, MARGIN)
                }
                pageNo++
                return p
            }

            fun buildWaybillLayout(
                text: String,
                paint: TextPaint,
                widthInt: Int,
                maxLines: Int = Int.MAX_VALUE
            ): StaticLayout {
                val normalized = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(text)
                val configured = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(paint), letterSpacingEm = 0.03f)
                return StaticLayout.Builder
                    .obtain(normalized, 0, normalized.length, configured, widthInt.coerceAtLeast(30))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1f)
                    .setMaxLines(maxLines)
                    .build()
            }

            var page = startWaybillPage()
            var canvas = page.canvas
            val contentWidth = A4_WIDTH - (MARGIN * 2)
            val centerX = A4_WIDTH / 2f
            val safeBottomY = A4_HEIGHT - 44f
            val nextPageTopY = if (isSandbox) 42f else MARGIN + 10f

            var y = ReportExporter.drawKopSuratResmi(
                context = context,
                canvas = canvas,
                pageWidth = A4_WIDTH,
                margin = MARGIN,
                pageNumber = 1,
                documentSettings = docSettings,
                spacingAfterLine = 16f
            )

            val titlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    textSize = 13.0f
                }
            )
            val subTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    textSize = 8.8f
                }
            )
            val bodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                    textSize = 9.0f
                }
            )
            val boldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 9.0f
                }
            )
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(100, 116, 139)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }

            val waybillTitleText = "SURAT PERINTAH TUGAS & SURAT JALAN DISTRIBUSI LOGISTIK"
            val fittedTitleSize = PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = waybillTitleText,
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = titlePaint,
                initialFontSize = 13.0f,
                minFontSize = 8.5f
            )
            val titleMeasurePaint = Paint(titlePaint).apply { textSize = fittedTitleSize }
            val titleHalfW = (titleMeasurePaint.measureText(PdfTextAutoShrinkHelper.normalizePdfWordSpacing(waybillTitleText)) / 2f)
                .coerceIn(100f, contentWidth / 2f)
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                strokeWidth = 1f
            }
            canvas.drawLine(centerX - titleHalfW, y + 3f, centerX + titleHalfW, y + 3f, linePaint)
            y += 13f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "DROPING BANTUAN LOGISTIK DARURAT KE POSKO / LAPANGAN (UU NO. 24/2007 PASAL 51-55)",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = subTitlePaint,
                initialFontSize = 8.8f,
                minFontSize = 6.2f
            )
            y += 12f
            val numPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(boldPaint).apply { textAlign = Paint.Align.CENTER }
            )
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "Nomor SPT: $sptLetterNo   •   Nomor Surat Jalan: $waybillNo",
                x = centerX,
                y = y,
                maxWidth = contentWidth,
                basePaint = numPaint,
                initialFontSize = 9.0f,
                minFontSize = 6.5f
            )
            y += 16f

            // Kotak Informasi Penugasan & Tujuan Distribusi (2 kolom terkunci batas lebar agar tidak bertabrakan)
            val infoBoxTop = y
            val infoBoxH = 92f
            val infoBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }
            canvas.drawRect(MARGIN, infoBoxTop, MARGIN + contentWidth, infoBoxTop + infoBoxH, infoBgPaint)
            canvas.drawRect(MARGIN, infoBoxTop, MARGIN + contentWidth, infoBoxTop + infoBoxH, borderPaint)

            val leftX = MARGIN + 8f
            val rightX = MARGIN + (contentWidth * 0.51f)
            val leftColMaxW = (rightX - leftX - 10f).coerceAtLeast(120f)
            val rightColMaxW = (MARGIN + contentWidth - rightX - 8f).coerceAtLeast(120f)
            canvas.drawLine(rightX - 5f, infoBoxTop + 6f, rightX - 5f, infoBoxTop + infoBoxH - 6f, Paint(borderPaint).apply {
                color = Color.rgb(203, 213, 225)
            })

            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Dasar Penugasan : Rekomendasi Kaji Cepat TRC (${primary.trcReportId.ifBlank { "Tanggap Darurat" }})", leftX, infoBoxTop + 14f, leftColMaxW, boldPaint, 8.4f, 5.6f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Tujuan Droping : ${primary.poskoName.ifBlank { "Posko Lapangan" }} (Kec. ${primary.district})", leftX, infoBoxTop + 29f, leftColMaxW, bodyPaint, 8.4f, 5.6f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Otoritas Gudang : ${team.warehouseOfficer.fullName} (${team.warehouseOfficer.formattedIdLine()})", leftX, infoBoxTop + 44f, leftColMaxW, bodyPaint, 8.4f, 5.6f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Pengantar TRC : ${team.trcDeliveryOfficer.fullName} (${team.trcDeliveryOfficer.formattedIdLine()})", leftX, infoBoxTop + 59f, leftColMaxW, bodyPaint, 8.4f, 5.6f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Koord. Posko : ${team.poskoCoordinator.fullName} (${team.poskoCoordinator.formattedIdLine()})", leftX, infoBoxTop + 74f, leftColMaxW, bodyPaint, 8.4f, 5.6f)

            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Tanggal Pengiriman : $todayStr", rightX, infoBoxTop + 14f, rightColMaxW, boldPaint, 8.4f, 5.6f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Otorisasi Kalaksa : $kalaksaName (NIP. $kalaksaNip)", rightX, infoBoxTop + 29f, rightColMaxW, bodyPaint, 8.4f, 5.6f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "No. Ref SPT TRC : ${primary.assignmentLetterNumber.ifBlank { sptLetterNo }}", rightX, infoBoxTop + 44f, rightColMaxW, bodyPaint, 8.4f, 5.6f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Keahlian Acuan : ${team.requiredSkills.joinToString(", ").ifBlank { "Logistik & SAR" }}", rightX, infoBoxTop + 59f, rightColMaxW, bodyPaint, 8.4f, 5.6f)
            val allDelivered = requests.all { !it.isPending }
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Status Pengiriman : ${if (allDelivered) "TERKIRIM / DROPING SELESAI" else "SIAP KIRIM / DALAM PENGIRIMAN"}", rightX, infoBoxTop + 74f, rightColMaxW, boldPaint, 8.4f, 5.6f)

            y = infoBoxTop + infoBoxH + 14f

            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = "DAFTAR RINCIAN BARANG / LOGISTIK BANTUAN YANG DIKIRIM KE LAPANGAN:",
                x = MARGIN,
                y = y,
                maxWidth = contentWidth,
                basePaint = boldPaint,
                initialFontSize = 9.0f,
                minFontSize = 7.0f
            )
            y += 7f

            // Tabel Daftar Barang yang Dikirim
            val colWeights = floatArrayOf(0.07f, 0.25f, 0.14f, 0.22f, 0.32f)
            val headers = arrayOf("NO", "NAMA BARANG / KOMODITAS", "KUANTITAS", "POSKO TUJUAN", "NO. SURAT JALAN & CATATAN")
            val headerH = 20f
            val headerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(226, 232, 240)
                style = Paint.Style.FILL
            }
            val headerTextPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textSize = 8.0f
                    textAlign = Paint.Align.CENTER
                }
            )

            fun drawWaybillTableHeader() {
                var colX = MARGIN
                for (i in headers.indices) {
                    val colW = contentWidth * colWeights[i]
                    canvas.drawRect(colX, y, colX + colW, y + headerH, headerBgPaint)
                    canvas.drawRect(colX, y, colX + colW, y + headerH, borderPaint)
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = headers[i],
                        x = colX + colW / 2f,
                        y = y + 13f,
                        maxWidth = (colW - 6f).coerceAtLeast(16f),
                        basePaint = headerTextPaint,
                        initialFontSize = 8.0f,
                        minFontSize = 5.4f
                    )
                    colX += colW
                }
                y += headerH
            }

            drawWaybillTableHeader()

            val cellPaint = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(bodyPaint).apply { textSize = 8.2f })
            val cellBoldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(TextPaint(boldPaint).apply { textSize = 8.2f })
            val centerCellPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(boldPaint).apply {
                    textSize = 8.2f
                    textAlign = Paint.Align.CENTER
                }
            )
            val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(248, 250, 252)
                style = Paint.Style.FILL
            }

            requests.forEachIndexed { index, req ->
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

                val l1 = buildWaybillLayout(itemText, cellBoldPaint, (w1 - 10f).toInt().coerceAtLeast(30))
                val l3 = buildWaybillLayout(destText, cellPaint, (w3 - 10f).toInt().coerceAtLeast(30))
                val l4 = buildWaybillLayout(refNoteText, cellPaint, (w4 - 10f).toInt().coerceAtLeast(30))

                val rowH = maxOf(l1.height, l3.height, l4.height, 18) + 10f
                if (y + rowH > safeBottomY) {
                    ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                    page = startWaybillPage()
                    canvas = page.canvas
                    y = nextPageTopY
                    drawWaybillTableHeader()
                }

                if (index % 2 == 1) {
                    canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + rowH, stripePaint)
                }

                var cx = MARGIN
                // Col 0: No
                canvas.drawRect(cx, y, cx + w0, y + rowH, borderPaint)
                PdfTextAutoShrinkHelper.drawPdfText(canvas, "${index + 1}", cx + w0 / 2f, y + 14f, centerCellPaint)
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
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = qtyText,
                    x = cx + w2 / 2f,
                    y = y + 15f,
                    maxWidth = (w2 - 8f).coerceAtLeast(24f),
                    basePaint = centerCellPaint,
                    initialFontSize = 8.2f,
                    minFontSize = 5.6f
                )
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

            y += 12f
            val volunteerSummaryText = if (team.appointedVolunteers.isNotEmpty()) {
                buildString {
                    append("RELAWAN PENDAMPING DITUNJUK BERDASARKAN KEAHLIAN & PERTIMBANGAN LAPANGAN:\n")
                    team.appointedVolunteers.forEachIndexed { idx, v ->
                        append("${idx + 1}. ${v.fullName} (ID Relawan: ${v.volunteerId}) — ${v.assignmentRole} • Keahlian: ${v.skillsLabel()}")
                        if (v.appointmentReason.isNotBlank()) {
                            append(" (${v.appointmentReason})")
                        }
                        if (idx < team.appointedVolunteers.lastIndex) append("\n")
                    }
                }
            } else {
                ""
            }
            val volunteerLayout = if (volunteerSummaryText.isNotBlank()) {
                buildWaybillLayout(volunteerSummaryText, bodyPaint, (contentWidth - 16f).toInt().coerceAtLeast(100))
            } else {
                null
            }
            val volunteerBoxH = if (volunteerLayout != null) volunteerLayout.height + 14f else 0f

            val instructionText = "INSTRUKSI PENUGASAN & SERAH TERIMA LAPANGAN:\n" +
                "1. Petugas Logistik/Gudang dan Tim TRC yang ditugaskan wajib mengawal pengiriman barang bantuan hingga tiba di Posko Tujuan.\n" +
                "2. Koordinator Posko Penerima wajib memeriksa kesesuaian jenis dan jumlah barang sebelum menandatangani Berita Acara / Surat Jalan ini."
            val instrLayout = buildWaybillLayout(instructionText, bodyPaint, contentWidth.toInt())
            val closingHeight = volunteerBoxH + (if (volunteerBoxH > 0f) 10f else 0f) + instrLayout.height + 18f + TteSignaturePlacementStandard.RESERVE_HEIGHT_LOGISTICS_3_PLUS_1
            if (y + closingHeight > safeBottomY) {
                ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
                page = startWaybillPage()
                canvas = page.canvas
                y = nextPageTopY
            }

            if (volunteerLayout != null) {
                val volBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(236, 253, 245)
                    style = Paint.Style.FILL
                }
                val volBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(16, 185, 129)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                }
                canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + volunteerBoxH, volBgPaint)
                canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + volunteerBoxH, volBorderPaint)
                canvas.save()
                canvas.translate(MARGIN + 8f, y + 7f)
                volunteerLayout.draw(canvas)
                canvas.restore()
                y += volunteerBoxH + 10f
            }

            canvas.save()
            canvas.translate(MARGIN, y)
            instrLayout.draw(canvas)
            canvas.restore()
            y += instrLayout.height + 16f

            // Blok Tanda Tangan 3 Kolom (Petugas Gudang / Pengirim, Petugas Pengantar / TRC, Koordinator Posko Penerima) + Mengetahui Kalaksa
            val colW = contentWidth / 3f
            val colSigMaxW = (colW - 10f).coerceAtLeast(90f)
            val c1 = MARGIN + colW * 0.5f
            val c2 = MARGIN + colW * 1.5f
            val c3 = MARGIN + colW * 2.5f
            val sigRolePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(boldPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8.4f }
            )
            val sigNamePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(boldPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8.6f; isUnderlineText = true }
            )
            val sigSubPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER; textSize = 7.8f }
            )
            val sigSmallNotePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(bodyPaint).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 7.0f
                    color = Color.BLACK
                }
            )

            val approvedWaybillTteList = runCatching {
                val repo = com.example.data.repository.TteApprovalRepository.getInstance(context)
                val waybillRef = primary.fulfilledRefDocNo.ifBlank {
                    "SJ-TRC-${primary.trcReportId.ifBlank { "MMK" }}"
                }
                val candidateKeys = listOf(
                    com.example.model.TteDocumentCategory.buildStableKey(
                        com.example.model.TteDocumentCategory.SURAT_JALAN_LOGISTIK,
                        "${waybillRef}_${requests.size}"
                    ),
                    com.example.model.TteDocumentCategory.buildStableKey(
                        com.example.model.TteDocumentCategory.SURAT_JALAN_LOGISTIK,
                        primary.requestId.ifBlank { waybillNo }
                    ),
                    com.example.model.TteDocumentCategory.buildStableKey(
                        com.example.model.TteDocumentCategory.SURAT_JALAN_LOGISTIK,
                        waybillNo
                    )
                )
                repo.allRequests.value.filter { rec ->
                    rec.isApproved &&
                        rec.docId.isNotBlank() &&
                        (candidateKeys.any { k -> rec.mailId.equals(k, ignoreCase = true) } ||
                            (rec.mailType.equals(com.example.model.TteDocumentCategory.SURAT_JALAN_LOGISTIK, ignoreCase = true) &&
                                (rec.nomorSurat.equals(waybillNo, ignoreCase = true) ||
                                    rec.nomorSurat.equals(waybillRef, ignoreCase = true) ||
                                    rec.nomorSurat.equals(sptLetterNo, ignoreCase = true))))
                }
            }.getOrDefault(emptyList())

            val cleanKalakNip = com.example.model.SignatureRequestRecord.normalizeNip(kalaksaNip)
            val cleanWhNip = com.example.model.SignatureRequestRecord.normalizeNip(team.warehouseOfficer.formattedIdLine())
            val cleanTrcNip = com.example.model.SignatureRequestRecord.normalizeNip(team.trcDeliveryOfficer.formattedIdLine())
            val cleanPoskoNip = com.example.model.SignatureRequestRecord.normalizeNip(team.poskoCoordinator.formattedIdLine())

            var whApprovedTte: com.example.model.SignatureRequestRecord? = null
            var trcApprovedTte: com.example.model.SignatureRequestRecord? = null
            var poskoApprovedTte: com.example.model.SignatureRequestRecord? = null
            var kalakApprovedTte: com.example.model.SignatureRequestRecord? = null

            approvedWaybillTteList.forEach { rec ->
                val targetNip = com.example.model.SignatureRequestRecord.normalizeNip(rec.targetSignatory)
                val meta = "${rec.targetSignatoryName} ${rec.targetSignatoryJabatan} ${rec.targetSignatoryRole}".lowercase(Locale.ROOT)
                when {
                    (targetNip.isNotBlank() && targetNip == cleanWhNip) || meta.contains("gudang") || meta.contains("administrasi") -> {
                        if (whApprovedTte == null) whApprovedTte = rec
                    }
                    (targetNip.isNotBlank() && targetNip == cleanTrcNip) || meta.contains("trc") || meta.contains("pengantar") -> {
                        if (trcApprovedTte == null) trcApprovedTte = rec
                    }
                    (targetNip.isNotBlank() && targetNip == cleanPoskoNip) || meta.contains("posko") -> {
                        if (poskoApprovedTte == null) poskoApprovedTte = rec
                    }
                    (targetNip.isNotBlank() && targetNip == cleanKalakNip) || meta.contains("kalak") || meta.contains("kepala pelaksana") || meta.contains("pengawas") || meta.contains("manajer") -> {
                        if (kalakApprovedTte == null) kalakApprovedTte = rec
                    }
                    else -> {
                        if (kalakApprovedTte == null) kalakApprovedTte = rec
                    }
                }
            }

            val qrCaptionPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    textSize = 6.2f
                }
            )

            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Yang Menyerahkan,", c1, y, colSigMaxW, sigSubPaint, 8.0f, 6.2f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Petugas Penyalur / Pengantar,", c2, y, colSigMaxW, sigSubPaint, 8.0f, 6.2f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Yang Menerima di Lokasi,", c3, y, colSigMaxW, sigSubPaint, 8.0f, 6.2f)
            y += 11.5f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "OTORITAS GUDANG BPBD", c1, y, colSigMaxW, sigRolePaint, 8.6f, 6.2f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "TIM REAKSI CEPAT (TRC)", c2, y, colSigMaxW, sigRolePaint, 8.6f, 6.2f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "KOORDINATOR POSKO PENERIMA", c3, y, colSigMaxW, sigRolePaint, 8.6f, 6.0f)

            val waybillPageIdx = (pageNo - 2).coerceAtLeast(0)
            val row1SlotTop = y + 6f
            val row1SlotBottom = (y + 72f) - 10f
            val row1Anchors = listOf(
                Triple(TteSignaturePlacementStandard.SLOT_TOP_LEFT, c1, whApprovedTte),
                Triple(TteSignaturePlacementStandard.SLOT_TOP_MID, c2, trcApprovedTte),
                Triple(TteSignaturePlacementStandard.SLOT_TOP_RIGHT, c3, poskoApprovedTte)
            ).map { (tag, colCenterX, tteRec) ->
                if (tteRec != null) {
                    val verifyUrl = QrCodeGenerator.buildVerifyUrl(tteRec.docId)
                    TteSignaturePlacementStandard.drawQrCenteredInBounds(
                        canvas = canvas,
                        centerXPt = colCenterX,
                        topPt = row1SlotTop,
                        bottomPt = row1SlotBottom,
                        maxWidthPt = colSigMaxW,
                        verifyUrl = verifyUrl,
                        preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_FOUR_COL_PT
                    )
                }
                TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                    slotTag = tag,
                    pageIndex = waybillPageIdx,
                    centerXPt = colCenterX,
                    topPt = row1SlotTop,
                    bottomPt = row1SlotBottom,
                    maxWidthPt = colSigMaxW,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_FOUR_COL_PT
                )
            }
            y += 72f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, team.warehouseOfficer.fullName.uppercase(Locale.getDefault()), c1, y, colSigMaxW, sigNamePaint, 8.8f, 6.0f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, team.trcDeliveryOfficer.fullName.uppercase(Locale.getDefault()), c2, y, colSigMaxW, sigNamePaint, 8.8f, 6.0f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, team.poskoCoordinator.fullName.uppercase(Locale.getDefault()), c3, y, colSigMaxW, sigNamePaint, 8.8f, 6.0f)

            y += 11f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, team.warehouseOfficer.formattedIdLine(), c1, y, colSigMaxW, sigSubPaint, 8.0f, 5.8f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, team.trcDeliveryOfficer.formattedIdLine(), c2, y, colSigMaxW, sigSubPaint, 8.0f, 5.8f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, team.poskoCoordinator.formattedIdLine(), c3, y, colSigMaxW, sigSubPaint, 8.0f, 5.8f)

            y += 9.5f
            val leftNote = team.warehouseOfficer.officialRole.ifBlank { "Administrasi & Gudang" }
            val midNote = team.trcDeliveryOfficer.companionText.ifBlank {
                team.trcDeliveryOfficer.skillsSummary.ifBlank { team.trcDeliveryOfficer.officialRole }
            }
            val rightNote = team.poskoCoordinator.companionText.ifBlank {
                "${primary.poskoCode} • Kec. ${primary.district}"
            }
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, leftNote, c1, y, colSigMaxW, sigSmallNotePaint, 7.0f, 5.4f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, midNote, c2, y, colSigMaxW, sigSmallNotePaint, 7.0f, 5.4f)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, rightNote, c3, y, colSigMaxW, sigSmallNotePaint, 7.0f, 5.4f)

            val kalaksaSigMaxW = (contentWidth * 0.68f).coerceAtLeast(216f)
            val kalaksaGapPt = 76f
            y += 14f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Mengetahui / Mengesahkan Penugasan:", centerX, y, kalaksaSigMaxW, sigSubPaint, 8.4f, 6.4f)
            y += 11.5f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "KEPALA PELAKSANA BPBD KABUPATEN MUKOMUKO", centerX, y, kalaksaSigMaxW, sigRolePaint, 8.8f, 6.4f)
            val row2SlotTop = y + 6f
            val row2SlotBottom = y + kalaksaGapPt - 10f
            val kalaksaAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                slotTag = TteSignaturePlacementStandard.SLOT_CENTER,
                pageIndex = waybillPageIdx,
                centerXPt = centerX,
                topPt = row2SlotTop,
                bottomPt = row2SlotBottom,
                maxWidthPt = kalaksaSigMaxW,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
            )
            kalakApprovedTte?.let { tteRec ->
                val verifyUrl = QrCodeGenerator.buildVerifyUrl(tteRec.docId)
                TteSignaturePlacementStandard.drawQrCenteredInBounds(
                    canvas = canvas,
                    centerXPt = centerX,
                    topPt = kalaksaAnchor.topPt,
                    bottomPt = kalaksaAnchor.bottomPt,
                    maxWidthPt = kalaksaSigMaxW,
                    verifyUrl = verifyUrl,
                    preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
                )
            }
            y += kalaksaGapPt
            val finalKalaksaName = kalakApprovedTte?.targetSignatoryName?.takeIf { it.isNotBlank() } ?: kalaksaName
            val finalKalaksaNip = kalakApprovedTte?.targetSignatory
                ?.let { com.example.model.SignatureRequestRecord.normalizeNip(it) }
                ?.takeIf { it.isNotBlank() } ?: kalaksaNip
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, finalKalaksaName.uppercase(Locale.getDefault()), centerX, y, kalaksaSigMaxW, sigNamePaint, 9.2f, 6.6f)
            y += 11.5f
            PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "NIP. $finalKalaksaNip", centerX, y, kalaksaSigMaxW, sigSubPaint, 8.6f, 6.4f)

            ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
            pdfDocument.finishPage(page)
            activePage = null

            val bos = ByteArrayOutputStream()
            pdfDocument.writeTo(bos)
            val bytes = bos.toByteArray()
            if (bytes.size > 64) {
                return TteSignaturePlacementStandard.appendAnchorsToPdfBytes(bytes, row1Anchors + kalaksaAnchor)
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

        return buildMinimalValidWaybillFallbackPdf(
            requests = requests,
            docSettings = docSettings,
            team = team,
            sptLetterNo = sptLetterNo,
            waybillNo = waybillNo,
            dateStr = todayStr
        )
    }

    private fun buildMinimalValidWaybillFallbackPdf(
        requests: List<com.example.data.repository.TrcLogisticsFollowUpRequest>,
        docSettings: DocumentSettings,
        team: LogisticsDistributionTeam,
        sptLetterNo: String,
        waybillNo: String,
        dateStr: String
    ): ByteArray {
        val itemLines = requests.mapIndexed { idx, req ->
            "0 -14 Td (${idx + 1}. ${req.itemName} | ${req.requestedQuantity} ${req.unit} | ${req.poskoName}) Tj"
        }.joinToString("\n")
        val volLines = team.appointedVolunteers.mapIndexed { idx, v ->
            "0 -14 Td (Relawan ${idx + 1}. ${v.fullName} | ID Relawan: ${v.volunteerId} | ${v.skillsLabel()} | ${v.assignmentRole}) Tj"
        }.joinToString("\n")

        val streamContent = buildString {
            appendLine("BT")
            appendLine("/F1 11 Tf 40 800 Td (${docSettings.kopHeaderLine1}) Tj")
            appendLine("0 -14 Td (${docSettings.kopHeaderLine2}) Tj")
            appendLine("0 -14 Td (SURAT PERINTAH TUGAS & SURAT JALAN DISTRIBUSI LOGISTIK) Tj")
            appendLine("0 -14 Td (Nomor SPT: $sptLetterNo | Surat Jalan: $waybillNo | Tanggal: $dateStr) Tj")
            appendLine("0 -14 Td (Otoritas Gudang: ${team.warehouseOfficer.fullName} | ${team.warehouseOfficer.formattedIdLine()}) Tj")
            appendLine("0 -14 Td (Pengantar TRC: ${team.trcDeliveryOfficer.fullName} | ${team.trcDeliveryOfficer.formattedIdLine()}) Tj")
            appendLine("0 -14 Td (Koordinator Posko: ${team.poskoCoordinator.fullName} | ${team.poskoCoordinator.formattedIdLine()}) Tj")
            appendLine("0 -14 Td (Kalaksa BPBD: ${team.kalaksaName} | NIP. ${team.kalaksaNip}) Tj")
            if (itemLines.isNotBlank()) appendLine(itemLines)
            if (volLines.isNotBlank()) appendLine(volLines)
            appendLine("0 -14 Td (${docSettings.footerText}) Tj")
            append("ET")
        }

        val pdf = buildString {
            appendLine("%PDF-1.4")
            appendLine("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj")
            appendLine("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj")
            appendLine("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >> endobj")
            appendLine("4 0 obj << /Length ${streamContent.length} >>")
            appendLine("stream")
            appendLine(streamContent)
            appendLine("endstream")
            appendLine("endobj")
            appendLine("xref")
            appendLine("0 5")
            appendLine("0000000000 65535 f ")
            appendLine("trailer << /Size 5 /Root 1 0 R >>")
            appendLine("startxref")
            appendLine("0")
            append("%%EOF")
        }
        val cw = (A4_WIDTH - (MARGIN * 2f)) / 3f
        val fallbackAnchors = listOf(
            TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                slotTag = TteSignaturePlacementStandard.SLOT_TOP_LEFT,
                pageIndex = 0,
                centerXPt = MARGIN + cw * 0.5f,
                topPt = 486f,
                bottomPt = 544f,
                maxWidthPt = cw - 10f,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_FOUR_COL_PT
            ),
            TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                slotTag = TteSignaturePlacementStandard.SLOT_TOP_MID,
                pageIndex = 0,
                centerXPt = MARGIN + cw * 1.5f,
                topPt = 486f,
                bottomPt = 544f,
                maxWidthPt = cw - 10f,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_FOUR_COL_PT
            ),
            TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                slotTag = TteSignaturePlacementStandard.SLOT_TOP_RIGHT,
                pageIndex = 0,
                centerXPt = MARGIN + cw * 2.5f,
                topPt = 486f,
                bottomPt = 544f,
                maxWidthPt = cw - 10f,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_FOUR_COL_PT
            ),
            TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                slotTag = TteSignaturePlacementStandard.SLOT_CENTER,
                pageIndex = 0,
                centerXPt = A4_WIDTH / 2f,
                topPt = 612f,
                bottomPt = 674f,
                maxWidthPt = 216f,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
            )
        )
        return TteSignaturePlacementStandard.appendAnchorsToPdfBytes(
            pdfBytes = pdf.toByteArray(Charsets.UTF_8),
            anchors = fallbackAnchors
        )
    }

    private class SptPdfPrintAdapter(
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
                callback.onWriteFailed(e.localizedMessage ?: "Gagal mencetak Surat Tugas")
            }
        }
    }
}
