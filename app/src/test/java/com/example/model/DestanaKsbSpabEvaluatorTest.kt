package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DestanaKsbSpabEvaluatorTest {

    @Test
    fun indicatorCatalogHasExactly20OfficialIndicatorsAnd8VerifiedLaws() {
        assertEquals(20, DestanaIndicatorCatalog.TWENTY_INDICATORS.size)
        assertEquals((1..20).toList(), DestanaIndicatorCatalog.TWENTY_INDICATORS.map { it.number })
        assertEquals(8, DestanaKsbSpabLegalBasisCatalog.ALL_REGULATIONS.size)
    }

    @Test
    fun destanaScoringMapsToPratamaMadyaUtamaAccurately() {
        val pratama = DestanaKsbSpabEvaluator.evaluateDestana(List(20) { 1 })
        assertEquals(20, pratama.totalScore)
        assertEquals(DestanaTier.PRATAMA, pratama.tier)
        assertEquals(20, pratama.weakIndicatorNumbers.size)

        val madyaScores = List(16) { 2 } + List(4) { 1 } // 32 + 4 = 36
        val madya = DestanaKsbSpabEvaluator.evaluateDestana(madyaScores)
        assertEquals(36, madya.totalScore)
        assertEquals(DestanaTier.MADYA, madya.tier)

        val utamaScores = List(11) { 3 } + List(9) { 2 } // 33 + 18 = 51
        val utama = DestanaKsbSpabEvaluator.evaluateDestana(utamaScores)
        assertEquals(51, utama.totalScore)
        assertEquals(DestanaTier.UTAMA, utama.tier)
        assertTrue(utama.weakIndicatorNumbers.isEmpty())
    }

    @Test
    fun spabPillarReadinessAndRbacValidationWorkProperly() {
        assertEquals(3 to "Lengkap 3 Pilar", DestanaKsbSpabEvaluator.evaluateSpabReadiness(true, true, true))
        assertEquals(1 to "Rintisan (1/3 Pilar)", DestanaKsbSpabEvaluator.evaluateSpabReadiness(true, false, false))

        assertTrue(DestanaKsbSpabEvaluator.canManageCommunityResilience("Operator Pusdalops"))
        assertTrue(DestanaKsbSpabEvaluator.canManageCommunityResilience("Fasilitator Destana"))
        assertFalse(DestanaKsbSpabEvaluator.canManageCommunityResilience("Warga"))

        assertTrue(DestanaKsbSpabEvaluator.validateDestanaInput("Warga", "Air Dikit", 10, 4, 1).isFailure)
        assertTrue(DestanaKsbSpabEvaluator.validateDestanaInput("Operator", "Air Dikit", 10, 12, 1).isFailure)
        assertTrue(DestanaKsbSpabEvaluator.validateDestanaInput("Operator", "Air Dikit", 20, 8, 2).isSuccess)
    }

    @Test
    fun nonPiiSummaryContainsKeyAggregatesAndRegulations() {
        val text = DestanaKsbSpabEvaluator.buildNonPiiSummaryShareText(
            destanaCount = 3, pratamaCount = 1, madyaCount = 1, utamaCount = 1,
            totalVolunteers = 60, ksbCount = 2, ksbWithBarnCount = 2,
            spabCount = 4, spabFullPillarCount = 3, drillCompletedCount = 5, drillScheduledCount = 2
        )
        assertTrue(text.contains("3 desa"))
        assertTrue(text.contains("Perka BNPB 1/2012"))
        assertTrue(text.contains("Permensos 128/2011"))
        assertTrue(text.contains("Permendikbud 33/2019"))
    }
}
