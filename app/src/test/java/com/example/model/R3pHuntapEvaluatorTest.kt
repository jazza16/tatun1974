package com.example.model

import com.example.data.local.HuntapProgressEntity
import com.example.data.local.R3pProgramEntity
import com.example.data.repository.R3pHuntapManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class R3pHuntapEvaluatorTest {

    @Test
    fun `5 funding sources and 8 regulations match Perban BNPB 5 2017 catalog`() {
        assertEquals(5, R3pFundingSource.entries.size)
        assertEquals(4, R3pProgramStatus.entries.size)
        assertEquals(5, HuntapStage.entries.size)
        assertEquals(8, R3pLegalBasisCatalog.ALL_REGULATIONS.size)
        assertTrue(R3pLegalBasisCatalog.ALL_REGULATIONS.any { it.regulationNumber.contains("5 Tahun 2017") })
        assertTrue(R3pLegalBasisCatalog.ALL_REGULATIONS.any { it.regulationNumber.contains("12 Tahun 2025") })
        assertTrue(R3pLegalBasisCatalog.ALL_REGULATIONS.any { it.regulationNumber.contains("83 Tahun 2022") })
    }

    @Test
    fun `rbac separates operational management from approval authority`() {
        assertTrue(R3pHuntapEvaluator.canManageR3pHuntap("Koord. TRC"))
        assertTrue(R3pHuntapEvaluator.canManageR3pHuntap("Operator Pusdalops"))
        assertTrue(R3pHuntapEvaluator.canManageR3pHuntap("Petugas Perkim"))
        assertFalse(R3pHuntapEvaluator.canManageR3pHuntap("Warga"))
        assertFalse(R3pHuntapEvaluator.canManageR3pHuntap("Tamu"))

        assertFalse(R3pHuntapEvaluator.canValidateOrApproveR3p("Operator Pusdalops"))
        assertFalse(R3pHuntapEvaluator.canValidateOrApproveR3p("Koord. TRC"))
        assertTrue(R3pHuntapEvaluator.canValidateOrApproveR3p("Kalaksa BPBD"))
        assertTrue(R3pHuntapEvaluator.canValidateOrApproveR3p("Manajer Pusdalops-PB"))
        assertTrue(R3pHuntapEvaluator.canValidateOrApproveR3p("Bappeda Kabid"))
    }

    @Test
    fun `r3p program state machine enforces sequential validation`() {
        assertTrue(
            R3pHuntapEvaluator.canTransitionProgramStatus(
                R3pProgramStatus.USULAN_R3P,
                R3pProgramStatus.TERVALIDASI_BAPPEDA
            )
        )
        assertTrue(
            R3pHuntapEvaluator.canTransitionProgramStatus(
                R3pProgramStatus.TERVALIDASI_BAPPEDA,
                R3pProgramStatus.PELAKSANAAN
            )
        )
        assertTrue(
            R3pHuntapEvaluator.canTransitionProgramStatus(
                R3pProgramStatus.PELAKSANAAN,
                R3pProgramStatus.SELESAI
            )
        )
        assertFalse(
            R3pHuntapEvaluator.canTransitionProgramStatus(
                R3pProgramStatus.USULAN_R3P,
                R3pProgramStatus.SELESAI
            )
        )
        assertFalse(
            R3pHuntapEvaluator.canTransitionProgramStatus(
                R3pProgramStatus.SELESAI,
                R3pProgramStatus.USULAN_R3P
            )
        )
    }

    @Test
    fun `program and huntap input validations enforce strict bounds`() {
        assertTrue(
            R3pHuntapEvaluator.validateProgramInput(
                officerRole = "Manajer Pusdalops-PB",
                activityTitle = "Pembangunan Jembatan Air Dikit",
                fiscalYear = 2026,
                targetDistrict = "Air Dikit",
                picAgency = "Dinas PUPR",
                budgetPaguRupiah = 500_000_000L,
                realizationRupiah = 100_000_000L,
                physicalProgressPercent = 20
            ).isSuccess
        )

        assertTrue(
            R3pHuntapEvaluator.validateProgramInput(
                officerRole = "Warga",
                activityTitle = "Pembangunan Jembatan",
                fiscalYear = 2026,
                targetDistrict = "Air Dikit",
                picAgency = "Dinas PUPR",
                budgetPaguRupiah = 100_000_000L,
                realizationRupiah = 0L,
                physicalProgressPercent = 0
            ).isFailure
        )

        assertTrue(
            R3pHuntapEvaluator.validateProgramInput(
                officerRole = "Koord. TRC",
                activityTitle = "Jembatan",
                fiscalYear = 2019,
                targetDistrict = "Air Dikit",
                picAgency = "PUPR",
                budgetPaguRupiah = 100_000_000L,
                realizationRupiah = 0L,
                physicalProgressPercent = 0
            ).isFailure
        )

        assertTrue(
            R3pHuntapEvaluator.validateHuntapInput(
                officerRole = "Koord. TRC",
                siteName = "Tapak Huntap Bukit Makmur",
                district = "Kota Mukomuko",
                targetUnits = 40,
                completedUnits = 15,
                progressPercent = 40
            ).isSuccess
        )

        assertTrue(
            R3pHuntapEvaluator.validateHuntapInput(
                officerRole = "Koord. TRC",
                siteName = "Tapak Huntap",
                district = "Kota Mukomuko",
                targetUnits = 20,
                completedUnits = 25,
                progressPercent = 50
            ).isFailure
        )
    }

    @Test
    fun `computeGlobalSummary and buildR3pShareReport summarize multi-funding and huntap accurately`() {
        val programs = listOf(
            R3pHuntapEvaluator.ProgramMetrics(
                fundingSourceCode = R3pFundingSource.APBN_HIBAH_RR.code,
                paguRupiah = 1_000_000_000L,
                realizationRupiah = 500_000_000L,
                physicalProgressPercent = 60,
                statusCode = R3pProgramStatus.PELAKSANAAN.code
            ),
            R3pHuntapEvaluator.ProgramMetrics(
                fundingSourceCode = R3pFundingSource.APBD_KAB.code,
                paguRupiah = 500_000_000L,
                realizationRupiah = 500_000_000L,
                physicalProgressPercent = 100,
                statusCode = R3pProgramStatus.SELESAI.code
            )
        )
        val huntaps = listOf(
            R3pHuntapEvaluator.HuntapMetrics(
                targetUnits = 40,
                completedUnits = 30,
                progressPercent = 80,
                isRelocationSafeKrb = true
            ),
            R3pHuntapEvaluator.HuntapMetrics(
                targetUnits = 10,
                completedUnits = 10,
                progressPercent = 100,
                isRelocationSafeKrb = false
            )
        )

        val summary = R3pHuntapEvaluator.computeGlobalSummary(programs, huntaps)
        assertEquals(2, summary.totalPrograms)
        assertEquals(1, summary.completedPrograms)
        assertEquals(1_500_000_000L, summary.totalPaguRupiah)
        assertEquals(1_000_000_000L, summary.totalRealizationRupiah)
        assertEquals(67, summary.financialAbsorptionPercent)
        assertEquals(80, summary.avgPhysicalProgressPercent)
        assertEquals(2, summary.totalHuntapSites)
        assertEquals(50, summary.totalHuntapTargetUnits)
        assertEquals(40, summary.totalHuntapCompletedUnits)
        assertEquals(90, summary.avgHuntapProgressPercent)
        assertEquals(1, summary.krbSafeRelocationSites)

        val share = R3pHuntapEvaluator.buildR3pShareReport("Banjir Mukomuko", summary)
        assertTrue(share.contains("PERBAN BNPB 5/2017"))
        assertTrue(share.contains("40/50 unit"))
        assertTrue(share.contains("Hibah RR BNPB"))
    }

    @Test
    fun `firestore map builders include required audit and sync keys`() {
        val now = 1_735_000_000_000L
        val prg = R3pProgramEntity(
            programId = "R3P-PRG-001",
            incidentId = "INC-MM-ACTIVE",
            sourceJitupasnaId = "JTP-DMG-001",
            sectorCode = "INFRASTRUKTUR",
            activityTitle = "Rekonstruksi Jalan",
            fundingSourceCode = "APBD_KAB",
            fiscalYear = 2026,
            targetDistrict = "Air Dikit",
            budgetPaguRupiah = 300_000_000L,
            realizationRupiah = 150_000_000L,
            physicalProgressPercent = 50,
            statusCode = "PELAKSANAAN",
            picAgency = "Dinas PUPR",
            notes = "Aktif",
            recordedByName = "Ahmad",
            recordedByNip = "197302182006041005",
            recordedByRole = "Koord. TRC",
            approvedByName = "Kalak",
            approvedByNip = "197001011999031001",
            createdAt = now,
            updatedAt = now,
            syncStatus = "PENDING_RELAY"
        )
        val prgMap = R3pHuntapManager.buildProgramFirestoreMap(prg)
        assertEquals("R3P-PRG-001", prgMap["programId"])
        assertEquals("SENT_CLOUD", prgMap["syncStatus"])
        assertEquals(2026, prgMap["fiscalYear"])

        val hnt = HuntapProgressEntity(
            huntapId = "HNT-001",
            incidentId = "INC-MM-ACTIVE",
            siteName = "Bukit Makmur",
            district = "Kota Mukomuko",
            originHazardZone = "KRB Merah",
            isRelocationSafeKrb = true,
            targetUnits = 30,
            completedUnits = 15,
            stageCode = "BANGUNAN_STRUKTUR",
            progressPercent = 65,
            hasCleanWaterPsu = true,
            hasElectricityAccess = true,
            hasDisabilityRamp = true,
            photoUri = "",
            notes = "Aman RTRW",
            recordedByName = "Ahmad",
            recordedByNip = "197302182006041005",
            recordedByRole = "Koord. TRC",
            createdAt = now,
            updatedAt = now,
            syncStatus = "PENDING_RELAY"
        )
        val hntMap = R3pHuntapManager.buildHuntapFirestoreMap(hnt)
        assertEquals("HNT-001", hntMap["huntapId"])
        assertEquals("SENT_CLOUD", hntMap["syncStatus"])
        assertEquals(true, hntMap["isRelocationSafeKrb"])
    }

    @Test
    fun `executive pusdalops narrative reports r3p and huntap without rupiah or pii`() {
        val snapshot = CrossModuleOpsSnapshot(
            r3pProgramCount = 4,
            r3pCompletedProgramCount = 1,
            huntapSiteCount = 2,
            huntapCompletedUnitCount = 25,
            huntapTargetUnitCount = 40
        )
        val narrative = CrossModuleOpsFormatter.buildExecutiveNarrative(snapshot)
        assertTrue(narrative.contains("R3P & Huntap (Non-PII): 4 program R3P (selesai: 1) • 2 tapak Huntap (25/40 unit selesai)"))
        assertFalse(narrative.contains("Rp"))
    }
}
