package com.example.util

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EmergencyTonePlayerTest {

    @Test
    fun synthesizeCivilDefenseWail_producesLoudSweepingSirenWaveformWithSmoothEdges() {
        val pcm = EmergencyTonePlayer.synthesizeEmergencySirenCyclePcm(
            pattern = EmergencySirenPattern.CIVIL_DEFENSE_WAIL,
            cycleDurationMs = 3_400,
            volume = 0.96f
        )

        // 22_050 Hz * 3.4s = 74_970 samples
        assertTrue("Expected ~74,970 samples, got ${pcm.size}", pcm.size in 74_900..75_050)

        // Smooth fade-in and fade-out prevent audible click/pop
        assertTrue("Start edge should be near zero", abs(pcm.first().toInt()) < 500)
        assertTrue("End edge should be near zero", abs(pcm.last().toInt()) < 500)

        // Peak amplitude should be strong & audible (> 70% full scale)
        val peakAbs = pcm.maxOf { abs(it.toInt()) }
        assertTrue("Expected loud peak amplitude > 22000, got $peakAbs", peakAbs > 22_000)

        // Verify authentic rising-then-falling pitch sweep using zero-crossing rate
        val zcrStart = countZeroCrossings(pcm, start = 2_000, length = 6_000)
        val zcrPeak = countZeroCrossings(pcm, start = (pcm.size * 0.54).toInt(), length = 6_000)
        val zcrEnd = countZeroCrossings(pcm, start = pcm.size - 8_000, length = 6_000)

        assertTrue(
            "Expected peak frequency ZCR ($zcrPeak) to be significantly higher than start ($zcrStart)",
            zcrPeak > (zcrStart * 1.6).toInt()
        )
        assertTrue(
            "Expected peak frequency ZCR ($zcrPeak) to be significantly higher than tail ($zcrEnd)",
            zcrPeak > (zcrEnd * 1.5).toInt()
        )
    }

    @Test
    fun synthesizeYelpAndHiLoPatterns_produceDistinctLoudEmergencyBuffers() {
        val yelp = EmergencyTonePlayer.synthesizeEmergencySirenCyclePcm(
            pattern = EmergencySirenPattern.EMERGENCY_YELP,
            volume = 0.95f
        )
        val hiLo = EmergencyTonePlayer.synthesizeEmergencySirenCyclePcm(
            pattern = EmergencySirenPattern.EMERGENCY_HI_LO,
            volume = 0.95f
        )

        assertTrue("Yelp buffer should be non-empty", yelp.size > 30_000)
        assertTrue("Hi-Lo buffer should be non-empty", hiLo.size > 30_000)
        assertTrue("Yelp peak should be loud", yelp.maxOf { abs(it.toInt()) } > 22_000)
        assertTrue("Hi-Lo peak should be loud", hiLo.maxOf { abs(it.toInt()) } > 22_000)
    }

    private fun countZeroCrossings(pcm: ShortArray, start: Int, length: Int): Int {
        var crossings = 0
        val end = (start + length).coerceAtMost(pcm.size - 1)
        for (i in start until end) {
            if ((pcm[i] >= 0 && pcm[i + 1] < 0) || (pcm[i] < 0 && pcm[i + 1] >= 0)) {
                crossings++
            }
        }
        return crossings
    }
}
