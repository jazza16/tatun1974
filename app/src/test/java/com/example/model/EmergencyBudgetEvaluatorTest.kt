package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmergencyBudgetEvaluatorTest {

    @Test
    fun rbacSeparatesRecordingFromSpjApproval() {
        assertTrue(EmergencyBudgetEvaluator.canRecordBudgetAndExpense("Operator Pusdalops"))
        assertTrue(EmergencyBudgetEvaluator.canRecordBudgetAndExpense("Logistik"))
        assertFalse(EmergencyBudgetEvaluator.canRecordBudgetAndExpense("Warga"))

        // Pemisahan fungsi: Operator/Logistik/TRC tidak boleh mengesahkan SPJ sendiri
        assertFalse(EmergencyBudgetEvaluator.canApprovePlanOrVerifySpj("Operator"))
        assertFalse(EmergencyBudgetEvaluator.canApprovePlanOrVerifySpj("Logistik"))
        assertFalse(EmergencyBudgetEvaluator.canApprovePlanOrVerifySpj("TRC"))

        // Pejabat pengelola keuangan/pimpinan berwenang
        assertTrue(EmergencyBudgetEvaluator.canApprovePlanOrVerifySpj("Manajer Pusdalops-PB"))
        assertTrue(EmergencyBudgetEvaluator.canApprovePlanOrVerifySpj("Sekretaris"))
        assertTrue(EmergencyBudgetEvaluator.canApprovePlanOrVerifySpj("Koord. Administrasi"))
    }

    @Test
    fun validatePlanExpenseAndSpjEnforceRules() {
        assertTrue(EmergencyBudgetEvaluator.validatePlanInput("Manajer", "AB", 10_000_000L, "300.2.6/001").isFailure)
        assertTrue(EmergencyBudgetEvaluator.validatePlanInput("Manajer", "RKB Banjir", 0L, "300.2.6/001").isFailure)
        assertTrue(EmergencyBudgetEvaluator.validatePlanInput("Manajer", "RKB Banjir", 50_000_000L, "").isFailure)
        assertTrue(EmergencyBudgetEvaluator.validatePlanInput("Manajer", "RKB Banjir", 50_000_000L, "300.2.6/001").isSuccess)

        assertTrue(EmergencyBudgetEvaluator.validateExpenseInput("Logistik", "RKB-1", "BBM Solar", "SPBU Mukomuko", 2_500_000L).isSuccess)
        assertTrue(EmergencyBudgetEvaluator.validateExpenseInput("Logistik", "", "BBM Solar", "SPBU", 2_500_000L).isFailure)

        // SPJ Sah wajib bukti nomor nota/kuitansi + peran verifikator
        assertTrue(
            EmergencyBudgetEvaluator.validateSpjVerification(
                officerRole = "Manajer",
                newStatus = SpjVerificationStatus.TERVERIFIKASI_SAH,
                evidenceNumber = ""
            ).isFailure
        )
        assertTrue(
            EmergencyBudgetEvaluator.validateSpjVerification(
                officerRole = "Logistik",
                newStatus = SpjVerificationStatus.TERVERIFIKASI_SAH,
                evidenceNumber = "KW-001/2026"
            ).isFailure
        )
        assertTrue(
            EmergencyBudgetEvaluator.validateSpjVerification(
                officerRole = "Manajer",
                newStatus = SpjVerificationStatus.TERVERIFIKASI_SAH,
                evidenceNumber = "KW-001/2026"
            ).isSuccess
        )
    }

    @Test
    fun computeSummaryCalculatesAbsorptionSpjAndOverBudgetAccurately() {
        val summary = EmergencyBudgetEvaluator.computeSummary(
            planPagus = listOf("P1" to 100_000_000L, "P2" to 20_000_000L),
            expenses = listOf(
                Triple("P1", 60_000_000L, SpjVerificationStatus.TERVERIFIKASI_SAH.code),
                Triple("P2", 25_000_000L, SpjVerificationStatus.MENUNGGU_VERIFIKASI.code)
            )
        )
        assertEquals(120_000_000L, summary.totalPaguRupiah)
        assertEquals(85_000_000L, summary.totalRealisasiRupiah)
        assertEquals(35_000_000L, summary.remainingRupiah)
        assertEquals(70, summary.absorptionPercent)
        assertEquals(60_000_000L, summary.totalSpjVerifiedRupiah)
        assertEquals(70, summary.spjVerifiedPercent)
        assertEquals(1, summary.overBudgetPlanCount)
        assertEquals(1, summary.pendingSpjCount)
    }

    @Test
    fun legalCatalogContainsVerifiedBttDspAndLkpp2024Regulations() {
        val numbers = BttDspLegalBasisCatalog.ALL_REGULATIONS.map { it.regulationNumber }
        assertEquals(8, numbers.size)
        assertTrue(numbers.any { it.contains("12 Tahun 2019") })
        assertTrue(numbers.any { it.contains("77 Tahun 2020") })
        assertTrue(numbers.any { it.contains("22 Tahun 2008") })
        assertTrue(numbers.any { it.contains("4 Tahun 2020") })
        assertTrue(numbers.any { it.contains("LKPP No. 6 Tahun 2024") })
        assertTrue(numbers.any { it.contains("24 Tahun 2007") })
        assertTrue(numbers.any { it.contains("83 Tahun 2022") })
    }

    @Test
    fun planStatusMachineRequiresSubmissionBeforeApprovalOrRejection() {
        assertEquals(BudgetPlanStatus.DITOLAK, BudgetPlanStatus.fromCode("DITOLAK"))
        assertTrue(
            EmergencyBudgetEvaluator.canTransitionPlanStatus(
                BudgetPlanStatus.DRAFT_RKB,
                BudgetPlanStatus.DIAJUKAN
            )
        )
        assertFalse(
            EmergencyBudgetEvaluator.canTransitionPlanStatus(
                BudgetPlanStatus.DRAFT_RKB,
                BudgetPlanStatus.DISETUJUI
            )
        )
        assertTrue(
            EmergencyBudgetEvaluator.canTransitionPlanStatus(
                BudgetPlanStatus.DIAJUKAN,
                BudgetPlanStatus.DISETUJUI
            )
        )
        assertTrue(
            EmergencyBudgetEvaluator.canTransitionPlanStatus(
                BudgetPlanStatus.DIAJUKAN,
                BudgetPlanStatus.DITOLAK
            )
        )
        assertTrue(
            EmergencyBudgetEvaluator.canTransitionPlanStatus(
                BudgetPlanStatus.DISETUJUI,
                BudgetPlanStatus.SELESAI_LPJ
            )
        )
        assertFalse(
            EmergencyBudgetEvaluator.canTransitionPlanStatus(
                BudgetPlanStatus.DITOLAK,
                BudgetPlanStatus.DISETUJUI
            )
        )
        assertFalse(
            EmergencyBudgetEvaluator.canTransitionPlanStatus(
                BudgetPlanStatus.SELESAI_LPJ,
                BudgetPlanStatus.DIAJUKAN
            )
        )
    }
}
