package com.example.util

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.KarhutlaHotspotEntity
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerRoles
import com.example.data.repository.PoskoLogisticCommodity
import com.example.model.AirQuality
import com.example.model.BmkgEarthquake
import com.example.model.CitizenDisasterReport
import com.example.model.CurrentWeather
import com.example.model.DetailedEarlyWarning
import com.example.model.EarthquakeUrgency
import com.example.model.MarineWeather
import com.example.model.MukomukoDistricts
import com.example.model.TidalData
import com.example.model.WeatherFullReport
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DisasterTriageNotificationManagerTest {

    private lateinit var context: Context
    private lateinit var notificationManager: NotificationManager
    private lateinit var officerAuthManager: OfficerAuthManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        Shadows.shadowOf(context as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancelAll()
        officerAuthManager = OfficerAuthManager(context)
        officerAuthManager.clearSavedOfficerIdentity()
        DisasterTriageNotificationManager.clearCooldownHistory(context)
        EarthquakeNotificationHelper.clearNotifiedHistory(context)
        DisasterTriageNotificationManager.saveSettings(context, TriageNotificationSettings())
    }

    @After
    fun tearDown() {
        officerAuthManager.clearSavedOfficerIdentity()
        DisasterTriageNotificationManager.clearCooldownHistory(context)
        EarthquakeNotificationHelper.clearNotifiedHistory(context)
    }

    private fun formatFreshIso(epochMillis: Long): String {
        val sdf = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("GMT+7")
        }
        return sdf.format(java.util.Date(epochMillis))
    }

    private fun formatFreshDate(epochMillis: Long): String {
        val sdf = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("GMT+7")
        }
        return sdf.format(java.util.Date(epochMillis))
    }

    private fun formatFreshTimeWib(epochMillis: Long): String {
        val sdf = java.text.SimpleDateFormat("HH:mm:ss 'WIB'", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("GMT+7")
        }
        return sdf.format(java.util.Date(epochMillis))
    }

    @Test
    fun allFeatureEvaluators_mapDomainMetricsToExactColorTriageLevels() {
        val district = MukomukoDistricts.defaultDistrict

        // 1. Early Warnings: AWAS -> MERAH, SIAGA -> ORANYE, WASPADA -> KUNING, empty -> HIJAU
        val awasSignal = DisasterTriageNotificationManager.evaluateEarlyWarnings(
            warnings = listOf(
                DetailedEarlyWarning(
                    id = "w1",
                    severity = "AWAS",
                    category = "Badai Petir",
                    title = "Banjir Bandang & Angin Kencang",
                    description = "Curah hujan ekstrem",
                    affectedDistricts = listOf(district.name),
                    validUntil = "22:00 WIB",
                    safetyInstructions = listOf("Evakuasi ke tempat aman")
                )
            ),
            districtName = district.name
        )
        assertEquals(DisasterTriageLevel.MERAH_AWAS, awasSignal.level)
        assertEquals(5, awasSignal.resolvedTargetTab)

        val emptyWarningSignal = DisasterTriageNotificationManager.evaluateEarlyWarnings(emptyList(), district.name)
        assertEquals(DisasterTriageLevel.HIJAU_AMAN, emptyWarningSignal.level)

        // 2. Marine Waves: >= 4.0m MERAH, >= 2.5m ORANYE, >= 1.25m KUNING, < 1.25m HIJAU
        assertEquals(
            DisasterTriageLevel.MERAH_AWAS,
            DisasterTriageNotificationManager.evaluateMarineWave(
                MarineWeather(4.2, "Sangat Tinggi", 25.0, "Pasang", "Bahaya Melaut", "Larangan melaut"),
                district.name
            ).level
        )
        assertEquals(
            DisasterTriageLevel.ORANYE_SIAGA,
            DisasterTriageNotificationManager.evaluateMarineWave(
                MarineWeather(2.8, "Tinggi", 18.0, "Pasang", "Tunda Melaut", "Tunda berlayar"),
                district.name
            ).level
        )
        assertEquals(
            DisasterTriageLevel.KUNING_WASPADA,
            DisasterTriageNotificationManager.evaluateMarineWave(
                MarineWeather(1.5, "Sedang", 12.0, "Normal", "Waspada Perahu Kecil", "Hati-hati"),
                district.name
            ).level
        )
        assertEquals(
            DisasterTriageLevel.HIJAU_AMAN,
            DisasterTriageNotificationManager.evaluateMarineWave(
                MarineWeather(0.8, "Tenang", 6.0, "Surut", "Aman Melaut", "Kondisi kondusif"),
                district.name
            ).level
        )

        // 3. Tidal Rob: Awas -> MERAH, Siaga -> ORANYE, Waspada -> KUNING, Rendah -> HIJAU
        assertEquals(
            DisasterTriageLevel.ORANYE_SIAGA,
            DisasterTriageNotificationManager.evaluateTidalRob(
                TidalData(
                    stationName = "Pantai Mukomuko",
                    currentWaterLevelMeters = 2.2f,
                    waterLevelPercent = 0.9f,
                    isRisingTide = true,
                    tideMovementText = "Sedang Menuju Pasang Naik",
                    nextEventTime = "18:00 WIB",
                    nextEventType = "Pasang Tertinggi",
                    highTideMorningTime = "06:45 WIB",
                    highTideMorningHeight = "2.1 m",
                    highTideEveningTime = "19:15 WIB",
                    highTideEveningHeight = "2.4 m",
                    lowTideNoonTime = "13:10 WIB",
                    lowTideNoonHeight = "0.5 m",
                    lowTideNightTime = "01:25 WIB",
                    lowTideNightHeight = "0.4 m",
                    lunarPhaseName = "Purnama",
                    tidalCycleType = "Semi-diurnal",
                    estuarineCrossingAdvice = "Waspada muara",
                    robFloodRiskLevel = "Siaga",
                    hourlyLevels = emptyList()
                ),
                district.name
            ).level
        )

        // 4. Air Quality: AQI >= 201 MERAH, >= 151 ORANYE, >= 101 KUNING, < 101 HIJAU
        assertEquals(
            DisasterTriageLevel.MERAH_AWAS,
            DisasterTriageNotificationManager.evaluateAirQuality(
                AirQuality(aqi = 235, pm25 = 165.0, pm10 = 210.0, status = "Sangat Tidak Sehat", recommendation = "Gunakan N95"),
                district.name
            ).level
        )
        assertEquals(
            DisasterTriageLevel.ORANYE_SIAGA,
            DisasterTriageNotificationManager.evaluateAirQuality(
                AirQuality(aqi = 168, pm25 = 72.0, pm10 = 110.0, status = "Tidak Sehat", recommendation = "Kurangi aktivitas luar"),
                district.name
            ).level
        )
        assertEquals(
            DisasterTriageLevel.HIJAU_AMAN,
            DisasterTriageNotificationManager.evaluateAirQuality(
                AirQuality(aqi = 38, pm25 = 9.0, pm10 = 15.0, status = "Baik", recommendation = "Aman"),
                district.name
            ).level
        )

        // 5. Earthquake & Tsunami: Tsunami routes to Tab 6 (Evakuasi) with MERAH_AWAS
        val eqNow = System.currentTimeMillis()
        val tsunamiEventMs = eqNow - 10 * 60_000L
        val tsunamiEq = BmkgEarthquake(
            id = "eq_tsunami_1",
            date = formatFreshDate(tsunamiEventMs),
            timeWib = formatFreshTimeWib(tsunamiEventMs),
            dateTimeIso = formatFreshIso(tsunamiEventMs),
            magnitude = 7.4,
            depth = "10 km",
            region = "70 km Barat Daya Mukomuko",
            latitude = -2.8,
            longitude = 100.8,
            potentialTsunami = "BERPOTENSI TSUNAMI",
            feltDescription = "V-VI MMI Mukomuko",
            shakemapUrl = null,
            distanceKmToMukomuko = 70,
            isNearMukomuko = true,
            urgencyLevel = EarthquakeUrgency.CRITICAL
        )
        val tsunamiSignal = DisasterTriageNotificationManager.evaluateEarthquake(tsunamiEq, nowMillis = eqNow)
        assertEquals(DisasterTriageLevel.MERAH_AWAS, tsunamiSignal.level)
        assertEquals(7, tsunamiSignal.resolvedTargetTab)

        // 6. Karhutla Hotspots: ignores simulation, detects HIGH/matched -> MERAH_AWAS on Tab 5
        val simHotspot = KarhutlaHotspotEntity(
            sourceId = "SIM|1",
            sourceType = KarhutlaHotspotEntity.SOURCE_FIRMS,
            satellite = "VIIRS",
            acqDateTime = System.currentTimeMillis(),
            lat = -2.58,
            lon = 101.12,
            confidenceLabel = "HIGH",
            brightnessKelvin = 355.0,
            frpMw = 40.0,
            nearestSubDistrict = "Kota Mukomuko",
            isSimulation = true
        )
        assertEquals(
            DisasterTriageLevel.HIJAU_AMAN,
            DisasterTriageNotificationManager.evaluateKarhutlaHotspots(listOf(simHotspot)).level
        )

        val realHigh1 = simHotspot.copy(sourceId = "REAL|1", isSimulation = false, isMatchedWithCrossSource = true)
        val karhutlaSignal = DisasterTriageNotificationManager.evaluateKarhutlaHotspots(listOf(realHigh1))
        assertEquals(DisasterTriageLevel.MERAH_AWAS, karhutlaSignal.level)
        assertEquals(6, karhutlaSignal.resolvedTargetTab)

        // 7. Weather Telemetry: severe wind/thunderstorm -> MERAH_AWAS
        val stormReport = WeatherFullReport(
            district = district,
            current = CurrentWeather(
                temperature = 25.0,
                feelsLike = 24.0,
                humidity = 92,
                precipitation = 35.0,
                weatherCode = 96,
                surfacePressure = 1002.0,
                windSpeed = 65.0,
                windDirection = 220,
                time = "2026-11-25T14:00"
            ),
            hourly = emptyList(),
            daily = emptyList(),
            marine = MarineWeather(1.0, "Tenang", 6.0, "Normal", "Aman", "Aman"),
            airQuality = AirQuality(35, 8.0, 14.0, "Baik", "Aman"),
            alert = null
        )
        assertEquals(
            DisasterTriageLevel.MERAH_AWAS,
            DisasterTriageNotificationManager.evaluateWeatherTelemetry(stormReport).level
        )

        // 8. Citizen Disaster Report Surge: >= 3 critical active reports -> MERAH_AWAS
        val criticalReports = (1..3).map { idx ->
            CitizenDisasterReport(
                id = "rep_$idx",
                disasterType = "Banjir Bandang",
                incidentTime = "14:00 WIB",
                incidentLocation = "Jalan Lintas Desa $idx",
                district = district.name,
                village = "Desa $idx",
                latitude = -2.58,
                longitude = 101.12,
                casualtiesInjured = 4,
                reporterName = "Warga $idx",
                reporterPhone = "0812000000$idx",
                additionalNotes = "Kondisi darurat air naik cepat",
                status = "Diproses"
            )
        }
        assertEquals(
            DisasterTriageLevel.MERAH_AWAS,
            DisasterTriageNotificationManager.evaluateDisasterReportSurge(criticalReports).level
        )
    }

    @Test
    fun greenSafeSignal_neverPostsNotification() {
        val safeSignal = DisasterTriageNotificationManager.evaluateMarineWave(
            MarineWeather(0.7, "Tenang", 5.0, "Surut", "Aman Melaut", "Aman"),
            "Kota Mukomuko"
        )
        val result = DisasterTriageNotificationManager.evaluateAndNotify(context, safeSignal)
        assertEquals(TriageDispatchResult.SKIPPED_SAFE_GREEN, result)
        assertEquals(0, Shadows.shadowOf(notificationManager).allNotifications.size)
    }

    @Test
    fun thresholdFiltering_andEscalationBypassCooldown_workCorrectly() {
        val baseTime = 1_760_000_000_000L

        // Default minimumLevel is KUNING_WASPADA (Kuning, Oranye, Merah all active out-of-the-box)
        assertEquals(
            DisasterTriageLevel.KUNING_WASPADA,
            DisasterTriageNotificationManager.getSettings(context).minimumLevel
        )

        // When user raises threshold to ORANYE_SIAGA -> KUNING should be skipped
        DisasterTriageNotificationManager.saveSettings(
            context,
            TriageNotificationSettings(minimumLevel = DisasterTriageLevel.ORANYE_SIAGA)
        )
        val yellowSignal = DisasterTriageSignal(
            source = TriageFeatureSource.CUACA_EKSTREM,
            level = DisasterTriageLevel.KUNING_WASPADA,
            districtOrLocation = "Kota Mukomuko",
            headline = "Waspada Anomali Akumulasi Hujan",
            metricSummary = "Hujan 3 Hari 65.0 mm • Indeks API 52.0 mm",
            safetyAdvice = "Waspada",
            signatureKey = "weather_kuning_1"
        )
        assertEquals(
            TriageDispatchResult.SKIPPED_BELOW_THRESHOLD,
            DisasterTriageNotificationManager.evaluateAndNotify(context, yellowSignal, nowMillis = baseTime)
        )

        // Lower threshold back to KUNING_WASPADA -> now KUNING posts!
        DisasterTriageNotificationManager.saveSettings(
            context,
            TriageNotificationSettings(minimumLevel = DisasterTriageLevel.KUNING_WASPADA)
        )
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, yellowSignal, nowMillis = baseTime)
        )

        // Duplicate within 2-hour cooldown (90 minutes later, even if minor metric signature changed) -> skipped!
        assertEquals(
            TriageDispatchResult.SKIPPED_COOLDOWN_DUPLICATE,
            DisasterTriageNotificationManager.evaluateAndNotify(
                context,
                yellowSignal.copy(signatureKey = "weather_kuning_minor_drift"),
                nowMillis = baseTime + 90 * 60_000L
            )
        )

        // Escalation to ORANYE_SIAGA 1 minute later -> immediately bypasses cooldown and posts!
        val orangeSignal = yellowSignal.copy(
            level = DisasterTriageLevel.ORANYE_SIAGA,
            headline = "Siaga Tanah Jenuh Air & Hujan Lebat",
            metricSummary = "Hujan 3 Hari 125.0 mm • Indeks API 95.0 mm",
            signatureKey = "weather_oranye_2"
        )
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, orangeSignal, nowMillis = baseTime + 91 * 60_000L)
        )

        // Escalation to MERAH_AWAS 1 minute later -> immediately bypasses cooldown and posts on RED channel!
        val redSignal = yellowSignal.copy(
            level = DisasterTriageLevel.MERAH_AWAS,
            headline = "Awas Kejenuhan Tanah Kritis",
            metricSummary = "Hujan 3 Hari 210.0 mm • Indeks API 150.0 mm",
            signatureKey = "weather_merah_3"
        )
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, redSignal, nowMillis = baseTime + 92 * 60_000L)
        )

        val postedNotif = Shadows.shadowOf(notificationManager).getNotification(
            DisasterTriageNotificationManager.notificationIdForSource(TriageFeatureSource.CUACA_EKSTREM)
        )
        assertNotNull("Notifikasi Triase Merah harus terpasang di NotificationManager", postedNotif)
        assertEquals(DisasterTriageNotificationManager.CHANNEL_TRIAGE_MERAH, postedNotif.channelId)
        assertEquals(DisasterTriageLevel.MERAH_AWAS.colorInt, postedNotif.color)
        assertTrue(
            "Notifikasi Merah wajib menyertakan tombol darurat 117",
            postedNotif.actions?.any { it.title.toString().contains("117") } == true
        )
    }

    @Test
    fun poskoLogisticsTriageAlert_strictlyBlockedInCitizenMode_andPostedWhenOfficerLoggedIn() {
        val criticalStock = listOf(
            PoskoLogisticCommodity(
                code = "LOG-BERAS",
                name = "Beras Darurat",
                category = "PANGAN",
                unit = "Karung",
                currentStock = 4, // < 10 -> KRITIS (MERAH)
                minThreshold = 10,
                poskoCode = "POSKO-MM-001"
            )
        )
        val poskoSignal = DisasterTriageNotificationManager.evaluatePoskoLogistics(criticalStock)
        assertEquals(DisasterTriageLevel.MERAH_AWAS, poskoSignal.level)
        assertTrue(poskoSignal.source.requiresOfficerSession)

        // Citizen Mode (no officer logged in) -> MUST be blocked!
        assertEquals(
            TriageDispatchResult.SKIPPED_OFFICER_SESSION_REQUIRED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, poskoSignal)
        )
        assertEquals(0, Shadows.shadowOf(notificationManager).allNotifications.size)

        // Officer Logged In -> MUST be posted!
        officerAuthManager.loginOfficerDirectly(
            name = "HITATUN ARAZAK",
            badgeId = "197401282006041006",
            shift = "Shift Siaga 24 Jam",
            role = OfficerRoles.MANAJER
        )
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, poskoSignal)
        )
        val posted = Shadows.shadowOf(notificationManager).getNotification(
            DisasterTriageNotificationManager.notificationIdForSource(TriageFeatureSource.POSKO_LOGISTIK_KRITIS)
        )
        assertNotNull(posted)
        assertEquals(DisasterTriageLevel.MERAH_AWAS.colorInt, posted.color)
    }

    @Test
    fun testTriagePreviewNotifications_postForKuningOranyeMerah_withExactChannelAndColor() {
        assertTrue(
            DisasterTriageNotificationManager.postTestTriageNotification(
                context = context,
                level = DisasterTriageLevel.KUNING_WASPADA,
                districtName = "Kota Mukomuko"
            )
        )
        val yellowNotif = Shadows.shadowOf(notificationManager).getNotification(
            DisasterTriageNotificationManager.notificationIdForSource(TriageFeatureSource.CUACA_EKSTREM)
        )
        assertNotNull(yellowNotif)
        assertEquals(DisasterTriageNotificationManager.CHANNEL_TRIAGE_KUNING, yellowNotif.channelId)
        assertEquals(DisasterTriageLevel.KUNING_WASPADA.colorInt, yellowNotif.color)

        assertTrue(
            DisasterTriageNotificationManager.postTestTriageNotification(
                context = context,
                level = DisasterTriageLevel.ORANYE_SIAGA,
                districtName = "Kota Mukomuko"
            )
        )
        val orangeNotif = Shadows.shadowOf(notificationManager).getNotification(
            DisasterTriageNotificationManager.notificationIdForSource(TriageFeatureSource.PERINGATAN_CUACA)
        )
        assertNotNull(orangeNotif)
        assertEquals(DisasterTriageNotificationManager.CHANNEL_TRIAGE_ORANYE, orangeNotif.channelId)
        assertEquals(DisasterTriageLevel.ORANYE_SIAGA.colorInt, orangeNotif.color)

        assertTrue(
            DisasterTriageNotificationManager.postTestTriageNotification(
                context = context,
                level = DisasterTriageLevel.MERAH_AWAS,
                districtName = "Kota Mukomuko"
            )
        )
        val redNotif = Shadows.shadowOf(notificationManager).getNotification(
            DisasterTriageNotificationManager.notificationIdForSource(TriageFeatureSource.PERINGATAN_CUACA)
        )
        assertNotNull(redNotif)
        assertEquals(DisasterTriageNotificationManager.CHANNEL_TRIAGE_MERAH, redNotif.channelId)
        assertEquals(DisasterTriageLevel.MERAH_AWAS.colorInt, redNotif.color)
    }

    @Test
    fun globalIndonesiaEarthquakesOutsideBengkulu_areStrictlySuppressedAndNeverNotify() {
        val now = System.currentTimeMillis()
        val recentEventMs = now - 15 * 60_000L
        val outsideEarthquakes = listOf(
            // Gempa besar & berpotensi tsunami di Papua (luar Bengkulu) -> HARUS dibisukan
            BmkgEarthquake(
                id = "eq_papua_68",
                date = formatFreshDate(recentEventMs),
                timeWib = formatFreshTimeWib(recentEventMs),
                dateTimeIso = formatFreshIso(recentEventMs),
                latitude = -2.53,
                longitude = 140.71,
                magnitude = 6.8,
                depth = "10 km",
                region = "82 km Timur Laut JAYAPURA-PAPUA",
                potentialTsunami = "BERPOTENSI TSUNAMI",
                feltDescription = "V MMI Jayapura, IV MMI Sarmi",
                shakemapUrl = null,
                distanceKmToMukomuko = 4380,
                isNearMukomuko = false,
                urgencyLevel = EarthquakeUrgency.CRITICAL
            ),
            // Gempa M 6.2 di Maluku -> HARUS dibisukan
            BmkgEarthquake(
                id = "eq_maluku_62",
                date = formatFreshDate(recentEventMs),
                timeWib = formatFreshTimeWib(recentEventMs),
                dateTimeIso = formatFreshIso(recentEventMs),
                latitude = -3.69,
                longitude = 128.18,
                magnitude = 6.2,
                depth = "25 km",
                region = "95 km Barat Daya AMBON-MALUKU",
                potentialTsunami = "Tidak berpotensi tsunami",
                feltDescription = "IV MMI Ambon",
                shakemapUrl = null,
                distanceKmToMukomuko = 2990,
                isNearMukomuko = false,
                urgencyLevel = EarthquakeUrgency.CRITICAL
            ),
            // Gempa M 5.6 di Jawa Barat -> HARUS dibisukan
            BmkgEarthquake(
                id = "eq_jabar_56",
                date = formatFreshDate(recentEventMs),
                timeWib = formatFreshTimeWib(recentEventMs),
                dateTimeIso = formatFreshIso(recentEventMs),
                latitude = -7.35,
                longitude = 107.12,
                magnitude = 5.6,
                depth = "15 km",
                region = "52 km Barat Daya GARUT-JABAR",
                potentialTsunami = "Tidak berpotensi tsunami",
                feltDescription = "III-IV MMI Bandung, III MMI Garut",
                shakemapUrl = null,
                distanceKmToMukomuko = 850,
                isNearMukomuko = false,
                urgencyLevel = EarthquakeUrgency.WARNING
            ),
            // Gempa provinsi tetangga (Lubuklinggau Sumsel) yang TIDAK dirasakan di Bengkulu -> HARUS dibisukan
            BmkgEarthquake(
                id = "eq_sumsel_48",
                date = formatFreshDate(recentEventMs),
                timeWib = formatFreshTimeWib(recentEventMs),
                dateTimeIso = formatFreshIso(recentEventMs),
                latitude = -3.29,
                longitude = 102.86,
                magnitude = 4.8,
                depth = "12 km",
                region = "18 km Timur Laut LUBUKLINGGAU-SUMSEL",
                potentialTsunami = "Tidak berpotensi tsunami",
                feltDescription = "III MMI Lubuklinggau",
                shakemapUrl = null,
                distanceKmToMukomuko = 205,
                isNearMukomuko = true,
                urgencyLevel = EarthquakeUrgency.ADVISORY
            )
        )

        DisasterTriageNotificationManager.saveSettings(
            context,
            TriageNotificationSettings(minimumLevel = DisasterTriageLevel.KUNING_WASPADA)
        )

        outsideEarthquakes.forEach { eq ->
            org.junit.Assert.assertFalse(
                "Gempa luar Bengkulu (${eq.region}) tidak boleh ditandai sebagai terdampak Provinsi Bengkulu",
                eq.isBengkuluProvinceAffected
            )
            val signal = DisasterTriageNotificationManager.evaluateEarthquake(eq, nowMillis = now)
            assertEquals(DisasterTriageLevel.HIJAU_AMAN, signal.level)
            assertEquals(
                TriageDispatchResult.SKIPPED_SAFE_GREEN,
                DisasterTriageNotificationManager.evaluateAndNotify(context, signal, nowMillis = now)
            )
            org.junit.Assert.assertFalse(
                EarthquakeNotificationHelper.postEarthquakeNotification(context, eq, nowMillis = now)
            )
            org.junit.Assert.assertFalse(
                EarthquakeNotificationHelper.postTsunamiWarningNotification(context, eq, nowMillis = now)
            )
        }

        assertEquals(
            "Tidak boleh ada satu pun notifikasi gempa yang muncul untuk gempa luar Provinsi Bengkulu",
            0,
            Shadows.shadowOf(notificationManager).allNotifications.size
        )
    }

    @Test
    fun bengkuluLocalAndFeltEarthquakes_postTriageAndDirectNotificationsAccurately() {
        DisasterTriageNotificationManager.saveSettings(
            context,
            TriageNotificationSettings(minimumLevel = DisasterTriageLevel.KUNING_WASPADA)
        )

        val now = System.currentTimeMillis()
        val engganoEventMs = now - 20 * 60_000L
        val mentawaiEventMs = now - 10 * 60_000L
        val curupEventMs = now - 5 * 60_000L

        // 1. Gempa lokal di Pulau Enggano / Bengkulu Utara (M 5.3) -> ORANYE / MERAH dan memicu notifikasi
        val engganoEq = BmkgEarthquake(
            id = "eq_enggano_53",
            date = formatFreshDate(engganoEventMs),
            timeWib = formatFreshTimeWib(engganoEventMs),
            dateTimeIso = formatFreshIso(engganoEventMs),
            latitude = -5.35,
            longitude = 102.25,
            magnitude = 5.3,
            depth = "16 km",
            region = "24 km Barat Daya ENGGANO-BENGKULU",
            potentialTsunami = "Tidak berpotensi tsunami",
            feltDescription = "III-IV MMI Enggano, II-III MMI Kota Bengkulu",
            shakemapUrl = null,
            distanceKmToMukomuko = 330,
            isNearMukomuko = false,
            urgencyLevel = EarthquakeUrgency.WARNING
        )
        assertTrue(engganoEq.isBengkuluProvinceAffected)
        val engganoSignal = DisasterTriageNotificationManager.evaluateEarthquake(engganoEq, nowMillis = now)
        assertEquals(DisasterTriageLevel.ORANYE_SIAGA, engganoSignal.level)
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, engganoSignal, nowMillis = now)
        )
        assertTrue(EarthquakeNotificationHelper.postEarthquakeNotification(context, engganoEq, nowMillis = now))

        // 2. Gempa episenter di luar (Mentawai Sumbar) TETAPI dirasakan masyarakat di Mukomuko & Curup -> LOLOS!
        val feltFromMentawai = BmkgEarthquake(
            id = "eq_mentawai_felt_mmk",
            date = formatFreshDate(mentawaiEventMs),
            timeWib = formatFreshTimeWib(mentawaiEventMs),
            dateTimeIso = formatFreshIso(mentawaiEventMs),
            latitude = -2.05,
            longitude = 99.65,
            magnitude = 5.4,
            depth = "20 km",
            region = "65 km Tenggara KEP-MENTAWAI-SUMBAR",
            potentialTsunami = "Tidak berpotensi tsunami",
            feltDescription = "IV MMI Tuapejat, III MMI Mukomuko, II MMI Curup",
            shakemapUrl = null,
            distanceKmToMukomuko = 175,
            isNearMukomuko = true,
            urgencyLevel = EarthquakeUrgency.WARNING
        )
        assertTrue(feltFromMentawai.isBengkuluProvinceAffected)
        val feltSignal = DisasterTriageNotificationManager.evaluateEarthquake(feltFromMentawai, nowMillis = now)
        assertEquals(DisasterTriageLevel.MERAH_AWAS, feltSignal.level)

        // 3. Evaluasi daftar gabungan (autogempa Papua + gempa dirasakan lokal Rejang Lebong Curup M 4.1)
        val papuaEq = BmkgEarthquake(
            id = "eq_papua_latest",
            date = formatFreshDate(now - 2 * 60_000L),
            timeWib = formatFreshTimeWib(now - 2 * 60_000L),
            dateTimeIso = formatFreshIso(now - 2 * 60_000L),
            latitude = -2.53,
            longitude = 140.71,
            magnitude = 6.5,
            depth = "10 km",
            region = "70 km Timur Laut JAYAPURA-PAPUA",
            potentialTsunami = "Tidak berpotensi tsunami",
            feltDescription = "IV MMI Jayapura",
            shakemapUrl = null,
            distanceKmToMukomuko = 4380,
            isNearMukomuko = false,
            urgencyLevel = EarthquakeUrgency.CRITICAL
        )
        val curupLocalEq = BmkgEarthquake(
            id = "eq_curup_41",
            date = formatFreshDate(curupEventMs),
            timeWib = formatFreshTimeWib(curupEventMs),
            dateTimeIso = formatFreshIso(curupEventMs),
            latitude = -3.47,
            longitude = 102.52,
            magnitude = 4.1,
            depth = "10 km",
            region = "14 km Barat Daya REJANG LEBONG-BENGKULU",
            potentialTsunami = "Tidak berpotensi tsunami",
            feltDescription = "III MMI Curup, II MMI Kepahiang",
            shakemapUrl = null,
            distanceKmToMukomuko = 185,
            isNearMukomuko = false,
            urgencyLevel = EarthquakeUrgency.ADVISORY
        )
        val combinedSignal = DisasterTriageNotificationManager.evaluateEarthquakesForBengkulu(
            earthquakes = listOf(papuaEq, curupLocalEq),
            nowMillis = now
        )
        assertEquals(DisasterTriageLevel.KUNING_WASPADA, combinedSignal.level)
        assertTrue(combinedSignal.districtOrLocation.contains("REJANG LEBONG", ignoreCase = true))
    }

    @Test
    fun staleAndFallbackEarthquakes_areBlockedAndNeverNotify() {
        val now = System.currentTimeMillis()
        val staleEventMs = now - (3L * 60L * 60_000L) // 3 jam lalu (> jendela maks 2 jam)

        val fallbackMukomuko = BmkgEarthquake(
            id = "gempa_mukomuko_latest",
            date = "16 Okt 2026",
            timeWib = "17:42:10 WIB",
            dateTimeIso = "2026-10-16T10:42:10+00:00",
            latitude = -2.85,
            longitude = 101.02,
            magnitude = 5.2,
            depth = "18 km",
            region = "42 km BaratDaya MUKOMUKO-BENGKULU",
            potentialTsunami = "Tidak berpotensi tsunami",
            feltDescription = "III-IV Mukomuko",
            shakemapUrl = null,
            distanceKmToMukomuko = 42,
            isNearMukomuko = true,
            urgencyLevel = EarthquakeUrgency.CRITICAL,
            isFallbackData = true
        )

        val staleRealEvent = BmkgEarthquake(
            id = "eq_mmk_old_3h",
            date = formatFreshDate(staleEventMs),
            timeWib = formatFreshTimeWib(staleEventMs),
            dateTimeIso = formatFreshIso(staleEventMs),
            latitude = -2.85,
            longitude = 101.02,
            magnitude = 5.2,
            depth = "18 km",
            region = "42 km BaratDaya MUKOMUKO-BENGKULU",
            potentialTsunami = "Tidak berpotensi tsunami",
            feltDescription = "III-IV Mukomuko",
            shakemapUrl = null,
            distanceKmToMukomuko = 42,
            isNearMukomuko = true,
            urgencyLevel = EarthquakeUrgency.CRITICAL,
            isFallbackData = false
        )

        listOf(fallbackMukomuko, staleRealEvent).forEach { eq ->
            val signal = DisasterTriageNotificationManager.evaluateEarthquake(eq, nowMillis = now)
            assertEquals(DisasterTriageLevel.HIJAU_AMAN, signal.level)
            assertEquals(
                TriageDispatchResult.SKIPPED_SAFE_GREEN,
                DisasterTriageNotificationManager.evaluateAndNotify(context, signal, nowMillis = now)
            )
            org.junit.Assert.assertFalse(
                EarthquakeNotificationHelper.postEarthquakeNotification(context, eq, nowMillis = now)
            )
        }
        assertEquals(0, Shadows.shadowOf(notificationManager).allNotifications.size)
    }

    @Test
    fun freshBengkuluEarthquake_includesDate_has1To2HourTimeout_andNeverRepeats() {
        val now = System.currentTimeMillis()
        val eventMs = now - (15L * 60_000L) // 15 menit lalu
        val freshEq = BmkgEarthquake(
            id = "eq_mmk_fresh_52",
            date = formatFreshDate(eventMs),
            timeWib = formatFreshTimeWib(eventMs),
            dateTimeIso = formatFreshIso(eventMs),
            latitude = -2.85,
            longitude = 101.02,
            magnitude = 5.2,
            depth = "18 km",
            region = "42 km BaratDaya MUKOMUKO-BENGKULU",
            potentialTsunami = "Tidak berpotensi tsunami",
            feltDescription = "III-IV Mukomuko",
            shakemapUrl = null,
            distanceKmToMukomuko = 42,
            isNearMukomuko = true,
            urgencyLevel = EarthquakeUrgency.CRITICAL
        )

        val signal = DisasterTriageNotificationManager.evaluateEarthquake(freshEq, nowMillis = now)
        assertEquals(DisasterTriageLevel.MERAH_AWAS, signal.level)
        assertTrue(
            "Ringkasan metrik gempa harus mencantumkan tanggal kejadian",
            signal.metricSummary.contains(freshEq.date)
        )
        assertTrue(
            "Ringkasan metrik gempa harus mencantumkan koordinat Lok LS - BT",
            signal.metricSummary.contains("Lok: 2.85 LS - 101.02 BT")
        )
        assertEquals(
            com.example.model.BengkuluEarthquakeScope.BMKG_OFFICIAL_DISCLAIMER,
            signal.footerDisclaimer
        )
        assertTrue(
            "Label tanggal & waktu event harus tersedia",
            signal.eventDateTimeLabel?.contains(freshEq.date) == true
        )
        val timeoutMs = signal.timeoutAfterMillis ?: 0L
        assertTrue(
            "Durasi tampil notifikasi gempa harus berada dalam rentang 1–2 jam (${timeoutMs} ms)",
            timeoutMs in com.example.model.BengkuluEarthquakeScope.MIN_EARTHQUAKE_DISPLAY_TIMEOUT_MS..
                com.example.model.BengkuluEarthquakeScope.MAX_EARTHQUAKE_NOTIFICATION_WINDOW_MS
        )

        // Dispatch pertama -> POSTED
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, signal, nowMillis = now)
        )
        val postedNotif = Shadows.shadowOf(notificationManager).getNotification(
            DisasterTriageNotificationManager.notificationIdForSource(TriageFeatureSource.GEMPA_TSUNAMI)
        )
        assertNotNull(postedNotif)
        val bigText = postedNotif.extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        assertTrue("BigText notifikasi gempa wajib mencantumkan tanggal kejadian", bigText.contains(freshEq.date))
        assertTrue(
            "BigText notifikasi gempa wajib menyertakan Disclaimer resmi BMKG",
            bigText.contains(com.example.model.BengkuluEarthquakeScope.BMKG_OFFICIAL_DISCLAIMER)
        )
        assertTrue(
            "Android notification timeoutAfter harus diset 1–2 jam",
            postedNotif.timeoutAfter in com.example.model.BengkuluEarthquakeScope.MIN_EARTHQUAKE_DISPLAY_TIMEOUT_MS..
                com.example.model.BengkuluEarthquakeScope.MAX_EARTHQUAKE_NOTIFICATION_WINDOW_MS
        )

        // Dispatch ulang setelah 20 menit & 75 menit (melewati cooldown 15m MERAH) -> TETAP SKIPPED!
        assertEquals(
            TriageDispatchResult.SKIPPED_COOLDOWN_DUPLICATE,
            DisasterTriageNotificationManager.evaluateAndNotify(context, signal, nowMillis = now + 20L * 60_000L)
        )
        assertEquals(
            TriageDispatchResult.SKIPPED_COOLDOWN_DUPLICATE,
            DisasterTriageNotificationManager.evaluateAndNotify(context, signal, nowMillis = now + 75L * 60_000L)
        )

        // Helper langsung juga tidak boleh mengulang event yang sama dan harus memuat Disclaimer BMKG
        assertTrue(EarthquakeNotificationHelper.postEarthquakeNotification(context, freshEq, nowMillis = now))
        val directNotif = Shadows.shadowOf(notificationManager).getNotification(
            com.example.model.BengkuluEarthquakeScope.buildEarthquakeEventIdentity(freshEq).hashCode()
        )
        assertNotNull(directNotif)
        val directBigText = directNotif.extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        assertTrue("BigText notifikasi langsung wajib mencantumkan Lok LS - BT", directBigText.contains("Lok: 2.85 LS - 101.02 BT"))
        assertTrue(
            "BigText notifikasi langsung wajib menyertakan Disclaimer resmi BMKG",
            directBigText.contains(com.example.model.BengkuluEarthquakeScope.BMKG_OFFICIAL_DISCLAIMER)
        )
        org.junit.Assert.assertFalse(
            EarthquakeNotificationHelper.postEarthquakeNotification(context, freshEq, nowMillis = now + 30L * 60_000L)
        )
    }

    @Test
    fun onlySelectedDistrictSetting_persistsAndFiltersEarlyWarnings() {
        val settings = TriageNotificationSettings(onlySelectedDistrict = true)
        DisasterTriageNotificationManager.saveSettings(context, settings)
        assertTrue(DisasterTriageNotificationManager.getSettings(context).onlySelectedDistrict)

        DisasterTriageNotificationManager.saveSettings(context, settings.copy(onlySelectedDistrict = false))
        org.junit.Assert.assertFalse(DisasterTriageNotificationManager.getSettings(context).onlySelectedDistrict)

        val ipuhOnlyWarning = DetailedEarlyWarning(
            id = "w_ipuh_only",
            severity = "SIAGA",
            category = "Hujan Lebat",
            title = "Siaga Hujan Lebat Kec. Ipuh",
            description = "Curah hujan tinggi terlokalisir di Ipuh",
            affectedDistricts = listOf("Ipuh"),
            validUntil = "21:00 WIB",
            safetyInstructions = listOf("Waspada genangan")
        )

        // Saat onlySelectedDistrict = true untuk Kota Mukomuko -> Hening (HIJAU_AMAN)
        val filteredOut = DisasterTriageNotificationManager.evaluateEarlyWarnings(
            warnings = listOf(ipuhOnlyWarning),
            districtName = "Kota Mukomuko",
            onlySelectedDistrict = true
        )
        assertEquals(DisasterTriageLevel.HIJAU_AMAN, filteredOut.level)

        // Saat onlySelectedDistrict = false (15 Kecamatan Kab. Mukomuko) -> ORANYE_SIAGA
        val countyWide = DisasterTriageNotificationManager.evaluateEarlyWarnings(
            warnings = listOf(ipuhOnlyWarning),
            districtName = "Kota Mukomuko",
            onlySelectedDistrict = false
        )
        assertEquals(DisasterTriageLevel.ORANYE_SIAGA, countyWide.level)
        assertTrue(!countyWide.eventDateTimeLabel.isNullOrBlank())
        assertEquals(
            DisasterTriageNotificationManager.DEFAULT_ALERT_DISPLAY_TIMEOUT_MS,
            countyWide.timeoutAfterMillis
        )
    }

    @Test
    fun emergencyWarningPopupPolicy_enforcesDateDurationBengkuluWindowAndNonRepetition() {
        com.example.ui.components.EmergencyWarningPopupPolicy.clearDismissedPopupLedger(context)
        val nowMs = System.currentTimeMillis()
        val recentEventMs = nowMs - 25 * 60_000L

        // 1. Normalisasi WIB tidak pernah menduplikasi "WIB WIB"
        assertEquals(
            "17:42:10 WIB",
            com.example.ui.components.EmergencyWarningPopupPolicy.normalizeTimeWib("17:42:10 WIB")
        )
        assertEquals(
            "17:42:10 WIB",
            com.example.ui.components.EmergencyWarningPopupPolicy.normalizeTimeWib("17:42:10 WIB WIB")
        )
        assertEquals(
            "17:42:10 WIB",
            com.example.ui.components.EmergencyWarningPopupPolicy.normalizeTimeWib("17:42:10")
        )

        // 2. "Tidak berpotensi tsunami" tidak boleh dianggap berpotensi tsunami
        org.junit.Assert.assertFalse(
            com.example.ui.components.EmergencyWarningPopupPolicy.hasRealTsunamiPotential("Tidak berpotensi tsunami")
        )
        assertTrue(
            com.example.ui.components.EmergencyWarningPopupPolicy.hasRealTsunamiPotential("BERPOTENSI TSUNAMI")
        )

        // 3. Gempa fallback statis ("16 Okt 2026" M 5.2) TIDAK BOLEH memicu popup darurat
        val fallbackEq = BmkgEarthquake(
            id = "eq_fallback_1",
            date = "16 Okt 2026",
            timeWib = "17:42:10 WIB",
            dateTimeIso = "2026-10-16T10:42:10+00:00",
            latitude = -2.71,
            longitude = 101.02,
            magnitude = 5.2,
            depth = "18 km",
            region = "42 km BaratDaya MUKOMUKO-BENGKULU",
            potentialTsunami = "Tidak berpotensi tsunami",
            feltDescription = "III-IV Mukomuko",
            shakemapUrl = null,
            distanceKmToMukomuko = 42,
            isNearMukomuko = true,
            urgencyLevel = com.example.model.EarthquakeUrgency.WARNING,
            isFallbackData = true
        )
        org.junit.Assert.assertFalse(
            com.example.ui.components.EmergencyWarningPopupPolicy.isEligibleLiveEarthquakeAlert(fallbackEq, nowMs)
        )

        // 4. Gempa nyata lokal Bengkulu dalam jendela 1-2 jam memenuhi syarat & menampilkan tanggal + durasi 1-2 jam
        val liveBengkuluEq = fallbackEq.copy(
            id = "eq_live_bkl",
            date = formatFreshDate(recentEventMs),
            timeWib = formatFreshTimeWib(recentEventMs),
            dateTimeIso = formatFreshIso(recentEventMs),
            isFallbackData = false
        )
        assertTrue(
            com.example.ui.components.EmergencyWarningPopupPolicy.isEligibleLiveEarthquakeAlert(liveBengkuluEq, nowMs)
        )
        val (eqDateLabel, eqDurationLabel) = com.example.ui.components.EmergencyWarningPopupPolicy
            .formatEarthquakeDateAndDuration(liveBengkuluEq, nowMs)
        assertTrue(eqDateLabel.contains(liveBengkuluEq.date))
        org.junit.Assert.assertFalse(eqDateLabel.contains("WIB WIB"))
        assertTrue(eqDurationLabel.contains("1–2 Jam"))

        // 5. Kartu gelombang tinggi / cuaca mencantumkan tanggal event hari ini dan durasi berlaku 1-2 jam
        val (waveDateLabel, waveDurationLabel) = com.example.ui.components.EmergencyWarningPopupPolicy
            .formatWeatherOrMarineDateAndDuration("Berlaku hingga 3 hari ke depan (Pukul 23:59 WIB)", nowMs)
        val todayStr = com.example.ui.components.EmergencyWarningPopupPolicy.formatWibDateOnly(nowMs)
        assertTrue(waveDateLabel.contains(todayStr))
        assertTrue(waveDurationLabel.contains(todayStr))
        assertTrue(waveDurationLabel.contains("1–2 Jam"))

        // 6. Deduplikasi persisten: setelah ditutup pengguna, signature event yang sama tidak muncul berulang
        val activeMarine = MarineWeather(2.8, "Tinggi", 18.0, "Pasang", "Tunda Melaut", "Tunda berlayar")
        val sig = com.example.ui.components.EmergencyWarningPopupPolicy.buildActivePopupSignature(
            weatherAlert = null,
            marineWeather = activeMarine,
            latestEarthquake = liveBengkuluEq,
            nowMillis = nowMs
        )
        assertTrue(sig.isNotBlank())
        org.junit.Assert.assertFalse(
            com.example.ui.components.EmergencyWarningPopupPolicy.isPopupSignatureAlreadyDismissed(context, sig, nowMs)
        )
        com.example.ui.components.EmergencyWarningPopupPolicy.markPopupSignatureDismissed(context, sig, nowMs)
        assertTrue(
            com.example.ui.components.EmergencyWarningPopupPolicy.isPopupSignatureAlreadyDismissed(context, sig, nowMs)
        )
    }

    @Test
    fun roleDifferentiatedNotifications_suppressIncomingReportsInCitizenMode_andDeliverOnlyToActiveOfficer() {
        com.example.data.sync.OfficerPushNotificationHelper.clearNotificationHistoryForTesting(context)
        com.example.data.sync.OfficerPushNotificationHelper.overrideOfficerSessionForTesting = null
        officerAuthManager.clearSavedOfficerIdentity()
        org.junit.Assert.assertFalse("Tidak boleh ada sesi login aktif", officerAuthManager.isOfficerLoggedIn())
        org.junit.Assert.assertFalse(
            "Perangkat Mode Warga tidak boleh dianggap sebagai perangkat Petugas",
            com.example.data.sync.OfficerPushNotificationHelper.isDeviceLoggedInAsOfficer(context)
        )

        // 1. Mode Warga (Tanpa Login): Laporan warga masuk TIDAK BOLEH memicu notifikasi panjang / alarm
        DisasterTriageNotificationManager.saveSettings(
            context,
            TriageNotificationSettings(
                minimumLevel = DisasterTriageLevel.KUNING_WASPADA,
                rolePortion = NotificationRolePortion.CITIZEN_PUBLIC
            )
        )
        val citizenIncomingReport = CitizenDisasterReport(
            id = "LAP-MMK-20261127-163000-R101",
            disasterType = "Banjir & Luapan Sungai",
            incidentTime = "27 Nov 2026 16:30 WIB",
            incidentLocation = "Jembatan Sungai Manjunto",
            district = "Lubuk Pinang",
            village = "Desa Lubuk Pinang",
            latitude = -2.45,
            longitude = 101.18,
            reporterName = "Budi Warga",
            reporterPhone = "081234567890",
            additionalNotes = "Air naik ke bahu jalan",
            status = "Diproses"
        )
        org.junit.Assert.assertFalse(
            "Mode Warga tidak boleh menerima notifikasi panjang laporan warga masuk",
            com.example.data.sync.OfficerPushNotificationHelper.dispatchRoleAwareNewReportNotification(
                context = context,
                report = citizenIncomingReport
            )
        )
        org.junit.Assert.assertNull(
            "Panel notifikasi HP warga harus bersih dari notifikasi laporan masuk",
            Shadows.shadowOf(notificationManager).getNotification(citizenIncomingReport.id.hashCode())
        )

        // Bahkan jika pengaturan diubah ke OFFICER_OPERATIONAL namun belum login petugas resmi,
        // laporan masuk tetap diblokir agar HP warga tidak berbunyi terus-menerus.
        DisasterTriageNotificationManager.saveSettings(
            context,
            TriageNotificationSettings(
                minimumLevel = DisasterTriageLevel.KUNING_WASPADA,
                rolePortion = NotificationRolePortion.OFFICER_OPERATIONAL
            )
        )
        val blockedWithoutLoginReport = citizenIncomingReport.copy(id = "LAP-MMK-20261127-163200-R101B")
        org.junit.Assert.assertFalse(
            "Tanpa sesi login Petugas Resmi aktif, laporan masuk harus tetap dinonaktifkan",
            com.example.data.sync.OfficerPushNotificationHelper.dispatchRoleAwareNewReportNotification(
                context = context,
                report = blockedWithoutLoginReport
            )
        )
        val citizenSurgeSignal = DisasterTriageNotificationManager.evaluateDisasterReportSurge(
            reports = listOf(citizenIncomingReport),
            fallbackDistrict = "Lubuk Pinang"
        )
        assertEquals(DisasterTriageLevel.KUNING_WASPADA, citizenSurgeSignal.level)
        assertEquals(
            TriageDispatchResult.SKIPPED_OFFICER_SESSION_REQUIRED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, citizenSurgeSignal, forceBypassCooldown = true)
        )

        // 2. Mode Petugas Resmi (Sesi Aktif): Laporan warga masuk & eskalasi laporan aktif menerima Porsi Petugas/TRC
        try {
            com.example.data.sync.OfficerPushNotificationHelper.overrideOfficerSessionForTesting = true
            val officerIncomingReport = citizenIncomingReport.copy(id = "LAP-MMK-20261127-163500-R102")
            assertTrue(
                "Sesi Petugas Resmi aktif wajib menerima notifikasi real-time laporan warga masuk",
                com.example.data.sync.OfficerPushNotificationHelper.dispatchRoleAwareNewReportNotification(
                    context = context,
                    report = officerIncomingReport
                )
            )
            val officerNotif = Shadows.shadowOf(notificationManager).getNotification(officerIncomingReport.id.hashCode())
            assertNotNull(officerNotif)
            val officerTitle = officerNotif.extras.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty()
            val officerBigText = officerNotif.extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
            assertTrue(officerTitle.contains("PORSI PETUGAS/TRC"))
            assertTrue(officerBigText.contains("Instruksi Operasional Petugas / TRC"))
            org.junit.Assert.assertFalse(
                "Baris 'Porsi Notifikasi:' tidak boleh ditampilkan",
                officerBigText.contains("Porsi Notifikasi:")
            )
            assertTrue("Porsi Petugas wajib memuat nomor kontak pelapor & instruksi TRC", officerBigText.contains("081234567890"))

            // 3. Evaluasi 1 laporan aktif pada sesi Petugas Resmi menghasilkan POSTED dengan instruksi TRC
            val singleReportSignal = DisasterTriageNotificationManager.evaluateDisasterReportSurge(
                reports = listOf(officerIncomingReport),
                fallbackDistrict = "Lubuk Pinang"
            )
            assertEquals(DisasterTriageLevel.KUNING_WASPADA, singleReportSignal.level)
            assertEquals(
                TriageDispatchResult.POSTED,
                DisasterTriageNotificationManager.evaluateAndNotify(context, singleReportSignal, forceBypassCooldown = true)
            )
            val triageNotif = Shadows.shadowOf(notificationManager).getNotification(
                DisasterTriageNotificationManager.notificationIdForSource(TriageFeatureSource.LAPORAN_DARURAT_WARGA)
            )
            assertNotNull(triageNotif)
            val triageBigText = triageNotif.extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
            assertTrue(triageBigText.contains("Instruksi Operasional Petugas / TRC BPBD"))
            org.junit.Assert.assertFalse(
                "Notifikasi triase tidak boleh menampilkan 'Porsi Notifikasi:'",
                triageBigText.contains("Porsi Notifikasi:")
            )
        } finally {
            com.example.data.sync.OfficerPushNotificationHelper.overrideOfficerSessionForTesting = null
            com.example.ui.components.OfficerAlarmPlayer.stopActiveRingtone()
        }
    }

    @Test
    fun earlyWarningTriage_omitsPorsiHeaderAndBerlakuWord_keepsNumericMetric() {
        DisasterTriageNotificationManager.saveSettings(
            context,
            TriageNotificationSettings(
                minimumLevel = DisasterTriageLevel.KUNING_WASPADA,
                rolePortion = NotificationRolePortion.OFFICER_OPERATIONAL
            )
        )
        val marineWarning = DetailedEarlyWarning(
            id = "warn_marine_1",
            title = "Peringatan Dini Gelombang Tinggi Samudra Hindia Barat Bengkulu",
            severity = "SIAGA",
            category = "Gelombang Tinggi Pesisir",
            affectedDistricts = listOf("Kota Mukomuko", "Ipuh"),
            validUntil = "Tanggal 04 Des 2026 • Durasi Aktif 1–2 Jam (16:41 – 18:41 WIB)",
            description = "Prakiraan BMKG Maritim: Tinggi gelombang laut mencapai 2.5 hingga 4.0 meter di perairan Samudra Hindia sebelah barat Bengkulu dan Mukomuko, dipicu pola sirkulasi angin siklonik.",
            safetyInstructions = listOf("Perahu Nelayan diimbau tidak melaut.")
        )

        val signal = DisasterTriageNotificationManager.evaluateEarlyWarnings(
            warnings = listOf(marineWarning),
            districtName = "Kota Mukomuko",
            onlySelectedDistrict = true
        )
        org.junit.Assert.assertFalse(
            "Indikator Tercatat tidak boleh mengulang kata 'Berlaku'",
            signal.metricSummary.contains("Berlaku", ignoreCase = true)
        )
        assertTrue(signal.metricSummary.contains("Gelombang Tinggi Pesisir"))
        assertTrue(
            "Indikator Tercatat harus memuat angka / penjelasan ringkas gelombang",
            signal.metricSummary.contains("2.5") && signal.metricSummary.contains("4.0")
        )

        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, signal, forceBypassCooldown = true)
        )
        val notif = Shadows.shadowOf(notificationManager).getNotification(
            DisasterTriageNotificationManager.notificationIdForSource(TriageFeatureSource.PERINGATAN_CUACA)
        )
        assertNotNull(notif)
        val bigText = notif.extras.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        org.junit.Assert.assertFalse(bigText.contains("Porsi Notifikasi:", ignoreCase = true))
        org.junit.Assert.assertFalse(bigText.contains("RESPON LAPANGAN"))
        val indicatorSection = bigText.substringAfter("Indikator Tercatat:\n").substringBefore("\n\n")
        org.junit.Assert.assertFalse(
            "Bagian Indikator Tercatat tidak boleh mengandung kata 'Berlaku'",
            indicatorSection.contains("Berlaku", ignoreCase = true)
        )
        assertTrue(indicatorSection.contains("2.5 hingga 4.0 meter"))
    }

    @Test
    fun triageNotificationActions_useExplicitLabelsAndDistinctTargetRoutes() {
        // 1. Porsi Petugas untuk ancaman bahaya (mis. Maritim/Cuaca) -> Body buka modul pemantauan, tombol aksi buka Komando TRC
        DisasterTriageNotificationManager.saveSettings(
            context,
            TriageNotificationSettings(
                minimumLevel = DisasterTriageLevel.KUNING_WASPADA,
                rolePortion = NotificationRolePortion.OFFICER_OPERATIONAL
            )
        )
        val marineSignal = DisasterTriageNotificationManager.evaluateMarineWave(
            MarineWeather(3.2, "Berawan", 12.0, "Pasang", "Gelombang Tinggi", "Siaga"),
            "Kota Mukomuko"
        )
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, marineSignal, forceBypassCooldown = true)
        )
        val marineNotif = Shadows.shadowOf(notificationManager).getNotification(
            DisasterTriageNotificationManager.notificationIdForSource(TriageFeatureSource.MARITIM_GELOMBANG)
        )
        assertNotNull(marineNotif)
        val officerAction = marineNotif.actions.first()
        assertEquals("Buka Komando TRC", officerAction.title.toString())
        org.junit.Assert.assertFalse(
            "Label ambigu 'Respon & Tindak Lanjut' harus diganti dengan tujuan eksplisit",
            officerAction.title.toString().contains("Respon & Tindak Lanjut", ignoreCase = true)
        )
        val bodyIntent = Shadows.shadowOf(marineNotif.contentIntent).savedIntent
        val actionIntent = Shadows.shadowOf(officerAction.actionIntent).savedIntent
        assertEquals(10, bodyIntent.getIntExtra(DisasterTriageNotificationManager.EXTRA_NAVIGATE_TAB, -1))
        assertEquals(1, actionIntent.getIntExtra(DisasterTriageNotificationManager.EXTRA_NAVIGATE_TAB, -1))
        assertTrue(actionIntent.getBooleanExtra(DisasterTriageNotificationManager.EXTRA_OPEN_RUANG_KERJA, false))
        assertTrue(actionIntent.getBooleanExtra(DisasterTriageNotificationManager.EXTRA_OPEN_TRC_COMMAND, false))
        assertEquals(0, actionIntent.getIntExtra(DisasterTriageNotificationManager.EXTRA_OPEN_TRC_SUB_TAB, -1))

        // 2. Porsi Warga -> tombol aksi membuka Tab 7 (Peta & SOP Evakuasi)
        DisasterTriageNotificationManager.saveSettings(
            context,
            TriageNotificationSettings(
                minimumLevel = DisasterTriageLevel.KUNING_WASPADA,
                rolePortion = NotificationRolePortion.CITIZEN_PUBLIC
            )
        )
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, marineSignal, forceBypassCooldown = true)
        )
        val citizenMarineNotif = Shadows.shadowOf(notificationManager).getNotification(
            DisasterTriageNotificationManager.notificationIdForSource(TriageFeatureSource.MARITIM_GELOMBANG)
        )
        assertNotNull(citizenMarineNotif)
        val citizenAction = citizenMarineNotif.actions.first()
        assertEquals("Peta & SOP Evakuasi", citizenAction.title.toString())
        val citizenActionIntent = Shadows.shadowOf(citizenAction.actionIntent).savedIntent
        assertEquals(7, citizenActionIntent.getIntExtra(DisasterTriageNotificationManager.EXTRA_NAVIGATE_TAB, -1))
    }

    @Test
    fun conditionalTwoHourAntiSpamPolicy_focusesKuningOranyeOnNowcastingAndHydroAnomaly() {
        val t0 = 1_760_000_000_000L
        val twoHoursMs = 2L * 60L * 60_000L

        // 1. Durasi cooldown Kuning & Oranye wajib 2 jam (anti-spam), Merah tetap 15 menit
        assertEquals(twoHoursMs, DisasterTriageLevel.KUNING_WASPADA.cooldownMillis)
        assertEquals(twoHoursMs, DisasterTriageLevel.ORANYE_SIAGA.cooldownMillis)
        assertEquals(15L * 60_000L, DisasterTriageLevel.MERAH_AWAS.cooldownMillis)

        // Default fokus aktif: Nowcasting BMKG + Monitor Anomali Cuaca & Hidrometeorologi
        assertTrue(DisasterTriageNotificationManager.getSettings(context).focusNowcastingAndHydroAnomalyForKuningOranye)

        // 2. Modul sekunder (Maritim / AQI / Pasang Rob) pada level Kuning & Oranye ditahan (anti-spam)
        val marineOrange = DisasterTriageNotificationManager.evaluateMarineWave(
            MarineWeather(2.8, "Tinggi", 18.0, "Pasang", "Tunda Melaut", "Tunda berlayar"),
            "Kota Mukomuko"
        )
        assertEquals(DisasterTriageLevel.ORANYE_SIAGA, marineOrange.level)
        assertEquals(
            TriageDispatchResult.SKIPPED_CONDITIONAL_NON_PRIMARY,
            DisasterTriageNotificationManager.evaluateAndNotify(context, marineOrange, nowMillis = t0)
        )

        val aqiYellow = DisasterTriageNotificationManager.evaluateAirQuality(
            AirQuality(115, 42.0, 70.0, "Sensitif", "Kurangi paparan"),
            "Kota Mukomuko"
        )
        assertEquals(DisasterTriageLevel.KUNING_WASPADA, aqiYellow.level)
        assertEquals(
            TriageDispatchResult.SKIPPED_CONDITIONAL_NON_PRIMARY,
            DisasterTriageNotificationManager.evaluateAndNotify(context, aqiYellow, nowMillis = t0)
        )

        // Namun jika modul sekunder eskalasi ke MERAH (Awas), WAJIB langsung tayang tanpa hambatan!
        val marineRed = DisasterTriageNotificationManager.evaluateMarineWave(
            MarineWeather(4.5, "Sangat Tinggi", 26.0, "Pasang", "Bahaya Melaut", "Larangan melaut"),
            "Kota Mukomuko"
        )
        assertEquals(DisasterTriageLevel.MERAH_AWAS, marineRed.level)
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, marineRed, nowMillis = t0)
        )

        // 3. Prioritas evaluateEarlyWarnings memilih Nowcasting BMKG di atas peringatan umum pada level sama
        val genericSiaga = DetailedEarlyWarning(
            id = "real_live_marine_kota_28",
            title = "Peringatan Gelombang Pesisir",
            severity = "SIAGA",
            category = "Telemetri Maritim",
            affectedDistricts = listOf("Kota Mukomuko"),
            validUntil = "18:00 WIB",
            description = "Gelombang tinggi 2.8 m",
            safetyInstructions = listOf("Tunda melaut")
        )
        val nowcastingBmkgSiaga = DetailedEarlyWarning(
            id = "bmkg_cap_bengkulu_001",
            title = "Nowcasting BMKG: Hujan Lebat & Petir Mukomuko",
            severity = "SIAGA",
            category = "Nowcasting CAP Resmi BMKG",
            affectedDistricts = listOf("Kota Mukomuko"),
            validUntil = "18:30 WIB",
            description = "Hujan intensitas sedang hingga lebat disertai kilat/petir di wilayah Mukomuko.",
            safetyInstructions = listOf("Waspadai genangan dan pohon tumbang")
        )
        val prioritizedSignal = DisasterTriageNotificationManager.evaluateEarlyWarnings(
            warnings = listOf(genericSiaga, nowcastingBmkgSiaga),
            districtName = "Kota Mukomuko",
            onlySelectedDistrict = true
        )
        assertTrue(prioritizedSignal.headline.contains("Nowcasting BMKG"))

        // 4. Jarak tayang 2 jam lintas modul Kuning/Oranye (Nowcasting BMKG + Anomali Hidrometeorologi)
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, prioritizedSignal, nowMillis = t0)
        )

        // 45 menit kemudian, sinyal Anomali Hidrometeorologi level SIAGA (sama level) ditahan karena < 2 jam!
        val anomalyOrange = DisasterTriageSignal(
            source = TriageFeatureSource.CUACA_EKSTREM,
            level = DisasterTriageLevel.ORANYE_SIAGA,
            districtOrLocation = "Kota Mukomuko",
            headline = "Siaga Tanah Jenuh Air (Akumulasi Hujan Multi-Hari)",
            metricSummary = "Hujan 3 Hari 118.0 mm • Indeks API 88.0 mm",
            safetyAdvice = "Pantau TMA sungai",
            signatureKey = "weather_kota_ORANYE_65_SIAGA_0"
        )
        assertEquals(
            TriageDispatchResult.SKIPPED_COOLDOWN_DUPLICATE,
            DisasterTriageNotificationManager.evaluateAndNotify(
                context,
                anomalyOrange,
                nowMillis = t0 + 45L * 60_000L
            )
        )

        // Setelah >= 2 jam penuh (121 menit), sinyal Anomali Hidrometeorologi diizinkan tayang kembali!
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(
                context,
                anomalyOrange,
                nowMillis = t0 + 121L * 60_000L
            )
        )

        // 5. Bila pengguna menonaktifkan sakelar fokus, modul sekunder tetap boleh tayang (tetap dengan jeda 2 jam)
        DisasterTriageNotificationManager.clearCooldownHistory(context)
        DisasterTriageNotificationManager.saveSettings(
            context,
            TriageNotificationSettings(focusNowcastingAndHydroAnomalyForKuningOranye = false)
        )
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(context, marineOrange, nowMillis = t0)
        )
        assertEquals(
            TriageDispatchResult.SKIPPED_COOLDOWN_DUPLICATE,
            DisasterTriageNotificationManager.evaluateAndNotify(
                context,
                marineOrange.copy(signatureKey = "marine_changed_minor"),
                nowMillis = t0 + 119L * 60_000L
            )
        )
        assertEquals(
            TriageDispatchResult.POSTED,
            DisasterTriageNotificationManager.evaluateAndNotify(
                context,
                marineOrange,
                nowMillis = t0 + 121L * 60_000L
            )
        )
    }
}

