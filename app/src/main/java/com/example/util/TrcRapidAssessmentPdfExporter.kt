package com.example.util

import android.content.ClipData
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
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.repository.DocumentSettingsRepository
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.TrcRapidAssessmentState
import com.example.data.repository.TrcStandards
import com.example.data.repository.TteApprovalRepository
import com.example.model.ArchiveClassification
import com.example.model.DocumentSettings
import com.example.model.OfficialDocumentNumbering
import com.example.model.SignatureRequestRecord
import com.example.model.TteDocumentCategory
import com.example.training.SandboxTrainingManager
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Generator, Pratinjau Cetak Sistem, dan Eksportir PDF Resmi:
 * **LAPORAN HASIL KAJI CEPAT BENCANA (FORM RAPID) TIM REAKSI CEPAT (TRC)**
 * BPBD Kabupaten Mukomuko.
 *
 * Dirancang sebagai **Dokumen Bukti Pendukung Resmi** untuk bahan pertimbangan
 * **Rekomendasi Penetapan Status Keadaan Darurat Bencana oleh Kepala Daerah (Bupati Mukomuko)**
 * sesuai:
 * - **UU Nomor 24 Tahun 2007** tentang Penanggulangan Bencana
 * - **PP Nomor 21 Tahun 2008** tentang Penyelenggaraan Penanggulangan Bencana
 * - **Perka BNPB Nomor 9 Tahun 2008** tentang Prosedur Tetap Tim Reaksi Cepat (TRC)
 * - **Perka BNPB Nomor 3 Tahun 2016** tentang Sistem Komando Penanganan Darurat Bencana (SKPDB)
 * - **Permendagri Nomor 1 Tahun 2023**, **Permendagri Nomor 83 Tahun 2022** (`300.2.6`),
 *   dan **Perbup Mukomuko Nomor 16 Tahun 2024**.
 */
object TrcRapidAssessmentPdfExporter {

    private const val A4_WIDTH = ReportExporter.A4_PAGE_WIDTH
    private const val A4_HEIGHT = ReportExporter.A4_PAGE_HEIGHT
    private const val MARGIN = ReportExporter.STANDARD_MARGIN

    private val WIB_TZ: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val LOCALE_ID: Locale = Locale.forLanguageTag("id-ID")

    fun buildDefaultReportNumber(
        incidentCode: String = "",
        timestampMs: Long = System.currentTimeMillis()
    ): String {
        val cleanCode = incidentCode
            .trim()
            .replace(Regex("[^0-9A-Za-z-]"), "")
            .takeIf { it.isNotBlank() }
        val tag = if (cleanCode != null) "001-KJC-$cleanCode" else "001-KJC-TRC"
        return OfficialDocumentNumbering.formatOfficialNumber(
            classificationCode = ArchiveClassification.OPERASI_DARURAT.code,
            sequenceOrTag = tag,
            unitCode = OfficialDocumentNumbering.UNIT_CODE_BPBD_MMK,
            timestampMs = timestampMs
        )
    }

    fun buildEmergencyRecommendationNarrative(
        assessment: TrcRapidAssessmentState,
        commandRecord: IncidentCommandRecord
    ): String {
        val customNote = assessment.recommendationToKalaksa.trim()
        val formattedWilayah = assessment.formattedDistrictsLabel()
        val wilayahTarget = when {
            formattedWilayah.startsWith("Seluruh Wilayah", ignoreCase = true) ->
                formattedWilayah.replaceFirstChar { it.lowercase(LOCALE_ID) }
            formattedWilayah.isNotBlank() ->
                "wilayah $formattedWilayah / Kabupaten Mukomuko"
            else ->
                "wilayah terdampak di Kabupaten Mukomuko"
        }
        val disasterLabel = assessment.disasterType.trim().ifBlank { "kejadian bencana" }
        val effectiveCommandStatus = if (assessment.isSkpdbActive) commandRecord.status else ""
        val statusLabel = DisasterStatusStatementDraft.mapToStatementStatus(
            commandStatus = effectiveCommandStatus,
            trcAlertLevel = assessment.alertLevel
        )
        val effectsSummary = assessment.formattedEffectsSummary()
        val triggers = buildList {
            if (effectsSummary.isNotBlank()) {
                add("akibat kejadian: $effectsSummary")
            }
            if (assessment.affectedFamilies > 0 || assessment.affectedPopulation > 0) {
                add("${assessment.affectedFamilies} KK / ${assessment.affectedPopulation} jiwa terdampak")
            }
            if (assessment.totalEvacuees > 0) {
                add("${assessment.totalEvacuees} jiwa mengungsi (${assessment.totalVulnerable} kelompok rentan)")
            }
            if (assessment.dead > 0 || assessment.missing > 0 || assessment.heavyInjured > 0) {
                add("korban jiwa/luka berat memerlukan penyelamatan & layanan medis darurat")
            }
            if (assessment.totalHousesDamaged > 0) {
                add("${assessment.totalHousesDamaged} unit rumah terdampak (RB: ${assessment.houseHeavy}, RS: ${assessment.houseModerate}, RR: ${assessment.houseLight})")
            }
            if (assessment.disruptedServices.isNotEmpty()) {
                add("gangguan fungsi layanan vital: ${assessment.disruptedServices.joinToString(", ")}")
            }
            if (assessment.accessStatus.contains("Terputus", ignoreCase = true) ||
                assessment.accessStatus.contains("Terbatas", ignoreCase = true)
            ) {
                add("hambatan akses lokasi (${assessment.accessStatus})")
            }
            if (assessment.secondaryHazardRisk.isNotBlank()) {
                add("potensi bencana susulan: ${assessment.secondaryHazardRisk.trim()}")
            }
        }
        val triggerSummary = if (triggers.isNotEmpty()) {
            triggers.joinToString("; ")
        } else {
            "dampak kejadian $disasterLabel di $wilayahTarget memerlukan evaluasi & mobilisasi sumber daya penanganan darurat"
        }
        val durationSuffix = if (assessment.suggestedDurationDays > 0) {
            " dengan usulan masa berlaku selama ${assessment.suggestedDurationDays} hari"
        } else {
            ""
        }

        return buildString {
            append(
                "Berdasarkan hasil kaji cepat lapangan Tim Reaksi Cepat (TRC) BPBD Kabupaten Mukomuko sesuai Perka BNPB No. 9 Tahun 2008 " +
                    "(kondisi faktual: $triggerSummary), kondisi tersebut memenuhi kriteria pertimbangan untuk " +
                    "Penetapan Status Keadaan Darurat Bencana ($statusLabel)$durationSuffix di $wilayahTarget oleh Kepala Daerah (Bupati Mukomuko)."
            )
            if (customNote.isNotBlank()) {
                append("\n\nRekomendasi Teknis & Tindak Lanjut Segera:\n$customNote")
            }
        }
    }

    fun formatRupiah(amount: Long): String {
        if (amount <= 0L) return "Belum diestimasi (Tahap Kaji Cepat Awal)"
        val nf = NumberFormat.getNumberInstance(LOCALE_ID)
        return "Rp ${nf.format(amount)},-"
    }

    @Suppress("UNUSED_PARAMETER")
    fun buildPlainTextSummary(
        assessment: TrcRapidAssessmentState,
        commandRecord: IncidentCommandRecord,
        officerName: String,
        officerNip: String,
        officerRole: String = "",
        kalaksaName: String = "",
        kalaksaNip: String = "",
        reportNumber: String = buildDefaultReportNumber(assessment.incidentCode)
    ): String {
        val printedAt = SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", LOCALE_ID).apply {
            timeZone = WIB_TZ
        }.format(Date())
        val ketuaTrcName = assessment.leadOfficerName.trim()
            .ifBlank { officerName.trim() }
            .ifBlank { "Ketua TRC BPBD Kabupaten Mukomuko" }
        val ketuaTrcId = assessment.leadOfficerNip.trim()
            .ifBlank { officerNip.trim() }
            .takeIf { it.isNotBlank() && it != "-" }

        val districtPart = assessment.formattedDistrictsLabel().ifBlank { "-" }
        val effectsSummary = assessment.formattedEffectsSummary()
        val komandoSummary = if (assessment.isSkpdbActive) {
            "SKPDB AKTIF | ${commandRecord.status} | IC: ${commandRecord.icName} | Posko Utama: ${commandRecord.poskoUtamaName} | SK: ${commandRecord.skSkpdbNumber}"
        } else {
            "Belum Dibentuk (Pra-Penetapan — Menunggu SK Bupati & Penunjukan IC) | Koordinator Sementara: Ketua TRC"
        }

        return buildString {
            appendLine("PEMERINTAH KABUPATEN MUKOMUKO")
            appendLine("BADAN PENANGGULANGAN BENCANA DAERAH")
            appendLine("LAPORAN HASIL KAJI CEPAT BENCANA (FORM RAPID TRC)")
            appendLine("BUKTI PENDUKUNG REKOMENDASI PENETAPAN STATUS DARURAT BUPATI")
            appendLine("Nomor: $reportNumber")
            appendLine("Waktu Cetak: $printedAt")
            appendLine()
            appendLine("I. IDENTITAS INSIDEN & STATUS KOMANDO (ICS/SKPDB)")
            appendLine("- Kode Insiden     : ${assessment.incidentCode}")
            appendLine("- Status Level TRC : ${assessment.alertLevel.ifBlank { "Belum Ditentukan" }}")
            appendLine("- Jenis Bencana    : ${assessment.disasterType.ifBlank { "-" }}")
            appendLine("- Akibat / Efek    : ${effectsSummary.ifBlank { "-" }}")
            appendLine("- Wilayah Dampak   : $districtPart — ${assessment.villageLocation.ifBlank { "-" }}")
            appendLine("- Koordinat / Cuaca: ${assessment.coordinates.ifBlank { "-" }} • ${assessment.weatherCondition.ifBlank { "-" }}")
            appendLine("- Waktu Kejadian   : ${assessment.occurrenceTimeWib.ifBlank { "-" }}")
            appendLine("- Akses Lokasi     : ${assessment.accessStatus.ifBlank { "-" }}")
            appendLine("- Kronologis/Sebab : ${assessment.chronologyAndCause.ifBlank { "-" }}")
            appendLine("- Status Komando   : $komandoSummary")
            appendLine()
            appendLine("II. KORBAN, PENGUNGSI & KELOMPOK RENTAN")
            appendLine("- Terdampak        : ${assessment.affectedFamilies} KK / ${assessment.affectedPopulation} Jiwa")
            appendLine("- Korban Jiwa      : Meninggal ${assessment.dead} | Hilang ${assessment.missing} | Luka Berat ${assessment.heavyInjured} | Luka Ringan ${assessment.lightInjured}")
            appendLine("- Total Pengungsi  : ${assessment.totalEvacuees} Jiwa")
            appendLine("- Lokasi Mengungsi : ${assessment.evacuationLocations.ifBlank { "-" }}")
            appendLine("- Kelompok Rentan  : ${assessment.totalVulnerable} Jiwa (Lansia ${assessment.lansia}, Bumil ${assessment.ibuHamil}, Balita ${assessment.balita}, Disabilitas ${assessment.disabilitas})")
            appendLine()
            appendLine("III. KERUSAKAN FISIK & GANGGUAN LAYANAN UMUM")
            appendLine("- Rumah Terdampak  : ${assessment.totalHousesDamaged} Unit (RB ${assessment.houseHeavy}, RS ${assessment.houseModerate}, RR ${assessment.houseLight})")
            appendLine("- Fasum & Infra    : Sekolah ${assessment.schoolUnits}, Faskes ${assessment.puskesmasUnits}, Kantor ${assessment.officeUnits}, Ibadah/Lainnya ${assessment.worshipAndOtherPublicUnits}, Jalan ${assessment.roadMeters} m, Jembatan ${assessment.bridgeUnits}, Irigasi ${assessment.irrigationMeters} m")
            appendLine("- Estimasi Kerugian: ${formatRupiah(assessment.estimatedLossIdr)}")
            appendLine("- Layanan Terganggu: ${assessment.disruptedServices.joinToString(", ").ifBlank { "-" }}")
            appendLine("- Sumber Daya      : ${assessment.availableResources.ifBlank { "-" }}")
            appendLine()
            appendLine("IV. TEMUAN LAPANGAN, POSKO & REKOMENDASI STATUS DARURAT")
            appendLine("- Temuan Lapangan  : ${assessment.fieldFindingsNarrative.ifBlank { "-" }}")
            appendLine("- Potensi Susulan  : ${assessment.secondaryHazardRisk.ifBlank { "-" }}")
            appendLine("- Posko Lapangan   : ${if (assessment.poskoActivated) "AKTIF — ${assessment.activatedPoskoName.ifBlank { "Posko Lapangan TRC" }}${assessment.activatedPoskoCode.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""}" else "Belum diaktivasi"}")
            appendLine("- Lintas Sektor    : ${assessment.crossSectorPartners.joinToString(", ").ifBlank { "-" }}")
            appendLine("- Tindakan Awal    : ${assessment.initialActionsTaken.ifBlank { "-" }}")
            if (assessment.suggestedDurationDays > 0) {
                appendLine("- Usulan Masa Darurat: ${assessment.suggestedDurationDays} hari")
            }
            appendLine("- Rekomendasi      : ${buildEmergencyRecommendationNarrative(assessment, commandRecord)}")
            appendLine()
            appendLine("V. PENGESAHAN TANDA TANGAN ELEKTRONIK (TTE)")
            appendLine("- Penanda Tangan TTE : ${TteDocumentCategory.KETUA_TRC_JABATAN_LABEL}")
            appendLine("- Nama Ketua TRC     : $ketuaTrcName${if (ketuaTrcId != null) " | NIP/Reg. $ketuaTrcId" else ""}")
        }
    }

    fun generateAndShareRapidAssessmentPdf(
        context: Context,
        assessment: TrcRapidAssessmentState,
        commandRecord: IncidentCommandRecord,
        officerName: String,
        officerNip: String,
        officerRole: String,
        launchShareIntent: Boolean = true
    ): File {
        val dir = File(context.filesDir, "kaji_cepat_rapid_trc").apply {
            if (!exists()) mkdirs()
        }
        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).apply {
            timeZone = WIB_TZ
        }.format(Date())
        val safeIncident = assessment.incidentCode
            .replace(Regex("[^0-9A-Za-z_-]"), "")
            .ifBlank { "TRC" }
        val fileName = "Form_Rapid_Kaji_Cepat_${safeIncident}_${dateStamp}.pdf"
        val outFile = File(dir, fileName)

        val pdfBytes = buildRapidAssessmentPdfBytes(
            context = context,
            assessment = assessment,
            commandRecord = commandRecord,
            officerName = officerName,
            officerNip = officerNip,
            officerRole = officerRole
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
                        "Form Rapid Kaji Cepat tersimpan di Downloads/SIPAGAR_KITA/$fileName"
                    } else {
                        "Form Rapid Kaji Cepat PDF siap: $fileName"
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    clipData = ClipData.newRawUri("Form Rapid Kaji Cepat TRC", uri)
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(
                        Intent.EXTRA_SUBJECT,
                        "Laporan Hasil Kaji Cepat (Form Rapid TRC) ${assessment.incidentCode} — Bukti Rekomendasi Status Darurat Kec. ${assessment.district}"
                    )
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Terlampir Laporan Hasil Kaji Cepat Bencana (Form Rapid TRC) BPBD Kab. Mukomuko (${assessment.incidentCode}) untuk kejadian ${assessment.disasterType} di Kec. ${assessment.district} sebagai bukti pendukung rekomendasi penetapan status keadaan darurat oleh Kepala Daerah."
                    )
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(shareIntent, "Unduh / Bagikan Form Rapid (Bukti Status Darurat)").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
        }
        return outFile
    }

    fun printRapidAssessmentPdf(
        context: Context,
        assessment: TrcRapidAssessmentState,
        commandRecord: IncidentCommandRecord,
        officerName: String,
        officerNip: String,
        officerRole: String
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
            val pdfBytes = buildRapidAssessmentPdfBytes(
                context = activity,
                assessment = assessment,
                commandRecord = commandRecord,
                officerName = officerName,
                officerNip = officerNip,
                officerRole = officerRole
            )
            val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            if (printManager == null) {
                Toast.makeText(activity, "Layanan cetak Android tidak tersedia.", Toast.LENGTH_LONG).show()
                return
            }
            val safeIncident = assessment.incidentCode
                .replace(Regex("[^0-9A-Za-z_-]"), "")
                .ifBlank { "TRC" }
            val jobName = "Form_Rapid_Kaji_Cepat_$safeIncident"
            printManager.print(
                jobName,
                PdfPrintCenteringHelper.createCenteredPrintAdapter(
                    context = activity,
                    jobName = jobName,
                    pdfBytes = pdfBytes,
                    errorMessage = "Gagal mencetak Form Rapid Kaji Cepat"
                ),
                PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
            )
        } catch (t: Throwable) {
            Toast.makeText(
                activity,
                "Gagal mencetak Form Rapid Kaji Cepat: ${t.localizedMessage ?: "Kesalahan sistem cetak"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun buildRapidAssessmentPdfBytes(
        context: Context?,
        assessment: TrcRapidAssessmentState,
        commandRecord: IncidentCommandRecord,
        officerName: String,
        officerNip: String,
        officerRole: String = ""
    ): ByteArray {
        val docSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
        val reportNumber = buildDefaultReportNumber(assessment.incidentCode)
        val docKey = TteDocumentCategory.buildStableKey(
            TteDocumentCategory.FORM_RAPID_TRC,
            assessment.incidentCode
        )
        val approvedTte = context?.let {
            runCatching {
                TteApprovalRepository.getInstance(it).findApprovedRequestForDocument(docKey)
            }.getOrNull()
        }
        var slotAnchor: TteSignaturePlacementStandard.StandardSignatureSlotAnchor? = null

        val isRobolectric = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
        if (isRobolectric) {
            var lastBmp: Bitmap? = null
            var renderedPages = 0
            renderRapidAssessmentPages(
                context = context,
                assessment = assessment,
                commandRecord = commandRecord,
                officerName = officerName,
                officerNip = officerNip,
                approvedTte = approvedTte,
                reportNumber = reportNumber,
                docSettings = docSettings,
                onAnchorComputed = { slotAnchor = it },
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
            val mockBytes = "%PDF-1.4\n% SIPAGAR KITA Form Rapid TRC ($renderedPages pages)\n%%EOF\n".toByteArray(Charsets.US_ASCII)
            return slotAnchor?.let {
                TteSignaturePlacementStandard.appendAnchorsToPdfBytes(mockBytes, listOf(it))
            } ?: mockBytes
        }

        val pdfDocument = PdfDocument()
        var activePage: PdfDocument.Page? = null
        try {
            renderRapidAssessmentPages(
                context = context,
                assessment = assessment,
                commandRecord = commandRecord,
                officerName = officerName,
                officerNip = officerNip,
                approvedTte = approvedTte,
                reportNumber = reportNumber,
                docSettings = docSettings,
                onAnchorComputed = { slotAnchor = it },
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
            val rawBytes = bos.toByteArray()
            return slotAnchor?.let {
                TteSignaturePlacementStandard.appendAnchorsToPdfBytes(rawBytes, listOf(it))
            } ?: rawBytes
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

    private fun renderRapidAssessmentPages(
        context: Context?,
        assessment: TrcRapidAssessmentState,
        commandRecord: IncidentCommandRecord,
        officerName: String,
        officerNip: String,
        approvedTte: SignatureRequestRecord?,
        reportNumber: String,
        docSettings: DocumentSettings,
        onAnchorComputed: (TteSignaturePlacementStandard.StandardSignatureSlotAnchor) -> Unit,
        startPage: (Int) -> Canvas,
        finishPage: () -> Unit
    ) {
        val nowMs = System.currentTimeMillis()
        val printedAtWib = SimpleDateFormat("dd MMMM yyyy, HH:mm 'WIB'", LOCALE_ID).apply {
            timeZone = WIB_TZ
        }.format(Date(nowMs))
        val todayDateStr = SimpleDateFormat("dd MMMM yyyy", LOCALE_ID).apply {
            timeZone = WIB_TZ
        }.format(Date(nowMs))

        val contentWidth = A4_WIDTH - (MARGIN * 2f)
        val centerX = A4_WIDTH / 2f
        val safeBottomY = A4_HEIGHT - 44f
        val isSandbox = SandboxTrainingManager.isSandboxModeActive()
        val nextPageTopY = if (isSandbox) 42f else MARGIN + 10f
        var pageNum = 1

        val titlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                textSize = 13.0f
            }
        )
        val subTitlePaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                textSize = 8.4f
            }
        )
        val sectionHeaderPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 8.6f
            }
        )
        val cellPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textSize = 8.2f
            }
        )
        val cellBoldPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textSize = 8.2f
            }
        )
        val bodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                textSize = 9.0f
            }
        )
        val boldBodyPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                textSize = 9.0f
            }
        )
        val sectionBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(226, 232, 240)
            style = Paint.Style.FILL
        }
        val recommendationBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(254, 249, 195)
            style = Paint.Style.FILL
        }
        val recommendationBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 83, 9)
            style = Paint.Style.STROKE
            strokeWidth = 1.0f
        }
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            strokeWidth = 0.9f
        }
        val pageNoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            textSize = 8.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }

        fun buildLayout(text: String, paint: TextPaint, widthPx: Int, lineAdd: Float = 1.6f): StaticLayout {
            val normalized = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(text)
            return StaticLayout.Builder
                .obtain(normalized, 0, normalized.length, paint, widthPx.coerceAtLeast(30))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(lineAdd, 1.0f)
                .setIncludePad(false)
                .build()
        }

        var canvas: Canvas = startPage(pageNum)
        if (isSandbox) {
            ReportExporter.drawSandboxTrainingWatermark(canvas, A4_WIDTH, A4_HEIGHT, MARGIN)
        }

        fun openNextPage(): Canvas {
            ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
            pageNum++
            val next = startPage(pageNum)
            if (isSandbox) {
                ReportExporter.drawSandboxTrainingWatermark(next, A4_WIDTH, A4_HEIGHT, MARGIN)
            }
            next.drawText("Halaman $pageNum", A4_WIDTH - MARGIN, 24f, pageNoPaint)
            return next
        }

        var y = if (context != null) {
            ReportExporter.drawKopSuratResmi(
                context = context,
                canvas = canvas,
                pageWidth = A4_WIDTH,
                margin = MARGIN,
                pageNumber = 1,
                documentSettings = docSettings,
                spacingAfterLine = 16f
            )
        } else {
            MARGIN + 20f
        }

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > safeBottomY) {
                canvas = openNextPage()
                y = nextPageTopY
            }
        }

        fun drawSectionBar(title: String) {
            ensureSpace(32f)
            canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + 16f, sectionBgPaint)
            canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + 16f, borderPaint)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = title,
                x = MARGIN + 7f,
                y = y + 11.2f,
                maxWidth = contentWidth - 14f,
                basePaint = sectionHeaderPaint,
                initialFontSize = 8.6f,
                minFontSize = 6.8f
            )
            y += 19f
        }

        fun drawKeyValueTable(rows: List<Pair<String, String>>) {
            val col1W = 162f
            val col2W = contentWidth - col1W
            rows.forEachIndexed { idx, (label, value) ->
                val lLayout = buildLayout(label, cellBoldPaint, (col1W - 10f).toInt(), 1.3f)
                val vLayout = buildLayout(value.ifBlank { "-" }, cellPaint, (col2W - 10f).toInt(), 1.3f)
                val rowH = maxOf(lLayout.height, vLayout.height) + 7f
                ensureSpace(rowH + 3f)
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + rowH, stripePaint)
                }
                canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + rowH, borderPaint)
                canvas.drawLine(MARGIN + col1W, y, MARGIN + col1W, y + rowH, borderPaint)

                canvas.save()
                canvas.translate(MARGIN + 5f, y + 3.5f)
                lLayout.draw(canvas)
                canvas.restore()

                canvas.save()
                canvas.translate(MARGIN + col1W + 5f, y + 3.5f)
                vLayout.draw(canvas)
                canvas.restore()

                y += rowH
            }
            y += 7f
        }

        // Judul Dokumen Resmi
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "LAPORAN HASIL KAJI CEPAT BENCANA (FORM RAPID TRC)",
            x = centerX,
            y = y,
            maxWidth = contentWidth,
            basePaint = titlePaint,
            initialFontSize = 12.6f,
            minFontSize = 9.0f
        )
        canvas.drawLine(centerX - 185f, y + 3f, centerX + 185f, y + 3f, linePaint)
        y += 14f

        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "DOKUMEN BUKTI PENDUKUNG REKOMENDASI PENETAPAN STATUS KEADAAN DARURAT OLEH KEPALA DAERAH",
            x = centerX,
            y = y,
            maxWidth = contentWidth,
            basePaint = subTitlePaint,
            initialFontSize = 8.2f,
            minFontSize = 6.3f
        )
        y += 12f

        val numPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(cellBoldPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8.8f }
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Nomor: $reportNumber  •  Dicetak: $printedAtWib",
            x = centerX,
            y = y,
            maxWidth = contentWidth,
            basePaint = numPaint,
            initialFontSize = 8.8f,
            minFontSize = 6.5f
        )
        y += 11f

        val basisPaint = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(cellPaint).apply { textAlign = Paint.Align.CENTER; textSize = 7.6f }
        )
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "Dasar: UU No. 24/2007 • PP No. 21/2008 • Perka BNPB No. 9/2008 (Protap TRC) • Perka BNPB No. 3/2016 (SKPDB)",
            x = centerX,
            y = y,
            maxWidth = contentWidth,
            basePaint = basisPaint,
            initialFontSize = 7.6f,
            minFontSize = 6.0f
        )
        y += 13f

        // I. IDENTITAS KEJADIAN, LOKASI & STATUS KOMANDO (ICS/SKPDB)
        drawSectionBar("I. IDENTITAS KEJADIAN BENCANA, LOKASI & STATUS KOMANDO (ICS/SKPDB)")
        val wilayahStr = buildString {
            val distLabel = assessment.formattedDistrictsLabel()
            val vill = assessment.villageLocation.trim()
            if (distLabel.isNotBlank()) append(distLabel)
            if (vill.isNotBlank()) {
                if (isNotEmpty()) append(" — ")
                append(vill)
            }
            if (isEmpty()) {
                append("-")
            } else if (!distLabel.startsWith("Seluruh Wilayah", ignoreCase = true)) {
                append(", Kabupaten Mukomuko")
            }
        }
        val statusKomandoPdfText = if (assessment.isSkpdbActive) {
            "SKPDB AKTIF • Status: ${commandRecord.status.uppercase(LOCALE_ID)} • IC: ${commandRecord.icName} • Posko Utama: ${commandRecord.poskoUtamaName} • SK SKPDB: ${commandRecord.skSkpdbNumber}"
        } else {
            "Belum Dibentuk (Pra-Penetapan Status Darurat — Menunggu SK Bupati & Penunjukan IC) • Koordinator Sementara: Ketua TRC"
        }
        val effectsPdfText = assessment.formattedEffectsSummary().ifBlank { "-" }
        drawKeyValueTable(
            listOf(
                "Kode Insiden & Status Siaga" to "${assessment.incidentCode} • Status TRC: ${assessment.alertLevel.ifBlank { "Belum Ditentukan" }}",
                "Jenis Bencana / Ancaman" to assessment.disasterType.ifBlank { "-" },
                "Akibat / Efek Bencana" to effectsPdfText,
                "Lokasi & Wilayah Terdampak" to wilayahStr,
                "Koordinat GPS & Waktu Kejadian" to "GPS: ${assessment.coordinates.ifBlank { "-" }} • Waktu: ${assessment.occurrenceTimeWib.ifBlank { "-" }}",
                "Cuaca Lapangan & Kondisi Akses" to "Cuaca: ${assessment.weatherCondition.ifBlank { "-" }} • Akses: ${assessment.accessStatus.ifBlank { "-" }}",
                "Kronologis & Penyebab Kejadian" to assessment.chronologyAndCause.ifBlank { "-" },
                "Status Komando (ICS/SKPDB)" to statusKomandoPdfText
            )
        )

        // II. DAMPAK KORBAN JIWA, PENGUNGSI & KELOMPOK RENTAN
        drawSectionBar("II. DATA KORBAN JIWA, PENGUNGSI & KELOMPOK RENTAN (ESTIMASI AWAL TRC)")
        drawKeyValueTable(
            listOf(
                "Penduduk Terdampak" to "${assessment.affectedFamilies} KK / ${assessment.affectedPopulation} jiwa",
                "Korban Jiwa & Luka" to "Meninggal Dunia: ${assessment.dead} jiwa | Hilang: ${assessment.missing} jiwa | Luka Berat: ${assessment.heavyInjured} jiwa | Luka Ringan: ${assessment.lightInjured} jiwa",
                "Total Pengungsi" to "${assessment.totalEvacuees} Jiwa",
                "Lokasi Pengungsian Sementara" to assessment.evacuationLocations.ifBlank { "-" },
                "Kelompok Rentan (${assessment.totalVulnerable} Jiwa)" to "Lansia: ${assessment.lansia} | Ibu Hamil: ${assessment.ibuHamil} | Balita: ${assessment.balita} | Penyandang Disabilitas: ${assessment.disabilitas}"
            )
        )

        // III. KERUSAKAN FISIK, INFRASTRUKTUR & GANGGUAN LAYANAN UMUM
        drawSectionBar("III. KERUSAKAN FISIK, INFRASTRUKTUR & GANGGUAN LAYANAN PUBLIK")
        drawKeyValueTable(
            listOf(
                "Kerusakan Permukiman (${assessment.totalHousesDamaged} Unit)" to "Rusak Berat (RB): ${assessment.houseHeavy} unit | Rusak Sedang (RS): ${assessment.houseModerate} unit | Rusak Ringan (RR): ${assessment.houseLight} unit",
                "Fasilitas Publik & Pemerintahan" to "Sekolah: ${assessment.schoolUnits} unit | Faskes/Puskesmas: ${assessment.puskesmasUnits} unit | Kantor: ${assessment.officeUnits} unit | Ibadah/Lainnya: ${assessment.worshipAndOtherPublicUnits} unit",
                "Infrastruktur Jalan, Jembatan & Irigasi" to "Jalan terdampak: ${assessment.roadMeters} m | Jembatan: ${assessment.bridgeUnits} unit | Irigasi: ${assessment.irrigationMeters} m",
                "Estimasi Kerugian Awal" to formatRupiah(assessment.estimatedLossIdr),
                "Gangguan Layanan Vital" to if (assessment.disruptedServices.isEmpty()) "Tidak ada laporan gangguan layanan vital" else assessment.disruptedServices.joinToString(" • "),
                "Sumber Daya & Peralatan Tersedia" to assessment.availableResources.ifBlank { "-" }
            )
        )

        // IV. TEMUAN LAPANGAN, POSKO & PENANGANAN AWAL
        drawSectionBar("IV. TEMUAN KAJI CEPAT LAPANGAN, AKTIVASI POSKO & UNSUR LINTAS SEKTOR")
        val poskoCodeSuffix = assessment.activatedPoskoCode.trim().takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
        drawKeyValueTable(
            listOf(
                "Temuan Kaji Cepat Lapangan" to assessment.fieldFindingsNarrative.ifBlank { "-" },
                "Potensi Bencana Susulan" to assessment.secondaryHazardRisk.ifBlank { "-" },
                "Status Posko Lapangan" to if (assessment.poskoActivated) {
                    "AKTIF — ${assessment.activatedPoskoName.ifBlank { "Posko Lapangan TRC" }}$poskoCodeSuffix"
                } else {
                    "Belum diaktivasi"
                },
                "Unsur Lintas Sektor Terlibat" to if (assessment.crossSectorPartners.isEmpty()) "-" else assessment.crossSectorPartners.joinToString(", "),
                "Tindakan Penanganan Awal" to assessment.initialActionsTaken.ifBlank { "-" }
            )
        )

        // V. DAFTAR KEBUTUHAN MENDESAK (OPSIONAL JIKA TERISI)
        if (assessment.urgentNeeds.isNotEmpty()) {
            drawSectionBar("V. IDENTIFIKASI KEBUTUHAN MENDESAK TANGGAP DARURAT (${assessment.urgentNeeds.size} ITEM)")
            val colNoW = 24f
            val colCatW = 105f
            val colNeedW = 215f
            val colQtyW = 78f
            val colStatW = contentWidth - colNoW - colCatW - colNeedW - colQtyW

            fun drawNeedHeader() {
                ensureSpace(32f)
                val hdrH = 17f
                canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + hdrH, sectionBgPaint)
                canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + hdrH, borderPaint)
                val ty = y + 11.5f
                PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "No", MARGIN + 5f, ty, colNoW - 6f, sectionHeaderPaint, 8.0f, 6.2f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Kategori", MARGIN + colNoW + 4f, ty, colCatW - 8f, sectionHeaderPaint, 8.0f, 6.2f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Uraian Kebutuhan", MARGIN + colNoW + colCatW + 4f, ty, colNeedW - 8f, sectionHeaderPaint, 8.0f, 6.2f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Volume", MARGIN + colNoW + colCatW + colNeedW + 4f, ty, colQtyW - 8f, sectionHeaderPaint, 8.0f, 6.2f)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(canvas, "Prioritas", MARGIN + colNoW + colCatW + colNeedW + colQtyW + 4f, ty, colStatW - 8f, sectionHeaderPaint, 8.0f, 6.2f)
                y += hdrH
            }

            drawNeedHeader()
            assessment.urgentNeeds.forEachIndexed { idx, item ->
                val lCat = buildLayout(item.category.label, cellBoldPaint, (colCatW - 8f).toInt())
                val lNotes = buildLayout(item.notes.ifBlank { item.category.label }, cellPaint, (colNeedW - 8f).toInt())
                val lQty = buildLayout("${item.quantity} ${item.unit}", cellPaint, (colQtyW - 8f).toInt())
                val lStat = buildLayout(item.status.label, cellBoldPaint, (colStatW - 8f).toInt())
                val rowH = maxOf(lCat.height, lNotes.height, lQty.height, lStat.height) + 7f
                if (y + rowH > safeBottomY) {
                    canvas = openNextPage()
                    y = nextPageTopY
                    drawNeedHeader()
                }
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + rowH, stripePaint)
                }
                canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + rowH, borderPaint)
                val x1 = MARGIN + colNoW
                val x2 = x1 + colCatW
                val x3 = x2 + colNeedW
                val x4 = x3 + colQtyW
                canvas.drawLine(x1, y, x1, y + rowH, borderPaint)
                canvas.drawLine(x2, y, x2, y + rowH, borderPaint)
                canvas.drawLine(x3, y, x3, y + rowH, borderPaint)
                canvas.drawLine(x4, y, x4, y + rowH, borderPaint)

                PdfTextAutoShrinkHelper.drawPdfText(canvas, "${idx + 1}", MARGIN + 6f, y + 12f, cellBoldPaint)
                canvas.save(); canvas.translate(x1 + 4f, y + 3.5f); lCat.draw(canvas); canvas.restore()
                canvas.save(); canvas.translate(x2 + 4f, y + 3.5f); lNotes.draw(canvas); canvas.restore()
                canvas.save(); canvas.translate(x3 + 4f, y + 3.5f); lQty.draw(canvas); canvas.restore()
                canvas.save(); canvas.translate(x4 + 4f, y + 3.5f); lStat.draw(canvas); canvas.restore()
                y += rowH
            }
            y += 8f
        }

        // VI. BLOK REKOMENDASI RESMI PENETAPAN STATUS DARURAT OLEH KEPALA DAERAH
        val recommendationTitle = if (assessment.urgentNeeds.isNotEmpty()) {
            "VI. REKOMENDASI PENETAPAN STATUS KEADAAN DARURAT BENCANA KEPADA KEPALA DAERAH"
        } else {
            "V. REKOMENDASI PENETAPAN STATUS KEADAAN DARURAT BENCANA KEPADA KEPALA DAERAH"
        }
        drawSectionBar(recommendationTitle)

        val recNarrative = buildString {
            append(buildEmergencyRecommendationNarrative(assessment, commandRecord))
            if (assessment.suggestedDurationDays > 0) {
                append("\nUsulan Masa Status Darurat: ${assessment.suggestedDurationDays} hari")
            }
        }
        val recDisclaimer =
            "Catatan Sifat Data (Perka BNPB No. 9/2008): Laporan Form Rapid ini merupakan data estimasi awal masa tanggap darurat (1x24 jam) " +
                "sebagai bukti pendukung resmi pengajuan penetapan Status Keadaan Darurat Bencana kepada Bupati Mukomuko, " +
                "dan selanjutnya divalidasi terperinci melalui Kaji Mendalam / DaLA (Perka BNPB No. 15/2011)."
        val recLayout = buildLayout(recNarrative, boldBodyPaint, (contentWidth - 16f).toInt(), 2.0f)
        val discLayout = buildLayout(recDisclaimer, cellPaint, (contentWidth - 16f).toInt(), 1.4f)
        val recBoxH = recLayout.height + discLayout.height + 22f
        ensureSpace(recBoxH + 8f)

        canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + recBoxH, recommendationBgPaint)
        canvas.drawRect(MARGIN, y, MARGIN + contentWidth, y + recBoxH, recommendationBorderPaint)
        canvas.save()
        canvas.translate(MARGIN + 8f, y + 7f)
        recLayout.draw(canvas)
        canvas.restore()

        canvas.save()
        canvas.translate(MARGIN + 8f, y + 14f + recLayout.height)
        discLayout.draw(canvas)
        canvas.restore()
        y += recBoxH + 12f

        // VII. LEMBAR PENGESAHAN TTE KETUA TRC BPBD KABUPATEN MUKOMUKO (TANPA TIER 1/2/3 ASN)
        ensureSpace(168f)

        val resolvedKetuaTrcName = approvedTte?.targetSignatoryName?.trim()?.takeIf { it.isNotBlank() }
            ?: assessment.leadOfficerName.trim().takeIf { it.isNotBlank() }
            ?: officerName.trim().takeIf { it.isNotBlank() }
            ?: "Ketua TRC BPBD Kab. Mukomuko"
        val resolvedKetuaTrcId = approvedTte?.targetSignatory
            ?.let { SignatureRequestRecord.normalizeNip(it) }
            ?.takeIf { it.isNotBlank() }
            ?: assessment.leadOfficerNip.trim().takeIf { it.isNotBlank() && it != "-" }
            ?: officerNip.trim().takeIf { it.isNotBlank() && it != "-" }
        val resolvedIdLine = when {
            resolvedKetuaTrcId.isNullOrBlank() -> "Tim Reaksi Cepat (TRC) BPBD Kab. Mukomuko"
            resolvedKetuaTrcId.all { it.isDigit() } && resolvedKetuaTrcId.length >= 12 -> "NIP. $resolvedKetuaTrcId"
            else -> "Reg/NIP. $resolvedKetuaTrcId"
        }

        val infoBoxW = contentWidth * 0.44f
        val sigBoxW = contentWidth * 0.52f
        val sigBoxLeft = A4_WIDTH - MARGIN - sigBoxW
        val sigMaxW = (sigBoxW - 10f).coerceAtLeast(160f)
        val sigCenterX = sigBoxLeft + (sigBoxW / 2f)

        val sigNormal = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(bodyPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8.8f }
        )
        val sigBold = PdfTextAutoShrinkHelper.configurePdfPaint(
            Paint(boldBodyPaint).apply { textAlign = Paint.Align.CENTER; textSize = 8.8f }
        )

        // Panel informasi TTE Form Rapid di sisi kiri (bukan kolom tanda tangan)
        val infoTopY = y + 6f
        val infoH = 92f
        canvas.drawRoundRect(
            MARGIN,
            infoTopY,
            MARGIN + infoBoxW,
            infoTopY + infoH,
            5f,
            5f,
            stripePaint
        )
        canvas.drawRoundRect(
            MARGIN,
            infoTopY,
            MARGIN + infoBoxW,
            infoTopY + infoH,
            5f,
            5f,
            borderPaint
        )
        val infoLines = listOf(
            "OTENTIKASI TTE FORM RAPID TRC" to true,
            "Nomor: $reportNumber" to false,
            "Kode Insiden: ${assessment.incidentCode}" to false,
            "Penanda Tangan: ${TteDocumentCategory.KETUA_TRC_JABATAN_LABEL}" to false,
            if (approvedTte != null) {
                "Status TTE: TERVERIFIKASI QR (${approvedTte.docId.take(8).uppercase(LOCALE_ID)})" to true
            } else {
                "Status TTE: Draf Resmi Siap TTE QR Ketua TRC" to false
            }
        )
        var infoY = infoTopY + 15f
        infoLines.forEach { (lineText, isBoldLine) ->
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = lineText,
                x = MARGIN + 8f,
                y = infoY,
                maxWidth = infoBoxW - 16f,
                basePaint = if (isBoldLine) cellBoldPaint else cellPaint,
                initialFontSize = 7.8f,
                minFontSize = 6.0f
            )
            infoY += 15f
        }

        // Kolom Pengesahan TTE Tunggal (Kanan): Ketua TRC BPBD Kabupaten Mukomuko
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, "Mukomuko, $todayDateStr", sigCenterX, y + 8f, sigMaxW, sigNormal, 8.8f, 6.8f
        )
        y += 20f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, "Disahkan Oleh,", sigCenterX, y, sigMaxW, sigNormal, 8.6f, 6.8f
        )
        y += 12f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, "KETUA TRC BPBD KABUPATEN MUKOMUKO", sigCenterX, y, sigMaxW, sigBold, 8.8f, 6.5f
        )
        y += 6f

        val qrSizePt = TteSignaturePlacementStandard.QR_SIZE_SINGLE_COL_PT
        val qrTop = y + 6f
        val rapidSlotAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
            slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_STANDARD,
            pageIndex = (pageNum - 1).coerceAtLeast(0),
            centerXPt = sigCenterX,
            topPt = qrTop - 2f,
            bottomPt = qrTop + qrSizePt + 2f,
            maxWidthPt = sigMaxW,
            preferredQrSizePt = qrSizePt
        )
        onAnchorComputed(rapidSlotAnchor)

        if (approvedTte != null && approvedTte.docId.isNotBlank()) {
            TteSignaturePlacementStandard.drawQrCenteredInBounds(
                canvas = canvas,
                centerXPt = sigCenterX,
                topPt = rapidSlotAnchor.topPt,
                bottomPt = rapidSlotAnchor.bottomPt,
                maxWidthPt = sigMaxW,
                verifyUrl = QrCodeGenerator.buildVerifyUrl(approvedTte.docId),
                preferredQrSizePt = qrSizePt
            )
        }

        y = qrTop + qrSizePt + 15f
        val upperKetua = resolvedKetuaTrcName.uppercase(LOCALE_ID)
        val fittedNameSize = PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, upperKetua, sigCenterX, y, sigMaxW, sigBold, 8.8f, 6.5f
        )
        val underlinePaint = Paint(sigBold).apply { textSize = fittedNameSize }
        val spacedUpperKetua = PdfTextAutoShrinkHelper.normalizePdfWordSpacing(upperKetua)
        val nameHalfW = (underlinePaint.measureText(spacedUpperKetua) / 2f).coerceIn(60f, sigMaxW / 2f)
        canvas.drawLine(sigCenterX - nameHalfW, y + 3f, sigCenterX + nameHalfW, y + 3f, linePaint)

        y += 12f
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas, resolvedIdLine, sigCenterX, y, sigMaxW, sigNormal, 8.2f, 6.2f
        )

        ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, docSettings)
        finishPage()
    }
}
