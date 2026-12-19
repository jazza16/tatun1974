package com.example.model

import com.example.data.repository.IncidentCommandRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyStatusCycleEvaluatorTest {

    @Test
    fun `evaluate computes AMAN, H-3, H-1, KEDALUWARSA, and SAR 7-day window accurately`() {
        val base = IncidentCommandRecord(
            status = IncidentCommandRecord.STATUS_TANGGAP_DARURAT,
            skpdbActivatedAt = "2026-12-01",
            skSkpdbActiveDurationDays = 14,
            skSkpdbNumber = "300.2.6/012-SKPDB/BUPATI-MMK/XII/2026"
        )

        // Hari ke-5 (sisa 9 hari -> AMAN, SAR sisa 2 hari)
        val day5 = EmergencyStatusCycleEvaluator.evaluate(base, extensionCount = 0, referenceTodayIso = "2026-12-05")
        assertEquals(EmergencyLifecyclePhase.TANGGAP_DARURAT, day5.phase)
        assertEquals("2026-12-14", day5.endDateIso)
        assertEquals(5, day5.elapsedDays)
        assertEquals(9, day5.remainingDays)
        assertEquals(EmergencyCycleAlertSeverity.AMAN, day5.severity)
        assertEquals(2, day5.sarOptimalRemainingDays)

        // Hari ke-12 (sisa 2 hari -> PERINGATAN_H3, SAR sudah lewat 5 hari)
        val day12 = EmergencyStatusCycleEvaluator.evaluate(base, extensionCount = 1, referenceTodayIso = "2026-12-12")
        assertEquals(2, day12.remainingDays)
        assertEquals(EmergencyCycleAlertSeverity.PERINGATAN_H3, day12.severity)
        assertEquals(-5, day12.sarOptimalRemainingDays)
        assertEquals(1, day12.extensionCount)

        // Hari ke-14 (hari terakhir -> KRITIS_H1)
        val day14 = EmergencyStatusCycleEvaluator.evaluate(base, referenceTodayIso = "2026-12-14")
        assertEquals(0, day14.remainingDays)
        assertEquals(EmergencyCycleAlertSeverity.KRITIS_H1, day14.severity)

        // Hari ke-16 (lewat 2 hari -> KEDALUWARSA)
        val day16 = EmergencyStatusCycleEvaluator.evaluate(base, referenceTodayIso = "2026-12-16")
        assertEquals(-2, day16.remainingDays)
        assertEquals(EmergencyCycleAlertSeverity.KEDALUWARSA, day16.severity)
        assertTrue(day16.headline.contains("TELAH BERAKHIR"))
    }

    @Test
    fun `validateDecision enforces RBAC, valid SK number, dates, and rationale`() {
        val deniedRole = EmergencyCycleDecisionRequest(
            actionType = EmergencyCycleActionType.PERPANJANGAN,
            targetPhase = EmergencyLifecyclePhase.TANGGAP_DARURAT,
            skNumber = "300.2.6/015-SKPDB/BUPATI-MMK/XII/2026",
            skDateIso = "2026-12-14",
            startDateIso = "2026-12-15",
            durationDays = 14,
            extensionNumber = 1,
            rationale = "Hasil rapat evaluasi Posko PDB membutuhkan perpanjangan penanganan pengungsi.",
            sarEvaluated = true,
            officerName = "Warga Umum",
            officerNip = "",
            officerRole = "Relawan"
        )
        assertTrue(EmergencyStatusCycleEvaluator.validateDecision(deniedRole).isFailure)

        val validRequest = deniedRole.copy(
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue(EmergencyStatusCycleEvaluator.validateDecision(validRequest).isSuccess)

        val shortRationale = validRequest.copy(rationale = "ok")
        assertFalse(EmergencyStatusCycleEvaluator.validateDecision(shortRationale).isSuccess)
    }

    @Test
    fun `legal basis catalog contains verified real Indonesian disaster regulations`() {
        val regs = EmergencyStatusLegalBasisCatalog.PRIMARY_REGULATIONS.map { it.regulationNumber }
        assertTrue(regs.any { it.contains("UU No. 24 Tahun 2007") })
        assertTrue(regs.any { it.contains("PP No. 21 Tahun 2008") })
        assertTrue(regs.any { it.contains("PP No. 22 Tahun 2008") })
        assertTrue(regs.any { it.contains("Perka BNPB No. 3 Tahun 2016") })
        assertTrue(regs.any { it.contains("Peraturan BNPB No. 4 Tahun 2020") })
        assertTrue(regs.any { it.contains("Peraturan BNPB No. 3 Tahun 2022") })
        assertTrue(regs.any { it.contains("Permendagri No. 77 Tahun 2020") })
        assertEquals(9, EmergencyStatusLegalBasisCatalog.EASE_OF_ACCESS_PASAL_50.size)
        assertEquals(5, EmergencyStatusLegalBasisCatalog.BTT_ELIGIBLE_ACTIVITIES_PERMENDAGRI_77.size)

        val transisiText = EmergencyStatusCycleEvaluator.buildExecutiveShareText(
            incidentName = "Banjir Mukomuko",
            location = "Kota Mukomuko",
            icName = "CHOIRUL HUDA",
            snapshot = EmergencyStatusCycleEvaluator.evaluate(
                IncidentCommandRecord(
                    status = IncidentCommandRecord.STATUS_PEMULIHAN,
                    skpdbActivatedAt = "2026-12-15",
                    skSkpdbActiveDurationDays = 30
                ),
                referenceTodayIso = "2026-12-18"
            )
        )
        assertTrue(transisiText.contains("Transisi Darurat ke Pemulihan"))
        assertTrue(transisiText.contains("Perban BNPB 4/2020"))
        assertNotNull(EmergencyStatusCycleEvaluator.daysBetweenIso("2026-12-15", "2026-12-18"))
    }

    @Test
    fun `isPerluPerpanjangan flags remaining days less than or equal to 2 and isModulAktif guides phases`() {
        val base = IncidentCommandRecord(
            status = IncidentCommandRecord.STATUS_TANGGAP_DARURAT,
            skpdbActivatedAt = "2026-12-01",
            skSkpdbActiveDurationDays = 14,
            skSkpdbNumber = "300.2.6/012-SKPDB/BUPATI-MMK/XII/2026"
        )
        val day5 = EmergencyStatusCycleEvaluator.evaluate(base, referenceTodayIso = "2026-12-05")
        val day12 = EmergencyStatusCycleEvaluator.evaluate(base, referenceTodayIso = "2026-12-12")
        val normal = EmergencyStatusCycleEvaluator.evaluate(
            IncidentCommandRecord(status = IncidentCommandRecord.STATUS_KONDUSIF),
            referenceTodayIso = "2026-12-05"
        )
        assertFalse(EmergencyStatusCycleEvaluator.isPerluPerpanjangan(day5))
        assertTrue(EmergencyStatusCycleEvaluator.isPerluPerpanjangan(day12))
        assertFalse(EmergencyStatusCycleEvaluator.isPerluPerpanjangan(normal))

        assertTrue(EmergencyStatusCycleEvaluator.isModulAktif(EmergencyLifecyclePhase.NORMAL, "ews"))
        assertFalse(EmergencyStatusCycleEvaluator.isModulAktif(EmergencyLifecyclePhase.NORMAL, "btt_dsp"))
        assertTrue(EmergencyStatusCycleEvaluator.isModulAktif(EmergencyLifecyclePhase.TANGGAP_DARURAT, "rfl_dvi"))
        assertTrue(EmergencyStatusCycleEvaluator.isModulAktif(EmergencyLifecyclePhase.TRANSISI_DARURAT, "r3p"))
    }
}
