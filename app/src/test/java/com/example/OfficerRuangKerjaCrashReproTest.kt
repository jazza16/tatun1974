package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.fcm.FcmTokenManager
import com.example.data.local.AppDatabase
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerRoles
import com.example.model.MukomukoDistricts
import com.example.security.SecurityManager
import com.example.ui.components.CitizenReportScreen
import com.example.ui.components.OfficerDashboardConsoleView
import com.example.util.SessionManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OfficerRuangKerjaCrashReproTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var officerAuthManager: OfficerAuthManager
    private lateinit var securityManager: SecurityManager
    private val uncaughtExceptions = CopyOnWriteArrayList<Pair<String, Throwable>>()
    private var previousDefaultHandler: Thread.UncaughtExceptionHandler? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        officerAuthManager = OfficerAuthManager(context)
        securityManager = SecurityManager.getInstance(context)
        officerAuthManager.clearSavedOfficerIdentity()
        securityManager.clearLocalSession()
        uncaughtExceptions.clear()
        previousDefaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            uncaughtExceptions.add(thread.name to throwable)
        }
    }

    @After
    fun tearDown() {
        Thread.setDefaultUncaughtExceptionHandler(previousDefaultHandler)
        officerAuthManager.clearSavedOfficerIdentity()
        securityManager.clearLocalSession()
    }

    @Test
    fun appDatabaseSingleton_opensWritableAndQueriesCriticalDaosWithoutCrash() = runBlocking {
        val db = AppDatabase.getInstance(context)
        val writable = db.openHelper.writableDatabase
        assertTrue(writable.isOpen)

        // Query every DAO touched on Ruang Kerja entry
        db.slaDelegationDao().observeActiveMandate(System.currentTimeMillis()).first()
        db.weatherDao().observeOverdueSlaReports().first()
        db.personnelDao().getAllPersonnel().first()
        db.syncConflictLogDao().getAllConflictLogs().first()
        db.fcmTokenDao().getActiveTokensForNip("197401282006041006")
        db.shiftDao().getActiveShift()

        assertTrue(
            "Uncaught background exceptions: ${uncaughtExceptions.joinToString { "${it.first}: ${it.second}" }}",
            uncaughtExceptions.isEmpty()
        )
    }

    @Test
    fun sessionManagerAndFcmTokenManager_doNotThrowUncaughtExceptionsOnOfficerLogin() {
        val sessionManager = SessionManager(context)
        sessionManager.setPetugasLogin(
            nama = "HITATUN ARAZAK",
            nip = "197401282006041006",
            jabatan = OfficerRoles.MANAJER
        )
        officerAuthManager.saveNipToSecureStorage(
            nip = "197401282006041006",
            fullName = "HITATUN ARAZAK",
            role = OfficerRoles.MANAJER,
            shift = "Shift Siaga 24 Jam"
        )
        officerAuthManager.loginOfficerDirectly(
            name = "HITATUN ARAZAK",
            badgeId = "197401282006041006",
            shift = "Shift Siaga 24 Jam",
            role = OfficerRoles.MANAJER
        )
        FcmTokenManager.registerCurrentTokenAsync(
            context = context,
            officerNip = "197401282006041006",
            officerName = "HITATUN ARAZAK",
            officerRole = OfficerRoles.MANAJER
        )

        Thread.sleep(600L)
        shadowOf(Looper.getMainLooper()).idle()

        assertTrue(
            "Uncaught background exceptions during login/session/FCM: ${uncaughtExceptions.joinToString { "${it.first}: ${it.second.stackTraceToString()}" }}",
            uncaughtExceptions.isEmpty()
        )
    }

    @Test
    fun officerDashboardConsole_composesCleanlyWhenVerifiedOfficerSessionActive() {
        val testNip = "197401282006041006"
        officerAuthManager.saveNipToSecureStorage(testNip, "HITATUN ARAZAK", OfficerRoles.MANAJER, "Shift Siaga 24 Jam")
        officerAuthManager.loginOfficerDirectly("HITATUN ARAZAK", testNip, "Shift Siaga 24 Jam", OfficerRoles.MANAJER)
        runBlocking {
            securityManager.verifyDeviceAuthenticityDuringLogin(testNip, "HITATUN ARAZAK", OfficerRoles.MANAJER)
        }

        composeRule.setContent {
            OfficerDashboardConsoleView(
                reports = emptyList(),
                currentDistrict = MukomukoDistricts.list.first(),
                isOfficerLoggedIn = true,
                officerName = "HITATUN ARAZAK",
                officerBadgeId = testNip,
                officerShift = "Shift Siaga 24 Jam",
                officerRole = OfficerRoles.MANAJER,
                onLoginClick = {},
                onLogoutClick = {},
                onUpdateReportStatus = { _, _ -> },
                onViewPhoto = { _, _ -> }
            )
        }
        composeRule.waitForIdle()
        Thread.sleep(400L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("officer_dashboard_console_view").assertIsDisplayed()

        // Exercise subtabs (Arsip, Statistik, Catatan) to catch any hidden compose crash
        listOf("dashboard_subtab_1", "dashboard_subtab_2", "dashboard_subtab_4", "dashboard_subtab_0").forEach { tag ->
            if (composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) {
                composeRule.onNodeWithTag(tag).performClick()
                composeRule.waitForIdle()
            }
        }

        assertTrue(
            "Uncaught background exceptions in OfficerDashboardConsoleView: ${uncaughtExceptions.joinToString { "${it.first}: ${it.second.stackTraceToString()}" }}",
            uncaughtExceptions.isEmpty()
        )
    }

    @Test
    fun citizenReportScreen_demoOfficerLogin_entersRuangKerjaWithoutCrash() {
        composeRule.setContent {
            CitizenReportScreen(
                reports = emptyList(),
                currentDistrict = MukomukoDistricts.list.first(),
                onSubmitReport = {},
                onUpdateReportStatus = { _, _ -> },
                onBackClick = {},
                initialShowOfficerLogin = true
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("officer_nip_input").assertIsDisplayed()
        composeRule.onNodeWithTag("officer_nip_input").performTextInput(OfficerAuthManager.DEMO_OFFICER_NIP)
        composeRule.onNodeWithTag("officer_pin_input").performTextInput(OfficerAuthManager.DEMO_OFFICER_PIN)
        composeRule.onNodeWithTag("officer_login_submit_button").performClick()
        composeRule.waitForIdle()
        Thread.sleep(500L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("officer_dashboard_console_view").assertIsDisplayed()

        assertTrue(
            "Uncaught background exceptions in CitizenReportScreen login->RuangKerja: ${uncaughtExceptions.joinToString { "${it.first}: ${it.second.stackTraceToString()}" }}",
            uncaughtExceptions.isEmpty()
        )
    }

    @Test
    fun citizenReportScreen_demoButtonLogin_entersRuangKerjaWithoutCrash() {
        composeRule.setContent {
            CitizenReportScreen(
                reports = emptyList(),
                currentDistrict = MukomukoDistricts.list.first(),
                onSubmitReport = {},
                onUpdateReportStatus = { _, _ -> },
                onBackClick = {},
                initialShowOfficerLogin = true
            )
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("officer_login_scroll_container").performTouchInput { swipeUp() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("officer_demo_sandbox_login_button", useUnmergedTree = true).performClick()
        composeRule.waitForIdle()
        Thread.sleep(500L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("officer_dashboard_console_view").assertIsDisplayed()

        assertTrue(
            "Uncaught background exceptions in Demo button login->RuangKerja: ${uncaughtExceptions.joinToString { "${it.first}: ${it.second.stackTraceToString()}" }}",
            uncaughtExceptions.isEmpty()
        )
    }
}
