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

  @Test
  fun `verify OfficialDocumentNumbering complies with Permendagri 1 2023 and 83 2022`() {
    val dec2026Millis = com.example.model.OfficialDocumentNumbering.parseIsoDateOrFallback("2026-12-04")
    val feb2026Millis = com.example.model.OfficialDocumentNumbering.parseIsoDateOrFallback("2026-02-15")

    assertEquals("XII" to "2026", com.example.model.OfficialDocumentNumbering.romanMonthAndYear(dec2026Millis))
    assertEquals("II" to "2026", com.example.model.OfficialDocumentNumbering.romanMonthAndYear(feb2026Millis))

    // SPT TRC, DaLA & Logistik -> 800.1.11.1/SPT-.../BPBD-MMK/<Romawi>/<Tahun>
    assertEquals(
      "800.1.11.1/SPT-TRC-009/BPBD-MMK/XII/2026",
      com.example.model.OfficialDocumentNumbering.buildSptLetterNumber("SPT-TRC", "009", dec2026Millis)
    )
    assertEquals(
      "800.1.11.1/SPT-DALA-012/BPBD-MMK/XII/2026",
      com.example.model.OfficialDocumentNumbering.buildSptLetterNumber("SPT-DALA", "TRC-012", dec2026Millis)
    )

    // Surat Tugas Relawan & Direktori Relawan
    assertEquals(
      "800.1.11.1/ST-REL-0001/BPBD-MMK/XII/2026",
      com.example.model.OfficialDocumentNumbering.buildVolunteerAssignmentNumber("1706010101900001", dec2026Millis)
    )
    assertEquals(
      "300.2.11/DIR-REL/BPBD-MMK/XII/2026",
      com.example.model.OfficialDocumentNumbering.buildVolunteerDirectoryNumber(dec2026Millis)
    )

    // Laporan Harian Pusdalops & Dokumen Logistik/Gudang
    assertEquals(
      "300.2.12.1/LAP-HARIAN-2026-12-04/BPBD-MMK/XII/2026",
      com.example.model.OfficialDocumentNumbering.buildDailyReportNumber("2026-12-04", dec2026Millis)
    )
    assertEquals(
      "300.2.9/BA-OPNAME-20261204/BPBD-MMK/XII/2026",
      com.example.model.OfficialDocumentNumbering.buildLogisticsDocumentNumber("BA-OPNAME-20261204", dec2026Millis)
    )

    // SK Kepala Daerah / Incident Commander & migrasi kode lama 188.45 -> 100.3.3
    assertEquals(
      "100.3.3/312/KPTS/BUPATI-MMK/2026",
      com.example.model.OfficialDocumentNumbering.buildIcSkNumber("312", "2026")
    )
    assertEquals(
      "100.3.3/312/KPTS/BUPATI-MMK/2026",
      com.example.model.OfficialDocumentNumbering.normalizeLegacyIcSkNumber("188.45/312/KPTS/BUPATI-MMK/2026")
    )
    assertEquals(
      "100.3.3/045/KPTS/BUPATI-MMK/2026",
      com.example.model.OfficialDocumentNumbering.normalizeLegacyIcSkNumber("188.45/045/KPTS/BUPATI-MMK/2026")
    )

    // Deteksi klasifikasi otomatis berdasarkan perihal surat keluar
    assertEquals(
      com.example.model.ArchiveClassification.SURAT_PERINTAH_TUGAS,
      com.example.model.OfficialDocumentNumbering.suggestClassificationForPerihal("SPT Tim Reaksi Cepat Banjir Bandang")
    )
    assertEquals(
      com.example.model.ArchiveClassification.LOGISTIK_PERALATAN,
      com.example.model.OfficialDocumentNumbering.suggestClassificationForPerihal("Surat Jalan Droping Sembako Posko Penarik")
    )
    assertEquals(
      com.example.model.ArchiveClassification.EVALUASI_DALA,
      com.example.model.OfficialDocumentNumbering.suggestClassificationForPerihal("Pengkajian DaLA Pascabencana Gempa")
    )
    assertEquals(
      com.example.model.ArchiveClassification.KESEKRETARIATAN_UMUM,
      com.example.model.OfficialDocumentNumbering.suggestClassificationForPerihal("Undangan Rapat Koordinasi Rutin Sekretariat")
    )

    // Anti-duplikasi penomoran surat keluar meski ada penghapusan item
    val nextNumber = com.example.model.OfficialDocumentNumbering.buildOutgoingMailNumber(
      existingCount = 2,
      classification = com.example.model.ArchiveClassification.OPERASI_DARURAT,
      nowMillis = dec2026Millis,
      existingNumbers = listOf(
        "300.2/001/BPBD-MMK/XII/2026",
        "300.2.6/005/BPBD-MMK/XII/2026"
      )
    )
    assertEquals("300.2.6/006/BPBD-MMK/XII/2026", nextNumber)
  }

  @Test
  fun `verify DisasterRegulationCatalog cites official Permendagri and Peraturan BNPB 7 2020`() {
    val bnpbRegs = com.example.model.DisasterRegulationCatalog.bnpbRegulations
    assertTrue(bnpbRegs.any { it.regulationNumber.contains("Peraturan BNPB No. 7 Tahun 2020") })
    assertFalse(bnpbRegs.any { it.regulationNumber.contains("No. 3 Tahun 2022") })

    val archiveRegs = com.example.model.DisasterRegulationCatalog.digitalArchivingRegulations
    val tataNaskahRule = archiveRegs.firstOrNull { it.categoryTag.contains("Tata Naskah") }
    assertNotNull(tataNaskahRule)
    assertTrue(tataNaskahRule!!.regulationNumber.contains("Permendagri No. 1 Tahun 2023"))
    assertTrue(tataNaskahRule.regulationNumber.contains("83/2022"))
    assertTrue(tataNaskahRule.regulationNumber.contains("Peraturan BNPB No. 7 Tahun 2020"))
    assertFalse(tataNaskahRule.regulationNumber.contains("BNPB No. 3 Tahun 2022"))
  }

  @Test
  fun `verify ImageUtils validates JPEGs with large OEM trailing metadata after EOI and rejects truncated JPEGs`() {
    // Valid JPEG with SOI (FF D8), image payload, EOI (FF D9), plus 4 KB trailing Samsung SEFT/XMP metadata
    val validSamsungStyleJpeg = ByteArray(4500) { 0x11 }
    validSamsungStyleJpeg[0] = 0xFF.toByte()
    validSamsungStyleJpeg[1] = 0xD8.toByte()
    validSamsungStyleJpeg[250] = 0xFF.toByte()
    validSamsungStyleJpeg[251] = 0xD9.toByte()
    assertTrue(
      "JPEG with trailing OEM metadata > 128 bytes after FF D9 must validate",
      com.example.util.ImageUtils.isValidEncodedImageBytes(validSamsungStyleJpeg)
    )

    // Truncated JPEG missing EOI (FF D9)
    val truncatedJpeg = ByteArray(1024) { 0x22 }
    truncatedJpeg[0] = 0xFF.toByte()
    truncatedJpeg[1] = 0xD8.toByte()
    assertFalse(
      "Truncated JPEG without FF D9 must be rejected",
      com.example.util.ImageUtils.isValidEncodedImageBytes(truncatedJpeg)
    )
  }
}

