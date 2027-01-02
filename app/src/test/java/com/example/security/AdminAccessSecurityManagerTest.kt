package com.example.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.api.AdminAuthApi
import com.example.data.local.AppDatabase
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdminAccessSecurityManagerTest {

    private lateinit var context: Context

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        AdminAccessSecurityManager.resetForTesting()
        AdminAccessSecurityManager.disableFirestoreForTesting = true
        AppDatabase.getInstance(context).auditLogDao().clearAuditLogs()
    }

    @After
    fun tearDown() {
        AdminAccessSecurityManager.resetForTesting()
    }

    @Test
    fun verifyMasterPin_supabaseEdgeSuccessIssuesTemporaryTokenAndWritesAuditLog() = runBlocking {
        var fakeNow = 1_750_000_000_000L
        AdminAccessSecurityManager.clockProvider = { fakeNow }
        AdminAccessSecurityManager.overrideBaseUrlForTesting = ""
        AdminAccessSecurityManager.overrideSupabaseVerifierForTesting = { pin, nip, name, _, _ ->
            if (pin == "@helloworld26@") {
                AdminVerificationResult.Authorized(
                    accessToken = AdminTemporaryAccessToken(
                        token = "tmp_sb_unit_001",
                        issuedToNip = nip,
                        issuedToName = name,
                        scope = "KELOLA_PERSONIL_ADMIN",
                        issuedAtMs = fakeNow,
                        expiresAtMs = fakeNow + 600_000L,
                        verificationSource = "SUPABASE_EDGE:verify-admin-pin"
                    ),
                    message = "Verifikasi PIN Admin server berhasil. Token sementara aktif 10 menit."
                )
            } else {
                AdminVerificationResult.Denied(
                    message = "PIN Master Admin salah. Sisa percobaan: 4 kali.",
                    httpCode = 401,
                    canRetry = false,
                    errorCode = "PIN_SALAH"
                )
            }
        }

        val result = AdminAccessSecurityManager.verifyMasterPasswordAndIssueToken(
            context = context,
            masterPassword = "@helloworld26@",
            officerNip = "198501012010012001",
            officerName = "AINUN MARDIATI CANIAGO SPd",
            officerRole = "Operator Pusdalops",
            actionTitle = "Kelola Direktori Personil BPBD"
        )

        assertTrue(result is AdminVerificationResult.Authorized)
        val authorized = result as AdminVerificationResult.Authorized
        assertEquals(600L, authorized.accessToken.remainingSeconds(fakeNow))
        assertEquals("SUPABASE_EDGE:verify-admin-pin", authorized.accessToken.verificationSource)
        assertNotNull(AdminAccessSecurityManager.getActiveTokenForOfficer("198501012010012001"))

        val logs = AppDatabase.getInstance(context).auditLogDao().getAllAuditLogsList()
        assertEquals(1, logs.size)
        assertEquals(AdminAccessSecurityManager.ACTION_GRANTED, logs.first().action)
        assertEquals("198501012010012001", logs.first().nip)
    }

    @Test
    fun verifyMasterPin_supabaseWrongPinReturns401WithoutRetryFlag() = runBlocking {
        AdminAccessSecurityManager.overrideBaseUrlForTesting = ""
        AdminAccessSecurityManager.overrideSupabaseVerifierForTesting = { _, _, _, _, _ ->
            AdminVerificationResult.Denied(
                message = "PIN Master Admin salah. Sisa percobaan: 4 kali.",
                httpCode = 401,
                canRetry = false,
                errorCode = "PIN_SALAH"
            )
        }

        val result = AdminAccessSecurityManager.verifyMasterPasswordAndIssueToken(
            context = context,
            masterPassword = "pin-salah",
            officerNip = "198802022015011002",
            officerName = "Petugas Uji",
            officerRole = "Petugas Jaga",
            actionTitle = "Kelola Direktori Personil BPBD"
        )

        assertTrue(result is AdminVerificationResult.Denied)
        val denied = result as AdminVerificationResult.Denied
        assertEquals(401, denied.httpCode)
        assertTrue(denied.message.contains("Sisa percobaan: 4", ignoreCase = true))
        assertFalse(denied.canRetry)
        assertNull(AdminAccessSecurityManager.getActiveTokenForOfficer("198802022015011002"))
    }

    @Test
    fun verifyMasterPin_networkUnavailableReturnsSpecificMessageAndCanRetryTrue() = runBlocking {
        AdminAccessSecurityManager.overrideBaseUrlForTesting = ""
        AdminAccessSecurityManager.overrideSupabaseVerifierForTesting = { _, _, _, _, _ ->
            AdminVerificationResult.Denied(
                message = "Server Supabase tidak terjangkau (offline/DNS). Periksa koneksi internet lalu ketuk Coba Lagi.",
                canRetry = true,
                errorCode = "UNAVAILABLE"
            )
        }

        val result = AdminAccessSecurityManager.verifyMasterPasswordAndIssueToken(
            context = context,
            masterPassword = "@helloworld26@",
            officerNip = "199001012020011003",
            officerName = "Petugas Offline",
            officerRole = "Operator",
            actionTitle = "Kelola Direktori Personil BPBD"
        )

        assertTrue(result is AdminVerificationResult.Denied)
        val denied = result as AdminVerificationResult.Denied
        assertTrue(denied.message.contains("offline", ignoreCase = true))
        assertTrue(denied.canRetry)
        assertEquals("UNAVAILABLE", denied.errorCode)
    }

    @Test
    fun verifyMasterPassword_remoteRestApiSuccessIssuesTokenAndExpiresProperly() = runBlocking {
        var fakeNow = 1_750_000_000_000L
        AdminAccessSecurityManager.clockProvider = { fakeNow }
        AdminAccessSecurityManager.overrideApiForTesting = object : AdminAuthApi {
            override suspend fun verifyAdminPassword(payload: RequestBody): Response<ResponseBody> {
                val json = """
                    {
                      "authorized": true,
                      "accessToken": "tmp_adm_9988776655",
                      "expiresInSeconds": 600,
                      "scope": "KELOLA_PERSONIL_ADMIN",
                      "message": "Otorisasi berhasil"
                    }
                """.trimIndent()
                return Response.success(json.toResponseBody("application/json".toMediaType()))
            }

            override suspend fun recordAdminAuditLog(payload: RequestBody): Response<ResponseBody> {
                return Response.success("{}".toResponseBody("application/json".toMediaType()))
            }
        }

        val result = AdminAccessSecurityManager.verifyMasterPasswordAndIssueToken(
            context = context,
            masterPassword = "StrongServerVerifiedPass!99",
            officerNip = "198501012010012001",
            officerName = "AINUN MARDIATI CANIAGO SPd",
            officerRole = "Operator Pusdalops",
            actionTitle = "Kelola Direktori Personil BPBD"
        )

        assertTrue(result is AdminVerificationResult.Authorized)
        assertNotNull(AdminAccessSecurityManager.getActiveTokenForOfficer("198501012010012001"))

        fakeNow += 601_000L
        assertNull(AdminAccessSecurityManager.getActiveTokenForOfficer("198501012010012001"))
    }

    @Test
    fun verifyMasterPin_supabaseVerifierShortCircuitsFirestoreFallback() = runBlocking {
        var fakeNow = 1_750_000_000_000L
        AdminAccessSecurityManager.clockProvider = { fakeNow }
        AdminAccessSecurityManager.overrideBaseUrlForTesting = ""

        AdminAccessSecurityManager.overrideSupabaseVerifierForTesting = { pin, nip, name, _, _ ->
            if (pin == "edge-secret-pin") {
                AdminVerificationResult.Authorized(
                    accessToken = AdminTemporaryAccessToken(
                        token = "tmp_sb_test_token",
                        issuedToNip = nip,
                        issuedToName = name,
                        scope = "KELOLA_PERSONIL_ADMIN",
                        issuedAtMs = fakeNow,
                        expiresAtMs = fakeNow + 600_000L,
                        verificationSource = "SUPABASE_EDGE:verify-admin-pin"
                    ),
                    message = "Verifikasi PIN Admin server berhasil."
                )
            } else {
                AdminVerificationResult.Denied(
                    message = "PIN Master Admin salah. Sisa percobaan: 4 kali.",
                    httpCode = 401,
                    canRetry = false,
                    errorCode = "PIN_SALAH"
                )
            }
        }

        val denied = AdminAccessSecurityManager.verifyMasterPasswordAndIssueToken(
            context = context,
            masterPassword = "wrong-pin",
            officerNip = "198501012010012001",
            officerName = "AINUN MARDIATI",
            officerRole = "Operator Pusdalops",
            actionTitle = "Kelola Personil"
        )
        assertTrue(denied is AdminVerificationResult.Denied)
        assertEquals(401, (denied as AdminVerificationResult.Denied).httpCode)
        assertNull(AdminAccessSecurityManager.getActiveTokenForOfficer("198501012010012001"))

        val granted = AdminAccessSecurityManager.verifyMasterPasswordAndIssueToken(
            context = context,
            masterPassword = "edge-secret-pin",
            officerNip = "198501012010012001",
            officerName = "AINUN MARDIATI",
            officerRole = "Operator Pusdalops",
            actionTitle = "Kelola Personil"
        )
        assertTrue(granted is AdminVerificationResult.Authorized)
        assertEquals(
            "SUPABASE_EDGE:verify-admin-pin",
            (granted as AdminVerificationResult.Authorized).accessToken.verificationSource
        )
        assertNotNull(AdminAccessSecurityManager.getActiveTokenForOfficer("198501012010012001"))
    }

    @Test
    fun supabaseAdminPinClient_mapsHttp401And429AndAuthErrorClearly() {
        val wrongPinJson = org.json.JSONObject("""{"ok":false,"error":"PIN_SALAH","attemptsRemaining":3}""")
        val ex401 = SupabaseAdminPinClient.mapErrorResponse(401, "PIN_SALAH", wrongPinJson, nowMs = 1_750_000_000_000L)
        assertEquals(401, ex401.httpCode)
        assertEquals(3, ex401.attemptsRemaining)
        assertTrue(ex401.message.contains("Sisa percobaan: 3"))
        assertFalse(ex401.canRetry)

        val authJson = org.json.JSONObject("""{"ok":false,"error":"TOKEN_FIREBASE_TIDAK_VALID"}""")
        val exAuth = SupabaseAdminPinClient.mapErrorResponse(401, "TOKEN_FIREBASE_TIDAK_VALID", authJson, nowMs = 1_750_000_000_000L)
        assertEquals("TOKEN_FIREBASE_TIDAK_VALID", exAuth.errorCode)
        assertTrue(exAuth.message.contains("Sesi Google/Firebase", ignoreCase = true))
        assertFalse(exAuth.canRetry)

        val lockedUntil = 1_750_000_900_000L
        val rateJson = org.json.JSONObject("""{"ok":false,"error":"TERLALU_BANYAK_PERCOBAAN","lockedUntil":$lockedUntil}""")
        val ex429 = SupabaseAdminPinClient.mapErrorResponse(429, "TERLALU_BANYAK_PERCOBAAN", rateJson, nowMs = 1_750_000_000_000L)
        assertEquals(429, ex429.httpCode)
        assertEquals(lockedUntil, ex429.lockedUntilMs)
        assertTrue(ex429.message.contains("WIB"))
        assertFalse(ex429.canRetry)
    }
}

