package com.example.ui.components

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminPrdChecklistStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AdminPrdChecklistStore.resetDefaults(context)
    }

    @After
    fun tearDown() {
        AdminPrdChecklistStore.resetDefaults(context)
    }

    @Test
    fun defaultChecklistHasAccurateCompletedAndPendingCounts() {
        val map = AdminPrdChecklistStore.loadCompletionMap(context)
        val completed = map.values.count { it }
        val pending = map.values.count { !it }

        assertEquals(51, map.size)
        assertEquals(35, completed)
        assertEquals(16, pending)
        assertTrue(map["prd_trilogi_kebijakan"] == true)
        assertTrue(map["prd_live_usage_guide"] == true)
        assertTrue(map["prd_dapur_umum_wash"] == true)
        assertTrue(map["prd_form_rapid_pdf_tte"] == true)
        assertTrue(map["pending_gap_emergency_status_cycle"] == true)
        assertTrue(map["pending_gap_missing_person_rfl"] == true)
        assertTrue(map["pending_gap_btt_dsp_budget"] == true)
        assertTrue(map["pending_gap_huntara_gedsi_gbv"] == true)
        assertTrue(map["pending_gap_livestock_livelihood"] == true)
        assertFalse(map["prd_roadmap_kalaksa_sla"] == true)
        assertTrue(map["pending_gap_destana_spab_ops"] == true)
        assertTrue(map["pending_gap_vulnerable_evac_priority"] == true)
        assertFalse(map["pending_gap_jitupasna_5_sector"] == true)
        assertFalse(map["pending_gap_r3p_huntap_relocation"] == true)
        assertFalse(map["pending_gap_dibi_satudata_export"] == true)
        assertFalse(map.containsKey("pending_sos_hold_3s"))
    }

    @Test
    fun checklistTogglePersistsAndResetsCleanly() {
        AdminPrdChecklistStore.saveCompletion(context, "pending_sms_fallback", true)
        val updated = AdminPrdChecklistStore.loadCompletionMap(context)
        assertTrue(updated["pending_sms_fallback"] == true)

        val reset = AdminPrdChecklistStore.resetDefaults(context)
        assertFalse(reset["pending_sms_fallback"] == true)
    }
}
