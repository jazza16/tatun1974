package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.local.AppDatabase
import com.example.data.local.LaporanHarianEntity
import com.example.data.local.LaporanHarianWithLogKomunikasi
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.DocumentSettingsRepository
import com.example.data.repository.TteApprovalRepository
import com.example.model.DocumentSettings
import com.example.model.SignatureRequestRecord
import com.example.model.TteDocumentCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pengelola Arsip Bulanan Otomatis & Pencetakan Fisik Audit untuk Laporan Harian Pusdalops-PB.
 *
 * Aturan bisnis utama:
 * 1. Ketika kalender memasuki tanggal 1 bulan berikutnya (`reportMonth < currentMonth`),
 *    seluruh Laporan Harian bulan lalu yang telah dibuat dan berstatus TTE Sah (`APPROVED`)
 *    otomatis dipisahkan ke dalam folder arsip per bulan (`Arsip_Laporan_Harian/yyyy-MM_Bulan_yyyy/`).
 * 2. Setiap folder bulan arsip otomatis dilengkapi berkas **Cover / Sampul Rekapitulasi Bulanan**
 *    resmi berkop BPBD Mukomuko (`00_COVER_ARSIP_LAPORAN_HARIAN_yyyy-MM.pdf`).
 * 3. Tersedia kompilasi **Bundel PDF Audit Lengkap** (Cover + seluruh Laporan Harian TTE bulan dimaksud)
 *    serta opsi **Cetak Fisik** via `PrintManager` (A4 300 DPI) untuk keperluan pemeriksaan/audit Laporan.
 */
object MonthlyDailyReportArchiveManager {

    private const val PREFS_NAME = "sipagar_monthly_daily_archive_prefs"
    private const val KEY_PREFIX_MATERIALIZED_SIG = "materialized_sig_"
    private const val ARCHIVE_ROOT_FOLDER = "Arsip_Laporan_Harian"
    private const val PUBLIC_DOWNLOADS_SUBFOLDER = "SIPAGAR_KITA/Arsip_Laporan_Harian"
    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842
    private const val MARGIN = 36f
    private val JAKARTA_TZ: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val LOCALE_ID: Locale = Locale("id", "ID")

    private val INDONESIAN_MONTH_NAMES = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    private val MONTH_TOKEN_MAP: Map<String, Int> = mapOf(
        "januari" to 1, "jan" to 1, "january" to 1,
        "februari" to 2, "feb" to 2, "february" to 2,
        "maret" to 3, "mar" to 3, "march" to 3,
        "april" to 4, "apr" to 4,
        "mei" to 5, "may" to 5,
        "juni" to 6, "jun" to 6, "june" to 6,
        "juli" to 7, "jul" to 7, "july" to 7,
        "agustus" to 8, "agu" to 8, "agt" to 8, "aug" to 8, "august" to 8,
        "september" to 9, "sep" to 9, "sept" to 9,
        "oktober" to 10, "okt" to 10, "oct" to 10, "october" to 10,
        "november" to 11, "nov" to 11, "nop" to 11, "nopember" to 11,
        "desember" to 12, "des" to 12, "dec" to 12, "december" to 12
    )

    data class YearMonthKey(
        val year: Int,
        val month: Int
    ) : Comparable<YearMonthKey> {
        init {
            require(month in 1..12) { "Bulan harus antara 1..12, diterima: $month" }
        }

        val formattedKey: String
            get() = String.format(Locale.US, "%04d-%02d", year, month)

        val monthName: String
            get() = INDONESIAN_MONTH_NAMES[month - 1]

        val displayLabel: String
            get() = "$monthName $year"

        val folderName: String
            get() = "${formattedKey}_${monthName}_$year"

        val periodRangeLabel: String
            get() {
                val cal = Calendar.getInstance(JAKARTA_TZ).apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month - 1)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val lastDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                return String.format(Locale.US, "01 %s %04d s.d. %02d %s %04d", monthName, year, lastDay, monthName, year)
            }

        fun nextMonth(): YearMonthKey {
            return if (month == 12) YearMonthKey(year + 1, 1) else YearMonthKey(year, month + 1)
        }

        val rolloverCutoffLabel: String
            get() {
                val next = nextMonth()
                return "01 ${next.monthName} ${next.year}"
            }

        override fun compareTo(other: YearMonthKey): Int {
            return if (year != other.year) year.compareTo(other.year) else month.compareTo(other.month)
        }
    }

    data class MonthlyArchivedDailyReportItem(
        val archiveKey: String,
        val title: String,
        val nomorSurat: String,
        val tanggalLabel: String,
        val yearMonth: YearMonthKey,
        val jenisBencana: String,
        val lokasi: String,
        val pelaporName: String,
        val korbanMeninggal: Int,
        val korbanLuka: Int,
        val isTteSigned: Boolean,
        val tteRecords: List<SignatureRequestRecord>,
        val roomReport: LaporanHarianWithLogKomunikasi? = null,
        val sortTimestampMillis: Long = 0L
    ) {
        val primaryTteRecord: SignatureRequestRecord?
            get() = tteRecords.maxByOrNull { it.approvedAtMillis.takeIf { ts -> ts > 0L } ?: it.timestampMillis }

        val primaryDocId: String
            get() = primaryTteRecord?.docId.orEmpty()

        val signedPdfUrl: String
            get() = tteRecords.firstOrNull { it.signedPdfUrl.isNotBlank() }?.signedPdfUrl
                ?: tteRecords.firstOrNull { it.effectivePreviewPdfUrl.isNotBlank() }?.effectivePreviewPdfUrl.orEmpty()

        val latestApprovedAtMillis: Long
            get() = tteRecords.maxOfOrNull { it.approvedAtMillis.takeIf { ts -> ts > 0L } ?: it.timestampMillis } ?: 0L

        val safeFileStem: String
            get() {
                val cleanDate = tanggalLabel.replace("/", "-").replace(Regex("[^A-Za-z0-9_-]"), "_").take(20)
                val cleanType = jenisBencana.replace(Regex("[^A-Za-z0-9_-]"), "_").take(26).ifBlank { "Laporan" }
                val suffix = primaryDocId.takeLast(6).ifBlank { roomReport?.laporan?.id?.toString() ?: "00" }
                return "${cleanDate}_${cleanType}_$suffix".replace(Regex("_+"), "_")
            }
    }

    data class MonthlyDailyReportFolder(
        val yearMonth: YearMonthKey,
        val isPreviousMonthArchived: Boolean,
        val isCurrentMonth: Boolean,
        val reports: List<MonthlyArchivedDailyReportItem>,
        val localFolderPath: String,
        val publicDownloadsFolderPath: String,
        val coverPdfExists: Boolean,
        val bundlePdfExists: Boolean,
        val lastMaterializedAtMillis: Long
    ) {
        val tteSignedReports: List<MonthlyArchivedDailyReportItem>
            get() = reports.filter { it.isTteSigned }

        val unsignedReports: List<MonthlyArchivedDailyReportItem>
            get() = reports.filter { !it.isTteSigned }

        val pendingOrUnsignedCount: Int
            get() = unsignedReports.size

        val totalKorbanMeninggal: Int
            get() = tteSignedReports.sumOf { it.korbanMeninggal }

        val totalKorbanLuka: Int
            get() = tteSignedReports.sumOf { it.korbanLuka }

        val disasterBreakdown: Map<String, Int>
            get() = tteSignedReports.groupingBy {
                it.jenisBencana.ifBlank { "Kejadian Bencana" }
            }.eachCount()

        val districtBreakdown: List<String>
            get() = tteSignedReports
                .map { PdfGenerator.extractDistrictKeyForTte(it.lokasi) }
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()

        val archiveNomorRekap: String
            get() = "300.2.3/ARSIP-LH/${yearMonth.formattedKey}/BPBD-MMK"

        val coverFileName: String
            get() = "00_COVER_ARSIP_LAPORAN_HARIAN_${yearMonth.formattedKey}.pdf"

        val auditBundleFileName: String
            get() = "00_BUNDEL_AUDIT_LAPORAN_HARIAN_${yearMonth.formattedKey}.pdf"
    }

    data class MonthlyArchiveSnapshot(
        val referenceMonth: YearMonthKey,
        val referenceDateDisplay: String,
        val archivedPreviousMonthFolders: List<MonthlyDailyReportFolder>,
        val currentMonthFolder: MonthlyDailyReportFolder?,
        val newlyRolledOverFolder: MonthlyDailyReportFolder?
    ) {
        val totalArchivedTteReports: Int
            get() = archivedPreviousMonthFolders.sumOf { it.tteSignedReports.size }
    }

    data class FolderMaterializationResult(
        val folderDir: File,
        val coverFile: File,
        val reportFiles: List<File>,
        val bundleFile: File?,
        val publicDownloadPaths: List<String>
    )

    fun yearMonthFromMillis(timeMillis: Long): YearMonthKey {
        val cal = Calendar.getInstance(JAKARTA_TZ).apply {
            timeInMillis = if (timeMillis > 0L) timeMillis else System.currentTimeMillis()
        }
        return YearMonthKey(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1
        )
    }

    /**
     * Mem-parsing string tanggal Indonesia / ISO / slash menjadi [YearMonthKey].
     * Mendukung format `yyyy-MM-dd`, `dd/MM/yyyy`, `dd-MM-yyyy`, `07 Desember 2026`, dst.
     */
    fun parseYearMonthKey(
        vararg dateCandidates: String?,
        fallbackMillis: Long = 0L
    ): YearMonthKey {
        for (rawCandidate in dateCandidates) {
            val raw = rawCandidate?.trim().orEmpty()
            if (raw.isBlank()) continue

            val isoMatch = Regex("\\b(20\\d{2})[-/](0?[1-9]|1[0-2])[-/](0?[1-9]|[12]\\d|3[01])\\b").find(raw)
            if (isoMatch != null) {
                val y = isoMatch.groupValues[1].toIntOrNull()
                val m = isoMatch.groupValues[2].toIntOrNull()
                if (y != null && m != null && m in 1..12) {
                    return YearMonthKey(y, m)
                }
            }

            val dmyMatch = Regex("\\b(0?[1-9]|[12]\\d|3[01])[-/](0?[1-9]|1[0-2])[-/](20\\d{2})\\b").find(raw)
            if (dmyMatch != null) {
                val m = dmyMatch.groupValues[2].toIntOrNull()
                val y = dmyMatch.groupValues[3].toIntOrNull()
                if (y != null && m != null && m in 1..12) {
                    return YearMonthKey(y, m)
                }
            }

            val lower = raw.lowercase(LOCALE_ID)
            val yearMatch = Regex("\\b(20\\d{2})\\b").find(lower)
            if (yearMatch != null) {
                val y = yearMatch.groupValues[1].toIntOrNull()
                val matchedMonth = MONTH_TOKEN_MAP.entries.firstOrNull { (token, _) ->
                    Regex("\\b${Regex.escape(token)}\\b").containsMatchIn(lower)
                }?.value
                if (y != null && matchedMonth != null) {
                    return YearMonthKey(y, matchedMonth)
                }
            }
        }
        return yearMonthFromMillis(if (fallbackMillis > 0L) fallbackMillis else System.currentTimeMillis())
    }

    internal fun parseSortTimestampMillis(
        vararg dateCandidates: String?,
        fallbackMillis: Long = 0L
    ): Long {
        if (fallbackMillis > 0L) return fallbackMillis
        val patterns = listOf("yyyy-MM-dd", "dd/MM/yyyy", "dd-MM-yyyy", "dd MMMM yyyy", "dd MMM yyyy")
        for (rawCandidate in dateCandidates) {
            val raw = rawCandidate?.trim().orEmpty()
            if (raw.isBlank()) continue
            for (pattern in patterns) {
                val parsed = runCatching {
                    SimpleDateFormat(pattern, LOCALE_ID).apply {
                        timeZone = JAKARTA_TZ
                        isLenient = false
                    }.parse(raw)?.time
                }.getOrNull()
                if (parsed != null && parsed > 0L) return parsed
            }
        }
        return 0L
    }

    /**
     * Mengumpulkan seluruh Laporan Harian dari Room & TteApprovalRepository,
     * memisahkan laporan bulan lalu yang telah melewati tanggal 1 bulan berikutnya ke folder bulan masing-masing,
     * serta menandai folder bulan berjalan.
     */
    fun buildArchiveSnapshotFromInputs(
        context: Context,
        roomReports: List<LaporanHarianWithLogKomunikasi>,
        allTteRequests: List<SignatureRequestRecord>,
        referenceTimeMillis: Long = System.currentTimeMillis()
    ): MonthlyArchiveSnapshot {
        val refMonth = yearMonthFromMillis(referenceTimeMillis)
        val refDateDisplay = SimpleDateFormat("dd MMMM yyyy", LOCALE_ID).apply {
            timeZone = JAKARTA_TZ
        }.format(Date(referenceTimeMillis))

        val approvedDailyTte = allTteRequests.filter { rec ->
            rec.isApproved &&
                rec.docId.isNotBlank() &&
                (rec.mailType.equals(TteDocumentCategory.LAPORAN_HARIAN, ignoreCase = true) ||
                    rec.mailType.equals("LAPORAN HARIAN", ignoreCase = true))
        }

        val tteByGroupKey = approvedDailyTte.groupBy { rec ->
            rec.mailId.trim().ifBlank { rec.docId.trim() }
        }

        val consumedTteGroupKeys = LinkedHashSet<String>()
        val items = mutableListOf<MonthlyArchivedDailyReportItem>()

        roomReports.forEach { entry ->
            val lap = entry.laporan
            val candidateKeys = buildCandidateTteKeys(lap)
            val matchedTte = approvedDailyTte.filter { rec ->
                candidateKeys.any { key -> rec.mailId.equals(key, ignoreCase = true) }
            }
            matchedTte.forEach { rec ->
                consumedTteGroupKeys.add(rec.mailId.trim().ifBlank { rec.docId.trim() })
            }

            val latestApprovedTs = matchedTte.maxOfOrNull {
                it.approvedAtMillis.takeIf { ts -> ts > 0L } ?: it.timestampMillis
            } ?: 0L

            val ym = parseYearMonthKey(
                lap.tanggalLaporan,
                lap.tanggalKejadian,
                lap.tanggalSurat,
                matchedTte.firstOrNull()?.tanggal,
                fallbackMillis = latestApprovedTs
            )
            val sortTs = parseSortTimestampMillis(
                lap.tanggalLaporan,
                lap.tanggalKejadian,
                lap.tanggalSurat,
                fallbackMillis = latestApprovedTs
            )
            val primaryRec = matchedTte.firstOrNull()
            val districtLabel = PdfGenerator.extractDistrictKeyForTte(lap.lokasi)
            val displayNomor = primaryRec?.nomorSurat?.ifBlank { null }
                ?: PdfGenerator.resolveOfficialDailyReportNumber(
                    context = context,
                    laporan = lap
                )
            val displayTitle = primaryRec?.docTitle?.ifBlank { null }
                ?: "Laporan Harian • ${lap.jenisBencana.ifBlank { "Kejadian Bencana" }} (Kec. $districtLabel)"

            items.add(
                MonthlyArchivedDailyReportItem(
                    archiveKey = "ROOM_${lap.id}_${candidateKeys.first()}",
                    title = displayTitle,
                    nomorSurat = displayNomor,
                    tanggalLabel = lap.tanggalLaporan.ifBlank { lap.tanggalKejadian.ifBlank { primaryRec?.tanggal.orEmpty() } },
                    yearMonth = ym,
                    jenisBencana = lap.jenisBencana.ifBlank { "Kejadian Bencana" },
                    lokasi = lap.lokasi.ifBlank { "Kab. Mukomuko" },
                    pelaporName = lap.operatorCanonicalName,
                    korbanMeninggal = lap.korbanMeninggal,
                    korbanLuka = lap.korbanLuka,
                    isTteSigned = matchedTte.isNotEmpty(),
                    tteRecords = matchedTte,
                    roomReport = entry,
                    sortTimestampMillis = sortTs
                )
            )
        }

        // Tambahkan dokumen LAPORAN_HARIAN yang sudah TTE di cloud/repositori tetapi belum ada di Room lokal
        tteByGroupKey.forEach { (groupKey, groupRecords) ->
            if (groupKey in consumedTteGroupKeys) return@forEach
            val primary = groupRecords.maxByOrNull {
                it.approvedAtMillis.takeIf { ts -> ts > 0L } ?: it.timestampMillis
            } ?: return@forEach

            val fallbackTs = primary.approvedAtMillis.takeIf { it > 0L } ?: primary.timestampMillis
            val ym = parseYearMonthKey(
                primary.tanggal,
                primary.docTitle,
                primary.perihal,
                fallbackMillis = fallbackTs
            )
            val parsedDisaster = primary.docTitle
                .substringAfter("•", primary.perihal)
                .substringBefore("(")
                .trim()
                .ifBlank { "Laporan Harian TTE" }
            val parsedLocation = Regex("\\((Kec\\.[^)]+)\\)", RegexOption.IGNORE_CASE)
                .find(primary.docTitle)?.groupValues?.getOrNull(1)
                ?: primary.pengirimTujuan.ifBlank { "Kab. Mukomuko" }

            items.add(
                MonthlyArchivedDailyReportItem(
                    archiveKey = "TTE_$groupKey",
                    title = primary.docTitle.ifBlank { primary.perihal.ifBlank { "Laporan Harian Pusdalops-PB" } },
                    nomorSurat = primary.nomorSurat.ifBlank { "ARSIP-TTE-${primary.docId.takeLast(6)}" },
                    tanggalLabel = primary.tanggal.ifBlank {
                        SimpleDateFormat("dd/MM/yyyy", LOCALE_ID).apply { timeZone = JAKARTA_TZ }.format(Date(fallbackTs))
                    },
                    yearMonth = ym,
                    jenisBencana = parsedDisaster,
                    lokasi = parsedLocation,
                    pelaporName = primary.requestedByName.ifBlank { "Petugas Pusdalops-PB" },
                    korbanMeninggal = 0,
                    korbanLuka = 0,
                    isTteSigned = true,
                    tteRecords = groupRecords,
                    roomReport = null,
                    sortTimestampMillis = fallbackTs
                )
            )
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val groupedByMonth = items.groupBy { it.yearMonth }

        val folders = groupedByMonth.entries
            .sortedByDescending { it.key }
            .map { (ym, monthItems) ->
                val isArchived = ym < refMonth
                val isCurrent = ym == refMonth
                val sortedItems = monthItems.sortedByDescending { it.sortTimestampMillis }
                val folderDir = getLocalMonthlyFolder(context, ym)
                val coverFile = File(folderDir, "00_COVER_ARSIP_LAPORAN_HARIAN_${ym.formattedKey}.pdf")
                val bundleFile = File(folderDir, "00_BUNDEL_AUDIT_LAPORAN_HARIAN_${ym.formattedKey}.pdf")
                val lastSyncedTs = prefs.getLong("${KEY_PREFIX_MATERIALIZED_SIG}ts_${ym.formattedKey}", 0L)

                MonthlyDailyReportFolder(
                    yearMonth = ym,
                    isPreviousMonthArchived = isArchived,
                    isCurrentMonth = isCurrent,
                    reports = sortedItems,
                    localFolderPath = folderDir.absolutePath,
                    publicDownloadsFolderPath = "Download/$PUBLIC_DOWNLOADS_SUBFOLDER/${ym.folderName}",
                    coverPdfExists = coverFile.exists() && coverFile.length() > 0L,
                    bundlePdfExists = bundleFile.exists() && bundleFile.length() > 0L,
                    lastMaterializedAtMillis = lastSyncedTs
                )
            }

        val archivedPrevious = folders.filter { it.isPreviousMonthArchived }
        val prevCalendarMonth = if (refMonth.month == 1) {
            YearMonthKey(refMonth.year - 1, 12)
        } else {
            YearMonthKey(refMonth.year, refMonth.month - 1)
        }
        val currentFolder = folders.firstOrNull { it.isCurrentMonth } ?: run {
            val folderDir = getLocalMonthlyFolder(context, refMonth)
            val coverFile = File(folderDir, "00_COVER_ARSIP_LAPORAN_HARIAN_${refMonth.formattedKey}.pdf")
            val bundleFile = File(folderDir, "00_BUNDEL_AUDIT_LAPORAN_HARIAN_${refMonth.formattedKey}.pdf")
            val lastSyncedTs = prefs.getLong("${KEY_PREFIX_MATERIALIZED_SIG}ts_${refMonth.formattedKey}", 0L)
            MonthlyDailyReportFolder(
                yearMonth = refMonth,
                isPreviousMonthArchived = false,
                isCurrentMonth = true,
                reports = emptyList(),
                localFolderPath = folderDir.absolutePath,
                publicDownloadsFolderPath = "Download/$PUBLIC_DOWNLOADS_SUBFOLDER/${refMonth.folderName}",
                coverPdfExists = coverFile.exists() && coverFile.length() > 0L,
                bundlePdfExists = bundleFile.exists() && bundleFile.length() > 0L,
                lastMaterializedAtMillis = lastSyncedTs
            )
        }
        val newlyRolled = archivedPrevious.firstOrNull {
            it.yearMonth == prevCalendarMonth && it.tteSignedReports.isNotEmpty()
        } ?: archivedPrevious.firstOrNull { it.tteSignedReports.isNotEmpty() }

        return MonthlyArchiveSnapshot(
            referenceMonth = refMonth,
            referenceDateDisplay = refDateDisplay,
            archivedPreviousMonthFolders = archivedPrevious,
            currentMonthFolder = currentFolder,
            newlyRolledOverFolder = newlyRolled
        )
    }

    /**
     * Menyediakan folder contoh pratinjau visual Sampul (Cover) & Bundel Audit Bulan Lalu
     * apabila basis data lokal belum memiliki Laporan Harian ber-TTE pada bulan sebelumnya,
     * sehingga pimpinan/petugas tetap dapat memeriksa tata letak fisik Cover & Lembar Audit A4.
     */
    fun buildSampleInspectionFolder(
        context: Context,
        referenceMonth: YearMonthKey = yearMonthFromMillis(System.currentTimeMillis())
    ): MonthlyDailyReportFolder {
        val sampleMonth = if (referenceMonth.month == 1) {
            YearMonthKey(referenceMonth.year - 1, 12)
        } else {
            YearMonthKey(referenceMonth.year, referenceMonth.month - 1)
        }
        val romanMonths = arrayOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII")
        val roman = romanMonths[(sampleMonth.month - 1).coerceIn(0, 11)]
        val sampleTte1 = SignatureRequestRecord(
            id = "sample-tte-01",
            docId = "TTE-LH-${sampleMonth.formattedKey}-001",
            docTitle = "Laporan Harian • Banjir Luapan Sungai (Kec. Kota Mukomuko)",
            mailId = "LAPORAN_HARIAN_SAMPLE_01",
            mailType = TteDocumentCategory.LAPORAN_HARIAN,
            nomorSurat = "300.2.3/001/PUSDALOPS/BPBD-MMK/$roman/${sampleMonth.year}",
            tanggal = "12 ${sampleMonth.monthName} ${sampleMonth.year}",
            targetSignatoryName = "HITATUN ARAZAK",
            requestedByName = "YUDHA SOFRIANTO, S.A.P.",
            status = "APPROVED",
            approvedAtMillis = System.currentTimeMillis() - 86_400_000L
        )
        val sampleTte2 = SignatureRequestRecord(
            id = "sample-tte-02",
            docId = "TTE-LH-${sampleMonth.formattedKey}-002",
            docTitle = "Laporan Harian • Cuaca Ekstrem & Angin Kencang (Kec. Ipuh)",
            mailId = "LAPORAN_HARIAN_SAMPLE_02",
            mailType = TteDocumentCategory.LAPORAN_HARIAN,
            nomorSurat = "300.2.3/002/PUSDALOPS/BPBD-MMK/$roman/${sampleMonth.year}",
            tanggal = "24 ${sampleMonth.monthName} ${sampleMonth.year}",
            targetSignatoryName = "HITATUN ARAZAK",
            requestedByName = "AINUN MARDIATI.S.Pd.SD",
            status = "APPROVED",
            approvedAtMillis = System.currentTimeMillis() - 43_200_000L
        )
        val sampleItems = listOf(
            MonthlyArchivedDailyReportItem(
                archiveKey = "SAMPLE_01",
                title = sampleTte1.docTitle,
                nomorSurat = sampleTte1.nomorSurat,
                tanggalLabel = sampleTte1.tanggal,
                yearMonth = sampleMonth,
                jenisBencana = "Banjir Luapan Sungai",
                lokasi = "Kec. Kota Mukomuko",
                pelaporName = "YUDHA SOFRIANTO, S.A.P.",
                korbanMeninggal = 0,
                korbanLuka = 1,
                isTteSigned = true,
                tteRecords = listOf(sampleTte1),
                roomReport = null,
                sortTimestampMillis = sampleTte1.approvedAtMillis
            ),
            MonthlyArchivedDailyReportItem(
                archiveKey = "SAMPLE_02",
                title = sampleTte2.docTitle,
                nomorSurat = sampleTte2.nomorSurat,
                tanggalLabel = sampleTte2.tanggal,
                yearMonth = sampleMonth,
                jenisBencana = "Cuaca Ekstrem & Angin Kencang",
                lokasi = "Kec. Ipuh",
                pelaporName = "AINUN MARDIATI.S.Pd.SD",
                korbanMeninggal = 0,
                korbanLuka = 0,
                isTteSigned = true,
                tteRecords = listOf(sampleTte2),
                roomReport = null,
                sortTimestampMillis = sampleTte2.approvedAtMillis
            )
        )
        val folderDir = getLocalMonthlyFolder(context, sampleMonth)
        return MonthlyDailyReportFolder(
            yearMonth = sampleMonth,
            isPreviousMonthArchived = true,
            isCurrentMonth = false,
            reports = sampleItems,
            localFolderPath = folderDir.absolutePath,
            publicDownloadsFolderPath = "Download/$PUBLIC_DOWNLOADS_SUBFOLDER/${sampleMonth.folderName}",
            coverPdfExists = false,
            bundlePdfExists = false,
            lastMaterializedAtMillis = 0L
        )
    }

    suspend fun loadArchiveSnapshot(
        context: Context,
        referenceTimeMillis: Long = System.currentTimeMillis()
    ): MonthlyArchiveSnapshot = withContext(Dispatchers.IO) {
        val db = AppDatabase.getInstance(context)
        val roomSnapshot = runCatching {
            db.laporanHarianDao().getAllLaporanHarianSync().map { lap ->
                LaporanHarianWithLogKomunikasi(
                    laporan = lap,
                    logs = db.laporanHarianDao().getLogsForLaporanSync(lap.id),
                    logistik = db.laporanHarianDao().getLogistikForLaporanSync(lap.id)
                )
            }
        }.getOrElse { emptyList() }
        val tteRequests = runCatching {
            TteApprovalRepository.getInstance(context).allRequests.value
        }.getOrElse { emptyList() }

        buildArchiveSnapshotFromInputs(
            context = context,
            roomReports = roomSnapshot,
            allTteRequests = tteRequests,
            referenceTimeMillis = referenceTimeMillis
        )
    }

    /**
     * Memeriksa perpindahan bulan (mulai tanggal 1 bulan berikutnya) secara otomatis.
     * Jika ditemukan folder bulan lalu yang memiliki Laporan Harian bertanda tangan TTE
     * dan belum dibuatkan folder/Cover atau ada pembaruan TTE baru, folder beserta Cover PDF
     * otomatis disusun di penyimpanan aplikasi (dan disinkronkan ke folder Downloads).
     */
    suspend fun runAutoRolloverIfNeeded(
        context: Context,
        referenceTimeMillis: Long = System.currentTimeMillis()
    ): MonthlyArchiveSnapshot = withContext(Dispatchers.IO) {
        val initialSnapshot = loadArchiveSnapshot(context, referenceTimeMillis)
        val isOfficialOfficer = OfficerAuthManager(context).isOfficerLoggedIn()
        if (!isOfficialOfficer) return@withContext initialSnapshot

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        var anyMaterialized = false

        initialSnapshot.archivedPreviousMonthFolders.forEach { folder ->
            val signed = folder.tteSignedReports
            if (signed.isEmpty()) return@forEach

            val expectedSig = buildMaterializationSignature(signed)
            val savedSig = prefs.getString("${KEY_PREFIX_MATERIALIZED_SIG}${folder.yearMonth.formattedKey}", null)
            val coverFile = File(getLocalMonthlyFolder(context, folder.yearMonth), folder.coverFileName)

            if (savedSig != expectedSig || !coverFile.exists() || coverFile.length() <= 0L) {
                runCatching {
                    materializeMonthlyFolder(
                        context = context,
                        folder = folder,
                        includeAuditBundle = false,
                        alsoExportToPublicDownloads = true
                    )
                    anyMaterialized = true
                }
            }
        }

        if (anyMaterialized) {
            loadArchiveSnapshot(context, referenceTimeMillis)
        } else {
            initialSnapshot
        }
    }

    fun getLocalMonthlyFolder(context: Context, yearMonth: YearMonthKey): File {
        return File(File(context.filesDir, ARCHIVE_ROOT_FOLDER), yearMonth.folderName).apply {
            if (!exists()) mkdirs()
        }
    }

    private fun buildMaterializationSignature(items: List<MonthlyArchivedDailyReportItem>): String {
        val latestTs = items.maxOfOrNull { it.latestApprovedAtMillis } ?: 0L
        val idsPart = items.map { it.primaryDocId }.sorted().joinToString(",")
        return "${items.size}|$latestTs|$idsPart"
    }

    private fun buildCandidateTteKeys(laporan: LaporanHarianEntity): Set<String> {
        val set = LinkedHashSet<String>()
        set.add(PdfGenerator.buildLaporanTteDocumentKey(laporan))
        val typePart = laporan.jenisBencana.trim().ifBlank { "BENCANA" }
        val districtPart = PdfGenerator.extractDistrictKeyForTte(laporan.lokasi)
        listOf(laporan.tanggalLaporan, laporan.tanggalKejadian, laporan.tanggalSurat)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { d ->
                set.add(
                    TteDocumentCategory.buildStableKey(
                        TteDocumentCategory.LAPORAN_HARIAN,
                        "${d}_${typePart}_${districtPart}"
                    )
                )
            }
        return set
    }

    /**
     * Menghasilkan PDF **Cover / Sampul Rekapitulasi Bulanan** resmi berkop BPBD Mukomuko.
     */
    fun generateMonthlyCoverPdfBytes(
        context: Context,
        folder: MonthlyDailyReportFolder,
        documentSettings: DocumentSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context),
        isOfficialSessionOverride: Boolean? = null
    ): ByteArray {
        return try {
            val pdfDocument = PdfDocument()
            var activePage: PdfDocument.Page? = null
            try {
                renderMonthlyCoverPages(
                    context = context,
                    folder = folder,
                    documentSettings = documentSettings,
                    isOfficialSessionOverride = isOfficialSessionOverride,
                    startPage = { pageNum ->
                        val info = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, pageNum).create()
                        val page = pdfDocument.startPage(info)
                        activePage = page
                        page.canvas
                    },
                    finishPage = {
                        activePage?.let { pdfDocument.finishPage(it) }
                        activePage = null
                    }
                )
                val outBytes = ByteArrayOutputStream().use { out ->
                    pdfDocument.writeTo(out)
                    out.toByteArray()
                }
                if (outBytes.size > 64) outBytes else buildMinimalCoverPdfFallback(folder)
            } finally {
                activePage?.let { runCatching { pdfDocument.finishPage(it) } }
                runCatching { pdfDocument.close() }
            }
        } catch (_: Throwable) {
            buildMinimalCoverPdfFallback(folder)
        }
    }

    private fun buildMinimalCoverPdfFallback(folder: MonthlyDailyReportFolder): ByteArray {
        val summaryLine = "SAMPUL ARSIP BULANAN ${folder.yearMonth.displayLabel.uppercase(LOCALE_ID)} - ${folder.tteSignedReports.size} TTE"
        return buildMinimalTextPdf(
            listOf(
                DocumentSettings.DEFAULT_KOP_LINE_1,
                DocumentSettings.DEFAULT_KOP_LINE_2,
                summaryLine,
                "Folder: $ARCHIVE_ROOT_FOLDER/${folder.yearMonth.folderName}",
                "Nomor Rekap: ${folder.archiveNomorRekap}"
            )
        )
    }

    private fun buildMinimalTextPdf(lines: List<String>): ByteArray {
        val escapedLines = lines.map {
            it.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
        }
        val textOps = buildString {
            append("BT /F1 11 Tf 36 800 Td ")
            escapedLines.forEachIndexed { idx, line ->
                if (idx > 0) append("0 -16 Td ")
                append("($line) Tj ")
            }
            append("ET")
        }
        return buildString {
            append("%PDF-1.4\n")
            append("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n")
            append("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n")
            append("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R >> endobj\n")
            append("4 0 obj << /Length ${textOps.length} >> stream\n$textOps\nendstream endobj\n")
            append("trailer << /Root 1 0 R >>\n")
            append("%%EOF\n")
        }.toByteArray(Charsets.UTF_8)
    }

    /**
     * Menggambar Cover Bulanan ke abstraksi halaman Canvas sehingga dapat diuji deterministik pada unit test
     * maupun dirender ke `PdfDocument` A4.
     */
    internal fun renderMonthlyCoverPages(
        context: Context,
        folder: MonthlyDailyReportFolder,
        documentSettings: DocumentSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context),
        isOfficialSessionOverride: Boolean? = null,
        startPage: (pageNumber: Int) -> Canvas,
        finishPage: (pageNumber: Int) -> Unit
    ) {
        val settings = documentSettings.clamped()
        val isOfficialSession = isOfficialSessionOverride
            ?: DocumentSettingsRepository.isOfficialOfficerSessionActive(context)
        val contentWidth = A4_WIDTH - (MARGIN * 2f)
        val bottomSafeY = A4_HEIGHT - 44f
        val signedItems = folder.tteSignedReports

        var pageNum = 1
        var canvas = startPage(pageNum)

        var y = ReportExporter.drawKopSuratResmi(
            context = context,
            canvas = canvas,
            pageWidth = A4_WIDTH,
            margin = MARGIN,
            pageNumber = 1,
            documentSettings = settings,
            spacingAfterLine = 16f
        )

        // 1. Kotak Banner Cover Utama
        val bannerHeight = 82f
        val bannerRect = RectF(MARGIN, y, A4_WIDTH - MARGIN, y + bannerHeight)
        val bannerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(241, 245, 249)
            style = Paint.Style.FILL
        }
        val bannerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val bannerAccentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(22, 163, 74)
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(bannerRect, 6f, 6f, bannerFillPaint)
        canvas.drawRoundRect(bannerRect, 6f, 6f, bannerBorderPaint)
        canvas.drawRect(MARGIN, y, MARGIN + 6f, y + bannerHeight, bannerAccentPaint)

        val bannerKickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bannerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bannerMonthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 15.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val centerX = A4_WIDTH / 2f
        canvas.drawText("SAMPUL ARSIP BULANAN • BUNDEL AUDIT PEMERIKSAAN", centerX, y + 20f, bannerKickerPaint)
        PdfTextAutoShrinkHelper.drawAutoShrinkText(
            canvas = canvas,
            text = "ARSIP LAPORAN HARIAN PUSDALOPS-PB (TTE SAH)",
            x = centerX,
            y = y + 41f,
            maxWidth = contentWidth - 28f,
            basePaint = bannerTitlePaint,
            initialFontSize = 14.5f,
            minFontSize = 10f
        )
        canvas.drawText("PERIODE BULAN ${folder.yearMonth.displayLabel.uppercase(LOCALE_ID)}", centerX, y + 66f, bannerMonthPaint)
        y += bannerHeight + 14f

        // 2. Kotak Metadata Arsip Resmi
        val metaRows = listOf(
            "Nomor Rekapitulasi Arsip" to folder.archiveNomorRekap,
            "Nama Folder Arsip" to "$ARCHIVE_ROOT_FOLDER/${folder.yearMonth.folderName}",
            "Rentang Periode Laporan" to folder.yearMonth.periodRangeLabel,
            "Aturan Pemisahan Otomatis" to "Terpisah otomatis mulai ${folder.yearMonth.rolloverCutoffLabel} (Tanggal 1 Bulan Berikutnya)",
            "Status Pengesahan TTE" to "${signedItems.size} Dokumen TTE Sah dari ${folder.reports.size} Laporan Terdaftar",
            "Dicetak Untuk Keperluan" to "Arsip Digital Bulanan & Audit Fisik Laporan Kebencanaan"
        )
        val metaLineHeight = 16f
        val metaBoxHeight = (metaRows.size * metaLineHeight) + 14f
        val metaBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val metaBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val metaRect = RectF(MARGIN, y, A4_WIDTH - MARGIN, y + metaBoxHeight)
        canvas.drawRoundRect(metaRect, 4f, 4f, metaBgPaint)
        canvas.drawRoundRect(metaRect, 4f, 4f, metaBorderPaint)

        val metaLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        var metaY = y + 18f
        val valStartX = MARGIN + 158f
        metaRows.forEach { (label, value) ->
            canvas.drawText(label, MARGIN + 10f, metaY, metaLabelPaint)
            canvas.drawText(":", valStartX - 8f, metaY, metaLabelPaint)
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = value,
                x = valStartX,
                y = metaY,
                maxWidth = (A4_WIDTH - MARGIN - 10f) - valStartX,
                basePaint = metaValPaint,
                initialFontSize = 8.8f,
                minFontSize = 6.8f
            )
            metaY += metaLineHeight
        }
        y += metaBoxHeight + 12f

        // 3. Kartu Ringkasan Statistik Bulan Dimaksud (4 Kolom Sejajar)
        val kpiGap = 8f
        val kpiWidth = (contentWidth - (kpiGap * 3f)) / 4f
        val kpiHeight = 48f
        val kpiCards = listOf(
            Triple("DOKUMEN TTE SAH", "${signedItems.size}", Color.rgb(22, 163, 74)),
            Triple("TOTAL LAPORAN", "${folder.reports.size}", Color.rgb(3, 105, 161)),
            Triple("KORBAN JIWA (MD/LUKA)", "${folder.totalKorbanMeninggal} / ${folder.totalKorbanLuka}", Color.rgb(185, 28, 28)),
            Triple("KECAMATAN TERCATAT", "${folder.districtBreakdown.size}", Color.rgb(124, 58, 237))
        )
        val kpiTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val kpiValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        kpiCards.forEachIndexed { idx, (label, value, accentColor) ->
            val left = MARGIN + idx * (kpiWidth + kpiGap)
            val cardRect = RectF(left, y, left + kpiWidth, y + kpiHeight)
            val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }
            val cardStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColor
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRoundRect(cardRect, 4f, 4f, cardFill)
            canvas.drawRoundRect(cardRect, 4f, 4f, cardStroke)
            canvas.drawText(label, left + kpiWidth / 2f, y + 15f, kpiTitlePaint)
            kpiValuePaint.color = Color.BLACK
            canvas.drawText(value, left + kpiWidth / 2f, y + 36f, kpiValuePaint)
        }
        y += kpiHeight + 14f

        // 4. Rekap Jenis Kejadian
        val breakdownText = if (folder.disasterBreakdown.isEmpty()) {
            "Belum ada laporan TTE pada periode ini."
        } else {
            folder.disasterBreakdown.entries.joinToString("  •  ") { "${it.key}: ${it.value}" }
        }
        val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("RINGKASAN KEJADIAN & DAFTAR INDEKS DOKUMEN TTE", MARGIN, y, sectionTitlePaint)
        y += 12f
        val summaryLinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.2f
        }
        val fullSummaryText = "Rincian Jenis Bencana: $breakdownText"
        val summaryLayout = StaticLayout.Builder
            .obtain(fullSummaryText, 0, fullSummaryText.length, summaryLinePaint, contentWidth.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.0f)
            .build()
        canvas.save()
        canvas.translate(MARGIN, y)
        summaryLayout.draw(canvas)
        canvas.restore()
        y += summaryLayout.height + 8f

        // 5. Tabel Indeks Laporan Harian TTE (Dengan Auto-Pagination)
        val colNoW = 26f
        val colDateW = 68f
        val colTteW = 148f
        val colDetailW = contentWidth - colNoW - colDateW - colTteW

        fun drawTableHeader(startY: Float): Float {
            val headerH = 22f
            val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(226, 232, 240)
                style = Paint.Style.FILL
            }
            val hBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(148, 163, 184)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            val hText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawRect(MARGIN, startY, A4_WIDTH - MARGIN, startY + headerH, hPaint)
            canvas.drawRect(MARGIN, startY, A4_WIDTH - MARGIN, startY + headerH, hBorderPaint)
            canvas.drawText("No", MARGIN + 6f, startY + 14f, hText)
            canvas.drawText("Tanggal", MARGIN + colNoW + 4f, startY + 14f, hText)
            canvas.drawText("Nomor Dokumen, Kejadian & Lokasi", MARGIN + colNoW + colDateW + 4f, startY + 14f, hText)
            canvas.drawText("Verifikasi TTE & Pejabat", MARGIN + colNoW + colDateW + colDetailW + 4f, startY + 14f, hText)
            return startY + headerH
        }

        y = drawTableHeader(y)

        val cellBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.6f
        }
        val rowStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }

        if (signedItems.isEmpty()) {
            val emptyRowH = 28f
            canvas.drawRect(MARGIN, y, A4_WIDTH - MARGIN, y + emptyRowH, cellBorderPaint)
            canvas.drawText(
                "Belum ada Laporan Harian berstatus TTE Sah (APPROVED) pada bulan ${folder.yearMonth.displayLabel}.",
                MARGIN + 10f,
                y + 17f,
                cellTextPaint
            )
            y += emptyRowH
        } else {
            signedItems.forEachIndexed { index, item ->
                val detailText = "${item.nomorSurat}\n${item.jenisBencana} • ${item.lokasi}"
                val signatoryLabel = if (isOfficialSession) {
                    item.primaryTteRecord?.targetSignatoryName?.takeIf { it.isNotBlank() }
                        ?: item.pelaporName
                } else {
                    "Pejabat Berwenang BPBD (Dilindungi Mode Warga)"
                }
                val tteText = "ID: ${item.primaryDocId.take(18)}\n$signatoryLabel"

                val detailLayout = StaticLayout.Builder
                    .obtain(detailText, 0, detailText.length, cellTextPaint, (colDetailW - 8f).toInt())
                    .setLineSpacing(1.5f, 1.0f)
                    .build()
                val tteLayout = StaticLayout.Builder
                    .obtain(tteText, 0, tteText.length, cellTextPaint, (colTteW - 8f).toInt())
                    .setLineSpacing(1.5f, 1.0f)
                    .build()

                val rowH = maxOf(detailLayout.height, tteLayout.height).toFloat() + 10f

                if (y + rowH > bottomSafeY - 12f) {
                    ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, settings)
                    finishPage(pageNum)
                    pageNum += 1
                    canvas = startPage(pageNum)
                    y = MARGIN + 8f
                    canvas.drawText(
                        "LANJUTAN INDEKS ARSIP BULANAN • ${folder.yearMonth.displayLabel.uppercase(LOCALE_ID)} (Hal. $pageNum)",
                        MARGIN,
                        y,
                        sectionTitlePaint
                    )
                    y += 10f
                    y = drawTableHeader(y)
                }

                if (index % 2 == 1) {
                    canvas.drawRect(MARGIN, y, A4_WIDTH - MARGIN, y + rowH, rowStripePaint)
                }
                canvas.drawRect(MARGIN, y, A4_WIDTH - MARGIN, y + rowH, cellBorderPaint)
                val x1 = MARGIN + colNoW
                val x2 = x1 + colDateW
                val x3 = x2 + colDetailW
                canvas.drawLine(x1, y, x1, y + rowH, cellBorderPaint)
                canvas.drawLine(x2, y, x2, y + rowH, cellBorderPaint)
                canvas.drawLine(x3, y, x3, y + rowH, cellBorderPaint)

                canvas.drawText("${index + 1}", MARGIN + 7f, y + 14f, cellTextPaint)
                PdfTextAutoShrinkHelper.drawAutoShrinkText(
                    canvas = canvas,
                    text = item.tanggalLabel.ifBlank { "-" },
                    x = x1 + 4f,
                    y = y + 14f,
                    maxWidth = colDateW - 8f,
                    basePaint = cellTextPaint,
                    initialFontSize = 7.6f,
                    minFontSize = 6.2f
                )

                canvas.save()
                canvas.translate(x2 + 4f, y + 5f)
                detailLayout.draw(canvas)
                canvas.restore()

                canvas.save()
                canvas.translate(x3 + 4f, y + 5f)
                tteLayout.draw(canvas)
                canvas.restore()

                y += rowH
            }
        }

        if (folder.pendingOrUnsignedCount > 0) {
            y += 6f
            val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = 7.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
            }
            canvas.drawText(
                "Catatan: Terdapat ${folder.pendingOrUnsignedCount} draf laporan lain pada bulan ini yang belum berstatus TTE Sah dan tidak digabungkan ke bundel audit.",
                MARGIN,
                y + 6f,
                notePaint
            )
            y += 14f
        }

        // 6. Blok Verifikasi & Pengesahan Audit Fisik Laporan
        val auditBlockHeight = 114f
        if (y + 18f + auditBlockHeight > bottomSafeY) {
            ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, settings)
            finishPage(pageNum)
            pageNum += 1
            canvas = startPage(pageNum)
            y = MARGIN + 12f
        } else {
            y += 16f
        }

        val leftAuditW = contentWidth * 0.52f
        val leftRect = RectF(MARGIN, y, MARGIN + leftAuditW, y + auditBlockHeight)
        canvas.drawRoundRect(leftRect, 4f, 4f, metaBgPaint)
        canvas.drawRoundRect(leftRect, 4f, 4f, metaBorderPaint)

        val auditHeadingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.4f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val auditBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 7.8f
        }
        canvas.drawText("CHECKLIST KELENGKAPAN AUDIT FISIK", MARGIN + 10f, y + 16f, auditHeadingPaint)
        canvas.drawText("[v] Sampul Rekapitulasi Arsip Bulanan (${folder.yearMonth.displayLabel})", MARGIN + 10f, y + 34f, auditBodyPaint)
        canvas.drawText("[v] Pemisahan Folder Otomatis Tanggal 1 Bulan Berikutnya", MARGIN + 10f, y + 48f, auditBodyPaint)
        canvas.drawText("[v] Lampiran ${signedItems.size} Dokumen Laporan Harian Bertanda Tangan TTE", MARGIN + 10f, y + 62f, auditBodyPaint)
        canvas.drawText("[  ] Pemeriksaan / Paraf Tim Auditor Internal / Eksternal", MARGIN + 10f, y + 76f, auditBodyPaint)
        canvas.drawText("Tanggal Pemeriksaan Audit: _________________________", MARGIN + 10f, y + 96f, auditBodyPaint)

        // Kolom Pengesahan Kanan (Hanya menampilkan nama pejabat saat Sesi Login Petugas Resmi aktif!)
        val rightX = MARGIN + leftAuditW + 14f
        val rightCenterX = (rightX + (A4_WIDTH - MARGIN)) / 2f
        val sigTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.4f
            textAlign = Paint.Align.CENTER
        }
        val sigBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Mukomuko, ${folder.yearMonth.rolloverCutoffLabel}", rightCenterX, y + 16f, sigTextPaint)
        canvas.drawText("Penanggung Jawab Arsip Pusdalops-PB,", rightCenterX, y + 30f, sigTextPaint)

        if (isOfficialSession) {
            val signatories = DocumentSettingsRepository.resolveSignatories(context, settings)
            val manajer = signatories[DocumentSettings.SLOT_MANAJER_PUSDALOPS]
            val managerName = manajer?.formattedName?.ifBlank { "Manajer Pusdalops-PB" } ?: "Manajer Pusdalops-PB"
            val managerNip = manajer?.nipLine?.ifBlank { "-" } ?: "-"
            val verifyUrl = QrCodeGenerator.buildVerifyUrl("ARSIP-${folder.yearMonth.formattedKey}")
            runCatching {
                QrCodeGenerator.drawQrVectorOnCanvas(
                    canvas = canvas,
                    content = verifyUrl,
                    left = rightCenterX - 20f,
                    top = y + 38f,
                    sizePt = 40f,
                    quietZoneModules = 1
                )
            }
            PdfTextAutoShrinkHelper.drawAutoShrinkText(
                canvas = canvas,
                text = managerName,
                x = rightCenterX,
                y = y + 92f,
                maxWidth = (A4_WIDTH - MARGIN) - rightX - 6f,
                basePaint = sigBoldPaint,
                initialFontSize = 8.8f,
                minFontSize = 7.0f
            )
            canvas.drawText(managerNip, rightCenterX, y + 104f, sigTextPaint.apply { textSize = 7.6f })
        } else {
            canvas.drawText("Pejabat Pengelola Arsip Pusdalops-PB BPBD", rightCenterX, y + 92f, sigBoldPaint)
            canvas.drawText("(Identitas Petugas Dilindungi pada Mode Warga)", rightCenterX, y + 104f, sigTextPaint.apply { textSize = 7.0f })
        }

        ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, settings)
        finishPage(pageNum)
    }

    /**
     * Mengambil atau menyusun PDF bertanda tangan TTE untuk 1 item Laporan Harian pada folder bulanan.
     */
    suspend fun resolveDailyReportPdfBytes(
        context: Context,
        item: MonthlyArchivedDailyReportItem
    ): ByteArray = withContext(Dispatchers.IO) {
        val remoteUrl = item.signedPdfUrl
        if (remoteUrl.startsWith("http://", ignoreCase = true) ||
            remoteUrl.startsWith("https://", ignoreCase = true)
        ) {
            val cachedRes = SuratKeluarPdfGenerator.downloadUrlToCachedFile(
                context = context,
                sourceUrl = remoteUrl,
                cacheSubDir = "monthly_archive_pdf_cache",
                filePrefix = "lh_${item.yearMonth.formattedKey}"
            )
            val file = cachedRes.getOrNull()
            if (file != null && file.exists() && file.length() > 128L) {
                return@withContext file.readBytes()
            }
        }

        val roomEntry = item.roomReport
        if (roomEntry != null) {
            return@withContext PdfGenerator.generateLaporanPdfBytes(
                context = context,
                laporan = roomEntry.laporan,
                listLog = roomEntry.logs,
                listLogistik = roomEntry.logistik,
                includeApprovedTte = item.isTteSigned
            )
        }

        return@withContext generateTteArchiveSummaryFallbackPdfBytes(context, item)
    }

    private fun generateTteArchiveSummaryFallbackPdfBytes(
        context: Context,
        item: MonthlyArchivedDailyReportItem
    ): ByteArray {
        return try {
            val pdfDocument = PdfDocument()
            var activePage: PdfDocument.Page? = null
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
                val page = pdfDocument.startPage(pageInfo)
                activePage = page
                val canvas = page.canvas
                val settings = DocumentSettingsRepository.getCachedOrDefaultSettings(context)
                val isOfficialSession = DocumentSettingsRepository.isOfficialOfficerSessionActive(context)

                var y = ReportExporter.drawKopSuratResmi(
                    context = context,
                    canvas = canvas,
                    pageWidth = A4_WIDTH,
                    margin = MARGIN,
                    pageNumber = 1,
                    documentSettings = settings,
                    spacingAfterLine = 18f
                )

                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 13f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("SALINAN ARSIP LAPORAN HARIAN BERTANDA TANGAN TTE", A4_WIDTH / 2f, y, titlePaint)
                y += 22f

                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 9.5f
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 9.5f
                }

                val rows = listOf(
                    "Judul Dokumen" to item.title,
                    "Nomor Dokumen" to item.nomorSurat,
                    "Tanggal Laporan" to item.tanggalLabel,
                    "Periode Bulan Arsip" to item.yearMonth.displayLabel,
                    "Jenis Kejadian" to item.jenisBencana,
                    "Lokasi Kejadian" to item.lokasi,
                    "ID Verifikasi TTE" to item.primaryDocId.ifBlank { "-" },
                    "Pejabat Penandatangan" to if (isOfficialSession) {
                        item.primaryTteRecord?.targetSignatoryName?.ifBlank { item.pelaporName } ?: item.pelaporName
                    } else {
                        "Pejabat Berwenang BPBD (Dilindungi Mode Warga)"
                    }
                )
                rows.forEach { (lbl, v) ->
                    canvas.drawText("$lbl:", MARGIN, y, labelPaint)
                    PdfTextAutoShrinkHelper.drawAutoShrinkText(
                        canvas = canvas,
                        text = v,
                        x = MARGIN + 150f,
                        y = y,
                        maxWidth = A4_WIDTH - (MARGIN * 2f) - 150f,
                        basePaint = valPaint,
                        initialFontSize = 9.5f,
                        minFontSize = 7.2f
                    )
                    y += 18f
                }

                val primaryDocId = item.primaryDocId
                if (primaryDocId.isNotBlank()) {
                    y += 16f
                    runCatching {
                        QrCodeGenerator.drawQrVectorOnCanvas(
                            canvas = canvas,
                            content = QrCodeGenerator.buildVerifyUrl(primaryDocId),
                            left = A4_WIDTH - MARGIN - 80f,
                            top = y,
                            sizePt = 72f,
                            quietZoneModules = 2
                        )
                    }
                }

                ReportExporter.drawFooterAtribusiResmi(canvas, A4_WIDTH, A4_HEIGHT, MARGIN, settings)
                pdfDocument.finishPage(page)
                activePage = null

                val outBytes = ByteArrayOutputStream().use { out ->
                    pdfDocument.writeTo(out)
                    out.toByteArray()
                }
                if (outBytes.size > 64) outBytes else buildMinimalTextPdf(
                    listOf(
                        "ARSIP LAPORAN HARIAN TTE",
                        item.nomorSurat,
                        "${item.jenisBencana} - ${item.lokasi}",
                        "ID TTE: ${item.primaryDocId}"
                    )
                )
            } finally {
                activePage?.let { runCatching { pdfDocument.finishPage(it) } }
                runCatching { pdfDocument.close() }
            }
        } catch (_: Throwable) {
            buildMinimalTextPdf(
                listOf(
                    "ARSIP LAPORAN HARIAN TTE",
                    item.nomorSurat,
                    "${item.jenisBencana} - ${item.lokasi}",
                    "ID TTE: ${item.primaryDocId}"
                )
            )
        }
    }

    /**
     * Mengompilasi 1 berkas PDF **Bundel Audit Bulanan Lengkap**:
     * Halaman Cover Rekapitulasi Bulanan + seluruh halaman PDF Laporan Harian ber-TTE pada bulan tersebut.
     */
    suspend fun generateMonthlyAuditBundlePdfBytes(
        context: Context,
        folder: MonthlyDailyReportFolder,
        includeOnlyTteSigned: Boolean = true
    ): ByteArray = withContext(Dispatchers.IO) {
        val coverBytes = generateMonthlyCoverPdfBytes(context, folder)
        val itemsToInclude = if (includeOnlyTteSigned) folder.tteSignedReports else folder.reports
        if (itemsToInclude.isEmpty()) {
            return@withContext coverBytes
        }

        val partPdfByteList = mutableListOf<ByteArray>()
        partPdfByteList.add(coverBytes)
        for (item in itemsToInclude) {
            val reportBytes = runCatching { resolveDailyReportPdfBytes(context, item) }.getOrNull()
            if (reportBytes != null && reportBytes.isNotEmpty()) {
                partPdfByteList.add(reportBytes)
            }
        }

        mergePdfByteArraysIntoA4(context, partPdfByteList)
    }

    private fun mergePdfByteArraysIntoA4(
        context: Context,
        pdfByteParts: List<ByteArray>
    ): ByteArray {
        return try {
            val outputDoc = PdfDocument()
            var currentPageNum = 1
            var activeOutPage: PdfDocument.Page? = null

            try {
                val whiteBgPaint = Paint().apply { color = Color.WHITE }
                val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

                pdfByteParts.forEach { bytes ->
                    if (bytes.isEmpty()) return@forEach
                    var tempFile: File? = null
                    try {
                        tempFile = File.createTempFile("bpbd_merge_part_", ".pdf", context.cacheDir)
                        FileOutputStream(tempFile).use { it.write(bytes) }

                        ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                            PdfRenderer(pfd).use { renderer ->
                                for (i in 0 until renderer.pageCount) {
                                    renderer.openPage(i).use { srcPage ->
                                        val renderScale = 2f
                                        val bmpW = (srcPage.width * renderScale).toInt().coerceIn(595, 1600)
                                        val bmpH = (srcPage.height * renderScale).toInt().coerceIn(842, 2260)
                                        val pageBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                        try {
                                            pageBitmap.eraseColor(Color.WHITE)
                                            srcPage.render(
                                                pageBitmap,
                                                null,
                                                null,
                                                PdfRenderer.Page.RENDER_MODE_FOR_PRINT
                                            )
                                            val outInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, currentPageNum++).create()
                                            val outPage = outputDoc.startPage(outInfo)
                                            activeOutPage = outPage
                                            outPage.canvas.drawRect(0f, 0f, A4_WIDTH.toFloat(), A4_HEIGHT.toFloat(), whiteBgPaint)
                                            val dst = RectF(0f, 0f, A4_WIDTH.toFloat(), A4_HEIGHT.toFloat())
                                            outPage.canvas.drawBitmap(pageBitmap, null, dst, bitmapPaint)
                                            outputDoc.finishPage(outPage)
                                            activeOutPage = null
                                        } finally {
                                            if (!pageBitmap.isRecycled) pageBitmap.recycle()
                                        }
                                    }
                                }
                            }
                        }
                    } catch (_: Throwable) {
                        // Jika bagian PDF gagal dirender pada environment tertentu, lewati dengan aman tanpa membatalkan bagian lainnya
                    } finally {
                        runCatching { tempFile?.delete() }
                    }
                }

                if (currentPageNum == 1) {
                    return pdfByteParts.firstOrNull() ?: ByteArray(0)
                }

                ByteArrayOutputStream().use { out ->
                    outputDoc.writeTo(out)
                    out.toByteArray()
                }
            } finally {
                activeOutPage?.let { runCatching { outputDoc.finishPage(it) } }
                runCatching { outputDoc.close() }
            }
        } catch (_: Throwable) {
            pdfByteParts.firstOrNull() ?: ByteArray(0)
        }
    }

    /**
     * Memisahkan & menyimpan fisik seluruh berkas folder bulan dimaksud:
     * - Cover Bulanan (`00_COVER_ARSIP_LAPORAN_HARIAN_yyyy-MM.pdf`)
     * - Masing-masing PDF Laporan Harian bertanda tangan TTE ke dalam subfolder bulan
     * - Opsional Bundel Audit Lengkap (`00_BUNDEL_AUDIT_LAPORAN_HARIAN_yyyy-MM.pdf`)
     * - Sinkronisasi ke `Download/SIPAGAR_KITA/Arsip_Laporan_Harian/<FolderBulan>/`
     */
    suspend fun materializeMonthlyFolder(
        context: Context,
        folder: MonthlyDailyReportFolder,
        includeAuditBundle: Boolean = true,
        alsoExportToPublicDownloads: Boolean = true
    ): FolderMaterializationResult = withContext(Dispatchers.IO) {
        val monthDir = getLocalMonthlyFolder(context, folder.yearMonth)
        val publicPaths = mutableListOf<String>()

        val coverBytes = generateMonthlyCoverPdfBytes(context, folder)
        val coverFile = File(monthDir, folder.coverFileName)
        FileOutputStream(coverFile).use {
            it.write(coverBytes)
            it.flush()
        }
        if (alsoExportToPublicDownloads) {
            savePdfBytesToPublicDownloadsFolder(
                context = context,
                subFolder = "$PUBLIC_DOWNLOADS_SUBFOLDER/${folder.yearMonth.folderName}",
                fileName = folder.coverFileName,
                pdfBytes = coverBytes
            )?.let { publicPaths.add(it) }
        }

        val savedReportFiles = mutableListOf<File>()
        folder.tteSignedReports.forEachIndexed { idx, item ->
            val seqPrefix = String.format(Locale.US, "%02d", idx + 1)
            val fileName = "${seqPrefix}_${item.safeFileStem}_TTE.pdf"
            val pdfBytes = resolveDailyReportPdfBytes(context, item)
            val targetFile = File(monthDir, fileName)
            FileOutputStream(targetFile).use {
                it.write(pdfBytes)
                it.flush()
            }
            savedReportFiles.add(targetFile)
            if (alsoExportToPublicDownloads) {
                savePdfBytesToPublicDownloadsFolder(
                    context = context,
                    subFolder = "$PUBLIC_DOWNLOADS_SUBFOLDER/${folder.yearMonth.folderName}",
                    fileName = fileName,
                    pdfBytes = pdfBytes
                )?.let { publicPaths.add(it) }
            }
        }

        var bundleFile: File? = null
        if (includeAuditBundle) {
            val bundleBytes = generateMonthlyAuditBundlePdfBytes(context, folder)
            val targetBundle = File(monthDir, folder.auditBundleFileName)
            FileOutputStream(targetBundle).use {
                it.write(bundleBytes)
                it.flush()
            }
            bundleFile = targetBundle
            if (alsoExportToPublicDownloads) {
                savePdfBytesToPublicDownloadsFolder(
                    context = context,
                    subFolder = "$PUBLIC_DOWNLOADS_SUBFOLDER/${folder.yearMonth.folderName}",
                    fileName = folder.auditBundleFileName,
                    pdfBytes = bundleBytes
                )?.let { publicPaths.add(it) }
            }
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(
                "${KEY_PREFIX_MATERIALIZED_SIG}${folder.yearMonth.formattedKey}",
                buildMaterializationSignature(folder.tteSignedReports)
            )
            .putLong(
                "${KEY_PREFIX_MATERIALIZED_SIG}ts_${folder.yearMonth.formattedKey}",
                System.currentTimeMillis()
            )
            .apply()

        FolderMaterializationResult(
            folderDir = monthDir,
            coverFile = coverFile,
            reportFiles = savedReportFiles,
            bundleFile = bundleFile,
            publicDownloadPaths = publicPaths
        )
    }

    /**
     * Cetak fisik Sampul (Cover) Bulanan ke printer/PDF sistem Android (A4 300 DPI).
     */
    suspend fun printMonthlyCoverForAudit(
        context: Context,
        folder: MonthlyDailyReportFolder
    ) {
        val coverBytes = withContext(Dispatchers.IO) {
            generateMonthlyCoverPdfBytes(context, folder)
        }
        PdfGenerator.printPdfBytesWithSystemDialog(
            context = context,
            jobName = "Cover_Arsip_Laporan_Harian_${folder.yearMonth.formattedKey}",
            pdfBytes = coverBytes
        )
    }

    /**
     * Cetak fisik Bundel Audit Lengkap (Cover + seluruh Laporan Harian TTE bulan dimaksud)
     * ke printer/PDF sistem Android (A4 300 DPI) untuk kebutuhan audit Laporan.
     */
    suspend fun printMonthlyAuditBundle(
        context: Context,
        folder: MonthlyDailyReportFolder
    ) {
        val bundleBytes = withContext(Dispatchers.IO) {
            generateMonthlyAuditBundlePdfBytes(context, folder)
        }
        PdfGenerator.printPdfBytesWithSystemDialog(
            context = context,
            jobName = "Bundel_Audit_Laporan_Harian_${folder.yearMonth.formattedKey}",
            pdfBytes = bundleBytes
        )
    }

    /**
     * Cetak fisik 1 dokumen Laporan Harian TTE dari dalam folder arsip bulanan.
     */
    suspend fun printArchivedDailyReport(
        context: Context,
        item: MonthlyArchivedDailyReportItem
    ) {
        val pdfBytes = withContext(Dispatchers.IO) {
            resolveDailyReportPdfBytes(context, item)
        }
        PdfGenerator.printPdfBytesWithSystemDialog(
            context = context,
            jobName = "Audit_Laporan_${item.safeFileStem}",
            pdfBytes = pdfBytes
        )
    }

    private fun savePdfBytesToPublicDownloadsFolder(
        context: Context,
        subFolder: String,
        fileName: String,
        pdfBytes: ByteArray
    ): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$subFolder"
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, relativePath)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(pdfBytes)
                        out.flush()
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return "$relativePath/$fileName"
                }
                null
            } else {
                @Suppress("DEPRECATION")
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val targetDir = File(downloadsDir, subFolder).apply {
                    if (!exists()) mkdirs()
                }
                val outFile = File(targetDir, fileName)
                FileOutputStream(outFile).use { out ->
                    out.write(pdfBytes)
                    out.flush()
                }
                outFile.absolutePath
            }
        } catch (_: Throwable) {
            null
        }
    }
}
