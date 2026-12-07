package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.example.data.local.LaporanHarianEntity
import com.example.data.local.LaporanHarianWithLogKomunikasi
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.DocumentSettingsRepository
import com.example.model.SignatureRequestRecord
import com.example.model.TteDocumentCategory
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MonthlyDailyReportArchiveTest {

    private lateinit var context: Context
    private lateinit var officerAuth: OfficerAuthManager
    private val jakartaTz: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")

    @Before
    fun setUp() {
        context = RuntimeEnvironment.getApplication()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        DocumentSettingsRepository.resetForTesting()
        DocumentSettingsRepository.disableFirestoreForTesting = true
        officerAuth = OfficerAuthManager(context)
        officerAuth.logoutOfficer()
        officerAuth.clearSavedNipFromSecureStorage()
        File(context.filesDir, "Arsip_Laporan_Harian").deleteRecursively()
        context.getSharedPreferences("sipagar_monthly_daily_archive_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @After
    fun tearDown() {
        officerAuth.logoutOfficer()
        officerAuth.clearSavedNipFromSecureStorage()
        DocumentSettingsRepository.resetForTesting()
        File(context.filesDir, "Arsip_Laporan_Harian").deleteRecursively()
    }

    private class TextRecordingCanvas(bitmap: Bitmap) : Canvas(bitmap) {
        val capturedStrings = mutableListOf<String>()

        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
            capturedStrings.add(text)
            super.drawText(text, x, y, paint)
        }

        override fun drawText(text: String, start: Int, end: Int, x: Float, y: Float, paint: Paint) {
            if (start in 0..end && end <= text.length) {
                capturedStrings.add(text.substring(start, end))
            }
            super.drawText(text, start, end, x, y, paint)
        }

        override fun drawText(text: CharSequence, start: Int, end: Int, x: Float, y: Float, paint: Paint) {
            if (start in 0..end && end <= text.length) {
                capturedStrings.add(text.subSequence(start, end).toString())
            }
            super.drawText(text, start, end, x, y, paint)
        }

        fun normalizedRenderedText(): String =
            capturedStrings.joinToString("\n").replace(Regex("[ \\t]+"), " ")
    }

    private fun jakartaMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(jakartaTz).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun parseYearMonthKey_supportsIndonesianSlashAndIsoFormats() {
        val decSlash = MonthlyDailyReportArchiveManager.parseYearMonthKey("31/12/2026")
        assertEquals(2026, decSlash.year)
        assertEquals(12, decSlash.month)
        assertEquals("2026-12_Desember_2026", decSlash.folderName)
        assertEquals("01 Januari 2027", decSlash.rolloverCutoffLabel)

        val decIndo = MonthlyDailyReportArchiveManager.parseYearMonthKey("Senin, 07 Desember 2026")
        assertEquals(2026, decIndo.year)
        assertEquals(12, decIndo.month)

        val janIso = MonthlyDailyReportArchiveManager.parseYearMonthKey("2027-01-01")
        assertEquals(2027, janIso.year)
        assertEquals(1, janIso.month)
    }

    @Test
    fun rollover_separatesPreviousMonthTteReportsIntoMonthlyFolderOnDay1OfNextMonth() {
        val decReport = LaporanHarianEntity(
            id = 101,
            tanggalLaporan = "18 Desember 2026",
            jenisBencana = "Banjir Luapan Sungai",
            tanggalKejadian = "18 Desember 2026",
            lokasi = "Desa Retak Mudik, Kec. Sungai Rumbai",
            koordinat = "-2.7010, 101.2100",
            korbanLuka = 2,
            korbanMeninggal = 0,
            operatorName = "YUDHA SOFRIANTO, S.A.P."
        )
        val decDraftUnsigned = LaporanHarianEntity(
            id = 102,
            tanggalLaporan = "22 Desember 2026",
            jenisBencana = "Angin Kencang",
            tanggalKejadian = "22 Desember 2026",
            lokasi = "Kec. Ipuh",
            koordinat = "-3.0050, 101.4900"
        )
        val janReport = LaporanHarianEntity(
            id = 103,
            tanggalLaporan = "01 Januari 2027",
            jenisBencana = "Gempa Bumi Tektonik",
            tanggalKejadian = "01 Januari 2027",
            lokasi = "Kec. Kota Mukomuko",
            koordinat = "-2.5830, 101.1240"
        )

        val decMailKey = PdfGenerator.buildLaporanTteDocumentKey(decReport)
        val janMailKey = PdfGenerator.buildLaporanTteDocumentKey(janReport)

        val tteRecords = listOf(
            SignatureRequestRecord(
                id = "req-op",
                docId = "doc-dec-op-01",
                docTitle = "Laporan Harian • Banjir Luapan Sungai (Kec. Sungai Rumbai)",
                mailId = decMailKey,
                mailType = TteDocumentCategory.LAPORAN_HARIAN,
                nomorSurat = "300.2.3/018/PUSDALOPS/BPBD-MMK/XII/2026",
                tanggal = "18 Desember 2026",
                targetSignatoryName = "YUDHA SOFRIANTO, S.A.P.",
                status = "APPROVED",
                approvedAtMillis = jakartaMillis(2026, 12, 18, 14, 0)
            ),
            SignatureRequestRecord(
                id = "req-mgr",
                docId = "doc-dec-mgr-01",
                docTitle = "Laporan Harian • Banjir Luapan Sungai (Kec. Sungai Rumbai)",
                mailId = decMailKey,
                mailType = TteDocumentCategory.LAPORAN_HARIAN,
                nomorSurat = "300.2.3/018/PUSDALOPS/BPBD-MMK/XII/2026",
                tanggal = "18 Desember 2026",
                targetSignatoryName = "HITATUN ARAZAK",
                status = "APPROVED",
                approvedAtMillis = jakartaMillis(2026, 12, 18, 15, 30)
            ),
            SignatureRequestRecord(
                id = "req-jan",
                docId = "doc-jan-01",
                docTitle = "Laporan Harian • Gempa Bumi Tektonik (Kec. Kota Mukomuko)",
                mailId = janMailKey,
                mailType = TteDocumentCategory.LAPORAN_HARIAN,
                nomorSurat = "300.2.3/001/PUSDALOPS/BPBD-MMK/I/2027",
                tanggal = "01 Januari 2027",
                targetSignatoryName = "HITATUN ARAZAK",
                status = "APPROVED",
                approvedAtMillis = jakartaMillis(2027, 1, 1, 9, 0)
            )
        )

        val roomList = listOf(
            LaporanHarianWithLogKomunikasi(decReport),
            LaporanHarianWithLogKomunikasi(decDraftUnsigned),
            LaporanHarianWithLogKomunikasi(janReport)
        )

        val beforeRollover = MonthlyDailyReportArchiveManager.buildArchiveSnapshotFromInputs(
            context = context,
            roomReports = roomList.take(2),
            allTteRequests = tteRecords.take(2),
            referenceTimeMillis = jakartaMillis(2026, 12, 31, 23, 45)
        )
        assertTrue(beforeRollover.archivedPreviousMonthFolders.isEmpty())
        assertNotNull(beforeRollover.currentMonthFolder)
        assertEquals("2026-12", beforeRollover.currentMonthFolder?.yearMonth?.formattedKey)

        val afterRollover = MonthlyDailyReportArchiveManager.buildArchiveSnapshotFromInputs(
            context = context,
            roomReports = roomList,
            allTteRequests = tteRecords,
            referenceTimeMillis = jakartaMillis(2027, 1, 1, 0, 5)
        )
        assertEquals(1, afterRollover.archivedPreviousMonthFolders.size)
        val archivedDec = afterRollover.archivedPreviousMonthFolders.first()
        assertEquals("2026-12_Desember_2026", archivedDec.yearMonth.folderName)
        assertTrue(archivedDec.isPreviousMonthArchived)
        assertEquals(1, archivedDec.tteSignedReports.size)
        assertEquals(1, archivedDec.pendingOrUnsignedCount)
        assertEquals("300.2.3/018/PUSDALOPS/BPBD-MMK/XII/2026", archivedDec.tteSignedReports.first().nomorSurat)
        assertEquals(2, archivedDec.tteSignedReports.first().tteRecords.size)
        assertNotNull(afterRollover.newlyRolledOverFolder)
        assertEquals("2026-12", afterRollover.newlyRolledOverFolder?.yearMonth?.formattedKey)
        assertEquals("2027-01", afterRollover.currentMonthFolder?.yearMonth?.formattedKey)
        assertEquals(1, afterRollover.currentMonthFolder?.tteSignedReports?.size)
    }

    @Test
    fun materializeMonthlyFolder_writesCoverTteReportsAndAuditBundleIntoMonthDirectory() = runBlocking {
        val decReport = LaporanHarianEntity(
            id = 201,
            tanggalLaporan = "20 Desember 2026",
            jenisBencana = "Tanah Longsor",
            tanggalKejadian = "20 Desember 2026",
            lokasi = "Kec. Lubuk Pinang",
            koordinat = "-2.5120, 101.0890",
            upayaDilakukan = "Pembersihan material longsor bersama TRC.",
            kondisiMutakhir = "Akses jalan kembali normal."
        )
        val decMailKey = PdfGenerator.buildLaporanTteDocumentKey(decReport)
        val tteRecord = SignatureRequestRecord(
            id = "req-dec-201",
            docId = "doc-dec-201",
            docTitle = "Laporan Harian • Tanah Longsor (Kec. Lubuk Pinang)",
            mailId = decMailKey,
            mailType = TteDocumentCategory.LAPORAN_HARIAN,
            nomorSurat = "300.2.3/020/PUSDALOPS/BPBD-MMK/XII/2026",
            tanggal = "20 Desember 2026",
            targetSignatoryName = "HITATUN ARAZAK",
            status = "APPROVED",
            approvedAtMillis = jakartaMillis(2026, 12, 20, 16, 0)
        )

        val snap = MonthlyDailyReportArchiveManager.buildArchiveSnapshotFromInputs(
            context = context,
            roomReports = listOf(LaporanHarianWithLogKomunikasi(decReport)),
            allTteRequests = listOf(tteRecord),
            referenceTimeMillis = jakartaMillis(2027, 1, 1, 8, 0)
        )
        val folder = snap.archivedPreviousMonthFolders.first()

        val result = MonthlyDailyReportArchiveManager.materializeMonthlyFolder(
            context = context,
            folder = folder,
            includeAuditBundle = true,
            alsoExportToPublicDownloads = false
        )

        assertTrue(result.folderDir.exists())
        assertTrue(result.folderDir.absolutePath.endsWith("Arsip_Laporan_Harian/2026-12_Desember_2026"))
        assertTrue(result.coverFile.exists())
        assertTrue(result.coverFile.name == "00_COVER_ARSIP_LAPORAN_HARIAN_2026-12.pdf")
        assertTrue(result.coverFile.length() > 100L)
        assertEquals("%PDF", String(result.coverFile.readBytes().take(4).toByteArray()))
        assertEquals(1, result.reportFiles.size)
        assertTrue(result.reportFiles.first().exists())
        assertTrue(result.reportFiles.first().name.endsWith("_TTE.pdf"))
        assertNotNull(result.bundleFile)
        assertTrue(result.bundleFile!!.exists())
        assertEquals("00_BUNDEL_AUDIT_LAPORAN_HARIAN_2026-12.pdf", result.bundleFile!!.name)
    }

    @Test
    fun renderMonthlyCoverPages_includesOfficialMetadataAndRespectsCitizenPrivacyMode() {
        val decReport = LaporanHarianEntity(
            id = 301,
            tanggalLaporan = "28 Desember 2026",
            jenisBencana = "Cuaca Ekstrem",
            tanggalKejadian = "28 Desember 2026",
            lokasi = "Kec. Penarik",
            koordinat = "-2.6500, 101.2000"
        )
        val decMailKey = PdfGenerator.buildLaporanTteDocumentKey(decReport)
        val tteRecord = SignatureRequestRecord(
            id = "req-dec-301",
            docId = "doc-dec-301",
            docTitle = "Laporan Harian • Cuaca Ekstrem (Kec. Penarik)",
            mailId = decMailKey,
            mailType = TteDocumentCategory.LAPORAN_HARIAN,
            nomorSurat = "300.2.3/028/PUSDALOPS/BPBD-MMK/XII/2026",
            tanggal = "28 Desember 2026",
            targetSignatoryName = "HITATUN ARAZAK",
            status = "APPROVED",
            approvedAtMillis = jakartaMillis(2026, 12, 28, 12, 0)
        )
        val folder = MonthlyDailyReportArchiveManager.buildArchiveSnapshotFromInputs(
            context = context,
            roomReports = listOf(LaporanHarianWithLogKomunikasi(decReport)),
            allTteRequests = listOf(tteRecord),
            referenceTimeMillis = jakartaMillis(2027, 1, 1, 7, 0)
        ).archivedPreviousMonthFolders.first()

        val officialCanvases = mutableListOf<TextRecordingCanvas>()
        MonthlyDailyReportArchiveManager.renderMonthlyCoverPages(
            context = context,
            folder = folder,
            isOfficialSessionOverride = true,
            startPage = { _ ->
                val bmp = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888)
                TextRecordingCanvas(bmp).also { officialCanvases.add(it) }
            },
            finishPage = {}
        )
        val officialText = officialCanvases.joinToString("\n") { it.normalizedRenderedText() }
        assertTrue(officialText.contains("SAMPUL ARSIP BULANAN"))
        assertTrue(officialText.contains("PERIODE BULAN DESEMBER 2026"))
        assertTrue(officialText.contains("Arsip_Laporan_Harian/2026-12_Desember_2026"))
        assertTrue(officialText.contains("01 Januari 2027"))
        assertTrue(officialText.contains("CHECKLIST KELENGKAPAN AUDIT FISIK"))
        assertTrue(officialText.contains("HITATUN ARAZAK"))

        val citizenCanvases = mutableListOf<TextRecordingCanvas>()
        MonthlyDailyReportArchiveManager.renderMonthlyCoverPages(
            context = context,
            folder = folder,
            isOfficialSessionOverride = false,
            startPage = { _ ->
                val bmp = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888)
                TextRecordingCanvas(bmp).also { citizenCanvases.add(it) }
            },
            finishPage = {}
        )
        val citizenText = citizenCanvases.joinToString("\n") { it.normalizedRenderedText() }
        assertTrue(citizenText.contains("SAMPUL ARSIP BULANAN"))
        assertFalse(citizenText.contains("HITATUN ARAZAK"))
        assertNull(
            MonthlyDailyReportArchiveManager.buildArchiveSnapshotFromInputs(
                context = context,
                roomReports = emptyList(),
                allTteRequests = emptyList(),
                referenceTimeMillis = jakartaMillis(2027, 1, 1, 7, 0)
            ).newlyRolledOverFolder
        )
    }
}
