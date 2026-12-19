package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LivestockLivelihoodEvaluatorTest {

    @Test
    fun shelterReadinessFollowsPermentan14Of2024() {
        assertEquals(
            ShelterVetReadiness.LAYAK_PERMENTAN_14,
            LivestockLivelihoodEvaluator.evaluateShelterReadiness(
                hasCleanWater = true,
                hasFeedSupply = true,
                hasVetAccess = true,
                hasHealthySickSegregation = true
            )
        )
        assertEquals(
            ShelterVetReadiness.PERLU_SEGREGASI_ZOONOSIS,
            LivestockLivelihoodEvaluator.evaluateShelterReadiness(
                hasCleanWater = true,
                hasFeedSupply = true,
                hasVetAccess = false,
                hasHealthySickSegregation = true
            )
        )
        assertEquals(
            ShelterVetReadiness.KRITIS_PAKAN_AIR,
            LivestockLivelihoodEvaluator.evaluateShelterReadiness(
                hasCleanWater = false,
                hasFeedSupply = true,
                hasVetAccess = true,
                hasHealthySickSegregation = true
            )
        )
    }

    @Test
    fun dailyFeedEstimateAndValidatorsEnforceRbacAndBounds() {
        assertEquals(150.0, LivestockLivelihoodEvaluator.estimateDailyFeedKg(LivestockSpecies.SAPI_KERBAU, 10), 0.001)
        assertEquals(30.0, LivestockLivelihoodEvaluator.estimateDailyFeedKg(LivestockSpecies.KAMBING_DOMBA, 10), 0.001)

        assertFalse(LivestockLivelihoodEvaluator.canManageLivestockAndLivelihood("Warga"))
        assertTrue(LivestockLivelihoodEvaluator.canManageLivestockAndLivelihood("Petugas Dinas Pertanian & Peternakan"))
        assertTrue(LivestockLivelihoodEvaluator.canManageLivestockAndLivelihood("Anggota TRC"))

        assertTrue(LivestockLivelihoodEvaluator.validateShelterInput("Warga", "Kandang A", 10, 0, 0).isFailure)
        assertTrue(LivestockLivelihoodEvaluator.validateShelterInput("Anggota TRC", "Kandang A", 10, 6, 5).isFailure)
        assertTrue(LivestockLivelihoodEvaluator.validateShelterInput("Anggota TRC", "Kandang A", 10, 2, 1).isSuccess)

        assertTrue(LivestockLivelihoodEvaluator.validateAssetInput("Warga", "KUB-01", "Perahu 5 GT", 1, 1000L).isFailure)
        assertTrue(LivestockLivelihoodEvaluator.validateAssetInput("Anggota TRC", "KUB-01", "Perahu 5 GT", 1, -1L).isFailure)
        assertTrue(LivestockLivelihoodEvaluator.validateAssetInput("Anggota TRC", "KUB-01", "Perahu 5 GT", 2, 15000000L).isSuccess)

        assertTrue(LivestockLivelihoodEvaluator.validateFeedDistributionInput("Anggota TRC", "Kandang A", 0.0, "Distan").isFailure)
        assertTrue(LivestockLivelihoodEvaluator.validateFeedDistributionInput("Anggota TRC", "Kandang A", 250.0, "Distan").isSuccess)
    }

    @Test
    fun summaryIncludesAggregatesAndRealRegulations() {
        val text = LivestockLivelihoodEvaluator.buildNonPiiSummaryShareText(
            incidentName = "Banjir Ipuh",
            shelterCount = 3,
            totalLivestockAlive = 120,
            totalLivestockDeceased = 4,
            compliantShelters = 2,
            boatOrAssetCount = 15,
            insuredAssetCount = 6,
            totalEstimatedLossRupiah = 85000000L,
            feedDistributionCount = 5
        )
        assertTrue(text.contains("120 ekor"))
        assertTrue(text.contains("4 ekor"))
        assertTrue(text.contains("15 unit (6 terdaftar asuransi)"))
        assertTrue(text.contains("Permentan 14/2024"))
        assertTrue(text.contains("UU 7/2016"))
    }

    @Test
    fun legalBasisCatalogContainsEightRealRegulations() {
        val regs = LivestockLivelihoodLegalBasisCatalog.ALL_REGULATIONS
        assertEquals(8, regs.size)
        val joined = regs.joinToString(" ") { it.regulationNumber }
        assertTrue(joined.contains("Permentan No. 14 Tahun 2024"))
        assertTrue(joined.contains("UU No. 18/2009 jo. UU No. 41 Tahun 2014"))
        assertTrue(joined.contains("PP No. 95 Tahun 2012"))
        assertTrue(joined.contains("UU No. 19 Tahun 2013"))
        assertTrue(joined.contains("Permentan No. 40/Permentan/SR.230/7/2015"))
        assertTrue(joined.contains("UU No. 7 Tahun 2016"))
        assertTrue(joined.contains("Permen KP No. 12/2014"))
        assertTrue(joined.contains("UU No. 24 Tahun 2007"))
    }
}
