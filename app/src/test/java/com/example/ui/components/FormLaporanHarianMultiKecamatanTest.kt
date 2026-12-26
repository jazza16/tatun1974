package com.example.ui.components

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerRoles
import com.example.model.MukomukoDistricts
import com.example.util.SessionManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FormLaporanHarianMultiKecamatanTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var officerAuthManager: OfficerAuthManager
    private lateinit var sessionManager: SessionManager
    private lateinit var database: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        officerAuthManager = OfficerAuthManager(context)
        sessionManager = SessionManager(context)
        database = AppDatabase.getInstance(context)

        val testNip = "198504122010011001"
        officerAuthManager.saveNipToSecureStorage(
            nip = testNip,
            fullName = "OPERATOR PUSDALOPS",
            role = OfficerRoles.OPERATOR,
            shift = "Shift Siaga 24 Jam"
        )
        officerAuthManager.loginOfficerDirectly(
            name = "OPERATOR PUSDALOPS",
            badgeId = testNip,
            shift = "Shift Siaga 24 Jam",
            role = OfficerRoles.OPERATOR
        )
        sessionManager.setPetugasLogin(
            nama = "OPERATOR PUSDALOPS",
            nip = testNip,
            jabatan = OfficerRoles.OPERATOR
        )
    }

    @After
    fun tearDown() {
        officerAuthManager.clearSavedOfficerIdentity()
        sessionManager.clearSession()
    }

    @Test
    fun extractMatchingDistricts_doesNotConfuseXivKotoWithVKoto() {
        val extracted = MukomukoDistricts.extractMatchingDistricts(
            "Banjir melanda Kecamatan XIV Koto, Air Manjunto, dan Air Dikit"
        )
        assertEquals(
            listOf("xiv_koto", "air_manjunto", "air_dikit"),
            extracted.map { it.id }
        )
    }

    @Test
    fun formLaporanHarian_allowsSelecting2To4DistrictsAndUpdatesLokasi() {
        composeRule.setContent {
            FormLaporanHarianScreen(
                database = database,
                onClose = {},
                currentDistrict = MukomukoDistricts.list.first()
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("form_laporan_harian_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("badge_jumlah_kecamatan_dipilih").assertTextContains("1 dipilih")

        // Pilih jenis bencana Banjir Luapan Sungai
        composeRule.onNodeWithText("Banjir Luapan Sungai")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        // Tambah 3 kecamatan lain sehingga total 4 kecamatan terpilih (Kota Mukomuko + XIV Koto + Air Dikit + Air Manjunto)
        listOf(
            "chip_kecamatan_xiv_koto",
            "chip_kecamatan_air_dikit",
            "chip_kecamatan_air_manjunto"
        ).forEach { chipTag ->
            composeRule.onNodeWithTag(chipTag)
                .performScrollTo()
                .performClick()
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithTag("badge_jumlah_kecamatan_dipilih").assertTextContains("4 dipilih")
        composeRule.onNodeWithTag("summary_kecamatan_terpilih")
            .assertTextContains("Kota Mukomuko, XIV Koto, Air Dikit, Air Manjunto", substring = true)
        composeRule.onNodeWithTag("input_detail_lokasi_kejadian")
            .performScrollTo()
            .assertTextContains("Kecamatan Kota Mukomuko, XIV Koto, Air Dikit, Air Manjunto", substring = true)

        // Batalkan pilihan 1 kecamatan -> tinggal 3 kecamatan
        composeRule.onNodeWithTag("chip_kecamatan_air_dikit")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("badge_jumlah_kecamatan_dipilih").assertTextContains("3 dipilih")
        composeRule.onNodeWithTag("input_detail_lokasi_kejadian")
            .assertTextContains("Kecamatan Kota Mukomuko, XIV Koto, Air Manjunto", substring = true)

        // Batalkan 2 kecamatan hingga tersisa 1 -> tidak boleh kosong (tetap minimal 1)
        composeRule.onNodeWithTag("chip_kecamatan_kota_mukomuko").performScrollTo().performClick()
        composeRule.onNodeWithTag("chip_kecamatan_air_manjunto").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("badge_jumlah_kecamatan_dipilih").assertTextContains("1 dipilih")
        composeRule.onNodeWithTag("chip_kecamatan_xiv_koto").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("badge_jumlah_kecamatan_dipilih").assertTextContains("1 dipilih")
    }
}
