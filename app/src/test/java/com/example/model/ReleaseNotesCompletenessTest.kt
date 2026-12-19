package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesCompletenessTest {

    @Test
    fun latestReleaseNotesContainAllInstalledModulesAndPolicies() {
        val changelog = LATEST_RELEASE_CHANGELOG
        assertEquals("2.1.2", changelog.version)
        assertTrue(changelog.isLatest)
        assertTrue(changelog.isCurrent)

        val joined = (listOf(changelog.releaseName) + changelog.highlights).joinToString("\n")
        assertTrue(joined.contains("Dapur Umum & WASH"))
        assertTrue(joined.contains("Ketua TRC BPBD Kabupaten Mukomuko"))
        assertTrue(joined.contains("Siklus Waktu Resmi Status Keadaan Darurat"))
        assertTrue(joined.contains("RFL/PHK"))
        assertTrue(joined.contains("DVI"))
        assertTrue(joined.contains("BTT & DSP"))
        assertTrue(joined.contains("Huntara & Perlindungan Rentan"))
        assertTrue(joined.contains("GBV/TPKS"))
        assertTrue(joined.contains("Evakuasi Ternak"))
        assertTrue(joined.contains("Destana (20 Indikator), KSB & SPAB"))
        assertTrue(joined.contains("Prioritas Evakuasi Warga Rentan"))
        assertTrue(joined.contains("UU PDP No. 27/2022"))
        assertTrue(joined.contains("Laporan Harian Pusdalops"))
        assertTrue(joined.contains("dikecualikan"))
        assertFalse(joined.contains("SLA Kalaksa 1 Jam", ignoreCase = true))
        assertFalse(joined.contains("izin Bupati", ignoreCase = true))
        assertTrue(joined.contains("Kwitansi Tanda Terima Donasi"))
    }
}
