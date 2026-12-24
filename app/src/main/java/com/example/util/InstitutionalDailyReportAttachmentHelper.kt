package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.example.data.api.CitizenSuratStorageHelper
import com.example.data.local.AppDatabase
import com.example.data.local.CitizenDisasterReportEntity
import com.example.data.local.LaporanHarianEntity
import com.example.model.CitizenDisasterReport
import com.example.model.CitizenReportStatusHelper
import com.example.model.CitizenReporterTypes
import com.example.training.SandboxTrainingManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pengelola lampiran otomatis dokumen dari Pemdes, Lurah (Kelurahan), dan Camat (Kecamatan)
 * ke dalam Laporan Harian pada hari disampaikan.
 */
object InstitutionalDailyReportAttachmentHelper {

    private const val TAG = "InstDailyAttachment"
    private const val CACHE_DIR_NAME = "surat_daily_cache"
    private const val MAX_PDF_PAGES_PER_ATTACHMENT = 5
    private const val MAX_IMAGE_DIM_PX = 1600

    private val MONTH_MAP: Map<String, Int> = mapOf(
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

    data class DayKey(
        val year: Int,
        val month: Int,
        val day: Int
    ) {
        val displayDate: String
            get() {
                val monthName = MONTH_DISPLAY_NAMES.getOrElse(month - 1) { month.toString() }
                return String.format(Locale.US, "%02d %s %04d", day, monthName, year)
            }

        companion object {
            private val MONTH_DISPLAY_NAMES = listOf(
                "Januari", "Februari", "Maret", "April", "Mei", "Juni",
                "Juli", "Agustus", "September", "Oktober", "November", "Desember"
            )
        }
    }

    data class SameDayInstitutionalSurat(
        val reportId: String,
        val jenisPelapor: String,
        val jenisPelaporLabel: String,
        val asalInstansi: String,
        val nomorSurat: String,
        val tanggalSuratLabel: String,
        val perihalSurat: String,
        val submittedAtMillis: Long,
        val submittedDateFormatted: String,
        val fileName: String,
        val fileSizeBytes: Long?,
        val mimeType: String,
        val remoteUrl: String?,
        val localPendingPath: String?,
        val district: String,
        val village: String,
        val disasterType: String
    ) {
        val senderSummary: String
            get() = if (asalInstansi.isNotBlank() && !asalInstansi.equals(jenisPelaporLabel, ignoreCase = true)) {
                "$asalInstansi ($jenisPelaporLabel)"
            } else {
                val locHint = listOfNotNull(
                    village.takeIf { it.isNotBlank() },
                    district.takeIf { it.isNotBlank() }?.let { "Kec. $it" }
                ).joinToString(", ")
                if (locHint.isNotBlank()) "$jenisPelaporLabel • $locHint" else jenisPelaporLabel
            }

        val isPdf: Boolean
            get() = CitizenSuratStorageHelper.normalizeMimeType(mimeType, fileName) == "application/pdf"
    }

    data class ResolvedAttachmentRenderPages(
        val item: SameDayInstitutionalSurat,
        val pageBitmaps: List<Bitmap>
    )

    fun dayKeyFromMillis(
        timeMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): DayKey {
        val cal = Calendar.getInstance(timeZone).apply {
            this.timeInMillis = if (timeMillis > 0L) timeMillis else System.currentTimeMillis()
        }
        return DayKey(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    /**
     * Mem-parsing string tanggal Indonesia/ISO/slash (`24 Desember 2026`, `24/12/2026`,
     * `2026-12-24`) menjadi [DayKey].
     */
    fun parseCalendarDayKey(vararg dateCandidates: String?): DayKey? {
        for (rawCandidate in dateCandidates) {
            val cleaned = rawCandidate?.trim().orEmpty()
            if (cleaned.isBlank() || cleaned == "-") continue

            // 1. yyyy-MM-dd atau yyyy/MM/dd
            Regex("""\b(20\d{2})[-/](\d{1,2})[-/](\d{1,2})\b""").find(cleaned)?.let { m ->
                val y = m.groupValues[1].toIntOrNull()
                val mo = m.groupValues[2].toIntOrNull()
                val d = m.groupValues[3].toIntOrNull()
                if (y != null && mo != null && d != null && mo in 1..12 && d in 1..31) {
                    return DayKey(y, mo, d)
                }
            }

            // 2. dd/MM/yyyy atau dd-MM-yyyy
            Regex("""\b(\d{1,2})[-/](\d{1,2})[-/](20\d{2})\b""").find(cleaned)?.let { m ->
                val d = m.groupValues[1].toIntOrNull()
                val mo = m.groupValues[2].toIntOrNull()
                val y = m.groupValues[3].toIntOrNull()
                if (y != null && mo != null && d != null && mo in 1..12 && d in 1..31) {
                    return DayKey(y, mo, d)
                }
            }

            // 3. dd MMMM yyyy / dd MMM yyyy
            Regex("""\b(\d{1,2})\s+([A-Za-z]+)\s+(20\d{2})\b""").find(cleaned)?.let { m ->
                val d = m.groupValues[1].toIntOrNull()
                val monthToken = m.groupValues[2].lowercase(Locale.ROOT)
                val mo = MONTH_MAP[monthToken]
                val y = m.groupValues[3].toIntOrNull()
                if (y != null && mo != null && d != null && d in 1..31) {
                    return DayKey(y, mo, d)
                }
            }
        }
        return null
    }

    /**
     * Memfilter laporan dari Pemdes, Kelurahan (Lurah), dan Kecamatan (Camat) yang memiliki
     * lampiran dokumen dan disampaikan pada hari yang sama dengan [targetDay].
     */
    fun filterSameDayInstitutionalSurat(
        reports: List<CitizenDisasterReport>,
        targetDay: DayKey,
        pendingLookup: (String) -> CitizenSuratStorageHelper.PendingSuratUpload? = { null },
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<SameDayInstitutionalSurat> {
        val dateTimeFmt = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).apply {
            this.timeZone = timeZone
        }
        val dateOnlyFmt = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).apply {
            this.timeZone = timeZone
        }

        val dedup = LinkedHashMap<String, CitizenDisasterReport>()
        reports.forEach { report ->
            val existing = dedup[report.id]
            if (existing == null || report.effectiveUpdatedAt() >= existing.effectiveUpdatedAt()) {
                dedup[report.id] = report
            }
        }

        return dedup.values
            .asSequence()
            .filter { CitizenReporterTypes.isSlaExempt(it.jenisPelapor) }
            .filterNot { CitizenReportStatusHelper.isHoax(it.status) }
            .filter { dayKeyFromMillis(it.timestamp, timeZone) == targetDay }
            .mapNotNull { report ->
                val pending = pendingLookup(report.id)
                val hasUrl = !report.dokumenSuratUrl.isNullOrBlank()
                val hasName = !report.dokumenSuratNama.isNullOrBlank()
                if (!hasUrl && !hasName && pending == null) {
                    return@mapNotNull null
                }
                val normalizedType = CitizenReporterTypes.normalize(report.jenisPelapor)
                val resolvedTypeLabel = CitizenReporterTypes.displayLabel(normalizedType)
                val resolvedMime = CitizenSuratStorageHelper.normalizeMimeType(
                    rawMime = report.dokumenSuratMime ?: pending?.mimeType,
                    fileName = report.dokumenSuratNama ?: pending?.fileName
                ).ifBlank { "application/pdf" }
                val resolvedFileName = report.dokumenSuratNama?.trim()?.takeIf { it.isNotBlank() }
                    ?: pending?.fileName?.trim()?.takeIf { it.isNotBlank() }
                    ?: CitizenSuratStorageHelper.sanitizeFileName("Surat_${normalizedType}_${report.id.takeLast(6)}", resolvedMime)
                val resolvedSize = report.dokumenSuratSize ?: pending?.sizeBytes
                val resolvedInstansi = report.asalInstansi?.trim()?.takeIf { it.isNotBlank() }
                    ?: listOfNotNull(
                        when (normalizedType) {
                            CitizenReporterTypes.PEMDES -> "Pemerintah Desa ${report.village}".trim()
                            CitizenReporterTypes.KELURAHAN -> "Kelurahan ${report.village}".trim()
                            CitizenReporterTypes.KECAMATAN -> "Kecamatan ${report.district}".trim()
                            else -> resolvedTypeLabel
                        }.takeIf { it.isNotBlank() }
                    ).firstOrNull().orEmpty()
                val tanggalSuratStr = report.tanggalSurat?.let { ts ->
                    if (ts > 0L) dateOnlyFmt.format(Date(ts)) else "-"
                } ?: "-"
                val perihal = report.perihalSurat?.trim()?.takeIf { it.isNotBlank() }
                    ?: report.disasterType.trim().ifBlank { "Laporan Kejadian Bencana" }

                SameDayInstitutionalSurat(
                    reportId = report.id,
                    jenisPelapor = normalizedType,
                    jenisPelaporLabel = resolvedTypeLabel,
                    asalInstansi = resolvedInstansi,
                    nomorSurat = report.nomorSurat?.trim()?.takeIf { it.isNotBlank() } ?: "-",
                    tanggalSuratLabel = tanggalSuratStr,
                    perihalSurat = perihal,
                    submittedAtMillis = report.timestamp,
                    submittedDateFormatted = dateTimeFmt.format(Date(report.timestamp)),
                    fileName = resolvedFileName,
                    fileSizeBytes = resolvedSize,
                    mimeType = resolvedMime,
                    remoteUrl = report.dokumenSuratUrl?.trim()?.takeIf { it.isNotBlank() },
                    localPendingPath = pending?.localPath?.takeIf { File(it).exists() },
                    district = report.district.trim(),
                    village = report.village.trim(),
                    disasterType = report.disasterType.trim()
                )
            }
            .sortedBy { it.submittedAtMillis }
            .toList()
    }

    /**
     * Memuat daftar dokumen Pemdes / Kelurahan / Kecamatan yang disampaikan pada tanggal Laporan Harian.
     */
    suspend fun loadSameDayInstitutionalSuratForLaporan(
        context: Context,
        laporan: LaporanHarianEntity,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<SameDayInstitutionalSurat> {
        val targetDay = parseCalendarDayKey(
            laporan.tanggalLaporan,
            laporan.tanggalKejadian,
            laporan.tanggalSurat
        ) ?: dayKeyFromMillis(System.currentTimeMillis(), timeZone)
        return loadSameDayInstitutionalSuratForDayKey(context, targetDay, timeZone)
    }

    suspend fun loadSameDayInstitutionalSuratForDate(
        context: Context,
        vararg dateCandidates: String?,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<SameDayInstitutionalSurat> {
        val targetDay = parseCalendarDayKey(*dateCandidates)
            ?: dayKeyFromMillis(System.currentTimeMillis(), timeZone)
        return loadSameDayInstitutionalSuratForDayKey(context, targetDay, timeZone)
    }

    suspend fun loadSameDayInstitutionalSuratForDayKey(
        context: Context,
        targetDay: DayKey,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<SameDayInstitutionalSurat> = withContext(Dispatchers.IO) {
        val combined = mutableListOf<CitizenDisasterReport>()
        if (SandboxTrainingManager.isSandboxModeActive()) {
            combined.addAll(SandboxTrainingManager.sandboxReports.value)
        }
        val dbEntities = runCatching {
            AppDatabase.getInstance(context).weatherDao().getAllCitizenDisasterReportsSync()
        }.getOrDefault(emptyList())
        dbEntities.mapTo(combined) { entityToReport(it) }

        filterSameDayInstitutionalSurat(
            reports = combined,
            targetDay = targetDay,
            pendingLookup = { reportId ->
                CitizenSuratStorageHelper.getPendingUploadForReport(context, reportId)
            },
            timeZone = timeZone
        )
    }

    /**
     * Mengunduh/membaca berkas dokumen Pemdes/Lurah/Camat dan merender halaman PDF atau gambarnya
     * menjadi daftar [Bitmap] yang siap dicetak sebagai halaman lampiran Laporan Harian PDF.
     */
    suspend fun resolveRenderableAttachmentsForPdf(
        context: Context,
        items: List<SameDayInstitutionalSurat>
    ): List<ResolvedAttachmentRenderPages> = withContext(Dispatchers.IO) {
        items.map { item ->
            val pages = runCatching {
                val localFile = resolveLocalDocumentFile(context, item)
                if (localFile != null && localFile.exists() && localFile.length() > 0L) {
                    if (item.isPdf) {
                        renderPdfFileToBitmaps(localFile)
                    } else {
                        decodeImageFileToBitmap(localFile)?.let { listOf(it) } ?: emptyList()
                    }
                } else {
                    emptyList()
                }
            }.getOrElse { err ->
                Log.w(TAG, "Gagal merender lampiran ${item.reportId}: ${err.message}")
                emptyList()
            }
            ResolvedAttachmentRenderPages(item = item, pageBitmaps = pages)
        }
    }

    private suspend fun resolveLocalDocumentFile(
        context: Context,
        item: SameDayInstitutionalSurat
    ): File? {
        item.localPendingPath?.let { path ->
            val f = File(path)
            if (f.exists() && f.length() > 0L) return f
        }

        CitizenSuratStorageHelper.getPendingUploadForReport(context, item.reportId)?.localPath?.let { path ->
            val f = File(path)
            if (f.exists() && f.length() > 0L) return f
        }

        val remote = item.remoteUrl?.trim().orEmpty()
        if (remote.startsWith("file:", ignoreCase = true)) {
            val f = Uri.parse(remote).path?.let { File(it) }
            if (f != null && f.exists() && f.length() > 0L) return f
        } else if (remote.startsWith("/")) {
            val f = File(remote)
            if (f.exists() && f.length() > 0L) return f
        }

        if (remote.startsWith("https://", ignoreCase = true) || remote.startsWith("http://", ignoreCase = true)) {
            val cacheDir = File(context.applicationContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
            val safeId = item.reportId.replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(48)
            val safeName = CitizenSuratStorageHelper.sanitizeFileName(item.fileName, item.mimeType)
            val cachedFile = File(cacheDir, "${safeId}_$safeName")
            if (cachedFile.exists() && cachedFile.length() > 64L) {
                return cachedFile
            }
            return withTimeoutOrNull(8_000L) {
                var conn: HttpURLConnection? = null
                try {
                    conn = (URL(remote).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 5_000
                        readTimeout = 6_000
                        instanceFollowRedirects = true
                        doInput = true
                    }
                    conn.connect()
                    if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                        val tempDest = File(cacheDir, "${safeId}_$safeName.tmp")
                        conn.inputStream.use { input ->
                            FileOutputStream(tempDest).use { output ->
                                input.copyTo(output, bufferSize = 16 * 1024)
                            }
                        }
                        if (tempDest.exists() && tempDest.length() > 0L) {
                            if (cachedFile.exists()) cachedFile.delete()
                            tempDest.renameTo(cachedFile)
                            return@withTimeoutOrNull cachedFile
                        } else {
                            tempDest.delete()
                        }
                    }
                    null
                } catch (_: Throwable) {
                    null
                } finally {
                    runCatching { conn?.disconnect() }
                }
            }
        }
        return null
    }

    private fun renderPdfFileToBitmaps(file: File): List<Bitmap> {
        val result = mutableListOf<Bitmap>()
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pageCount = renderer.pageCount.coerceAtMost(MAX_PDF_PAGES_PER_ATTACHMENT)
                    for (i in 0 until pageCount) {
                        renderer.openPage(i).use { page ->
                            val aspect = if (page.width > 0) page.height.toFloat() / page.width.toFloat() else 1.414f
                            val targetW = 1080
                            val targetH = (targetW * aspect).toInt().coerceIn(400, 1800)
                            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            result.add(bmp)
                        }
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "PdfRenderer gagal untuk ${file.name}: ${t.message}")
        }
        return result
    }

    private fun decodeImageFileToBitmap(file: File): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > MAX_IMAGE_DIM_PX ||
                (bounds.outHeight / sampleSize) > MAX_IMAGE_DIM_PX
            ) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Throwable) {
            null
        }
    }

    private fun entityToReport(entity: CitizenDisasterReportEntity): CitizenDisasterReport =
        CitizenDisasterReport(
            id = entity.id,
            disasterType = entity.disasterType,
            incidentTime = entity.incidentTime,
            incidentLocation = entity.incidentLocation,
            district = entity.district,
            village = entity.village,
            latitude = entity.latitude,
            longitude = entity.longitude,
            gpsAccuracyMeters = entity.gpsAccuracyMeters,
            isGpsVerified = entity.isGpsVerified,
            casualtiesDead = entity.casualtiesDead,
            casualtiesInjured = entity.casualtiesInjured,
            casualtiesMissing = entity.casualtiesMissing,
            photoUri = entity.photoUri,
            proofPhotoUri = entity.proofPhotoUri,
            reporterName = entity.reporterName,
            reporterPhone = entity.reporterPhone,
            additionalNotes = entity.additionalNotes,
            timestamp = entity.timestamp,
            status = entity.status,
            updatedAt = entity.effectiveUpdatedAt(),
            handledByOfficerName = entity.handledByOfficerName,
            handledByOfficerNip = entity.handledByOfficerNip,
            handledByOfficerRole = entity.handledByOfficerRole,
            isSyncedToCloud = entity.isSyncedToCloud,
            receivedByOfficerAt = entity.receivedByOfficerAt,
            sptIssuedAt = entity.sptIssuedAt,
            slaExceededAt = entity.slaExceededAt,
            kalaksaReason = entity.kalaksaReason,
            kalaksaReasonAt = entity.kalaksaReasonAt,
            kalaksaNip = entity.kalaksaNip,
            slaActedByNip = entity.slaActedByNip,
            slaDelegationId = entity.slaDelegationId,
            jenisPelapor = entity.jenisPelapor,
            asalInstansi = entity.asalInstansi,
            nomorSurat = entity.nomorSurat,
            tanggalSurat = entity.tanggalSurat,
            perihalSurat = entity.perihalSurat,
            dokumenSuratUrl = entity.dokumenSuratUrl,
            dokumenSuratNama = entity.dokumenSuratNama,
            dokumenSuratSize = entity.dokumenSuratSize,
            dokumenSuratMime = entity.dokumenSuratMime,
            archiveId = entity.archiveId,
            archivedAt = entity.archivedAt
        )
}
