package com.example.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CrossModuleOpsFormatterTest {

    @Test
    fun inactiveKondusifSnapshotWithNoRecordsReportsNotActive() {
        val empty = CrossModuleOpsSnapshot(disasterStatus = "Kondusif")
        assertFalse(empty.hasActiveEventOrData)
    }

    @Test
    fun activeDisasterOrModuleRecordsTriggersAutoBriefing() {
        val activeByStatus = CrossModuleOpsSnapshot(disasterStatus = "Tanggap Darurat")
        assertTrue(activeByStatus.hasActiveEventOrData)

        val activeByData = CrossModuleOpsSnapshot(
            disasterStatus = "Kondusif",
            livestockSheltersCount = 2
        )
        assertTrue(activeByData.hasActiveEventOrData)
    }

    @Test
    fun executiveNarrativeIncludesAllOpsModulesAndExplicitlyExcludesBttDsp() {
        val snapshot = CrossModuleOpsSnapshot(
            incidentName = "Banjir Kota Mukomuko",
            disasterStatus = "Tanggap Darurat",
            activeSkNumber = "300.2.6/001-SKPDB/2026",
            totalShelters = 4,
            overcapacityOrWaterAlertShelters = 1,
            totalHealthDailyReports = 3,
            totalPatientReferrals = 2,
            totalKitchenPortions = 450,
            totalKitchenSpecialPortions = 80,
            totalWashLogs = 4,
            washSafeBoothAlertCount = 1,
            rflActiveMissingCount = 2,
            rflSeparatedChildrenCount = 1,
            rflAntemortemReadyCount = 1,
            rflDviReferredCount = 0,
            rflReunitedCount = 3,
            huntaraUnitsCount = 6,
            huntaraCompliantCount = 5,
            huntaraRampUnitsCount = 4,
            huntaraCfsUnitsCount = 3,
            disabilityAidsNeededQty = 2,
            disabilityAidsFulfilledQty = 5,
            gbvAggregateReportCount = 1,
            livestockSheltersCount = 2,
            livestockCompliantSheltersCount = 2,
            livestockAliveCount = 60,
            livestockDeceasedCount = 1,
            livelihoodAssetsCount = 9,
            livelihoodInsuredCount = 4,
            feedDistributionsCount = 3,
            opdCoordinationsCount = 5,
            donationRecordsCount = 7,
            rehabRecordsCount = 2,
            destanaCount = 3,
            destanaUtamaMadyaCount = 2,
            ksbCount = 1,
            spabCount = 4,
            communityDrillsCompletedCount = 5
        )

        val text = CrossModuleOpsFormatter.buildExecutiveNarrative(snapshot)
        assertTrue(text.contains(CrossModuleOpsFormatter.SYNC_MARKER))
        assertTrue(text.contains("Banjir Kota Mukomuko"))
        assertTrue(text.contains("450 porsi"))
        assertTrue(text.contains("2 pencarian aktif"))
        assertTrue(text.contains("1 kasus (agregat anonim)"))
        assertTrue(text.contains("60 ekor"))
        assertTrue(text.contains("9 unit (4 terdaftar asuransi)"))
        assertTrue(text.contains("3 Destana (Utama/Madya: 2)"))
        assertTrue(text.contains("1 KSB • 4 SPAB • gladi selesai/BA: 5"))
        assertTrue(text.contains("5 koordinasi OPD"))
        assertTrue(text.contains(CrossModuleOpsFormatter.BTT_DSP_EXCLUSION_NOTE))
        assertFalse(text.contains("Rp"))
    }

    @Test
    fun mergeIntoUpayaDilakukanPreservesManualTextAndReplacesPreviousSyncBlock() {
        val snap1 = CrossModuleOpsSnapshot(incidentName = "Banjir A", disasterStatus = "Siaga", totalShelters = 2)
        val snap2 = CrossModuleOpsSnapshot(incidentName = "Banjir A", disasterStatus = "Tanggap Darurat", totalShelters = 5)

        val first = CrossModuleOpsFormatter.mergeIntoUpayaDilakukan("Tim TRC telah turun ke lokasi.", snap1)
        assertTrue(first.startsWith("Tim TRC telah turun ke lokasi."))
        assertTrue(first.contains("2 posko/shelter"))

        val second = CrossModuleOpsFormatter.mergeIntoUpayaDilakukan(first, snap2)
        assertTrue(second.startsWith("Tim TRC telah turun ke lokasi."))
        assertTrue(second.contains("5 posko/shelter"))
        assertFalse(second.contains("2 posko/shelter"))
        assertTrue(second.indexOf(CrossModuleOpsFormatter.SYNC_MARKER) == second.lastIndexOf(CrossModuleOpsFormatter.SYNC_MARKER))
    }
}
