package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.DocumentSettingsRepository
import com.example.data.repository.TteApprovalRepository
import com.example.model.CitizenDisasterReport
import com.example.model.SignatureRequestRecord
import com.example.model.TteDocumentCategory
import com.example.ui.components.DisasterChartCategory
import com.example.ui.components.MonthlyDisasterSummary
import com.example.ui.components.PieSliceData
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CitizenModeDocumentPrivacyTest {

    private lateinit var context: Context
    private lateinit var officerAuth: OfficerAuthManager
    private lateinit var tteRepo: TteApprovalRepository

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
        tteRepo = TteApprovalRepository.getInstance(context)
        tteRepo.clearConfidentialCache()
    }

    @After
    fun tearDown() {
        officerAuth.logoutOfficer()
        officerAuth.clearSavedNipFromSecureStorage()
        tteRepo.clearConfidentialCache()
        DocumentSettingsRepository.resetForTesting()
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

        override fun drawText(text: CharArray, index: Int, count: Int, x: Float, y: Float, paint: Paint) {
            if (index >= 0 && count >= 0 && index + count <= text.size) {
                capturedStrings.add(String(text, index, count))
            }
            super.drawText(text, index, count, x, y, paint)
        }

        fun normalizedRenderedText(): String =
            capturedStrings.joinToString("\n").replace(Regex("[ \\t]+"), " ")
    }

    @Suppress("UNCHECKED_CAST")
    private fun seedCachedOfficerAndApprovedTteRecords() {
        // Simulasikan kondisi nyata: sebelumnya petugas pernah login (saved_nip masih ada di SecureStorage)
        // dan tersedia rekor TTE disetujui lokal, tetapi saat ini pengguna berada di Mode Warga (sudah logout).
        officerAuth.saveNipToSecureStorage(
            nip = "197401282006041006",
            fullName = "HITATUN ARAZAK",
            role = "Manajer Pusdalops-PB",
            shift = "Shift Siaga 24 Jam"
        )
        officerAuth.logoutOfficer()

        val seededRecords = listOf(
            SignatureRequestRecord(
                docId = "tte-bmkg-001",
                mailId = TteDocumentCategory.buildStableKey(
                    TteDocumentCategory.BULETIN_CUACA_BMKG,
                    "BMKG_15_KECAMATAN"
                ),
                mailType = TteDocumentCategory.BULETIN_CUACA_BMKG,
                status = "APPROVED",
                targetSignatory = "197401282006041006",
                targetSignatoryName = "HITATUN ARAZAK",
                targetSignatoryJabatan = "Manajer Pusdalops-PB",
                targetSignatoryRole = "Manajer Pusdalops-PB BPBD Mukomuko"
            ),
            SignatureRequestRecord(
                docId = "tte-analytics-001",
                mailId = TteDocumentCategory.buildStableKey(
                    TteDocumentCategory.ANALISIS_TREN_BENCANA,
                    "2026_15 Kecamatan Kab. Mukomuko_false"
                ),
                mailType = TteDocumentCategory.ANALISIS_TREN_BENCANA,
                status = "APPROVED",
                targetSignatory = "197906072006041011",
                targetSignatoryName = "RURI IRWANDI, ST, MT",
                targetSignatoryJabatan = "Kepala Pelaksana BPBD Mukomuko",
                targetSignatoryRole = "Kepala Pelaksana BPBD Mukomuko"
            )
        )
        val field = TteApprovalRepository::class.java.getDeclaredField("_allRequests")
        field.isAccessible = true
        (field.get(tteRepo) as MutableStateFlow<List<SignatureRequestRecord>>).value = seededRecords
    }

    private fun sampleMonthlyData(): List<MonthlyDisasterSummary> = listOf(
        MonthlyDisasterSummary(
            monthIndex = 0,
            monthShort = "Jan",
            monthFull = "Januari",
            countsByCategory = mapOf(DisasterChartCategory.BANJIR to 3),
            casualtiesAffected = 12,
            resolvedCount = 3,
            topDistrict = "Kota Mukomuko"
        )
    )

    private fun samplePieSlices(): List<PieSliceData> = listOf(
        PieSliceData(
            label = DisasterChartCategory.BANJIR.label,
            shortLabel = DisasterChartCategory.BANJIR.shortLabel,
            count = 3,
            percentage = 100f,
            color = DisasterChartCategory.BANJIR.color
        )
    )

    @Test
    fun citizenMode_hidesOfficerAndSignatoryNamesAcrossAllAccessibleDocuments_evenWithCachedCredentials() {
        seedCachedOfficerAndApprovedTteRecords()
        assertFalse(DocumentSettingsRepository.isOfficialOfficerSessionActive(context))

        // 1. Verifikasi helper terpusat (dipakai oleh Peta Cuaca, BMKG, Statistik Bulanan, Literasi Hukum, Dokumen Teknis)
        val settings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
        val resolvedOfficer = DocumentSettingsRepository.resolveOfficerIdentity(context, settings = settings)
        val publicSigState = ReportExporter.resolveDocumentSignatureBoxState(
            context = context,
            defaultRoleTitle = "Petugas / Manajer Pusdalops-PB",
            resolvedOfficer = resolvedOfficer,
            approvedTte = tteRepo.allRequests.value.firstOrNull()
        )
        assertFalse(publicSigState.showOfficerIdentity)
        assertNull(publicSigState.approvedTte)
        assertFalse(publicSigState.primaryText.contains("HITATUN", ignoreCase = true))
        assertFalse(publicSigState.secondaryText.contains("19740128", ignoreCase = true))
        assertTrue(publicSigState.primaryText.contains("Informasi Publik", ignoreCase = true))
        assertTrue(publicSigState.secondaryText.contains("Mode Warga", ignoreCase = true))

        // 2. Render langsung Tabel Prakiraan Cuaca BMKG 15 Kecamatan pada Mode Warga
        val bmkgBmp = Bitmap.createBitmap(ReportExporter.A4_PAGE_WIDTH, ReportExporter.A4_PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val bmkgCanvas = TextRecordingCanvas(bmkgBmp)
        ReportExporter.drawBmkgForecastPageToCanvas(
            context = context,
            canvas = bmkgCanvas,
            pageWidth = ReportExporter.A4_PAGE_WIDTH,
            pageHeight = ReportExporter.A4_PAGE_HEIGHT,
            allDistrictsSummary = emptyList()
        )
        val bmkgText = bmkgCanvas.normalizedRenderedText()
        assertFalse("Mode Warga BMKG PDF tidak boleh menampilkan nama HITATUN ARAZAK: $bmkgText", bmkgText.contains("HITATUN", ignoreCase = true))
        assertFalse("Mode Warga BMKG PDF tidak boleh menampilkan NIP petugas: $bmkgText", bmkgText.contains("197401282006041006"))
        assertFalse("Mode Warga BMKG PDF tidak boleh menampilkan label 'Petugas:'", bmkgText.contains("Petugas:", ignoreCase = true))
        assertTrue("Mode Warga BMKG PDF harus menampilkan atribusi Mode Warga", bmkgText.contains("Mode Warga", ignoreCase = true))
        bmkgBmp.recycle()

        // 3. Render langsung Statistik Bencana Bulanan pada Mode Warga
        val analyticsBmp = Bitmap.createBitmap(ReportExporter.A4_PAGE_WIDTH, ReportExporter.A4_PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val analyticsCanvas = TextRecordingCanvas(analyticsBmp)
        ReportExporter.drawMonthlyDisasterAnalyticsPage(
            context = context,
            canvas = analyticsCanvas,
            monthlyData = sampleMonthlyData(),
            pieSlices = samplePieSlices(),
            selectedYear = 2026,
            scopeLabel = "15 Kecamatan Kab. Mukomuko"
        )
        val analyticsText = analyticsCanvas.normalizedRenderedText()
        assertFalse("Mode Warga Statistik PDF tidak boleh menampilkan HITATUN: $analyticsText", analyticsText.contains("HITATUN", ignoreCase = true))
        assertFalse("Mode Warga Statistik PDF tidak boleh menampilkan RURI IRWANDI: $analyticsText", analyticsText.contains("RURI IRWANDI", ignoreCase = true))
        assertFalse("Mode Warga Statistik PDF tidak boleh menampilkan NIP pejabat: $analyticsText", analyticsText.contains("197906072006041011"))
        assertFalse("Mode Warga Statistik PDF tidak boleh menampilkan NIP petugas: $analyticsText", analyticsText.contains("197401282006041006"))
        assertTrue("Mode Warga Statistik PDF harus menampilkan label Mode Warga", analyticsText.contains("Mode Warga", ignoreCase = true))
        analyticsBmp.recycle()

        // 4. Render langsung Blok Tanda Tangan Piramida Terbalik pada Mode Warga
        val sigBmp = Bitmap.createBitmap(ReportExporter.A4_PAGE_WIDTH, ReportExporter.A4_PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val sigCanvas = TextRecordingCanvas(sigBmp)
        ReportExporter.drawBlokTandaTanganPiramidaTerbalik(
            canvas = sigCanvas,
            pageWidth = ReportExporter.A4_PAGE_WIDTH,
            startY = 120f,
            context = context,
            documentSettings = settings
        )
        val sigText = sigCanvas.normalizedRenderedText()
        assertFalse("Mode Warga Piramida TTD tidak boleh menampilkan nama pejabat: $sigText", sigText.contains("HITATUN", ignoreCase = true))
        assertFalse("Mode Warga Piramida TTD tidak boleh menampilkan nama Kalaksa: $sigText", sigText.contains("RURI IRWANDI", ignoreCase = true))
        assertFalse("Mode Warga Piramida TTD tidak boleh menampilkan NIP: $sigText", sigText.contains("NIP.", ignoreCase = true))
        assertTrue("Mode Warga Piramida TTD harus menampilkan penanda Mode Warga", sigText.contains("Mode Warga", ignoreCase = true))
        sigBmp.recycle()

        // 5. Render langsung Peta Cuaca 15 Kecamatan pada Mode Warga & verifikasi teks kanvas
        val weatherBmp = Bitmap.createBitmap(ReportExporter.A4_PAGE_WIDTH, ReportExporter.A4_PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val weatherCanvas = TextRecordingCanvas(weatherBmp)
        ReportExporter.drawWeatherMapPageToCanvas(
            context = context,
            canvas = weatherCanvas,
            pageWidth = ReportExporter.A4_PAGE_WIDTH,
            pageHeight = ReportExporter.A4_PAGE_HEIGHT,
            items = emptyList(),
            activeLayerName = "Suhu Udara",
            documentSettings = settings
        )
        val weatherText = weatherCanvas.normalizedRenderedText()
        assertFalse("Mode Warga Peta Cuaca PDF tidak boleh menampilkan nama HITATUN: $weatherText", weatherText.contains("HITATUN", ignoreCase = true))
        assertFalse("Mode Warga Peta Cuaca PDF tidak boleh menampilkan NIP petugas: $weatherText", weatherText.contains("197401282006041006"))
        assertFalse("Mode Warga Peta Cuaca PDF tidak boleh menampilkan label 'Petugas:'", weatherText.contains("Petugas:", ignoreCase = true))
        assertTrue("Mode Warga Peta Cuaca PDF harus menampilkan penanda Mode Warga", weatherText.contains("Mode Warga", ignoreCase = true))
        weatherBmp.recycle()

        // 6. Verifikasi helper metadata petugas untuk Dokumen Literasi Hukum / Teknis / Keynote pada Mode Warga
        val legalMetaText = ReportExporter.resolveOfficerMetaTextForMode(
            context = context,
            officialText = "Disusun oleh: ${resolvedOfficer.formattedName} (NIP. ${resolvedOfficer.nipLine})",
            publicModeText = "Akses Publik: Mode Warga (Pusdalops-PB BPBD Kab. Mukomuko)"
        )
        assertFalse(legalMetaText.contains("HITATUN", ignoreCase = true))
        assertFalse(legalMetaText.contains("197401282006041006"))
        assertTrue(legalMetaText.contains("Mode Warga", ignoreCase = true))

        val sampleReport = CitizenDisasterReport(
            id = "rep-citizen-1",
            disasterType = "Banjir",
            incidentTime = "07/12/2026 08:00",
            district = "Kota Mukomuko",
            village = "Ujung Padang",
            incidentLocation = "Jl. Imam Bonjol",
            latitude = -2.58,
            longitude = 101.12,
            status = "Divalidasi",
            reporterName = "Warga",
            reporterPhone = "081200000000"
        )
        ReportExporter.exportToCsv(context, listOf(sampleReport))
        val csvFile = File(File(context.cacheDir, "exported_reports"), "Laporan_Bencana_Pusdalops_Mukomuko.csv")
        assertTrue(csvFile.exists())
        val csvContent = csvFile.readText()
        assertFalse("CSV Mode Warga tidak boleh memuat HITATUN: $csvContent", csvContent.contains("HITATUN", ignoreCase = true))
        assertFalse("CSV Mode Warga tidak boleh memuat NIP petugas: $csvContent", csvContent.contains("197401282006041006"))
        assertTrue(csvContent.contains("Mode Warga (Publik)"))
    }

    @Test
    fun officialOfficerSession_displaysSignatoryAndOfficerNamesInSignatureBlock() {
        officerAuth.loginOfficerDirectly(
            name = "HITATUN ARAZAK",
            badgeId = "197401282006041006",
            shift = "Shift Siaga 24 Jam",
            role = "Manajer Pusdalops-PB"
        )
        assertTrue(DocumentSettingsRepository.isOfficialOfficerSessionActive(context))

        // 1. Tabel Prakiraan Cuaca BMKG dalam Sesi Login Petugas Resmi wajib menampilkan nama & NIP pejabat
        val bmkgBmp = Bitmap.createBitmap(ReportExporter.A4_PAGE_WIDTH, ReportExporter.A4_PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val bmkgCanvas = TextRecordingCanvas(bmkgBmp)
        ReportExporter.drawBmkgForecastPageToCanvas(
            context = context,
            canvas = bmkgCanvas,
            pageWidth = ReportExporter.A4_PAGE_WIDTH,
            pageHeight = ReportExporter.A4_PAGE_HEIGHT,
            allDistrictsSummary = emptyList()
        )
        val bmkgText = bmkgCanvas.normalizedRenderedText()
        assertTrue("Sesi Petugas Resmi harus menampilkan HITATUN ARAZAK: $bmkgText", bmkgText.contains("HITATUN ARAZAK", ignoreCase = true))
        assertTrue("Sesi Petugas Resmi harus menampilkan NIP petugas: $bmkgText", bmkgText.contains("197401282006041006"))
        assertTrue("Sesi Petugas Resmi harus menampilkan 'Disahkan Oleh:'", bmkgText.contains("Disahkan Oleh:", ignoreCase = true))
        bmkgBmp.recycle()

        // 2. Statistik Bencana Bulanan dalam Sesi Login Petugas Resmi wajib menampilkan nama & NIP petugas
        val analyticsBmp = Bitmap.createBitmap(ReportExporter.A4_PAGE_WIDTH, ReportExporter.A4_PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val analyticsCanvas = TextRecordingCanvas(analyticsBmp)
        ReportExporter.drawMonthlyDisasterAnalyticsPage(
            context = context,
            canvas = analyticsCanvas,
            monthlyData = sampleMonthlyData(),
            pieSlices = samplePieSlices(),
            selectedYear = 2026,
            scopeLabel = "15 Kecamatan Kab. Mukomuko"
        )
        val analyticsText = analyticsCanvas.normalizedRenderedText()
        assertTrue("Sesi Petugas Resmi Statistik PDF harus menampilkan HITATUN ARAZAK: $analyticsText", analyticsText.contains("HITATUN ARAZAK", ignoreCase = true))
        assertTrue("Sesi Petugas Resmi Statistik PDF harus menampilkan NIP petugas: $analyticsText", analyticsText.contains("197401282006041006"))
        analyticsBmp.recycle()
        // 3. Peta Cuaca 15 Kecamatan dalam Sesi Login Petugas Resmi wajib menampilkan nama & NIP petugas
        val weatherBmp = Bitmap.createBitmap(ReportExporter.A4_PAGE_WIDTH, ReportExporter.A4_PAGE_HEIGHT, Bitmap.Config.ARGB_8888)
        val weatherCanvas = TextRecordingCanvas(weatherBmp)
        ReportExporter.drawWeatherMapPageToCanvas(
            context = context,
            canvas = weatherCanvas,
            pageWidth = ReportExporter.A4_PAGE_WIDTH,
            pageHeight = ReportExporter.A4_PAGE_HEIGHT,
            items = emptyList(),
            activeLayerName = "Suhu Udara"
        )
        val weatherText = weatherCanvas.normalizedRenderedText()
        assertTrue("Sesi Petugas Resmi Peta Cuaca PDF harus menampilkan HITATUN ARAZAK: $weatherText", weatherText.contains("HITATUN ARAZAK", ignoreCase = true))
        assertTrue("Sesi Petugas Resmi Peta Cuaca PDF harus menampilkan NIP petugas: $weatherText", weatherText.contains("197401282006041006"))
        weatherBmp.recycle()
    }
}
