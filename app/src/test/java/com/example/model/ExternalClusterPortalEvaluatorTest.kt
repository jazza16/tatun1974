package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalClusterPortalEvaluatorTest {

    @Test
    fun `rbac separates external approval from task updates and denies public roles`() {
        assertTrue(ExternalClusterEvaluator.canApproveExternalAccount("Manajer Pusdalops-PB"))
        assertTrue(ExternalClusterEvaluator.canApproveExternalAccount("Kalaksa BPBD"))
        assertFalse(ExternalClusterEvaluator.canApproveExternalAccount("EKSTERNAL_BASARNAS"))
        assertFalse(ExternalClusterEvaluator.canApproveExternalAccount("Warga"))

        assertTrue(ExternalClusterEvaluator.canManageExternalClusterTask("EKSTERNAL_PMI"))
        assertTrue(ExternalClusterEvaluator.canManageExternalClusterTask("Basarnas"))
        assertFalse(ExternalClusterEvaluator.canManageExternalClusterTask("Masyarakat"))
        assertTrue(ExternalClusterEvaluator.isExternalOnlyRole("EKSTERNAL_TNI_POLRI"))
    }

    @Test
    fun `task status machine, masking, validation, and non-pii summary work properly`() {
        assertTrue(ExternalClusterEvaluator.canTransitionTaskStatus(ExternalTaskStatus.ASSIGNED, ExternalTaskStatus.IN_PROGRESS))
        assertTrue(ExternalClusterEvaluator.canTransitionTaskStatus(ExternalTaskStatus.IN_PROGRESS, ExternalTaskStatus.COMPLETED))
        assertFalse(ExternalClusterEvaluator.canTransitionTaskStatus(ExternalTaskStatus.COMPLETED, ExternalTaskStatus.ASSIGNED))

        assertEquals("******5678", ExternalClusterEvaluator.maskBadgeOrPhone("0812345678"))
        assertTrue(ExternalClusterEvaluator.validateAccountInput("PMI Mukomuko", "Relawan", "Operator").isSuccess)
        assertTrue(ExternalClusterEvaluator.validateBkoLogInput("Kodim 0428", "SPMT-01", 12, "EKSTERNAL_TNI_POLRI").isSuccess)
        assertFalse(ExternalClusterEvaluator.validateBkoLogInput("Kodim", "SP", 0, "Operator").isSuccess)

        val summary = ExternalClusterEvaluator.buildNonPiiShareSummary(2, 3, 1, 18)
        assertTrue(summary.contains("2 instansi"))
        assertTrue(summary.contains("18 jiwa"))
        assertTrue(summary.contains("UU PDP 27/2022"))
        assertEquals(6, ExternalClusterLegalBasisCatalog.ALL_REGULATIONS.size)
    }
}
