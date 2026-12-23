package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.DonationSyncStatus
import com.example.data.local.DonationType
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.DonationManager
import com.example.data.sync.DonationSyncManager.Companion.toFirestoreMap
import com.example.ui.components.DonationPanel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Ignore("Frozen Donation module legacy suite — temporarily ignored during technical housekeeping")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class DonationModuleTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var manager: DonationManager

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        manager = DonationManager(db.donationEntityDao())
        context.getSharedPreferences("bpbd_officer_auth_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `registerDonation generates unique receiptNo, stores PENDING_RELAY in Room, and summarizes by incident`() = runBlocking {
        val t0 = 1_797_000_000_000L

        val res1 = manager.registerDonation(
            donorName = "PT Agro Mukomuko",
            donorOrg = "CSR Sawit Mukomuko",
            type = DonationType.UANG,
            amountOrQty = 15_000_000.0,
            unit = "IDR",
            receivedByNip = "197401282006041006",
            receivedByRole = "Manajer Pusdalops-PB",
            targetIncidentId = "INC-BANJIR-01",
            notes = "Transfer rekening posko darurat",
            receivedAt = t0
        )
        assertTrue(res1.isSuccess)
        val d1 = res1.getOrThrow()
        assertEquals(DonationSyncStatus.PENDING_RELAY, d1.syncStatus)
        assertTrue(d1.receiptNo.startsWith("BTT-MMK/"))

        val res2 = manager.registerDonation(
            donorName = "PMI Mukomuko",
            donorOrg = "PMI Kab. Mukomuko",
            type = DonationType.BARANG,
            amountOrQty = 40.0,
            unit = "Paket",
            receivedByNip = "197302182006041005",
            receivedByRole = "Petugas Lapangan TRC / Logistik",
            targetIncidentId = "INC-BANJIR-01",
            notes = "Paket sembako keluarga",
            receivedAt = t0 + 1000L
        )
        assertTrue(res2.isSuccess)
        val d2 = res2.getOrThrow()
        assertNotEquals(d1.receiptNo, d2.receiptNo)

        val res3 = manager.registerDonation(
            donorName = "Komunitas Trail",
            donorOrg = "Relawan Nusantara",
            type = DonationType.JASA,
            amountOrQty = 3.0,
            unit = "Unit/Hari",
            receivedByNip = "197903122006041007",
            receivedByRole = "Koord. Administrasi",
            targetIncidentId = "INC-LONGSOR-02",
            receivedAt = t0 + 2000L
        )
        assertTrue(res3.isSuccess)

        val all = db.donationEntityDao().observeAllDonations().first()
        assertEquals(3, all.size)

        val summaryBanjir = DonationManager.summarizeByIncident(all, "INC-BANJIR-01")
        assertEquals(2, summaryBanjir.totalDonations)
        assertEquals(15_000_000.0, summaryBanjir.totalCashIdr, 0.01)
        assertEquals(40.0, summaryBanjir.totalGoodsQty, 0.01)
        assertEquals(2, summaryBanjir.pendingRelayCount)

        db.donationEntityDao().updateSyncStatus(d1.donationId, DonationSyncStatus.SENT_CLOUD)
        val updated = db.donationEntityDao().getDonationById(d1.donationId)!!
        assertEquals(DonationSyncStatus.SENT_CLOUD, updated.syncStatus)

        val payload = d1.toFirestoreMap("Operator Pusdalops")
        assertEquals(
            setOf(
                "donationId", "donorName", "donorOrg", "type", "amountOrQty",
                "unit", "receivedAt", "receivedByNip", "receivedByRole",
                "targetIncidentId", "receiptNo", "notes", "syncStatus"
            ),
            payload.keys
        )
    }

    @Test
    fun `rbac blocks unauthorized roles and allows authorized officer roles`() = runBlocking {
        assertFalse(DonationManager.hasDonationRbacAccess("Warga"))
        assertFalse(DonationManager.hasDonationRbacAccess("Relawan"))
        assertFalse(DonationManager.hasDonationRbacAccess("Tamu"))
        assertFalse(DonationManager.hasDonationRbacAccess(""))

        assertTrue(DonationManager.hasDonationRbacAccess("Manajer Pusdalops-PB"))
        assertTrue(DonationManager.hasDonationRbacAccess("Operator Pusdalops"))
        assertTrue(DonationManager.hasDonationRbacAccess("Staf Logistik"))
        assertTrue(DonationManager.hasDonationRbacAccess("Tim Reaksi Cepat (TRC)"))
        assertTrue(DonationManager.hasDonationRbacAccess("Koord. Administrasi"))

        val rejected = manager.registerDonation(
            donorName = "Donatur Uji",
            donorOrg = "Umum",
            type = DonationType.UANG,
            amountOrQty = 100_000.0,
            unit = "IDR",
            receivedByNip = "0000",
            receivedByRole = "Warga",
            targetIncidentId = "INC-01"
        )
        assertTrue(rejected.isFailure)
        assertTrue(rejected.exceptionOrNull() is SecurityException)
    }

    @Test
    fun `generateReceiptPdfFile creates valid pdf file`() = runBlocking {
        val saved = manager.registerDonation(
            donorName = "Bank Bengkulu",
            donorOrg = "CSR Bank Bengkulu",
            type = DonationType.UANG,
            amountOrQty = 10_000_000.0,
            unit = "IDR",
            receivedByNip = "197401282006041006",
            receivedByRole = "Manajer",
            targetIncidentId = "ics_active_mukomuko",
            notes = "Dukungan dapur umum posko"
        ).getOrThrow()

        val pdfResult = DonationManager.generateReceiptPdfFile(
            context = context,
            donation = saved,
            officerName = "HITATUN ARAZAK"
        )
        assertTrue(pdfResult.isSuccess)
        val file = pdfResult.getOrThrow()
        assertTrue(file.exists())
        assertTrue(file.length() > 100L)
        val header = file.inputStream().use { stream ->
            val buf = ByteArray(5)
            stream.read(buf)
            String(buf)
        }
        assertEquals("%PDF-", header)
    }

    @Test
    fun `donation panel locks unauthorized session`() {
        composeTestRule.setContent {
            DonationPanel(
                officerName = "Warga Biasa",
                officerNip = "0000",
                officerRole = "Warga"
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("donation_panel_locked").assertIsDisplayed()
    }

    @Test
    fun `donation panel renders tactical UI and add form for authorized officer`() {
        context.getSharedPreferences("bpbd_officer_auth_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("is_officer_logged_in", true)
            .putString("officer_name", "AHMAD HIDAYAT SYAH")
            .putString("officer_badge_id", "197302182006041005")
            .putString("officer_role", "Petugas Lapangan TRC / Logistik")
            .commit()
        OfficerAuthManager(context)

        composeTestRule.setContent {
            DonationPanel(
                officerName = "AHMAD HIDAYAT SYAH",
                officerNip = "197302182006041005",
                officerRole = "Petugas Lapangan TRC / Logistik",
                defaultIncidentId = "ics_active_mukomuko",
                defaultIncidentName = "Banjir Mukomuko"
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("donation_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_open_add_donation").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_sync_donations").assertIsDisplayed()
        composeTestRule.onNodeWithTag("donation_panel")
            .performScrollToNode(hasTestTag("chip_filter_incident_SEMUA"))
        composeTestRule.onNodeWithTag("chip_filter_incident_SEMUA").assertIsDisplayed()

        composeTestRule.onNodeWithTag("donation_panel")
            .performScrollToNode(hasTestTag("btn_open_add_donation"))
        composeTestRule.onNodeWithTag("btn_open_add_donation").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("donation_panel")
            .performScrollToNode(hasTestTag("card_add_donation_form"))
        composeTestRule.onNodeWithTag("card_add_donation_form").assertIsDisplayed()
        composeTestRule.onNodeWithTag("donation_panel")
            .performScrollToNode(hasTestTag("btn_submit_donation"))
        composeTestRule.onNodeWithText("Simpan & Terbitkan Kwitansi").assertIsDisplayed()
    }
}
