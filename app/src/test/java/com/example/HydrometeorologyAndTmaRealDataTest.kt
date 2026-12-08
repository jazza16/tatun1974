package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.api.BmkgNowcastingCapService
import com.example.data.api.BmkgRainfallNature
import com.example.data.api.HydrometeorologyAnomalyService
import com.example.data.api.SoilSaturationRiskLevel
import com.example.data.local.AppDatabase
import com.example.data.repository.TmaAlertStatus
import com.example.data.repository.TmaMonitoringRepository
import com.example.data.repository.WeatherRepository
import com.example.model.MukomukoDistricts
import com.example.util.DisasterTriageLevel
import com.example.util.DisasterTriageNotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HydrometeorologyAndTmaRealDataTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TmaMonitoringRepository.clearAllLocalTmaObservations(context)
    }

    @Test
    fun bmkgCapRssParser_returnsZeroBengkuluAlertsWhenProvinceHasNoActiveWarning_noDummyAlerts() {
        val sampleNationalRssWithoutBengkulu = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0">
              <channel>
                <title>BMKG Nowcast Alerts</title>
                <lastBuildDate>Sat, 05 Dec 2026 07:00:00 +0000</lastBuildDate>
                <item>
                  <title>Hujan Lebat di Provinsi Jawa Barat</title>
                  <link>https://www.bmkg.go.id/alerts/nowcast/id/CJH2026_alert.xml</link>
                  <description>Berpotensi terjadi hujan sedang-lebat di Bogor dan Depok.</description>
                  <pubDate>Sat, 05 Dec 2026 14:00:00 +0700</pubDate>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val parsed = BmkgNowcastingCapService.parseBmkgRssFeedXml(sampleNationalRssWithoutBengkulu)
        assertEquals(1, parsed.totalItemsCount)
        assertTrue(
            "Tidak boleh ada alert Bengkulu palsu saat RSS resmi BMKG tidak memuat Bengkulu",
            parsed.bengkuluItems.isEmpty()
        )
    }

    @Test
    fun bmkgCapXmlParser_extractsMukomukoDistrictsAndMapsToDetailedEarlyWarning() {
        val rssItem = BmkgNowcastingCapService.RssItemRaw(
            title = "Peringatan Dini Cuaca Provinsi Bengkulu",
            link = "https://www.bmkg.go.id/alerts/nowcast/id/CBK20261205_alert.xml",
            description = "Potensi hujan lebat disertai kilat/petir di Kabupaten Mukomuko.",
            author = "BMKG Stasiun Meteorologi Fatmawati Soekarno Bengkulu",
            pubDate = "Sat, 05 Dec 2026 14:15:00 +0700"
        )

        val capDetailXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <alert xmlns="urn:oasis:names:tc:emergency:cap:1.2">
              <identifier>2.49.0.1.360.0.20261205141500</identifier>
              <info>
                <event>Hujan Lebat Disertai Petir dan Angin Kencang</event>
                <urgency>Immediate</urgency>
                <severity>Severe</severity>
                <certainty>Observed</certainty>
                <effective>05 Des 2026 14:20 WIB</effective>
                <expires>05 Des 2026 17:00 WIB</expires>
                <senderName>BMKG (Badan Meteorologi, Klimatologi, dan Geofisika)</senderName>
                <headline>Peringatan Dini Cuaca Wilayah Bengkulu</headline>
                <description>Berpotensi terjadi hujan sedang hingga lebat yang dapat disertai kilat/petir dan angin kencang di Kabupaten Mukomuko: Kota Mukomuko, Lubuk Pinang, V Koto, XIV Koto, Ipuh.</description>
                <instruction>Waspadai potensi genangan air dan pohon tumbang; pantau debit Sungai Manjunto.</instruction>
                <area>
                  <areaDesc>Kabupaten Mukomuko (Kota Mukomuko, Lubuk Pinang, V Koto, XIV Koto, Ipuh)</areaDesc>
                </area>
              </info>
            </alert>
        """.trimIndent()

        val alertItem = BmkgNowcastingCapService.parseCapDetailXml(capDetailXml, rssItem)
        assertTrue(alertItem.isMukomukoDirectlyAffected)
        assertEquals("SIAGA", alertItem.normalizedBpbdSeverity)
        assertTrue(alertItem.affectedMukomukoDistricts.containsAll(listOf("Kota Mukomuko", "Lubuk Pinang", "V Koto", "XIV Koto", "Ipuh")))

        val earlyWarning = alertItem.toDetailedEarlyWarning()
        assertEquals("SIAGA", earlyWarning.severity)
        assertTrue(earlyWarning.description.contains("BMKG (Badan Meteorologi, Klimatologi, dan Geofisika)"))
    }

    @Test
    fun tmaMonitoringRepository_hasZeroDummyDataInitially_andRecordsRealPeilschaalObservation() {
        val latestInitial = TmaMonitoringRepository.getLatestObservationPerStation(context)
        assertEquals(4, latestInitial.size)
        latestInitial.values.forEach { record ->
            assertNull("Pos TMA tidak boleh memiliki data dummy sebelum diinput nyata", record)
        }
        assertTrue(TmaMonitoringRepository.getActiveTmaEarlyWarnings(context).isEmpty())

        // Catat pembacaan papan duga (peilschaal) nyata untuk Bendung Air Manjunto (215 cm -> SIAGA >= 200 cm)
        val saved = TmaMonitoringRepository.recordRealTmaObservation(
            context = context,
            stationId = "manjunto_weir",
            waterLevelCm = 215.0,
            gateStatus = "Buka Sebagian",
            waterTrend = "Naik Cepat",
            upstreamWeather = "Hujan Lebat di Hulu",
            observerName = "Hendri Saputra",
            observerUnitOrRole = "Juru Bendung BWS Sumatera VII",
            notes = "Debit hulu V Koto meningkat tajam, pintu penguras dibuka 40 cm."
        )

        assertEquals(TmaAlertStatus.SIAGA, saved.status)
        val activeTmaWarnings = TmaMonitoringRepository.getActiveTmaEarlyWarnings(context)
        assertEquals(1, activeTmaWarnings.size)
        assertEquals("SIAGA", activeTmaWarnings.first().severity)
        assertTrue(activeTmaWarnings.first().title.contains("Bendung Air Manjunto"))
        assertTrue(activeTmaWarnings.first().title.contains("215 cm"))

        // Hapus catatan nyata bila dikoreksi petugas -> kembali kosong tanpa dummy
        TmaMonitoringRepository.deleteTmaObservation(context, saved.id)
        assertTrue(TmaMonitoringRepository.getActiveTmaEarlyWarnings(context).isEmpty())
    }

    @Test
    fun hydrometeorologyAnomalyService_computesCumulativeRainApiAndHthFromRealSeries() {
        val district = MukomukoDistricts.list.first { it.id == "v_koto" }

        // Sebelum sinkronisasi, pastikan status jujur isRealTelemetrySynced = false (tanpa angka dummy)
        val unsynced = HydrometeorologyAnomalyService.getCachedSnapshot(context, district)
        assertFalse(unsynced.isRealTelemetrySynced)
        assertTrue(unsynced.toDetailedEarlyWarnings().isEmpty())

        // Simulasikan payload JSON deret harian nyata dari Open-Meteo (10 hari observasi + 3 hari prakiraan)
        // dengan hujan beruntun tinggi pada 3 hari terakhir (45 mm + 52 mm + 48 mm = 145 mm)
        val rawOpenMeteoJson = """
            {
              "daily": {
                "time": [
                  "2026-11-26", "2026-11-27", "2026-11-28", "2026-11-29", "2026-11-30",
                  "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05",
                  "2026-12-06", "2026-12-07", "2026-12-08"
                ],
                "precipitation_sum": [
                  12.0, 15.0, 18.0, 22.0, 25.0,
                  20.0, 30.0, 45.0, 52.0, 48.0,
                  25.0, 18.0, 10.0
                ],
                "temperature_2m_max": [
                  30.0, 30.2, 29.8, 29.5, 29.4,
                  29.2, 29.0, 28.6, 28.4, 28.5,
                  29.0, 29.5, 30.0
                ],
                "temperature_2m_min": [
                  23.5, 23.6, 23.4, 23.2, 23.0,
                  23.1, 22.8, 22.5, 22.4, 22.6,
                  23.0, 23.2, 23.5
                ]
              }
            }
        """.trimIndent()

        // Epoch untuk 2026-12-05 siang WIB
        val dec5EpochMs = 1796454000000L
        val snapshot = HydrometeorologyAnomalyService.computeSnapshotFromOpenMeteoJson(
            district = district,
            rawJson = rawOpenMeteoJson,
            nowEpochMillis = dec5EpochMs
        )
        assertNotNull(snapshot)
        snapshot!!
        assertTrue(snapshot.isRealTelemetrySynced)
        assertEquals(145.0, snapshot.rain3DaysCumulativeMm, 0.1)
        assertEquals(0, snapshot.consecutiveDryDaysHth)
        assertTrue(
            "Akumulasi 3 hari 145 mm di wilayah hulu V Koto harus menaikkan kejenuhan tanah minimal ke SIAGA_JENUH",
            snapshot.soilSaturationLevel.ordinal >= SoilSaturationRiskLevel.SIAGA_JENUH.ordinal
        )
        assertEquals(BmkgRainfallNature.ATAS_NORMAL, snapshot.bmkgRainfallNature)
        assertTrue(snapshot.crossOpdRecommendations.isNotEmpty())

        // Pastikan peringatan dini otomatis terbentuk dari akumulasi hujan nyata
        val warnings = snapshot.toDetailedEarlyWarnings()
        assertFalse(warnings.isEmpty())
    }

    @Test
    fun weatherRepository_getDetailedEarlyWarnings_returnsEmptyListWhenNoRealAlertsActive() {
        val db = AppDatabase.getInstance(context)
        val repo = WeatherRepository(db.weatherDao())
        val district = MukomukoDistricts.defaultDistrict

        val warnings = repo.getDetailedEarlyWarnings(
            currentDistrict = district,
            context = context,
            liveReport = null,
            capSyncResult = null,
            anomalySnapshot = null
        )
        assertTrue(
            "getDetailedEarlyWarnings harus mengembalikan emptyList() saat tidak ada alert nyata (bukan 3 alert dummy lama)",
            warnings.isEmpty()
        )

        val triageSignal = DisasterTriageNotificationManager.evaluateEarlyWarnings(
            warnings = warnings,
            districtName = district.name,
            onlySelectedDistrict = true
        )
        assertEquals(DisasterTriageLevel.HIJAU_AMAN, triageSignal.level)
    }

    @Test
    fun officialBpbdReleaseAndHierarchicalReport_blocksUnauthenticatedCitizen_andGeneratesRealDataPdfForOfficialOfficer() {
        val officerAuth = com.example.data.local.OfficerAuthManager(context)
        officerAuth.logoutOfficer()
        assertFalse(com.example.util.OfficialBpbdReleaseReportPdfGenerator.isAuthorizedOfficialOfficer(context))

        val district = MukomukoDistricts.list.first { it.id == "kota_mukomuko" }
        val draftPayload = com.example.util.OfficialBpbdReleaseReportPdfGenerator.buildRealDataDraftPayload(
            context = context,
            mode = com.example.util.OfficialReleaseDocumentMode.LAPORAN_BERJENJANG_PIMPINAN,
            tier = com.example.util.HierarchicalReportingTier.JENJANG_2_MANAJER_KE_KALAKSA,
            currentDistrict = district,
            capSyncResult = null,
            hydroSnapshot = null,
            tmaObservations = emptyList(),
            latestEarthquake = null
        )

        // 1. Pastikan warga / sesi tanpa login Petugas Resmi DITOLAK (SecurityException)
        var blockedBySecurityGate = false
        try {
            com.example.util.OfficialBpbdReleaseReportPdfGenerator.buildOfficialPdfBytes(context, draftPayload)
        } catch (_: SecurityException) {
            blockedBySecurityGate = true
        }
        assertTrue(
            "Pembuatan PDF Kop Resmi BPBD wajib menolak akses apabila bukan Petugas Resmi yang login",
            blockedBySecurityGate
        )

        // 2. Login sebagai Petugas Resmi Pusdalops BPBD
        officerAuth.loginOfficerDirectly(
            name = "HITATUN ARAZAK",
            badgeId = "197401282006041006",
            shift = "Shift Siaga 24 Jam",
            role = com.example.data.local.OfficerRoles.MANAJER
        )
        assertTrue(com.example.util.OfficialBpbdReleaseReportPdfGenerator.isAuthorizedOfficialOfficer(context))

        // Catat 1 pembacaan nyata TMA Bendung Manjunto (210 cm -> SIAGA)
        val tmaRec = TmaMonitoringRepository.recordRealTmaObservation(
            context = context,
            stationId = "manjunto_weir",
            waterLevelCm = 210.0,
            gateStatus = "Buka Sebagian",
            waterTrend = "Naik Cepat",
            upstreamWeather = "Hujan Lebat di Hulu",
            observerName = "Hitatun Arazak",
            observerUnitOrRole = "Manajer Pusdalops-PB",
            notes = "Pemantauan lapangan nyata"
        )

        val verifiedPayload = com.example.util.OfficialBpbdReleaseReportPdfGenerator.buildRealDataDraftPayload(
            context = context,
            mode = com.example.util.OfficialReleaseDocumentMode.LAPORAN_BERJENJANG_PIMPINAN,
            tier = com.example.util.HierarchicalReportingTier.JENJANG_2_MANAJER_KE_KALAKSA,
            currentDistrict = district,
            capSyncResult = null,
            hydroSnapshot = null,
            tmaObservations = listOf(tmaRec),
            latestEarthquake = null
        )

        // Pastikan penomoran sesuai Permendagri No. 1/2023 & Permendagri No. 83/2022 (300.2.12.1/.../BPBD-MMK/...)
        assertTrue(verifiedPayload.nomorSurat.startsWith("300.2.12.1/"))
        assertTrue(verifiedPayload.nomorSurat.contains("/BPBD-MMK/"))
        assertTrue(verifiedPayload.section2DataFaktualNyata.contains("210 cm"))
        assertTrue(
            "Pos TMA yang belum dicatat tetap harus jujur tertulis BELUM ADA CATATAN TMA NYATA",
            verifiedPayload.section2DataFaktualNyata.contains("BELUM ADA CATATAN TMA NYATA")
        )

        val pdfBytes = com.example.util.OfficialBpbdReleaseReportPdfGenerator.buildOfficialPdfBytes(context, verifiedPayload)
        assertTrue(pdfBytes.isNotEmpty())
        val pdfText = String(pdfBytes, Charsets.UTF_8)
        assertTrue("Header dokumen wajib berformat PDF valid (%PDF-)", pdfText.startsWith("%PDF-"))

        officerAuth.logoutOfficer()
    }

    @Test
    fun tmaButtonsAndEndpoint_lockedForNonAdmin_andUnlockedForAdminOrLocationAssignedRecorder() {
        val officerAuth = com.example.data.local.OfficerAuthManager(context)
        officerAuth.logoutOfficer()
        TmaMonitoringRepository.clearAuthorizedTmaRecorders(context)

        // 1. Default daftar Juru Catat TMA wajib kosong (0 dummy) & sesi warga terkunci penuh
        assertTrue(TmaMonitoringRepository.getAuthorizedTmaRecorders(context).isEmpty())
        assertFalse(TmaMonitoringRepository.isAdminAuthorizedForTmaAndEndpoint(context))
        assertFalse(TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, null))
        assertFalse(TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, "air_dikit_awlr"))
        assertFalse(TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, "air_bantal_awlr"))

        // 2. Petugas non-Admin biasa yang belum terdaftar sebagai Juru Catat TMA lokasi pos juga tetap terkunci
        officerAuth.loginOfficerDirectly(
            name = "Operator Biasa",
            badgeId = "199002022020121002",
            shift = "Shift Siaga 24 Jam",
            role = com.example.data.local.OfficerRoles.OPERATOR
        )
        assertFalse(TmaMonitoringRepository.isAdminAuthorizedForTmaAndEndpoint(context))
        assertFalse(TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, null))
        assertFalse(TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, "air_dikit_awlr"))

        // 3. Sesi Admin (SuperAdmin / Administrator) memiliki akses penuh ke seluruh pos & Endpoint BWS
        officerAuth.loginOfficerDirectly(
            name = "Admin Sistem BPBD",
            badgeId = "197401282006041006",
            shift = "Shift Siaga 24 Jam",
            role = com.example.data.local.OfficerRoles.SUPER_ADMIN
        )
        assertTrue(TmaMonitoringRepository.isAdminAuthorizedForTmaAndEndpoint(context))
        assertTrue(TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, null))
        assertTrue(TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, "air_dikit_awlr"))
        assertTrue(TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, "air_bantal_awlr"))

        // 4. Ketika nanti Admin mendaftarkan Petugas Resmi Pencatat TMA sesuai lokasi posnya (misal khusus Pos Air Dikit)
        val registered = TmaMonitoringRepository.registerTmaRecorderForStation(
            context = context,
            officerNip = "198805052015031005",
            officerName = "Petugas Juru Catat Air Dikit",
            agencyUnit = "BWS Sumatera VII Bengkulu",
            assignedStationId = "air_dikit_awlr"
        )
        assertTrue(registered)

        // Login sebagai Petugas Juru Catat Pos Air Dikit (Role Operator):
        // Hanya Pos Air Dikit yang terbuka, sedangkan pos lain & Endpoint BWS tetap terkunci
        officerAuth.loginOfficerDirectly(
            name = "Petugas Juru Catat Air Dikit",
            badgeId = "198805052015031005",
            shift = "Shift Siaga 24 Jam",
            role = com.example.data.local.OfficerRoles.OPERATOR
        )
        assertFalse("Endpoint BWS tetap wajib dikunci khusus Admin", TmaMonitoringRepository.isAdminAuthorizedForTmaAndEndpoint(context))
        assertTrue(TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, null))
        assertTrue(
            "Pos Air Dikit wajib terbuka untuk Juru Catat TMA yang ditugaskan di lokasi Air Dikit",
            TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, "air_dikit_awlr")
        )
        assertFalse(
            "Pos lain (Air Bantal / Manjunto) tetap wajib terkunci bagi Juru Catat Air Dikit",
            TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, "air_bantal_awlr")
        )

        TmaMonitoringRepository.clearAuthorizedTmaRecorders(context)
        officerAuth.logoutOfficer()
    }

    @Test
    fun eightPreparednessSteps20262027_integratedInBothReleaseAndLeadershipAdvisoryLanguageModes() {
        val district = MukomukoDistricts.list.first { it.id == "kota_mukomuko" }

        // 1. Opsi Pertama (Default): 7 Langkah Penguatan Lokal Kabupaten Mukomuko — Mode Rilis Resmi
        val localReleasePayload = com.example.util.OfficialBpbdReleaseReportPdfGenerator.buildRealDataDraftPayload(
            context = context,
            mode = com.example.util.OfficialReleaseDocumentMode.PEMBERITAHUAN_RILIS_RESMI,
            tier = com.example.util.HierarchicalReportingTier.JENJANG_4_RILIS_LINTAS_OPD_CAMAT,
            currentDistrict = district,
            capSyncResult = null,
            hydroSnapshot = null,
            tmaObservations = emptyList(),
            latestEarthquake = null
        )
        assertEquals(
            com.example.util.PreparednessFrameworkOption.LOKAL_MUKOMUKO_UTAMA,
            localReleasePayload.preparednessFrameworkOption
        )
        assertEquals(
            com.example.util.PreparednessLanguageMode.RILIS_RESMI,
            localReleasePayload.preparednessLanguageMode
        )
        listOf(
            "1. Protokol Hulu–Hilir & Pra-Buka Pintu Air (4 DAS Utama):",
            "2. Pengamanan Koridor Jalinbar Sumatera & Pre-Positioning Alat Berat:",
            "3. Antisipasi Banjir Kombinasi Pesisir (Compound Flood & Abrasi):",
            "4. Mobilisasi Kemitraan Perusahaan Perkebunan & PKS (Pentahelix Lokal):",
            "5. Perlindungan Kawasan Pangan (KP2B) & Irigasi Teknis Agropolitan:",
            "6. Jalur Komunikasi Darurat Cadangan (Anti-Blank Spot):",
            "7. Verifikasi Pengungsian Layak & Surveilans Kesehatan 15 Kecamatan:",
            "Acuan Pedoman Nasional:"
        ).forEach { expectedPhrase ->
            assertTrue(
                "Opsi 1 Lokal Mukomuko (Rilis Resmi) wajib memuat '$expectedPhrase'",
                localReleasePayload.section3ArahanDanTindakLanjut.contains(expectedPhrase)
            )
        }

        // 2. Opsi Pertama (Default): 7 Langkah Penguatan Lokal Mukomuko — Mode Permohonan & Saran Tindak Pimpinan
        val localLeadershipPayload = com.example.util.OfficialBpbdReleaseReportPdfGenerator.buildRealDataDraftPayload(
            context = context,
            mode = com.example.util.OfficialReleaseDocumentMode.LAPORAN_BERJENJANG_PIMPINAN,
            tier = com.example.util.HierarchicalReportingTier.JENJANG_3_KALAKSA_KE_BUPATI_SEKDA,
            currentDistrict = district,
            capSyncResult = null,
            hydroSnapshot = null,
            tmaObservations = emptyList(),
            latestEarthquake = null
        )
        assertEquals(
            com.example.util.PreparednessFrameworkOption.LOKAL_MUKOMUKO_UTAMA,
            localLeadershipPayload.preparednessFrameworkOption
        )
        assertEquals(
            com.example.util.PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN,
            localLeadershipPayload.preparednessLanguageMode
        )
        assertTrue(localLeadershipPayload.section3ArahanDanTindakLanjut.contains("7 Saran Tindak Prioritas Lokal Kabupaten Mukomuko"))
        assertTrue(localLeadershipPayload.section3ArahanDanTindakLanjut.contains("Disarankan kepada Bapak/Ibu Pimpinan"))
        assertTrue(localLeadershipPayload.section3ArahanDanTindakLanjut.contains("Mohon arahan dan persetujuan Pimpinan"))

        // 3. Opsi Kedua (Terpadu): Lokal Mukomuko + Pedoman Nasional 8 Langkah
        val combinedPayload = com.example.util.OfficialBpbdReleaseReportPdfGenerator.buildRealDataDraftPayload(
            context = context,
            mode = com.example.util.OfficialReleaseDocumentMode.LAPORAN_BERJENJANG_PIMPINAN,
            tier = com.example.util.HierarchicalReportingTier.JENJANG_3_KALAKSA_KE_BUPATI_SEKDA,
            currentDistrict = district,
            capSyncResult = null,
            hydroSnapshot = null,
            tmaObservations = emptyList(),
            latestEarthquake = null,
            frameworkOption = com.example.util.PreparednessFrameworkOption.TERPADU_MUKOMUKO_DAN_NASIONAL
        )
        assertTrue(combinedPayload.section3ArahanDanTindakLanjut.contains("A. PRIORITAS PENGUATAN LOKAL KABUPATEN MUKOMUKO:"))
        assertTrue(combinedPayload.section3ArahanDanTindakLanjut.contains("B. PEDOMAN ACUAN NASIONAL (8 LANGKAH KESIAPSIAGAAN MUSIM HUJAN 2026/2027):"))
        assertTrue(combinedPayload.section3ArahanDanTindakLanjut.contains("Dana Siap Pakai (DSP)"))
        assertTrue(combinedPayload.section3ArahanDanTindakLanjut.contains("8. Pelaporan Berkala:"))

        // 4. Opsi Ketiga (Pedoman Nasional 8 Langkah) & E-Office header check
        val nationalReleasePayload = com.example.util.OfficialBpbdReleaseReportPdfGenerator.buildRealDataDraftPayload(
            context = context,
            mode = com.example.util.OfficialReleaseDocumentMode.PEMBERITAHUAN_RILIS_RESMI,
            tier = com.example.util.HierarchicalReportingTier.JENJANG_4_RILIS_LINTAS_OPD_CAMAT,
            currentDistrict = district,
            capSyncResult = null,
            hydroSnapshot = null,
            tmaObservations = emptyList(),
            latestEarthquake = null,
            frameworkOption = com.example.util.PreparednessFrameworkOption.PEDOMAN_NASIONAL_8_LANGKAH
        )
        listOf(
            "1. Pemetaan Risiko:",
            "2. Kesiapan Sumber Daya:",
            "5. Edukasi Masyarakat:",
            "8. Pelaporan Berkala:",
            "EVAKUASI MANDIRI",
            "KELOMPOK RENTAN"
        ).forEach { phrase ->
            assertTrue(
                "Opsi Pedoman Nasional wajib memuat '$phrase'",
                nationalReleasePayload.section3ArahanDanTindakLanjut.contains(phrase)
            )
        }

        val localBody = com.example.util.OfficialBpbdReleaseReportPdfGenerator.formatFullBodyForEOffice(localReleasePayload)
        val leadershipBody = com.example.util.OfficialBpbdReleaseReportPdfGenerator.formatFullBodyForEOffice(localLeadershipPayload)
        assertTrue(localBody.contains("III. 7 LANGKAH PENGUATAN LOKAL KABUPATEN MUKOMUKO"))
        assertTrue(leadershipBody.contains("III. PERMOHONAN ARAHAN & SARAN TINDAK LOKAL MUKOMUKO"))

        // 5. Verifikasi filter selektif (misal hanya Langkah 1, 2, dan 7)
        val selectiveSection3 = com.example.util.OfficialBpbdReleaseReportPdfGenerator.buildSection3WithEightPreparednessSteps(
            languageMode = com.example.util.PreparednessLanguageMode.PERMOHONAN_SARAN_PIMPINAN,
            tier = com.example.util.HierarchicalReportingTier.JENJANG_2_MANAJER_KE_KALAKSA,
            currentDistrictName = district.name,
            hydroSnapshot = null,
            selectedStepNumbers = setOf(1, 2, 7)
        )
        assertTrue(selectiveSection3.contains("1. Pemetaan Risiko:"))
        assertTrue(selectiveSection3.contains("2. Kesiapan Sumber Daya:"))
        assertTrue(selectiveSection3.contains("7. Pengurangan Risiko Fisik:"))
        assertFalse(selectiveSection3.contains("5. Edukasi Masyarakat:"))

        // 6. Verifikasi catatan rilis resmi v1.4.4 memuat 7 Langkah Penguatan Lokal Mukomuko & Pedoman Nasional 8 Langkah (2 Mode Bahasa)
        val changelog = com.example.model.LATEST_RELEASE_CHANGELOG
        assertEquals("1.4.4", changelog.version)
        val joinedReleaseNotes = (listOf(changelog.releaseName) + changelog.highlights).joinToString("\n")
        assertTrue(joinedReleaseNotes.contains("7 Langkah Penguatan Lokal Kabupaten Mukomuko", ignoreCase = true))
        assertTrue(joinedReleaseNotes.contains("Pedoman Nasional 8 Langkah", ignoreCase = true))
        assertTrue(joinedReleaseNotes.contains("2 Mode Bahasa Resmi", ignoreCase = true))
    }

    @Test
    fun officialBpbdReleaseAndLeadershipReport_restrictedStrictlyToFiveAuthorizedRoles() {
        val allowedRoles = listOf(
            "Manajer",
            com.example.data.local.OfficerRoles.MANAJER,
            "Koord. Administrasi",
            "Koordinator Administrasi",
            "Supervisor",
            com.example.data.local.OfficerRoles.SUPERVISOR,
            "Kalaksa",
            "Kalak BPBD",
            "Kepala Pelaksana",
            com.example.data.local.OfficerRoles.PENGAWAS,
            "Pengawas",
            com.example.data.local.OfficerRoles.SEKRETARIS,
            com.example.data.local.OfficerRoles.KABID_KL,
            com.example.data.local.OfficerRoles.KABID_RR,
            com.example.data.local.OfficerRoles.OPERATOR,
            "Operator Pusdalops-PB",
            "operator_pusdalops"
        )
        allowedRoles.forEach { role ->
            assertTrue(
                "Jabatan '$role' seharusnya DIIZINKAN mengakses Pemberitahuan/Rilis & Laporan Pimpinan",
                com.example.security.UserRole.canAccessOfficialReleaseAndLeadershipReport(role)
            )
        }

        val deniedRoles = listOf(
            null,
            "",
            "   ",
            "Warga",
            "Relawan BPBD",
            com.example.data.local.OfficialAsnBpbdPersonnel.ROLE_STAF_LOGISTIK_TRC,
            com.example.data.local.OfficerRoles.PETUGAS_LAPANGAN,
            com.example.data.local.OfficerRoles.PETUGAS_JAGA,
            "Petugas Posko & Logistik",
            "Petugas Kaji Cepat (DaLA)",
            com.example.data.local.OfficerRoles.RBAC_OPERATOR
        )
        deniedRoles.forEach { role ->
            assertFalse(
                "Jabatan '$role' seharusnya DITOLAK mengakses Pemberitahuan/Rilis & Laporan Pimpinan",
                com.example.security.UserRole.canAccessOfficialReleaseAndLeadershipReport(role)
            )
        }

        val officerAuth = com.example.data.local.OfficerAuthManager(context)
        val district = MukomukoDistricts.list.first { it.id == "kota_mukomuko" }
        val payload = com.example.util.OfficialBpbdReleaseReportPdfGenerator.buildRealDataDraftPayload(
            context = context,
            mode = com.example.util.OfficialReleaseDocumentMode.PEMBERITAHUAN_RILIS_RESMI,
            tier = com.example.util.HierarchicalReportingTier.JENJANG_1_OPERATOR_KE_MANAJER,
            currentDistrict = district,
            capSyncResult = null,
            hydroSnapshot = null,
            tmaObservations = emptyList(),
            latestEarthquake = null
        )

        // Pastikan login sebagai Tier 3 non-Operator Pusdalops (Staf Logistik/TRC, Petugas Lapangan, Petugas Jaga/Piket, Role Generik) DITOLAK oleh generator & sesi PDF
        listOf(
            com.example.data.local.OfficialAsnBpbdPersonnel.ROLE_STAF_LOGISTIK_TRC,
            com.example.data.local.OfficerRoles.PETUGAS_LAPANGAN,
            com.example.data.local.OfficerRoles.PETUGAS_JAGA,
            com.example.data.local.OfficerRoles.RBAC_OPERATOR
        ).forEach { blockedRole ->
            officerAuth.loginOfficerDirectly(
                name = "PETUGAS NON-WEWENANG",
                badgeId = "199001012020011001",
                shift = "Shift Siaga 24 Jam",
                role = blockedRole
            )
            assertFalse(
                "Role '$blockedRole' wajib ditolak oleh isAuthorizedOfficialOfficer",
                com.example.util.OfficialBpbdReleaseReportPdfGenerator.isAuthorizedOfficialOfficer(context)
            )
            var deniedByException = false
            try {
                com.example.util.OfficialBpbdReleaseReportPdfGenerator.buildOfficialPdfBytes(context, payload)
            } catch (_: SecurityException) {
                deniedByException = true
            }
            assertTrue("buildOfficialPdfBytes wajib melempar SecurityException untuk '$blockedRole'", deniedByException)
        }

        // Pastikan Tier 1, Tier 2 (termasuk Sekretaris, Kabid KL, Kabid RR), dan Tier 3 khusus Operator Pusdalops berhasil melewati gerbang sesi
        listOf(
            com.example.data.local.OfficerRoles.MANAJER,
            com.example.data.local.OfficerRoles.KOORD_ADMINISTRASI,
            com.example.data.local.OfficerRoles.SUPERVISOR,
            com.example.data.local.OfficerRoles.PENGAWAS,
            com.example.data.local.OfficerRoles.SEKRETARIS,
            com.example.data.local.OfficerRoles.KABID_KL,
            com.example.data.local.OfficerRoles.KABID_RR,
            com.example.data.local.OfficerRoles.OPERATOR
        ).forEach { permittedRole ->
            officerAuth.loginOfficerDirectly(
                name = "PETUGAS BERWENANG",
                badgeId = "197401282006041006",
                shift = "Shift Siaga 24 Jam",
                role = permittedRole
            )
            assertTrue(
                "Role '$permittedRole' wajib diizinkan oleh isAuthorizedOfficialOfficer",
                com.example.util.OfficialBpbdReleaseReportPdfGenerator.isAuthorizedOfficialOfficer(context)
            )
        }

        officerAuth.logoutOfficer()
    }
}
