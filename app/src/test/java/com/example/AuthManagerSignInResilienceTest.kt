package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AuthManager
import com.example.ui.components.EOfficeConfidentialAuthBanner
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AuthManagerSignInResilienceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @Test
    fun shouldFallbackAfterCancellation_detectsPlayServicesRejectionsAndFastCancels() {
        // Play Services rejection / SHA-1 mismatch / OEM Credential Provider error cancels in < 1.5s
        assertTrue(AuthManager.shouldFallbackAfterCancellation(elapsedMs = 120L, rawMessage = ""))
        assertTrue(AuthManager.shouldFallbackAfterCancellation(elapsedMs = 950L, rawMessage = "The user canceled the sign-in flow"))

        // Slow rejection with explicit Play Services / OAuth rejection diagnostics still falls back
        assertTrue(AuthManager.shouldFallbackAfterCancellation(elapsedMs = 2400L, rawMessage = "Caller has been temporarily blocked due to too many canceled prompts"))
        assertTrue(AuthManager.shouldFallbackAfterCancellation(elapsedMs = 3000L, rawMessage = "Developer error 28436 reauth failed"))
        assertTrue(AuthManager.shouldFallbackAfterCancellation(elapsedMs = 2500L, rawMessage = "No credential provider configured"))

        // Genuine manual dismissal after holding picker open >= 1.5s with no error indicator stays manual
        assertFalse(AuthManager.shouldFallbackAfterCancellation(elapsedMs = 2800L, rawMessage = ""))
        assertFalse(AuthManager.shouldFallbackAfterCancellation(elapsedMs = 3200L, rawMessage = "User dismissed credential selector"))
    }

    @Test
    fun formatGoogleSignInError_returnsActionableIndonesianMessages() {
        val networkErr = IllegalStateException("A network error (such as timeout, interrupted connection or unreachable host) has occurred.")
        assertTrue(AuthManager.formatGoogleSignInError(networkErr).contains("koneksi internet"))

        val oauthTestingErr = IllegalStateException("access_denied: OAuth app in testing")
        assertTrue(AuthManager.formatGoogleSignInError(oauthTestingErr).contains("OAuth Consent Screen"))

        val cancelErr = IllegalStateException("User cancelled the sign-in request")
        assertTrue(AuthManager.formatGoogleSignInError(cancelErr).contains("dibatalkan"))

        val browserErr = IllegalStateException("No Activity found to handle Intent")
        assertTrue(AuthManager.formatGoogleSignInError(browserErr).contains("browser aktif"))
    }

    @Test
    fun autoSignInCooldownAndActivityGuard_behaveSafelyWithoutBlocking() = runBlocking {
        // Cooldown logic prevents Play Services spam across screen transitions
        val firstElapsed = 1_000L
        assertTrue(
            AuthManager.canAttemptAutoSignIn(
                nowElapsedMs = firstElapsed,
                lastAttemptElapsedMs = -AuthManager.AUTO_SIGN_IN_COOLDOWN_MS
            )
        )
        assertFalse(
            AuthManager.canAttemptAutoSignIn(
                nowElapsedMs = firstElapsed + 5_000L,
                lastAttemptElapsedMs = firstElapsed
            )
        )
        assertTrue(
            AuthManager.canAttemptAutoSignIn(
                nowElapsedMs = firstElapsed + AuthManager.AUTO_SIGN_IN_COOLDOWN_MS,
                lastAttemptElapsedMs = firstElapsed
            )
        )

        // Interactive calls reject ApplicationContext cleanly instead of crashing
        val authManager = AuthManager.getInstance(context)
        val nonActivitySignIn = authManager.signInWithGoogle(context)
        assertTrue(nonActivitySignIn.isFailure)
        val nonActivityBrowser = authManager.signInWithGoogleOAuthBrowser(context)
        assertTrue(nonActivityBrowser.isFailure)
    }

    @Test
    fun confidentialAuthBanner_rendersPrimaryAndBrowserFallbackButtonsAndDispatchesClicks() {
        var primaryClicks = 0
        var browserClicks = 0

        composeRule.setContent {
            EOfficeConfidentialAuthBanner(
                isLoading = false,
                onConnectGoogleClick = { primaryClicks++ },
                onConnectBrowserGoogleClick = { browserClicks++ }
            )
        }

        composeRule.onNodeWithTag("banner_eoffice_require_google_auth").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_eoffice_google_signin").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("btn_eoffice_google_browser_signin").assertIsDisplayed().performClick()

        assertEquals(1, primaryClicks)
        assertEquals(1, browserClicks)
    }
}
