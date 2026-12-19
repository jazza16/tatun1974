package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DibiSatuDataMapperTest {

    private fun samplePayload() = DibiExportPayload(
        incidentId = "INC-MMK-2026-01",
        incidentName = "Banjir & Longsor Air Manjunto",
        disasterStatus = "Tanggap Darurat",
        hazardCode = DibiHazardCode.BANJIR.code,
        hazardLabel = DibiHazardCode.BANJIR.label,
        districtCode = MukomukoKemendagriCodeCatalog.resolveDistrictCode("Lubuk Pinang"),
        districtName = "Lubuk Pinang",
        eventDateIso = "2026-12-19",
        activeShelters = 3,
        activeMissingPersons = 1,
        reunitedPersons = 4,
        sarFoundVictims = 2,
        vulnerableResidentsRegistered = 15,
        jitupasnaDamageItems = 7,
        jitupasnaLossItems = 4,
        jitupasnaDamageRupiah = 250_000_000L,
        jitupasnaLossRupiah = 80_000_000L,
        r3pProgramCount = 2,
        huntapCompletedUnits = 10,
        huntapTargetUnits = 25,
        destanaCount = 5,
        spabCount = 3,
        ewsSensorCount = 5,
        activeRoadBlocksCount = 1,
        exportedByNip = "197401282006041006"
    )

    @Test
    fun `kemendagri catalog contains all 15 mukomuko districts and validates rbac`() {
        assertEquals(15, MukomukoKemendagriCodeCatalog.DISTRICT_CODES.size)
        assertEquals("17.06.01", MukomukoKemendagriCodeCatalog.resolveDistrictCode("Lubuk Pinang"))
        assertEquals("17.06.02", MukomukoKemendagriCodeCatalog.resolveDistrictCode("Kec. Kota Mukomuko"))
        assertEquals("17.06", MukomukoKemendagriCodeCatalog.resolveDistrictCode("Tidak Dikenal"))

        val payload = samplePayload()
        assertTrue(DibiSatuDataMapper.validatePayload(payload, "Operator Pusdalops").isSuccess)
        assertFalse(DibiSatuDataMapper.validatePayload(payload, "Warga").isSuccess)
    }

    @Test
    fun `json csv and xml exports produce valid non-pii payloads with kemendagri and dibi codes`() {
        val payload = samplePayload()
        val json = DibiSatuDataMapper.toJson(payload)
        assertTrue(json.contains("SATU_DATA_BENCANA_DIBI_BNPB"))
        assertTrue(json.contains("17.06.01"))
        assertTrue(json.contains("NON_PII_AGGREGATE_UU_PDP_27_2022"))
        assertFalse(json.contains("nik", ignoreCase = true))

        val csv = DibiSatuDataMapper.toCsv(payload)
        assertTrue(csv.startsWith("\uFEFFmapper_version,"))
        assertTrue(csv.contains("17.06.01"))
        assertTrue(csv.contains("250000000"))

        val xml = DibiSatuDataMapper.toXml(payload)
        assertTrue(xml.contains("<KodeKabupaten>17.06</KodeKabupaten>"))
        assertTrue(xml.contains("<KodeDibi>101</KodeDibi>"))
        assertTrue(xml.contains("<HuntapSelesai>10</HuntapSelesai>"))
    }
}
