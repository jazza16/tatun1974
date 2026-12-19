package com.example.model

import com.example.data.local.RoadBlockReportEntity
import com.example.data.local.SarSearchGridEntity
import com.example.data.repository.DynamicRoutingAndSarManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DynamicRoutingAndSarEvaluatorTest {

    private val sampleOsrmJson = """
        {
          "code": "Ok",
          "routes": [
            {
              "distance": 3420.5,
              "duration": 360.0,
              "geometry": {
                "type": "LineString",
                "coordinates": [
                  [101.1065, -2.5685],
                  [101.1120, -2.5650],
                  [101.1168, -2.5612]
                ]
              },
              "legs": [
                {
                  "steps": [
                    {
                      "name": "Jl. Lintas Barat Koto Jaya",
                      "distance": 1800.0,
                      "duration": 180.0,
                      "maneuver": { "type": "depart", "modifier": "straight" }
                    },
                    {
                      "name": "Jl. Soekarno-Hatta",
                      "distance": 1620.5,
                      "duration": 180.0,
                      "maneuver": { "type": "turn", "modifier": "right" }
                    },
                    {
                      "name": "TES Gedung Daerah",
                      "distance": 0.0,
                      "duration": 0.0,
                      "maneuver": { "type": "arrive", "modifier": "" }
                    }
                  ]
                }
              ]
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `osrm json parser extracts polyline steps and detects active block conflict`() {
        val blocks = listOf(
            RoadBlockCoordinate(
                blockId = "BLK-1",
                title = "Longsor Koto Jaya",
                latitude = -2.5651,
                longitude = 101.1121,
                statusCode = "ACTIVE_BLOCKED"
            )
        )
        val parsed = DynamicRoutingAndSarEvaluator.parseOsrmRouteJson(
            rawJson = sampleOsrmJson,
            originLabel = "Pantai Indah",
            destinationLabel = "TES Gedung Daerah",
            activeBlocks = blocks,
            sourceTag = "OSRM_LIVE"
        )
        assertNotNull(parsed)
        assertEquals(3.4205, parsed!!.distanceKm, 0.01)
        assertEquals(6, parsed.durationMinutes)
        assertEquals(3, parsed.polylinePoints.size)
        assertEquals(3, parsed.turnByTurnSteps.size)
        assertTrue(parsed.turnByTurnSteps[0].instruction.contains("Jl. Lintas Barat Koto Jaya"))
        assertTrue(parsed.warningMessage.contains("Longsor Koto Jaya"))
    }

    @Test
    fun `offline detour fallback routes around active road block accurately`() {
        val blocks = listOf(
            RoadBlockCoordinate(
                blockId = "BLK-SELAGAN",
                title = "Jembatan Selagan Terendam",
                latitude = -2.5648,
                longitude = 101.1116,
                statusCode = "ACTIVE_BLOCKED"
            )
        )
        val route = DynamicRoutingAndSarEvaluator.computeOfflineDetourRoute(
            originLat = -2.5685,
            originLon = 101.1065,
            originLabel = "Pantai Mukomuko",
            destLat = -2.5612,
            destLon = 101.1168,
            destLabel = "TES Gedung Daerah",
            blocks = blocks
        )
        assertEquals("OFFLINE_ESTIMATE", route.sourceTag)
        assertEquals(1, route.avoidsRoadBlockCount)
        assertEquals(3, route.polylinePoints.size) // start -> inland detour -> end
        assertTrue(route.distanceKm > 0.5)
        assertTrue(route.warningMessage.contains("dialihkan"))
    }

    @Test
    fun `rbac validation and 8 legal basis regulations are enforced`() {
        assertEquals(8, RoutingAndSarLegalBasisCatalog.ALL_REGULATIONS.size)
        assertTrue(DynamicRoutingAndSarEvaluator.canManageRoadBlocks("Koord. TRC"))
        assertTrue(DynamicRoutingAndSarEvaluator.canManageSarGrid("Basarnas Mukomuko"))
        assertFalse(DynamicRoutingAndSarEvaluator.canManageRoadBlocks("Warga"))
        assertFalse(DynamicRoutingAndSarEvaluator.canManageSarGrid("Masyarakat Umum"))

        assertTrue(
            DynamicRoutingAndSarEvaluator.validateRoadBlockInput(
                officerRole = "Operator Pusdalops",
                title = "Banjir Jembatan Selagan",
                district = "Kota Mukomuko",
                latitude = -2.5765,
                longitude = 101.1190,
                bypassRecommendation = "Via Air Manjunto"
            ).isSuccess
        )
        assertTrue(
            DynamicRoutingAndSarEvaluator.validateRoadBlockInput(
                officerRole = "Warga",
                title = "Banjir Jembatan",
                district = "Kota Mukomuko",
                latitude = -2.5765,
                longitude = 101.1190,
                bypassRecommendation = "Via Air Manjunto"
            ).isFailure
        )
        assertTrue(
            DynamicRoutingAndSarEvaluator.validateSarGridInput(
                officerRole = "Koord. TRC",
                gridCode = "A-1",
                sectorName = "Sektor Pantai Indah",
                district = "Kota Mukomuko",
                assignedUnit = "Basarnas + TRC",
                centerLat = -2.5750,
                centerLon = 101.1140,
                victimFoundCount = 2
            ).isSuccess
        )
        assertTrue(
            DynamicRoutingAndSarEvaluator.validateSarGridInput(
                officerRole = "Koord. TRC",
                gridCode = "A-1",
                sectorName = "Sektor Pantai Indah",
                district = "Kota Mukomuko",
                assignedUnit = "Basarnas + TRC",
                centerLat = 0.0,
                centerLon = 0.0,
                victimFoundCount = 0
            ).isFailure
        )
    }

    @Test
    fun `firestore map builders share report and pusdalops narrative stay non-pii without rupiah`() {
        val now = 1_735_000_000_000L
        val block = RoadBlockReportEntity(
            blockId = "BLK-01",
            routeRefId = "RT-01",
            title = "Genangan Jembatan Selagan",
            district = "Kota Mukomuko",
            obstacleTypeCode = "FLOOD",
            statusCode = "ACTIVE_BLOCKED",
            latitude = -2.5765,
            longitude = 101.1190,
            severityNote = "Tinggi 60 cm",
            bypassRecommendation = "Via Air Manjunto",
            photoUri = "",
            isSimulation = false,
            reportedByName = "Ahmad",
            reportedByNip = "197302182006041005",
            reportedByRole = "Koord. TRC",
            createdAt = now,
            updatedAt = now,
            syncStatus = "PENDING_RELAY"
        )
        val bMap = DynamicRoutingAndSarManager.buildRoadBlockFirestoreMap(block)
        assertEquals("SENT_CLOUD", bMap["syncStatus"])
        assertEquals(false, bMap["isSimulation"])

        val grid = SarSearchGridEntity(
            gridId = "SAR-A1",
            gridCode = "A-1",
            incidentId = "OPS-1",
            sectorName = "Sektor Pantai Indah",
            district = "Kota Mukomuko",
            priorityCode = "P1_KRITIS",
            statusCode = "SEARCHING",
            assignedUnit = "Basarnas + TRC",
            centerLat = -2.5750,
            centerLon = 101.1140,
            halfSpanLatDeg = 0.015,
            halfSpanLonDeg = 0.017,
            victimFoundCount = 1,
            notes = "Penyisiran perahu karet",
            isSimulation = false,
            recordedByName = "Ahmad",
            recordedByNip = "197302182006041005",
            recordedByRole = "Koord. TRC",
            createdAt = now,
            updatedAt = now,
            syncStatus = "PENDING_RELAY"
        )
        val gMap = DynamicRoutingAndSarManager.buildSarGridFirestoreMap(grid)
        assertEquals("SENT_CLOUD", gMap["syncStatus"])
        assertEquals(1, gMap["victimFoundCount"])

        val summary = RoutingAndSarSummary(
            totalRoadBlocks = 3,
            activeBlockedCount = 1,
            partialPassableCount = 1,
            clearedBlocksCount = 1,
            totalSarGrids = 3,
            activeSearchingGrids = 1,
            clearedGrids = 1,
            totalVictimFound = 1,
            simulatedItemsCount = 0,
            realFieldItemsCount = 6
        )
        val share = DynamicRoutingAndSarEvaluator.buildNonPiiShareReport(
            summary = summary,
            activeBlockLabels = listOf("[ACTIVE_BLOCKED] Kota Mukomuko: Genangan Jembatan Selagan"),
            sarGridLabels = listOf("[A-1/SEARCHING] Sektor Pantai Indah")
        )
        assertTrue(share.contains("LAPORAN JALUR EVAKUASI, BLOKADE & GRID SAR (NON-PII)"))
        assertFalse(share.contains("Rp"))

        val snapshot = CrossModuleOpsSnapshot(
            activeRoadBlocksCount = 2,
            sarActiveGridsCount = 3,
            sarTotalVictimFoundCount = 1
        )
        val narrative = CrossModuleOpsFormatter.buildExecutiveNarrative(snapshot)
        assertTrue(narrative.contains("Routing & Grid SAR (Non-PII): 2 blokade jalan aktif • 3 grid SAR aktif • temuan korban: 1 jiwa."))
        assertFalse(narrative.contains("Rp"))
    }
}
