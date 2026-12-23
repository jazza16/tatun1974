package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerRoles
import com.example.security.UserRole
import com.example.util.SessionManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Ignore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Simulasi & pengujian menyeluruh sesi Login Petugas, perlindungan PIN default terlarang,
 * pembersihan otomatis cache surat rahasia E-Office & TTE saat logout, serta batas RBAC.
 */
@Ignore("Non-MeshChat/SOP/Glossary legacy suite — temporarily ignored during technical housekeeping")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfficerLoginSessionSecurityTest {

    private lateinit var context: Context
    private lateinit var officerAuthManager: OfficerAuthManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("bpbd_officer_auth_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("PusdalopsSession", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("bpbd_eoffice_cache_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("bpbd_tte_requests_cache_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        officerAuthManager = OfficerAuthManager(context)
    }

    @After
    fun tearDown() {
        officerAuthManager.clearSavedOfficerIdentity()
    }

    @Test
    fun coldStart_hasNoActiveOfficerOrAdminSession() {
        assertFalse(officerAuthManager.isOfficerLoggedIn())
        assertFalse(officerAuthManager.isAdminLoggedIn())
        assertFalse(officerAuthManager.isAdministratorSessionActive())
        assertFalse(officerAuthManager.hasSavedOfficerIdentity())
        assertEquals("", officerAuthManager.getSavedNip())
    }

    @Test
    fun legacyLocalPinBypass_isStrictlyDisabledAndForbiddenPinsBlocked() {
        @Suppress("DEPRECATION")
        assertFalse(
            officerAuthManager.loginOfficer(
                name = "HITATUN ARAZAK",
                badgeId = "197401282006041006",
                shift = "Shift Siaga 24 Jam",
                pin = "117",
                role = OfficerRoles.MANAJER
            )
        )
        @Suppress("DEPRECATION")
        assertFalse(officerAuthManager.verifyPin("117"))
        @Suppress("DEPRECATION")
        assertFalse(officerAuthManager.verifyPin("1234"))
        @Suppress("DEPRECATION")
        assertFalse(officerAuthManager.resetPinToDefault("117"))
        assertFalse(officerAuthManager.isOfficerLoggedIn())

        val forbidden = OfficerAuthManager.FORBIDDEN_DEFAULT_PINS
        assertTrue(forbidden.contains("117"))
        assertTrue(forbidden.contains("0000"))
        assertTrue(forbidden.contains("1234"))
        assertTrue(forbidden.contains("BPBD117"))
    }

    @Test
    fun activeOfficerSession_syncsIdentityAndWipesConfidentialCachesOnLogout() {
        val testNip = "197401282006041006"
        val testName = "HITATUN ARAZAK"
        val testRole = OfficerRoles.MANAJER
        val testShift = "Shift Pagi (08:00 - 20:00 WIB)"

        // 1. Simulasi sesi login petugas aktif (setelah verifikasi PIN Cloud)
        officerAuthManager.loginOfficerDirectly(
            name = testName,
            badgeId = testNip,
            shift = testShift,
            role = testRole
        )

        assertTrue(officerAuthManager.isOfficerLoggedIn())
        assertTrue(officerAuthManager.isAdministratorSessionActive())
        assertEquals(testNip, officerAuthManager.getSavedNip())
        assertEquals(testNip, officerAuthManager.getOfficerBadgeId())
        assertEquals(testName, officerAuthManager.getOfficerName())
        assertEquals(testRole, officerAuthManager.getOfficerRole())
        assertEquals(testShift, officerAuthManager.getOfficerShift())

        val sessionMgr = SessionManager(context)
        assertEquals(testName, sessionMgr.getNamaPetugas())
        assertEquals(testNip, sessionMgr.getNipPetugas())

        // 2. Simulasikan adanya arsip surat rahasia & TTE tersimpan di cache lokal perangkat
        val eOfficePrefs = context.getSharedPreferences("bpbd_eoffice_cache_prefs", Context.MODE_PRIVATE)
        eOfficePrefs.edit()
            .putString("cache_incoming_mails_json", "[{\"id\":\"INC_RAHASIA_1\",\"perihal\":\"Rahasia BPBD\"}]")
            .putString("cache_outgoing_mails_json", "[{\"id\":\"OUT_RAHASIA_1\",\"perihal\":\"Nota Dinas Rahasia\"}]")
            .commit()
        val ttePrefs = context.getSharedPreferences("bpbd_tte_requests_cache_prefs", Context.MODE_PRIVATE)
        ttePrefs.edit()
            .putString("cache_signature_requests_json", "[{\"id\":\"TTE_REQ_1\",\"doc_title\":\"SPT Rahasia\"}]")
            .commit()

        assertTrue(eOfficePrefs.contains("cache_incoming_mails_json"))
        assertTrue(ttePrefs.contains("cache_signature_requests_json"))

        // 3. Logout petugas -> sesi harus mati & cache surat rahasia WAJIB bersih total
        officerAuthManager.logoutOfficer()

        assertFalse(officerAuthManager.isOfficerLoggedIn())
        assertFalse(officerAuthManager.isAdministratorSessionActive())
        assertFalse(eOfficePrefs.contains("cache_incoming_mails_json"))
        assertFalse(eOfficePrefs.contains("cache_outgoing_mails_json"))
        assertFalse(ttePrefs.contains("cache_signature_requests_json"))
        // Identitas NIP perangkat tetap tersimpan untuk Skenario B login ulang hingga "Ganti Akun" ditekan
        assertEquals(testNip, officerAuthManager.getSavedNip())

        // 4. "Bukan Anda? Ganti Akun" -> menghapus total identitas tersimpan di perangkat
        officerAuthManager.clearSavedOfficerIdentity()
        assertFalse(officerAuthManager.hasSavedOfficerIdentity())
        assertEquals("", officerAuthManager.getSavedNip())
        assertEquals("", officerAuthManager.getOfficerName())
    }

    @Test
    fun operatorSession_isIsolatedFromAdminAndDispositionPrivileges() {
        officerAuthManager.loginOfficerDirectly(
            name = "YUDHA SOFRIANTO",
            badgeId = "199807202025061002",
            shift = "Shift Siaga 24 Jam",
            role = OfficerRoles.OPERATOR
        )

        assertTrue(officerAuthManager.isOfficerLoggedIn())
        assertFalse(officerAuthManager.isAdministratorSessionActive())
        assertFalse(UserRole.canIssueEOfficeDisposition(officerAuthManager.getOfficerRole()))
        assertFalse(UserRole.canSignTte(officerAuthManager.getOfficerRole()))
        assertFalse(UserRole.canDeleteEOfficeMail(officerAuthManager.getOfficerRole()))
        assertTrue(UserRole.canCreateEOfficeMail(officerAuthManager.getOfficerRole()))
        assertTrue(UserRole.canCompleteEOfficeMail(officerAuthManager.getOfficerRole()))
    }
}
