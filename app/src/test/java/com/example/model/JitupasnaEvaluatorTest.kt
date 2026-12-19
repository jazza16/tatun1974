package com.example.model

import com.example.data.local.JitupasnaDamageEntity
import com.example.data.local.JitupasnaLossEntity
import com.example.data.repository.JitupasnaManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JitupasnaEvaluatorTest {

    @Test
    fun catalogDefinesAllFiveOfficialSectorsAndEightRegulations() {
        assertEquals(5, JitupasnaSector.entries.size)
        assertEquals(
            setOf("PERMUKIMAN", "INFRASTRUKTUR", "EKONOMI_PRODUKTIF", "SOSIAL", "LINTAS_SEKTOR"),
            JitupasnaSector.entries.map { it.code }.toSet()
        )
        assertEquals(8, JitupasnaLegalBasisCatalog.ALL_REGULATIONS.size)
    }

    @Test
    fun rbacEnforcesCreatorVsDalaVerifierSeparation() {
        assertTrue(JitupasnaEvaluator.canManageJitupasna("Koord. TRC"))
        assertTrue(JitupasnaEvaluator.canManageJitupasna("Operator DALA"))
        assertTrue(JitupasnaEvaluator.canManageJitupasna("Manajer Pusdalops-PB"))
        assertFalse(JitupasnaEvaluator.canManageJitupasna("Warga"))
        assertFalse(JitupasnaEvaluator.canManageJitupasna("Tamu"))

        assertTrue(JitupasnaEvaluator.canVerifyDalaOrApproveR3p("Manajer Pusdalops-PB"))
        assertTrue(JitupasnaEvaluator.canVerifyDalaOrApproveR3p("Kepala Pelaksana BPBD"))
        assertTrue(JitupasnaEvaluator.canVerifyDalaOrApproveR3p("Kabid Rehabilitasi & Rekonstruksi"))
        assertFalse(JitupasnaEvaluator.canVerifyDalaOrApproveR3p("Koord. TRC"))
        assertFalse(JitupasnaEvaluator.canVerifyDalaOrApproveR3p("Operator Lapangan"))
        assertFalse(JitupasnaEvaluator.canVerifyDalaOrApproveR3p("Warga"))
    }

    @Test
    fun stateMachineAllowsSequentialProgressionOnly() {
        assertTrue(
            JitupasnaEvaluator.canTransitionStatus(
                JitupasnaVerificationStatus.TERDATA,
                JitupasnaVerificationStatus.TERVERIFIKASI_DALA
            )
        )
        assertTrue(
            JitupasnaEvaluator.canTransitionStatus(
                JitupasnaVerificationStatus.TERVERIFIKASI_DALA,
                JitupasnaVerificationStatus.MASUK_R3P
            )
        )
        assertFalse(
            JitupasnaEvaluator.canTransitionStatus(
                JitupasnaVerificationStatus.TERDATA,
                JitupasnaVerificationStatus.MASUK_R3P
            )
        )
        assertFalse(
            JitupasnaEvaluator.canTransitionStatus(
                JitupasnaVerificationStatus.MASUK_R3P,
                JitupasnaVerificationStatus.TERDATA
            )
        )
    }

    @Test
    fun damageAndLossValidationRejectsInvalidInputs() {
        assertTrue(
            JitupasnaEvaluator.validateDamageInput(
                officerRole = "Koord. TRC",
                subSector = "Jembatan Air Dikit",
                district = "Air Dikit",
                locationDetail = "Desa Air Dikit RT 02",
                volume = 1.0,
                unitLabel = "Unit",
                unitCostRupiah = 350_000_000L,
                recoveryNeedRupiah = 400_000_000L
            ).isSuccess
        )

        assertTrue(
            JitupasnaEvaluator.validateDamageInput(
                officerRole = "Warga",
                subSector = "Rumah",
                district = "Kota Mukomuko",
                locationDetail = "Bandar Ratu",
                volume = 1.0,
                unitLabel = "Unit",
                unitCostRupiah = 50_000_000L,
                recoveryNeedRupiah = 55_000_000L
            ).isFailure
        )

        assertTrue(
            JitupasnaEvaluator.validateLossInput(
                officerRole = "Operator DALA",
                lossType = "Gagal panen sawah irigasi",
                district = "Lubuk Pinang",
                affectedUnitsOrHouseholds = 25,
                durationDays = 30,
                lossValueRupiah = 125_000_000L
            ).isSuccess
        )

        assertTrue(
            JitupasnaEvaluator.validateLossInput(
                officerRole = "Operator DALA",
                lossType = "AB",
                district = "Lubuk Pinang",
                affectedUnitsOrHouseholds = 0,
                durationDays = 0,
                lossValueRupiah = 0L
            ).isFailure
        )
    }

    @Test
    fun computeGlobalSummarySeparatesDamageVsLossAcrossFiveSectors() {
        val summary = JitupasnaEvaluator.computeGlobalSummary(
            damageItems = listOf(
                Triple("PERMUKIMAN", 400_000_000L, 440_000_000L to "TERVERIFIKASI_DALA"),
                Triple("INFRASTRUKTUR", 600_000_000L, 700_000_000L to "TERDATA")
            ),
            lossItems = listOf(
                Triple("EKONOMI_PRODUKTIF", 150_000_000L, "MASUK_R3P"),
                Triple("SOSIAL", 50_000_000L, "TERDATA")
            )
        )

        assertEquals(2, summary.totalDamageItems)
        assertEquals(2, summary.totalLossItems)
        assertEquals(1_000_000_000L, summary.totalDamageRupiah)
        assertEquals(200_000_000L, summary.totalLossRupiah)
        assertEquals(1_200_000_000L, summary.grandTotalRupiah)
        assertEquals(1_140_000_000L, summary.totalRecoveryNeedRupiah)
        assertEquals(2, summary.verifiedItemsCount)
        assertEquals(50, summary.verifiedPercent)
        assertEquals(5, summary.sectorSummaries.size)

        val csv = JitupasnaEvaluator.buildBnpbCsvExport(summary)
        assertTrue(csv.contains("PERMUKIMAN,\"Permukiman\",1,400000000,0,0,400000000,440000000,1"))
        val report = JitupasnaEvaluator.buildBnpbExportReportText("Banjir Air Manjunto", summary)
        assertTrue(report.contains("JITUPASNA 5 SEKTOR"))
        assertTrue(report.contains("Non-PII"))
    }

    @Test
    fun firestoreMapsMarkSentCloudAndExecutiveNarrativeIncludesNonPiiJitupasna() {
        val dmg = JitupasnaDamageEntity(
            damageId = "JTP-DMG-1",
            incidentId = "INC-1",
            sectorCode = "PERMUKIMAN",
            subSector = "Rumah Rusak Berat",
            damageLevelCode = "RUSAK_BERAT",
            district = "Kota Mukomuko",
            locationDetail = "Bandar Ratu",
            volume = 4.0,
            unitLabel = "Unit",
            unitCostRupiah = 50_000_000L,
            damageValueRupiah = 200_000_000L,
            recoveryNeedRupiah = 220_000_000L,
            photoUri = "",
            statusCode = "TERVERIFIKASI_DALA",
            notes = "",
            recordedByName = "Petugas",
            recordedByNip = "197401282006041006",
            recordedByRole = "Manajer Pusdalops-PB",
            verifiedByName = "KALAK",
            verifiedByNip = "197001011999031001",
            assessmentDateIso = "2026-12-19",
            createdAt = 1000L,
            updatedAt = 2000L,
            syncStatus = JitupasnaManager.STATUS_PENDING_RELAY
        )
        val dmgMap = JitupasnaManager.buildDamageFirestoreMap(dmg)
        assertEquals(JitupasnaManager.STATUS_SENT_CLOUD, dmgMap["syncStatus"])
        assertEquals("PERMUKIMAN", dmgMap["sectorCode"])

        val loss = JitupasnaLossEntity(
            lossId = "JTP-LSS-1",
            incidentId = "INC-1",
            sectorCode = "EKONOMI_PRODUKTIF",
            lossType = "Nelayan tidak melaut",
            district = "Ipuh",
            affectedUnitsOrHouseholds = 20,
            durationDays = 5,
            dailyLossRupiah = 100_000L,
            lossValueRupiah = 10_000_000L,
            statusCode = "TERDATA",
            notes = "",
            recordedByName = "Petugas",
            recordedByNip = "197401282006041006",
            recordedByRole = "Koord. TRC",
            assessmentDateIso = "2026-12-19",
            createdAt = 1000L,
            updatedAt = 1000L,
            syncStatus = JitupasnaManager.STATUS_PENDING_RELAY
        )
        val lossMap = JitupasnaManager.buildLossFirestoreMap(loss)
        assertEquals(JitupasnaManager.STATUS_SENT_CLOUD, lossMap["syncStatus"])
        assertEquals(10_000_000L, lossMap["lossValueRupiah"])

        val snapshot = CrossModuleOpsSnapshot(
            jitupasnaDamageCount = 2,
            jitupasnaLossCount = 1,
            jitupasnaDamageRupiah = 200_000_000L,
            jitupasnaLossRupiah = 10_000_000L,
            jitupasnaVerifiedCount = 1
        )
        assertTrue(snapshot.hasActiveEventOrData)
        assertEquals(3, snapshot.jitupasnaTotalItems)
        val narrative = CrossModuleOpsFormatter.buildExecutiveNarrative(snapshot)
        assertTrue(narrative.contains("JITUPASNA 5 Sektor (Non-PII)"))
        assertTrue(narrative.contains("2 objek kerusakan (Damage)"))
        assertTrue(narrative.contains("1 arus kerugian (Loss)"))
        assertFalse(narrative.contains("Rp"))
        assertTrue(narrative.contains(CrossModuleOpsFormatter.BTT_DSP_EXCLUSION_NOTE))
    }
}
