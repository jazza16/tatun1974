package com.example.model

import com.example.data.local.EwsReadingHistoryEntity
import com.example.data.local.EwsSensorEntity
import com.example.data.repository.EwsTelemetryManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EwsTelemetryEvaluatorTest {

    private val sampleMukomukoGeoJson = """
        {
          "type": "FeatureCollection",
          "features": [
            {
              "type": "Feature",
              "properties": {
                "hazard": "Banjir Bandang & Luapan Sungai Manjuto",
                "district": "Kota Mukomuko",
                "riskLevel": "TINGGI",
                "colorRgb": "#DC2626",
                "exposedPopulation": 3200,
                "description": "Zona merah rawan luapan DAS Manjuto."
              },
              "geometry": {
                "type": "Polygon",
                "coordinates": [
                  [
                    [101.1200, -2.5800],
                    [101.1350, -2.5800],
                    [101.1350, -2.5950],
                    [101.1200, -2.5950],
                    [101.1200, -2.5800]
                  ]
                ]
              }
            },
            {
              "type": "Feature",
              "properties": {
                "hazard": "Banjir Rob & Pasang Air Laut",
                "district": "Teramang Jaya",
                "riskLevel": "SEDANG",
                "colorRgb": "#FBBF24",
                "exposedPopulation": 1850,
                "description": "Zona kuning pesisir."
              },
              "geometry": {
                "type": "Polygon",
                "coordinates": [
                  [
                    [101.3500, -2.7500],
                    [101.3700, -2.7500],
                    [101.3700, -2.7700],
                    [101.3500, -2.7700],
                    [101.3500, -2.7500]
                  ]
                ]
              }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `krb geojson parser extracts polygon geometry and checks proximity accurately`() {
        val features = KrbGeoJsonParser.parseFeatureCollection(sampleMukomukoGeoJson)
        assertEquals(2, features.size)
        assertEquals(5, features[0].polygonPoints.size)
        assertEquals(-2.5800, features[0].polygonPoints[0].latitude, 0.0001)
        assertEquals(101.1200, features[0].polygonPoints[0].longitude, 0.0001)
        assertEquals(3200, features[0].exposedPopulation)
        assertEquals(KrbRiskLevel.TINGGI, features[0].riskLevel)

        assertTrue(KrbGeoJsonParser.isPointNearPolygon(-2.5875, 101.1275, features[0]))
        assertFalse(KrbGeoJsonParser.isPointNearPolygon(-2.9000, 101.5500, features[0]))
    }

    @Test
    fun `evaluateStatus maps thresholds cleanly across normal waspada siaga awas`() {
        assertEquals(EwsAlertStatus.NORMAL, EwsTelemetryEvaluator.evaluateStatus(120.0, 150.0, 200.0, 250.0))
        assertEquals(EwsAlertStatus.WASPADA, EwsTelemetryEvaluator.evaluateStatus(150.0, 150.0, 200.0, 250.0))
        assertEquals(EwsAlertStatus.SIAGA, EwsTelemetryEvaluator.evaluateStatus(210.0, 150.0, 200.0, 250.0))
        assertEquals(EwsAlertStatus.AWAS, EwsTelemetryEvaluator.evaluateStatus(265.0, 150.0, 200.0, 250.0))
    }

    @Test
    fun `rbac and validation enforce threshold order bounds and officer roles`() {
        assertEquals(8, EwsLegalBasisCatalog.ALL_REGULATIONS.size)
        assertTrue(EwsTelemetryEvaluator.canManageEws("Koord. TRC"))
        assertTrue(EwsTelemetryEvaluator.canConfigureStationThresholds("Manajer Pusdalops-PB"))
        assertFalse(EwsTelemetryEvaluator.canManageEws("Warga"))
        assertFalse(EwsTelemetryEvaluator.canConfigureStationThresholds("Relawan"))

        assertTrue(
            EwsTelemetryEvaluator.validateSensorInput(
                officerRole = "Operator Pusdalops",
                sensorName = "AWLR Manjunto",
                district = "Lubuk Pinang",
                waspadaThreshold = 150.0,
                siagaThreshold = 200.0,
                awasThreshold = 250.0,
                currentValue = 160.0,
                batteryPct = 90,
                latitude = -2.451,
                longitude = 101.152
            ).isSuccess
        )

        // Gagal jika siaga <= waspada
        assertTrue(
            EwsTelemetryEvaluator.validateSensorInput(
                officerRole = "Operator Pusdalops",
                sensorName = "AWLR Manjunto",
                district = "Lubuk Pinang",
                waspadaThreshold = 200.0,
                siagaThreshold = 180.0,
                awasThreshold = 250.0,
                currentValue = 160.0,
                batteryPct = 90,
                latitude = -2.451,
                longitude = 101.152
            ).isFailure
        )

        assertTrue(
            EwsTelemetryEvaluator.validateReadingInput("Warga", "EWS-1", 10.0).isFailure
        )
    }

    @Test
    fun `computeExposedPopulationSummary links alerted sensor districts to geojson population`() {
        val polygons = KrbGeoJsonParser.parseFeatureCollection(sampleMukomukoGeoJson)
        val sensors = listOf(
            EwsTelemetryEvaluator.SensorSummaryMetric(
                sensorId = "EWS-SELAGAN-02",
                district = "Kota Mukomuko",
                statusCode = "SIAGA",
                isSimulation = false,
                latitude = -2.5875,
                longitude = 101.1275
            ),
            EwsTelemetryEvaluator.SensorSummaryMetric(
                sensorId = "EWS-TERAMANG-04",
                district = "Teramang Jaya",
                statusCode = "NORMAL",
                isSimulation = true,
                latitude = -2.7600,
                longitude = 101.3600
            )
        )

        val summary = EwsTelemetryEvaluator.computeExposedPopulationSummary(
            polygons = polygons,
            sensors = sensors,
            crossLinkedVulnerableResidents = 14
        )
        assertEquals(2, summary.totalPolygons)
        assertEquals(2, summary.geoJsonPolygonsWithGeometry)
        assertEquals(5050, summary.totalRiskExposedPopulation)
        assertEquals(3200, summary.alertedExposedPopulation)
        assertEquals(1, summary.activeAlertSensors)
        assertEquals(1, summary.realTelemetrySensorsCount)
        assertEquals(1, summary.simulatedSensorsCount)
        assertEquals(14, summary.crossLinkedVulnerableResidents)

        val share = EwsTelemetryEvaluator.buildEwsNonPiiShareReport(
            summary = summary,
            polygons = polygons,
            sensorLabels = listOf("[SIAGA/NYATA] AWLR Selagan: 215 cm")
        )
        assertTrue(share.contains("LAPORAN TELEMETRI EWS & OVERLAY KRB GEOJSON (NON-PII)"))
        assertTrue(share.contains("3200 jiwa"))
        assertFalse(share.contains("Rp"))
    }

    @Test
    fun `firestore map builders and pusdalops narrative preserve metadata without rupiah`() {
        val now = 1_735_000_000_000L
        val sensor = EwsSensorEntity(
            sensorId = "EWS-MANJUNTO-01",
            sensorName = "AWLR Manjunto",
            district = "Lubuk Pinang",
            riverOrStation = "DAS Manjunto",
            sensorTypeCode = "WATER_LEVEL_AWLR",
            currentValue = 180.0,
            unitLabel = "cm",
            waspadaThreshold = 150.0,
            siagaThreshold = 200.0,
            awasThreshold = 250.0,
            statusCode = "WASPADA",
            batteryPct = 90,
            latitude = -2.451,
            longitude = 101.152,
            isSimulation = false,
            dataSource = "TMA_BWS_AWLR",
            linkedTmaStationId = "manjunto_weir",
            recordedByName = "Ahmad",
            recordedByNip = "197302182006041005",
            recordedByRole = "Koord. TRC",
            createdAt = now,
            updatedAt = now,
            syncStatus = "PENDING_RELAY"
        )
        val sensorMap = EwsTelemetryManager.buildSensorFirestoreMap(sensor)
        assertEquals("SENT_CLOUD", sensorMap["syncStatus"])
        assertEquals(false, sensorMap["isSimulation"])
        assertEquals("manjunto_weir", sensorMap["linkedTmaStationId"])

        val reading = EwsReadingHistoryEntity(
            readingId = "EWS-RD-01",
            sensorId = "EWS-MANJUNTO-01",
            sensorName = "AWLR Manjunto",
            district = "Lubuk Pinang",
            sensorTypeCode = "WATER_LEVEL_AWLR",
            readingValue = 180.0,
            unitLabel = "cm",
            statusCode = "WASPADA",
            isSimulation = false,
            dataSource = "TMA_BWS_AWLR",
            notes = "Pengamatan BWS",
            recordedByName = "Ahmad",
            recordedByNip = "197302182006041005",
            recordedByRole = "Koord. TRC",
            recordedAt = now,
            syncStatus = "PENDING_RELAY"
        )
        val readingMap = EwsTelemetryManager.buildReadingFirestoreMap(reading)
        assertEquals("SENT_CLOUD", readingMap["syncStatus"])
        assertEquals(180.0, readingMap["readingValue"])

        val snapshot = CrossModuleOpsSnapshot(
            ewsTotalSensors = 5,
            ewsActiveAlertCount = 2,
            ewsAwasCount = 1,
            ewsReadingHistoryCount = 24
        )
        val narrative = CrossModuleOpsFormatter.buildExecutiveNarrative(snapshot)
        assertTrue(narrative.contains("EWS & KRB GeoJSON (Non-PII): 5 stasiun (2 waspada/siaga/awas, 1 awas) • 24 log telemetri"))
        assertFalse(narrative.contains("Rp"))
    }
}
