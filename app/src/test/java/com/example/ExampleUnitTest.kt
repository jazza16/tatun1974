package com.example

import org.junit.Assert.*
import org.junit.Test

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun `verify DeviceSecuritySession serialization and deserialization`() {
    val session = com.example.security.DeviceSecuritySession(
      sessionId = "test-session-123",
      officerNip = "199807202025061002",
      officerName = "YUDHA SOFRIANTO,S.A.P",
      officerRole = "Operator Pusdalops",
      integrityToken = "sample-token-classic-mode",
      tokenHash = "sample-token-cla",
      classicNonce = "nonce-test-classic-12345",
      verdict = "MEETS_STRONG_INTEGRITY",
      deviceVerdict = "HARDWARE_BACKED_EVALUATION",
      deviceId = "android-device-test-id",
      deviceModel = "Google Pixel 8",
      osVersion = "Android 14 (API 34)",
      sdkInt = 34,
      isVerified = true,
      accessGranted = true,
      targetModule = "RUANG_KERJA",
      timestamp = 1700000000000L
    )

    val map = session.toMap()
    assertEquals("test-session-123", map["sessionId"])
    assertEquals("199807202025061002", map["officerNip"])
    assertEquals("MEETS_STRONG_INTEGRITY", map["verdict"])
    assertEquals("RUANG_KERJA", map["targetModule"])

    val restored = com.example.security.DeviceSecuritySession.fromMap(map)
    assertEquals(session.sessionId, restored.sessionId)
    assertEquals(session.officerNip, restored.officerNip)
    assertEquals(session.officerName, restored.officerName)
    assertEquals(session.integrityToken, restored.integrityToken)
    assertEquals(session.tokenHash, restored.tokenHash)
    assertEquals(session.verdict, restored.verdict)
    assertEquals(session.deviceVerdict, restored.deviceVerdict)
    assertEquals(session.accessGranted, restored.accessGranted)
  }

  @Test
  fun `verify BMKG earthquake coordinates and official disclaimer formatting`() {
    assertEquals(
      "4.32 LS - 101.96 BT",
      com.example.model.BengkuluEarthquakeScope.formatCoordinatesLsBt(-4.32, 101.96)
    )
    assertEquals(
      "1.25 LU - 98.50 BT",
      com.example.model.BengkuluEarthquakeScope.formatCoordinatesLsBt(1.25, 98.50)
    )
    assertEquals(
      "-",
      com.example.model.BengkuluEarthquakeScope.formatCoordinatesLsBt(0.0, 0.0)
    )

    val now = 1_796_378_879_000L
    val selumaEq = com.example.model.BmkgEarthquake(
      id = "eq_seluma_44",
      date = "04 Des 2026",
      timeWib = "17:07:59 WIB",
      dateTimeIso = "2026-12-04T17:07:59+07:00",
      latitude = -4.32,
      longitude = 101.96,
      magnitude = 4.4,
      depth = "25 km",
      region = "73 km Barat SELUMA-BENGKULU",
      potentialTsunami = "Tidak berpotensi tsunami",
      feltDescription = "-",
      shakemapUrl = null,
      distanceKmToMukomuko = 215,
      isNearMukomuko = true,
      urgencyLevel = com.example.model.EarthquakeUrgency.ADVISORY
    )
    val eventMillis = com.example.model.BengkuluEarthquakeScope.parseEventTimestampMillis(
      selumaEq.dateTimeIso,
      selumaEq.date,
      selumaEq.timeWib
    ) ?: now
    val signal = com.example.util.DisasterTriageNotificationManager.evaluateEarthquake(
      earthquake = selumaEq,
      nowMillis = eventMillis + 5 * 60_000L
    )
    assertTrue(signal.metricSummary.contains("Lok: 4.32 LS - 101.96 BT"))
    assertTrue(signal.metricSummary.contains("::BMKG"))
    assertEquals(
      com.example.model.BengkuluEarthquakeScope.BMKG_OFFICIAL_DISCLAIMER,
      signal.footerDisclaimer
    )
  }
}
