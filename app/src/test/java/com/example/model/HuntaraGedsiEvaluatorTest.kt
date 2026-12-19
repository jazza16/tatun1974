package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HuntaraGedsiEvaluatorTest {

    @Test
    fun unitComplianceFollowsPerkaBnpb3Of2023MinimumSpace() {
        val compliant = HuntaraGedsiEvaluator.evaluateUnitCompliance(
            floorAreaSqm = 14.0,
            occupantCount = 4,
            hasPrivacyPartition = true,
            hasVentilationLight = true
        )
        assertEquals(HuntaraComplianceLevel.LAYAK_STANDAR, compliant.level)
        assertEquals(3.5, compliant.areaPerPersonSqm, 0.001)

        val overcrowded = HuntaraGedsiEvaluator.evaluateUnitCompliance(
            floorAreaSqm = 12.0,
            occupantCount = 4,
            hasPrivacyPartition = true,
            hasVentilationLight = true
        )
        assertEquals(HuntaraComplianceLevel.PADAT_KRITIS, overcrowded.level)

        val missingPrivacy = HuntaraGedsiEvaluator.evaluateUnitCompliance(
            floorAreaSqm = 20.0,
            occupantCount = 4,
            hasPrivacyPartition = false,
            hasVentilationLight = true
        )
        assertEquals(HuntaraComplianceLevel.PERLU_PRIVASI_AKSES, missingPrivacy.level)
    }

    @Test
    fun gbvReadAccessIsStrictlyIsolatedByRole() {
        assertTrue(HuntaraGedsiEvaluator.canReadFullGbvCase("Kepala Pelaksana BPBD"))
        assertTrue(HuntaraGedsiEvaluator.canReadFullGbvCase("Pengawas / Sekretaris"))
        assertTrue(HuntaraGedsiEvaluator.canReadFullGbvCase("Koord. Administrasi"))
        assertTrue(HuntaraGedsiEvaluator.canReadFullGbvCase("Petugas Kesehatan & Psikososial"))
        assertTrue(HuntaraGedsiEvaluator.canReadFullGbvCase("Petugas UPTD PPA"))

        assertFalse(HuntaraGedsiEvaluator.canReadFullGbvCase("Relawan"))
        assertFalse(HuntaraGedsiEvaluator.canReadFullGbvCase("Operator Logistik"))
        assertFalse(HuntaraGedsiEvaluator.canReadFullGbvCase("Anggota TRC"))
        assertFalse(HuntaraGedsiEvaluator.canReadFullGbvCase("Warga"))
        assertFalse(HuntaraGedsiEvaluator.canReadFullGbvCase(""))
    }

    @Test
    fun validatorsEnforceRbacAndTpksConfidentialityConsent() {
        assertTrue(
            HuntaraGedsiEvaluator.validateUnitInput("Warga", "Huntara Tanah Rekah", "A-01", 18.0, 4).isFailure
        )
        assertTrue(
            HuntaraGedsiEvaluator.validateUnitInput("Anggota TRC", "Huntara Tanah Rekah", "A-01", 18.0, 4).isSuccess
        )
        assertTrue(
            HuntaraGedsiEvaluator.validateAidInput("Warga", "A01-L1", 1).isFailure
        )
        assertTrue(
            HuntaraGedsiEvaluator.validateAidInput("Relawan Posko", "A01-L1", 2).isSuccess
        )
        assertTrue(
            HuntaraGedsiEvaluator.validateGbvReport("Posko Utama", "Penerangan MCK kurang aman malam hari", false).isFailure
        )
        assertTrue(
            HuntaraGedsiEvaluator.validateGbvReport("Posko Utama", "Penerangan MCK kurang aman malam hari", true).isSuccess
        )
    }

    @Test
    fun nonPiiSummaryExcludesVictimAliasesAndIncludesAggregateMetrics() {
        val summary = HuntaraGedsiEvaluator.buildNonPiiSummaryShareText(
            incidentName = "Banjir Kota Mukomuko",
            totalUnits = 10,
            compliantUnits = 8,
            rampAccessibleUnits = 6,
            cfsReadyUnits = 5,
            aidsNeeded = 3,
            aidsFulfilled = 7,
            totalGbvAggregateOnly = 2
        )
        assertTrue(summary.contains("10 unit"))
        assertTrue(summary.contains("8 / 10 unit"))
        assertTrue(summary.contains("2 kasus (agregat anonim)"))
        assertTrue(summary.contains("UU TPKS 12/2022"))
        assertTrue(summary.contains("Perka BNPB 3/2023"))
    }

    @Test
    fun legalBasisCatalogContainsEightRealRegulations() {
        val regs = HuntaraGedsiLegalBasisCatalog.ALL_REGULATIONS
        assertEquals(8, regs.size)
        val joined = regs.joinToString(" ") { it.regulationNumber }
        assertTrue(joined.contains("Perka BNPB No. 3 Tahun 2023"))
        assertTrue(joined.contains("UU No. 8 Tahun 2016"))
        assertTrue(joined.contains("PP No. 42 Tahun 2020"))
        assertTrue(joined.contains("Perka BNPB No. 14 Tahun 2014"))
        assertTrue(joined.contains("Perka BNPB No. 13 Tahun 2014"))
        assertTrue(joined.contains("UU No. 12 Tahun 2022"))
        assertTrue(joined.contains("PP No. 78 Tahun 2021"))
        assertTrue(joined.contains("Peraturan BNPB No. 9 Tahun 2023"))
        assertTrue(joined.contains("UU No. 24 Tahun 2007"))
    }
}
