package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OfficerAuthManager
import com.example.ui.components.KomandoCluster
import com.example.ui.components.TrcCommandAndRapidAssessmentScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class TrcCommandClusterNavigationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("bpbd_officer_auth_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("is_officer_logged_in", true)
            .putString("officer_name", "AHMAD HIDAYAT SYAH")
            .putString("officer_badge_id", "197302182006041005")
            .putString("officer_role", "Petugas Lapangan TRC / Logistik")
            .commit()
        OfficerAuthManager(context)
    }

    @After
    fun teardown() {
        context.getSharedPreferences("bpbd_officer_auth_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `komando cluster enum maps all 29 tabs correctly to 6 clusters`() {
        val clusters = KomandoCluster.entries
        assertEquals(6, clusters.size)

        val expectedClusterTags = setOf(
            "cluster_kaji_posko",
            "cluster_operasi_trc",
            "cluster_logistik_donasi",
            "cluster_pasca_bencana",
            "cluster_mitigasi_ews",
            "cluster_komando_publik"
        )
        assertEquals(expectedClusterTags, clusters.map { it.testTag }.toSet())

        // Verify sub-tabs in each cluster
        assertEquals(
            listOf(
                "Kaji Cepat Insiden",
                "Personil & Posko",
                "Kesehatan Posko",
                "Kapasitas Shelter",
                "Dapur Umum & WASH",
                "RFL & DVI",
                "Huntara & GEDSI",
                "Ternak & Aset"
            ),
            KomandoCluster.KAJI_POSKO.subTabs.map { it.title }
        )
        assertEquals(
            listOf("Personil TRC & SPT", "Aset & Alat TRC", "Mesh Offline TRC", "Multi-Hop & Drone"),
            KomandoCluster.OPERASI_TRC.subTabs.map { it.title }
        )
        assertEquals(
            listOf("Gudang/Logistik", "Distribusi", "Manajemen Donasi", "RKB, BTT & DSP"),
            KomandoCluster.LOGISTIK_DONASI.subTabs.map { it.title }
        )
        assertEquals(
            listOf("Ringkasan & Pintu DALA", "JITUPASNA 5 Sektor", "R3P & Huntap", "Rehabilitasi Rumah", "Ekspor DIBI"),
            KomandoCluster.PASCA_BENCANA.subTabs.map { it.title }
        )
        assertEquals(
            listOf("Sensor EWS & Zonasi", "Alat Berat & Rute", "Destana, KSB & SPAB", "Evakuasi Rentan"),
            KomandoCluster.MITIGASI_EWS.subTabs.map { it.title }
        )
        assertEquals(
            listOf("Koordinasi OPD", "Akun Eksternal", "Transparansi Publik"),
            KomandoCluster.KOMANDO_PUBLIK.subTabs.map { it.title }
        )

        // Verify no duplicate non-zero tabIndex across cluster subTabs
        val allSubTabIndices = clusters.flatMap { cluster -> cluster.subTabs.map { it.tabIndex } }
        assertEquals(allSubTabIndices.size, allSubTabIndices.toSet().size)

        // Verify fromTabIndex mapping across 0..28
        assertEquals(KomandoCluster.KAJI_POSKO, KomandoCluster.fromTabIndex(0))
        assertEquals(KomandoCluster.KAJI_POSKO, KomandoCluster.fromTabIndex(1))
        assertEquals(KomandoCluster.LOGISTIK_DONASI, KomandoCluster.fromTabIndex(2))
        assertEquals(KomandoCluster.KAJI_POSKO, KomandoCluster.fromTabIndex(3))
        assertEquals(KomandoCluster.OPERASI_TRC, KomandoCluster.fromTabIndex(4))
        assertEquals(KomandoCluster.OPERASI_TRC, KomandoCluster.fromTabIndex(5))
        assertEquals(KomandoCluster.OPERASI_TRC, KomandoCluster.fromTabIndex(6))
        assertEquals(KomandoCluster.KAJI_POSKO, KomandoCluster.fromTabIndex(7))
        assertEquals(KomandoCluster.KAJI_POSKO, KomandoCluster.fromTabIndex(8))
        assertEquals(KomandoCluster.KOMANDO_PUBLIK, KomandoCluster.fromTabIndex(9))
        assertEquals(KomandoCluster.PASCA_BENCANA, KomandoCluster.fromTabIndex(10))
        assertEquals(KomandoCluster.LOGISTIK_DONASI, KomandoCluster.fromTabIndex(11))
        assertEquals(KomandoCluster.KOMANDO_PUBLIK, KomandoCluster.fromTabIndex(12))
        assertEquals(KomandoCluster.MITIGASI_EWS, KomandoCluster.fromTabIndex(13))
        assertEquals(KomandoCluster.MITIGASI_EWS, KomandoCluster.fromTabIndex(14))
        assertEquals(KomandoCluster.LOGISTIK_DONASI, KomandoCluster.fromTabIndex(15))
        assertEquals(KomandoCluster.KAJI_POSKO, KomandoCluster.fromTabIndex(16))
        assertEquals(KomandoCluster.KAJI_POSKO, KomandoCluster.fromTabIndex(17))
        assertEquals(KomandoCluster.LOGISTIK_DONASI, KomandoCluster.fromTabIndex(18))
        assertEquals(KomandoCluster.KAJI_POSKO, KomandoCluster.fromTabIndex(19))
        assertEquals(KomandoCluster.KAJI_POSKO, KomandoCluster.fromTabIndex(20))
        assertEquals(KomandoCluster.MITIGASI_EWS, KomandoCluster.fromTabIndex(21))
        assertEquals(KomandoCluster.MITIGASI_EWS, KomandoCluster.fromTabIndex(22))
        assertEquals(KomandoCluster.PASCA_BENCANA, KomandoCluster.fromTabIndex(23))
        assertEquals(KomandoCluster.PASCA_BENCANA, KomandoCluster.fromTabIndex(24))
        assertEquals(KomandoCluster.PASCA_BENCANA, KomandoCluster.fromTabIndex(25))
        assertEquals(KomandoCluster.KOMANDO_PUBLIK, KomandoCluster.fromTabIndex(26))
        assertEquals(KomandoCluster.OPERASI_TRC, KomandoCluster.fromTabIndex(27))
        assertEquals(KomandoCluster.PASCA_BENCANA, KomandoCluster.fromTabIndex(28))
    }

    @Test
    fun `trc command screen renders 6 cluster buttons and navigates sub-tabs seamlessly`() {
        composeTestRule.setContent {
            TrcCommandAndRapidAssessmentScreen(
                officerName = "AHMAD HIDAYAT SYAH",
                officerNip = "197302182006041005",
                officerRole = "Petugas Lapangan TRC / Logistik",
                initialSubTab = 0,
                onClose = {}
            )
        }
        composeTestRule.waitForIdle()

        // 1. Verify 6 Cluster buttons exist with required testTags
        composeTestRule.onNodeWithTag("cluster_kaji_posko").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cluster_operasi_trc").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cluster_logistik_donasi").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cluster_pasca_bencana").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cluster_mitigasi_ews").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cluster_komando_publik").assertIsDisplayed()

        // 2. Default cluster is KOMANDO, POSKO & KEMANUSIAAN, and default sub-tab is Kaji Cepat Insiden
        composeTestRule.onNodeWithText("Kaji Cepat Insiden").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_incident_command_system").assertIsDisplayed()

        // 3. Switch to OPERASI TRC & MESH
        composeTestRule.onNodeWithTag("cluster_operasi_trc").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Personil TRC & SPT").assertIsDisplayed()
        composeTestRule.onNodeWithText("Aset & Alat TRC").assertIsDisplayed()
        composeTestRule.onNodeWithText("Mesh Offline TRC").assertIsDisplayed()

        // 4. Click Mesh Offline TRC & Multi-Hop & Drone (Tab 27)
        composeTestRule.onNodeWithTag("tab_trc_tactical_mesh").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Mesh Offline TRC").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_tactical_mesh_relay").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("panel_tactical_mesh_relay").assertIsDisplayed()

        // 5. Switch to LOGISTIK, DONASI & ANGGARAN
        composeTestRule.onNodeWithTag("cluster_logistik_donasi").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Gudang/Logistik").assertIsDisplayed()
        composeTestRule.onNodeWithText("Distribusi").assertIsDisplayed()
        composeTestRule.onNodeWithText("Manajemen Donasi").assertIsDisplayed()
        composeTestRule.onNodeWithText("RKB, BTT & DSP").assertIsDisplayed()

        // 6. Switch to PASCA-BENCANA & open JITUPASNA Tab 24, R3P & Huntap Tab 25, Ekspor DIBI Tab 28
        composeTestRule.onNodeWithTag("cluster_pasca_bencana").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Ringkasan & Pintu DALA").assertIsDisplayed()
        composeTestRule.onNodeWithText("JITUPASNA 5 Sektor").assertIsDisplayed()
        composeTestRule.onNodeWithText("R3P & Huntap").assertIsDisplayed()
        composeTestRule.onNodeWithText("Rehabilitasi Rumah").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ekspor DIBI").assertIsDisplayed()
        composeTestRule.onNodeWithTag("panel_pasca_dala_overview").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_jitupasna_five_sector").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("panel_jitupasna_five_sector").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_r3p_huntap_tracker").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("panel_r3p_huntap_tracker").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_dibi_satudata_export").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("panel_dibi_satudata_export").assertIsDisplayed()

        // 7. Switch to PRA-BENCANA & MITIGASI (Default sub-tab: Sensor EWS & Zonasi Tab 13)
        composeTestRule.onNodeWithTag("cluster_mitigasi_ews").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Sensor EWS & Zonasi").assertIsDisplayed()
        composeTestRule.onNodeWithText("Alat Berat & Rute").assertIsDisplayed()
        composeTestRule.onNodeWithText("Destana, KSB & SPAB").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ews_geojson_zonasi_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_ews_sub_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("krb_geojson_osm_map_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Alat Berat & Rute").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("heavy_equipment_routing_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("routing_sar_osm_map_card").assertIsDisplayed()

        // 8. Switch to PUSDALOPS, OPD & PUBLIK & open Akun Eksternal Tab 26
        composeTestRule.onNodeWithTag("cluster_komando_publik").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Koordinasi OPD").assertIsDisplayed()
        composeTestRule.onNodeWithText("Akun Eksternal").assertIsDisplayed()
        composeTestRule.onNodeWithText("Transparansi Publik").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_external_cluster_portal").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("panel_external_cluster_portal").assertIsDisplayed()
    }
}
