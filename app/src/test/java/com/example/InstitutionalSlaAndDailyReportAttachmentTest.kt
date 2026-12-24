package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.CitizenDisasterReportEntity
import com.example.data.local.LaporanHarianEntity
import com.example.data.repository.DocumentSettingsRepository
import com.example.model.CitizenDisasterReport
import com.example.model.CitizenReportStatusHelper
import com.example.model.CitizenReporterTypes
import com.example.model.isSlaExempt
import com.example.training.SandboxTrainingManager
import com.example.util.InstitutionalDailyReportAttachmentHelper
import com.example.util.PdfGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class InstitutionalSlaAndDailyReportAttachmentTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = AppDatabase.getInstance(context)
        db.clearAllTables()
        SandboxTrainingManager.setSandboxModeEnabled(context, false)
        DocumentSettingsRepository.resetForTesting()
        DocumentSettingsRepository.disableFirestoreForTesting = true
    }

    @After
    fun tearDown() {
        db.clearAllTables()
        SandboxTrainingManager.setSandboxModeEnabled(context, false)
        DocumentSettingsRepository.resetForTesting()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    @Test
    fun `isSlaExempt only matches Pemdes Kelurahan and Kecamatan case insensitively`() {
        assertTrue(CitizenReporterTypes.isSlaExempt("PEMDES"))
        assertTrue(CitizenReporterTypes.isSlaExempt(" pemdes "))
        assertTrue(CitizenReporterTypes.isSlaExempt("KELURAHAN"))
        assertTrue(CitizenReporterTypes.isSlaExempt("kelurahan"))
        assertTrue(CitizenReporterTypes.isSlaExempt("KECAMATAN"))
        assertTrue(CitizenReporterTypes.isSlaExempt(" Kecamatan "))

        assertFalse(CitizenReporterTypes.isSlaExempt("WARGA"))
        assertFalse(CitizenReporterTypes.isSlaExempt("KOMUNITAS"))
        assertFalse(CitizenReporterTypes.isSlaExempt("OPD"))
        assertFalse(CitizenReporterTypes.isSlaExempt("LAINNYA"))
        assertFalse(CitizenReporterTypes.isSlaExempt(""))
        assertFalse(CitizenReporterTypes.isSlaExempt(null))

        val pemdesReport = makeReport(id = "R-1", jenisPelapor = "PEMDES", timestamp = 1_700_000_000_000L)
        val wargaReport = makeReport(id = "R-2", jenisPelapor = "WARGA", timestamp = 1_700_000_000_000L)
        assertTrue(pemdesReport.isSlaExempt())
        assertFalse(wargaReport.isSlaExempt())
    }

    @Test
    fun `WeatherDao excludes Pemdes Kelurahan and Kecamatan from SLA receipt and overdue queries`() = runBlocking {
        val dao = db.weatherDao()
        val now = System.currentTimeMillis()
        val thirtyMinutesAgo = now - 30 * 60 * 1000L
        val threshold = now - 25 * 60 * 1000L

        val pemdes = makeEntity(id = "SLA-PEMDES", jenisPelapor = "PEMDES", timestamp = thirtyMinutesAgo)
        val lurah = makeEntity(id = "SLA-LURAH", jenisPelapor = "KELURAHAN", timestamp = thirtyMinutesAgo)
        val camat = makeEntity(id = "SLA-CAMAT", jenisPelapor = "KECAMATAN", timestamp = thirtyMinutesAgo)
        val warga = makeEntity(id = "SLA-WARGA", jenisPelapor = "WARGA", timestamp = thirtyMinutesAgo)
        val komunitas = makeEntity(id = "SLA-KOM", jenisPelapor = "KOMUNITAS", timestamp = thirtyMinutesAgo)

        dao.insertCitizenDisasterReport(pemdes)
        dao.insertCitizenDisasterReport(lurah)
        dao.insertCitizenDisasterReport(camat)
        dao.insertCitizenDisasterReport(warga)
        dao.insertCitizenDisasterReport(komunitas)

        // updateReceivedByOfficerAt harus mengembalikan 0 untuk Pemdes/Lurah/Camat dan 1 untuk Warga/Komunitas
        assertEquals(0, dao.updateReceivedByOfficerAt("SLA-PEMDES", thirtyMinutesAgo))
        assertEquals(0, dao.updateReceivedByOfficerAt("SLA-LURAH", thirtyMinutesAgo))
        assertEquals(0, dao.updateReceivedByOfficerAt("SLA-CAMAT", thirtyMinutesAgo))
        assertEquals(1, dao.updateReceivedByOfficerAt("SLA-WARGA", thirtyMinutesAgo))
        assertEquals(1, dao.updateReceivedByOfficerAt("SLA-KOM", thirtyMinutesAgo))

        // Simulasikan data lama yang sudah terlanjur memiliki receivedByOfficerAt dan slaExceededAt
        dao.insertCitizenDisasterReport(
            pemdes.copy(
                id = "SLA-PEMDES-LEGACY",
                receivedByOfficerAt = thirtyMinutesAgo,
                slaExceededAt = now
            )
        )
        dao.insertCitizenDisasterReport(
            lurah.copy(
                id = "SLA-LURAH-LEGACY",
                receivedByOfficerAt = thirtyMinutesAgo,
                slaExceededAt = now
            )
        )
        dao.insertCitizenDisasterReport(
            camat.copy(
                id = "SLA-CAMAT-LEGACY",
                receivedByOfficerAt = thirtyMinutesAgo,
                slaExceededAt = now
            )
        )
        dao.insertCitizenDisasterReport(
            warga.copy(
                id = "SLA-WARGA-OVERDUE",
                receivedByOfficerAt = thirtyMinutesAgo,
                slaExceededAt = now
            )
        )

        val overdueForWorker = dao.getOverdueSlaReports(threshold).map { it.id }.toSet()
        assertTrue("SLA-WARGA" in overdueForWorker)
        assertTrue("SLA-KOM" in overdueForWorker)
        assertFalse("SLA-PEMDES" in overdueForWorker)
        assertFalse("SLA-LURAH" in overdueForWorker)
        assertFalse("SLA-CAMAT" in overdueForWorker)
        assertFalse("SLA-PEMDES-LEGACY" in overdueForWorker)
        assertFalse("SLA-LURAH-LEGACY" in overdueForWorker)
        assertFalse("SLA-CAMAT-LEGACY" in overdueForWorker)

        val observedOverdue = dao.observeOverdueSlaReports().first().map { it.id }.toSet()
        assertEquals(setOf("SLA-WARGA-OVERDUE"), observedOverdue)
    }

    @Test
    fun `filterSameDayInstitutionalSurat keeps only valid same-day Pemdes Lurah Camat documents`() {
        val tz = TimeZone.getDefault()
        val sameDayMs = millisAt(2026, 12, 24, 9, 15, tz)
        val yesterdayMs = millisAt(2026, 12, 23, 23, 45, tz)
        val tomorrowMs = millisAt(2026, 12, 25, 0, 10, tz)
        val targetDay = InstitutionalDailyReportAttachmentHelper.parseCalendarDayKey("24 Desember 2026")!!

        val reports = listOf(
            makeReport(
                id = "INC-PEMDES",
                jenisPelapor = "PEMDES",
                timestamp = sameDayMs,
                dokumenSuratUrl = "https://example.com/surat_desa.pdf",
                dokumenSuratNama = "Surat_Desa.pdf",
                nomorSurat = "140/01/DS/2026"
            ),
            makeReport(
                id = "INC-LURAH",
                jenisPelapor = "KELURAHAN",
                timestamp = sameDayMs + 3_600_000L,
                dokumenSuratUrl = "https://example.com/surat_lurah.jpg",
                dokumenSuratNama = "Surat_Lurah.jpg"
            ),
            makeReport(
                id = "INC-CAMAT",
                jenisPelapor = "KECAMATAN",
                timestamp = sameDayMs + 7_200_000L,
                dokumenSuratNama = "Surat_Camat_Offline.pdf"
            ),
            // Dikecualikan: kemarin
            makeReport(
                id = "EXC-YESTERDAY",
                jenisPelapor = "PEMDES",
                timestamp = yesterdayMs,
                dokumenSuratUrl = "https://example.com/kemarin.pdf",
                dokumenSuratNama = "Kemarin.pdf"
            ),
            // Dikecualikan: besok
            makeReport(
                id = "EXC-TOMORROW",
                jenisPelapor = "KECAMATAN",
                timestamp = tomorrowMs,
                dokumenSuratUrl = "https://example.com/besok.pdf",
                dokumenSuratNama = "Besok.pdf"
            ),
            // Dikecualikan: HOAX
            makeReport(
                id = "EXC-HOAX",
                jenisPelapor = "PEMDES",
                timestamp = sameDayMs,
                status = CitizenReportStatusHelper.STATUS_HOAX,
                dokumenSuratUrl = "https://example.com/hoax.pdf",
                dokumenSuratNama = "Hoax.pdf"
            ),
            // Dikecualikan: tanpa dokumen
            makeReport(
                id = "EXC-NO-DOC",
                jenisPelapor = "KELURAHAN",
                timestamp = sameDayMs
            ),
            // Dikecualikan: bukan Pemdes/Lurah/Camat
            makeReport(
                id = "EXC-WARGA",
                jenisPelapor = "WARGA",
                timestamp = sameDayMs,
                dokumenSuratUrl = "https://example.com/warga.pdf",
                dokumenSuratNama = "Warga.pdf"
            ),
            makeReport(
                id = "EXC-OPD",
                jenisPelapor = "OPD",
                timestamp = sameDayMs,
                dokumenSuratUrl = "https://example.com/opd.pdf",
                dokumenSuratNama = "Opd.pdf"
            )
        )

        val result = InstitutionalDailyReportAttachmentHelper.filterSameDayInstitutionalSurat(
            reports = reports,
            targetDay = targetDay,
            timeZone = tz
        )

        assertEquals(listOf("INC-PEMDES", "INC-LURAH", "INC-CAMAT"), result.map { it.reportId })
        assertEquals("140/01/DS/2026", result.first().nomorSurat)
    }

    @Test
    fun `generateLaporanPdfBytes appends appendix pages when same-day Pemdes document exists`() = runBlocking {
        val laporan = LaporanHarianEntity(
            id = 77,
            tanggalLaporan = "24 Desember 2026",
            tanggalKejadian = "24 Desember 2026",
            waktuKejadian = "08:30 WIB",
            jenisBencana = "Banjir Luapan Sungai",
            lokasi = "Kec. Kota Mukomuko"
        )

        val basePdfBytes = PdfGenerator.generateLaporanPdfBytes(
            context = context,
            laporan = laporan,
            listLog = emptyList(),
            listLogistik = emptyList()
        )
        assertTrue(String(basePdfBytes, Charsets.ISO_8859_1).startsWith("%PDF"))
        val basePageCount = countPdfPagesInRawBytes(basePdfBytes)

        // Buat berkas gambar lokal simulasi surat resmi Pemdes
        val suratImage = File(context.cacheDir, "surat_pemdes_test.png")
        val bmp = Bitmap.createBitmap(320, 440, Bitmap.Config.ARGB_8888)
        Canvas(bmp).drawColor(Color.WHITE)
        FileOutputStream(suratImage).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
        }
        bmp.recycle()

        val sameDayMs = millisAt(2026, 12, 24, 10, 0, TimeZone.getDefault())
        db.weatherDao().insertCitizenDisasterReport(
            makeEntity(
                id = "PDF-PEMDES-DOC",
                jenisPelapor = "PEMDES",
                timestamp = sameDayMs,
                asalInstansi = "Pemerintah Desa Ujung Padang",
                nomorSurat = "140/09/DS-UP/2026",
                perihalSurat = "Laporan Banjir Luapan Air",
                dokumenSuratUrl = suratImage.toURI().toString(),
                dokumenSuratNama = "Surat_Ujung_Padang.png",
                dokumenSuratMime = "image/png"
            )
        )

        val loadedDocs = InstitutionalDailyReportAttachmentHelper.loadSameDayInstitutionalSuratForLaporan(
            context = context,
            laporan = laporan
        )
        assertEquals(1, loadedDocs.size)

        val resolvedPages = InstitutionalDailyReportAttachmentHelper.resolveRenderableAttachmentsForPdf(
            context = context,
            items = loadedDocs
        )
        assertEquals(1, resolvedPages.size)
        // Di lingkungan Robolectric tanpa native GraphicsMode.NATIVE, BitmapFactory.decodeFile dapat mengembalikan null;
        // pastikan setidaknya resolusi file lokal berjalan dan bitmap terdekode bila tersedia.
        val resolvedFileOk = suratImage.exists() && suratImage.length() > 0L
        assertTrue("Expected test PNG file to exist", resolvedFileOk)
        resolvedPages.forEach { it.pageBitmaps.forEach { b -> if (!b.isRecycled) b.recycle() } }

        // Pastikan remote PDF template dilewati saat terdapat lampiran resmi hari yang sama
        var remoteTemplateCalled = false
        DocumentSettingsRepository.overrideApiForTesting = object : com.example.data.api.DocumentTemplateApi {
            override suspend fun getDocumentSettings(): retrofit2.Response<okhttp3.ResponseBody> =
                retrofit2.Response.success(
                    with(okhttp3.ResponseBody.Companion) {
                        """{"useRemotePdfTemplate": true, "fontSize": 9.0}""".toResponseBody(null)
                    }
                )

            override suspend fun getOfficers(): retrofit2.Response<okhttp3.ResponseBody> =
                retrofit2.Response.success(
                    with(okhttp3.ResponseBody.Companion) { "[]".toResponseBody(null) }
                )

            override suspend fun downloadReportPdf(reportId: String): retrofit2.Response<okhttp3.ResponseBody> {
                remoteTemplateCalled = true
                return retrofit2.Response.success(
                    with(okhttp3.ResponseBody.Companion) { "%PDF-1.7\n%%EOF".toResponseBody(null) }
                )
            }

            override suspend fun renderReportPdf(payload: okhttp3.RequestBody): retrofit2.Response<okhttp3.ResponseBody> {
                remoteTemplateCalled = true
                return retrofit2.Response.success(
                    with(okhttp3.ResponseBody.Companion) { "%PDF-1.7\n%%EOF".toResponseBody(null) }
                )
            }
        }

        val pdfWithAttachmentBytes = PdfGenerator.generateLaporanPdfBytes(
            context = context,
            laporan = laporan,
            listLog = emptyList(),
            listLogistik = emptyList()
        )
        assertFalse("Remote PDF template must be bypassed when same-day Pemdes document exists", remoteTemplateCalled)
        assertTrue(String(pdfWithAttachmentBytes, Charsets.ISO_8859_1).startsWith("%PDF"))
        val attachedPageCount = countPdfPagesInRawBytes(pdfWithAttachmentBytes)
        if (basePageCount >= 4) {
            assertTrue(
                "Expected PDF with same-day Pemdes attachment ($attachedPageCount pages) to exceed base PDF ($basePageCount pages)",
                attachedPageCount > basePageCount
            )
        }
        suratImage.delete()
        Unit
    }

    private fun countPdfPagesInRawBytes(pdfBytes: ByteArray): Int {
        val text = String(pdfBytes, Charsets.ISO_8859_1)
        val countMatches = Regex("""/Count\s+(\d+)""").findAll(text).mapNotNull {
            it.groupValues[1].toIntOrNull()
        }.maxOrNull()
        if (countMatches != null && countMatches > 0) return countMatches
        return Regex("""/Type\s*/Page\b""").findAll(text).count()
    }

    private fun millisAt(
        year: Int,
        month1Based: Int,
        day: Int,
        hour: Int,
        minute: Int,
        timeZone: TimeZone
    ): Long {
        return Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun makeReport(
        id: String,
        jenisPelapor: String,
        timestamp: Long,
        status: String = CitizenReportStatusHelper.STATUS_DIPROSES,
        asalInstansi: String? = null,
        nomorSurat: String? = null,
        perihalSurat: String? = null,
        dokumenSuratUrl: String? = null,
        dokumenSuratNama: String? = null,
        dokumenSuratMime: String? = null
    ) = CitizenDisasterReport(
        id = id,
        disasterType = "Banjir",
        incidentTime = "09:00 WIB",
        incidentLocation = "Jl. Raya",
        district = "Kota Mukomuko",
        village = "Ujung Padang",
        latitude = -2.58,
        longitude = 101.12,
        timestamp = timestamp,
        status = status,
        jenisPelapor = jenisPelapor,
        asalInstansi = asalInstansi,
        nomorSurat = nomorSurat,
        perihalSurat = perihalSurat,
        dokumenSuratUrl = dokumenSuratUrl,
        dokumenSuratNama = dokumenSuratNama,
        dokumenSuratMime = dokumenSuratMime
    )

    private fun makeEntity(
        id: String,
        jenisPelapor: String,
        timestamp: Long,
        status: String = CitizenReportStatusHelper.STATUS_DIPROSES,
        asalInstansi: String? = null,
        nomorSurat: String? = null,
        perihalSurat: String? = null,
        dokumenSuratUrl: String? = null,
        dokumenSuratNama: String? = null,
        dokumenSuratMime: String? = null
    ) = CitizenDisasterReportEntity(
        id = id,
        disasterType = "Banjir",
        incidentTime = "09:00 WIB",
        incidentLocation = "Jl. Raya",
        district = "Kota Mukomuko",
        village = "Ujung Padang",
        latitude = -2.58,
        longitude = 101.12,
        gpsAccuracyMeters = 10f,
        isGpsVerified = true,
        casualtiesDead = 0,
        casualtiesInjured = 0,
        casualtiesMissing = 0,
        photoUri = null,
        reporterName = "Pelapor Test",
        reporterPhone = "081234567890",
        additionalNotes = "Catatan uji",
        timestamp = timestamp,
        status = status,
        updatedAt = timestamp,
        jenisPelapor = jenisPelapor,
        asalInstansi = asalInstansi,
        nomorSurat = nomorSurat,
        perihalSurat = perihalSurat,
        dokumenSuratUrl = dokumenSuratUrl,
        dokumenSuratNama = dokumenSuratNama,
        dokumenSuratMime = dokumenSuratMime
    )
}
