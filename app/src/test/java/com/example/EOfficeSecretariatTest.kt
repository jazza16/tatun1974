package com.example

import com.example.data.repository.TrcAssignmentOrder
import com.example.model.DigitalSignatureRecord
import com.example.model.DigitalSignatureStatus
import com.example.model.EOfficeMailRecord
import com.example.model.EOfficeMailStatus
import com.example.model.EOfficeMailType
import com.example.security.UserRole
import com.example.util.QrCodeGenerator
import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EOfficeSecretariatTest {

    @Test
    fun rbac_dispositionAndDeletePermissionsMatchPolicy() {
        // Manajer / Sekretaris / Kalak dapat memberi disposisi
        assertTrue(UserRole.canIssueEOfficeDisposition("Manajer Pusdalops-PB"))
        assertTrue(UserRole.canIssueEOfficeDisposition("Sekretaris BPBD"))
        assertTrue(UserRole.canIssueEOfficeDisposition("Kalak BPBD"))
        assertTrue(UserRole.canIssueEOfficeDisposition("Kalaksa"))

        // Koord. Administrasi & Operator TIDAK dapat memberi disposisi
        assertFalse(UserRole.canIssueEOfficeDisposition("Koord. Administrasi"))
        assertFalse(UserRole.canIssueEOfficeDisposition("Operator Pusdalops-PB"))
        assertFalse(UserRole.canIssueEOfficeDisposition("Tim Reaksi Cepat (TRC)"))
        assertFalse(UserRole.canIssueEOfficeDisposition("Warga"))

        // Koord. Administrasi & Operator dapat membuat surat & menandai Selesai, namun TIDAK bisa hapus
        assertTrue(UserRole.canCreateEOfficeMail("Koord. Administrasi"))
        assertTrue(UserRole.canCreateEOfficeMail("Operator Pusdalops-PB"))
        assertTrue(UserRole.canCompleteEOfficeMail("Koord. Administrasi"))
        assertTrue(UserRole.canCompleteEOfficeMail("Operator Pusdalops-PB"))
        assertFalse(UserRole.canDeleteEOfficeMail("Koord. Administrasi"))
        assertFalse(UserRole.canDeleteEOfficeMail("Operator Pusdalops-PB"))
    }

    @Test
    fun outgoingMailNumber_autoGeneratesSequentialRomanFormat() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 2, 10, 0, 0)
        }
        val num1 = EOfficeMailRecord.generateAutoOutgoingNumber(existingCount = 0, nowMillis = cal.timeInMillis)
        val num12 = EOfficeMailRecord.generateAutoOutgoingNumber(existingCount = 11, nowMillis = cal.timeInMillis)

        assertEquals("360/001/BPBD-MMK/XII/2026", num1)
        assertEquals("360/012/BPBD-MMK/XII/2026", num12)
    }

    @Test
    fun firestorePayload_preservesRequiredSnakeCaseFieldsAndServerTimestamp() {
        val docUuid = "550e8400-e29b-41d4-a716-446655440000"
        val record = EOfficeMailRecord(
            id = "OUT_TEST_001",
            mailType = EOfficeMailType.OUTGOING,
            nomorSurat = "360/001/BPBD-MMK/XII/2026",
            tanggal = "2026-12-02",
            pengirimTujuan = "Bupati Mukomuko",
            perihal = "Laporan Kesiapsiagaan Bencana",
            fileUrl = "https://firebasestorage.googleapis.com/v0/b/test/o/signed.pdf?alt=media",
            fileName = "signed.pdf",
            fileMimeType = "application/pdf",
            status = EOfficeMailStatus.SELESAI,
            createdBy = "YUDHA SOFRIANTO (NIP. 199807202025061002)",
            createdByNip = "199807202025061002",
            createdByRole = "Operator Pusdalops-PB",
            isAutoNumber = true,
            tteDocId = docUuid,
            tteVerifyUrl = QrCodeGenerator.buildVerifyUrl(docUuid)
        )

        val map = record.toCreateFirestoreMap()
        assertEquals("OUT_TEST_001", map["id"])
        assertEquals("360/001/BPBD-MMK/XII/2026", map["nomor_surat"])
        assertEquals("2026-12-02", map["tanggal"])
        assertEquals("Bupati Mukomuko", map["pengirim_tujuan"])
        assertEquals("Laporan Kesiapsiagaan Bencana", map["perihal"])
        assertEquals("https://firebasestorage.googleapis.com/v0/b/test/o/signed.pdf?alt=media", map["file_url"])
        assertEquals("Selesai", map["status"])
        assertEquals("YUDHA SOFRIANTO (NIP. 199807202025061002)", map["created_by"])
        assertEquals(FieldValue.serverTimestamp(), map["created_at"])
        assertEquals(docUuid, map["tte_doc_id"])
        assertEquals("https://sipagar-kita.web.app/verify/$docUuid", map["tte_verify_url"])

        val roundTrip = EOfficeMailRecord.fromMap(
            docId = "OUT_TEST_001",
            mailType = EOfficeMailType.OUTGOING,
            data = record.toLocalSerializationMap()
        )
        assertEquals(record.nomorSurat, roundTrip.nomorSurat)
        assertEquals(record.pengirimTujuan, roundTrip.pengirimTujuan)
        assertEquals(record.perihal, roundTrip.perihal)
        assertEquals(record.fileUrl, roundTrip.fileUrl)
        assertEquals(EOfficeMailStatus.SELESAI, roundTrip.status)
        assertEquals(docUuid, roundTrip.tteDocId)
        assertEquals("https://sipagar-kita.web.app/verify/$docUuid", roundTrip.tteVerifyUrl)
    }

    @Test
    fun qrCodeGenerator_buildsParsesUrlsAndEncodesValidMatrix() {
        val docId = UUID.randomUUID().toString()
        val webUrl = QrCodeGenerator.buildVerifyUrl(docId)
        assertEquals("https://sipagar-kita.web.app/verify/$docId", webUrl)

        assertEquals(docId, QrCodeGenerator.extractDocIdFromVerifyUrl(webUrl))
        assertEquals(docId, QrCodeGenerator.extractDocIdFromVerifyUrl("sipagarkita://verify/$docId"))
        assertEquals(docId, QrCodeGenerator.extractDocIdFromVerifyUrl(docId))
        assertNull(QrCodeGenerator.extractDocIdFromVerifyUrl("   "))
        assertNull(QrCodeGenerator.extractDocIdFromVerifyUrl("bad id!@#"))

        val matrix = QrCodeGenerator.encodeMatrix(webUrl)
        assertTrue(matrix.size >= 29)
        // Top-left 7x7 finder pattern outer border & center 3x3 should be dark
        assertTrue(matrix.get(0, 0))
        assertTrue(matrix.get(6, 0))
        assertTrue(matrix.get(0, 6))
        assertTrue(matrix.get(3, 3))
        assertFalse(matrix.get(1, 1))
        // Mandatory dark module at (8, 4 * version + 9)
        assertTrue(matrix.get(8, 4 * matrix.version + 9))

        val bmp = QrCodeGenerator.generateBitmap(webUrl, sizePx = 220)
        assertNotNull(bmp)
        assertEquals(220, bmp.width)
        assertEquals(220, bmp.height)
    }

    @Test
    fun digitalSignatureRecord_serializesAndParsesAllFields() {
        val docId = "6ba7b810-9dad-11d1-80b4-00c04fd430c8"
        val sig = DigitalSignatureRecord(
            docId = docId,
            namaPejabat = "RURI IRWANDI, ST, MT",
            jabatan = "Kepala Pelaksana BPBD Kabupaten Mukomuko",
            tanggalTtd = "02 Des 2026, 14:15 WIB",
            status = DigitalSignatureStatus.VALID,
            nipPejabat = "197906072006041011",
            nomorSurat = "800/SPT-TRC/BPBD-MMK/12/2026/001",
            jenisDokumen = "Surat Tugas",
            perihal = "Penugasan Tim Reaksi Cepat",
            mailId = "SPT-2026-001",
            createdBy = "HITATUN ARAZAK",
            createdByRole = "Manajer Pusdalops-PB"
        )

        val firestoreMap = sig.toCreateFirestoreMap()
        assertEquals(docId, firestoreMap["doc_id"])
        assertEquals("RURI IRWANDI, ST, MT", firestoreMap["nama_pejabat"])
        assertEquals("Kepala Pelaksana BPBD Kabupaten Mukomuko", firestoreMap["jabatan"])
        assertEquals("02 Des 2026, 14:15 WIB", firestoreMap["tanggal_ttd"])
        assertEquals("VALID", firestoreMap["status"])
        assertEquals(FieldValue.serverTimestamp(), firestoreMap["created_at"])

        val roundTrip = DigitalSignatureRecord.fromMap(docId, sig.toLocalCacheMap())
        assertTrue(roundTrip.isValidStatus)
        assertEquals(sig.namaPejabat, roundTrip.namaPejabat)
        assertEquals(sig.jabatan, roundTrip.jabatan)
        assertEquals("https://sipagar-kita.web.app/verify/$docId", roundTrip.effectiveVerifyUrl)
    }

    @Test
    fun trcAssignmentOrder_preservesTteDocIdThroughJsonSerialization() {
        val order = TrcAssignmentOrder(
            orderId = "SPT-TEST-01",
            letterNumber = "800/SPT-TRC/BPBD-MMK/12/2026/009",
            incidentCode = "INC-001",
            disasterTitle = "Banjir Luapan",
            locationDistrict = "Kota Mukomuko",
            locationDetail = "Pasar Sebelah",
            startDate = "2026-12-02",
            endDate = "2026-12-04",
            missionSummary = "Evakuasi & Kaji Cepat",
            alertLevel = "TANGGAP DARURAT",
            assignedPersonnel = emptyList(),
            kalaksaName = "RURI IRWANDI, ST, MT",
            kalaksaNip = "197906072006041011",
            issuedAtWib = "02 Des 2026, 14:20 WIB",
            tteDocId = "a1b2c3d4-e5f6-4789-9012-abcdef123456"
        )
        val roundTrip = TrcAssignmentOrder.fromJson(order.toJson())
        assertEquals("a1b2c3d4-e5f6-4789-9012-abcdef123456", roundTrip.tteDocId)
    }
}

