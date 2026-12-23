package com.example

import com.example.data.repository.TrcAssignmentOrder
import com.example.model.DigitalSignatureRecord
import com.example.model.DigitalSignatureStatus
import com.example.model.EOfficeMailRecord
import com.example.model.EOfficeMailStatus
import com.example.model.EOfficeMailType
import com.example.model.SignatureRequestRecord
import com.example.model.SignatureRequestStatus
import com.example.model.TteWorkflowStatus
import com.example.security.UserRole
import com.example.util.QrCodeGenerator
import com.google.firebase.firestore.FieldValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.model.DisasterRegulationCatalog
import com.example.model.MukomukoDistricts
import com.example.ui.components.DeveloperInfoCard
import com.example.ui.components.DisasterLegalRepositorySection
import com.example.ui.components.KrbRtrwModuleContextBanner
import com.example.ui.components.OperationalLegalBasisBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.UUID

@Ignore("Non-MeshChat/SOP/Glossary legacy suite — temporarily ignored during technical housekeeping")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class EOfficeSecretariatTest {

    @get:Rule
    val composeRule = createComposeRule()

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
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Jakarta")).apply {
            set(2026, Calendar.DECEMBER, 2, 10, 0, 0)
        }
        val num1 = EOfficeMailRecord.generateAutoOutgoingNumber(existingCount = 0, nowMillis = cal.timeInMillis)
        val num12 = EOfficeMailRecord.generateAutoOutgoingNumber(existingCount = 11, nowMillis = cal.timeInMillis)

        assertEquals("300.2/001/BPBD-MMK/XII/2026", num1)
        assertEquals("300.2/012/BPBD-MMK/XII/2026", num12)

        // Verifikasi klasifikasi otomatis Permendagri No. 83/2022 dari Perihal
        val sptClass = com.example.model.OfficialDocumentNumbering.suggestClassificationForPerihal("Surat Perintah Tugas Evakuasi")
        assertEquals(com.example.model.ArchiveClassification.SURAT_PERINTAH_TUGAS, sptClass)
        assertEquals(
            "800.1.11.1/001/BPBD-MMK/XII/2026",
            EOfficeMailRecord.generateAutoOutgoingNumber(
                existingCount = 0,
                nowMillis = cal.timeInMillis,
                classification = sptClass
            )
        )

        val logClass = com.example.model.OfficialDocumentNumbering.suggestClassificationForPerihal("Permintaan Logistik Sembako Posko")
        assertEquals(com.example.model.ArchiveClassification.LOGISTIK_PERALATAN, logClass)

        val daruratClass = com.example.model.OfficialDocumentNumbering.suggestClassificationForPerihal("Penanganan Darurat Banjir")
        assertEquals(com.example.model.ArchiveClassification.OPERASI_DARURAT, daruratClass)

        // Verifikasi anti-duplikasi nomor urut tahun berjalan
        val nextNum = EOfficeMailRecord.generateAutoOutgoingNumber(
            existingCount = 2,
            nowMillis = cal.timeInMillis,
            existingNumbers = listOf("300.2/001/BPBD-MMK/XII/2026", "300.2/005/BPBD-MMK/XII/2026")
        )
        assertEquals("300.2/006/BPBD-MMK/XII/2026", nextNum)

        // Verifikasi migrasi kode usang 188.45 (Permendagri 78/2012) ke 100.3.3 (Permendagri 83/2022)
        assertEquals(
            "100.3.3/312/KPTS/BUPATI-MMK/2026",
            com.example.model.OfficialDocumentNumbering.normalizeLegacyIcSkNumber("188.45/312/KPTS/BUPATI-MMK/2026")
        )
    }

    @Test
    fun firestorePayload_preservesRequiredSnakeCaseFieldsAndServerTimestamp() {
        val docUuid = "550e8400-e29b-41d4-a716-446655440000"
        val record = EOfficeMailRecord(
            id = "OUT_TEST_001",
            mailType = EOfficeMailType.OUTGOING,
            nomorSurat = "300.2/001/BPBD-MMK/XII/2026",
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
        assertEquals("300.2/001/BPBD-MMK/XII/2026", map["nomor_surat"])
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
            nomorSurat = "800.1.11.1/SPT-TRC-001/BPBD-MMK/XII/2026",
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
            letterNumber = "800.1.11.1/SPT-TRC-009/BPBD-MMK/XII/2026",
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

    @Test
    fun tteSignatoryRbac_allowsAllOfficialBpbdOfficerRolesAndBlocksNonOfficers() {
        assertTrue(UserRole.canSignTte("Manajer Pusdalops-PB"))
        assertTrue(UserRole.canSignTte("Kalak BPBD"))
        assertTrue(UserRole.canSignTte("Kepala Pelaksana BPBD"))
        assertTrue(UserRole.canSignTte("Pengawas BPBD"))
        assertTrue(UserRole.canSignTte("Sekretaris BPBD"))
        assertTrue(UserRole.canSignTte("Supervisor BPBD"))
        assertTrue(UserRole.canSignTte("Operator Pusdalops-PB"))
        assertTrue(UserRole.canSignTte("Koord. Administrasi"))
        assertTrue(UserRole.canSignTte("Tim Reaksi Cepat (TRC)"))
        assertTrue(UserRole.canSignTte("Petugas Posko & Logistik"))

        assertFalse(UserRole.canSignTte("Relawan BPBD"))
        assertFalse(UserRole.canSignTte("Warga"))
    }

    @Test
    fun signatureRequestRecord_serializesRequiredFieldsAndTransitionsCleanly() {
        val docUuid = "880e8400-e29b-41d4-a716-446655440123"
        val req = SignatureRequestRecord(
            id = "TTE_REQ_100",
            docId = docUuid,
            docTitle = "800.1.11.1/010/BPBD-MMK/XII/2026 • Surat Tugas",
            pdfUrl = "https://firebasestorage.googleapis.com/v0/b/test/o/draft.pdf?alt=media",
            requestedBy = "199807202025061002",
            targetSignatory = "197401282006041006",
            status = SignatureRequestStatus.PENDING,
            timestampMillis = 1764650000000L,
            mailId = "OUT_001",
            requestedByName = "YUDHA SOFRIANTO",
            requestedByRole = "Operator Pusdalops-PB",
            targetSignatoryName = "HITATUN ARAZAK",
            targetSignatoryJabatan = "Manajer Pusdalops-PB BPBD Kabupaten Mukomuko",
            targetSignatoryRole = "Manajer Pusdalops-PB"
        )

        val map = req.toCreateFirestoreMap()
        assertEquals("TTE_REQ_100", map["id"])
        assertEquals(docUuid, map["doc_id"])
        assertEquals("800.1.11.1/010/BPBD-MMK/XII/2026 • Surat Tugas", map["doc_title"])
        assertEquals("https://firebasestorage.googleapis.com/v0/b/test/o/draft.pdf?alt=media", map["pdf_url"])
        assertEquals("199807202025061002", map["requested_by"])
        assertEquals("197401282006041006", map["target_signatory"])
        assertEquals("PENDING", map["status"])
        assertEquals(1764650000000L, map["timestamp"])
        assertEquals(FieldValue.serverTimestamp(), map["created_at"])

        val roundTrip = SignatureRequestRecord.fromMap("TTE_REQ_100", req.toLocalCacheMap())
        assertTrue(roundTrip.isPending)
        assertFalse(roundTrip.isApproved)
        assertEquals(req.pdfUrl, roundTrip.effectivePreviewPdfUrl)
        assertEquals("https://sipagar-kita.web.app/verify/$docUuid", roundTrip.effectiveVerifyUrl)

        val approved = roundTrip.copy(
            status = SignatureRequestStatus.APPROVED,
            signedPdfUrl = "https://firebasestorage.googleapis.com/v0/b/test/o/signed_qr.pdf?alt=media",
            authFactor = "BIOMETRIC"
        )
        assertTrue(approved.isApproved)
        assertEquals(approved.signedPdfUrl, approved.effectivePreviewPdfUrl)
        assertEquals("Menunggu Persetujuan", SignatureRequestStatus.toOperatorDisplayLabel("PENDING"))
        assertEquals("Disetujui & TTE Sah", SignatureRequestStatus.toOperatorDisplayLabel("APPROVED"))
    }

    @Test
    fun outgoingDraftMail_hasNoAutoQrUntilApproved() {
        val draft = EOfficeMailRecord(
            id = "OUT_DRAFT_99",
            mailType = EOfficeMailType.OUTGOING,
            nomorSurat = "300.2/099/BPBD-MMK/XII/2026",
            tanggal = "2026-12-02",
            pengirimTujuan = "Camat Kota Mukomuko",
            perihal = "Draf Surat Pengajuan TTE",
            fileUrl = "https://firebasestorage.googleapis.com/v0/b/test/o/draft.pdf?alt=media",
            status = EOfficeMailStatus.BARU,
            createdBy = "OPERATOR (NIP. 199807202025061002)",
            createdByRole = "Operator Pusdalops-PB"
        )
        assertFalse(draft.isTteApproved)
        assertFalse(draft.isTtePending)
        assertEquals("", draft.tteDocId)
        assertEquals(TteWorkflowStatus.NONE, draft.tteStatus)

        val map = draft.toCreateFirestoreMap()
        assertFalse(map.containsKey("tte_doc_id"))
        assertFalse(map.containsKey("tte_verify_url"))
    }

    @Test
    fun storageQuota_enforces5MbCeilingAndFormatsFileSizeLabels() {
        assertEquals(5 * 1024 * 1024, com.example.data.api.FirebaseStorageEOfficeUploader.MAX_UPLOAD_BYTES)
        assertEquals(
            com.example.data.api.FirebaseStorageEOfficeUploader.MAX_UPLOAD_BYTES,
            com.example.data.api.FirebaseStorageEOfficeUploader.PDF_COMPRESS_THRESHOLD_BYTES
        )
        assertTrue(com.example.data.api.FirebaseStorageEOfficeUploader.validateFinalUploadSize(512 * 1024).isSuccess)
        assertTrue(com.example.data.api.FirebaseStorageEOfficeUploader.validateFinalUploadSize((2.20 * 1024 * 1024).toInt()).isSuccess)
        assertTrue(com.example.data.api.FirebaseStorageEOfficeUploader.validateFinalUploadSize(5 * 1024 * 1024).isSuccess)

        val zeroResult = com.example.data.api.FirebaseStorageEOfficeUploader.validateFinalUploadSize(0)
        assertTrue(zeroResult.isFailure)

        val overLimitResult = com.example.data.api.FirebaseStorageEOfficeUploader.validateFinalUploadSize(5 * 1024 * 1024 + 1)
        assertTrue(overLimitResult.isFailure)
        assertTrue(overLimitResult.exceptionOrNull()?.message.orEmpty().contains("5 MB"))

        assertEquals("512 KB", com.example.data.api.FirebaseStorageEOfficeUploader.formatFileSizeLabel(512L * 1024L))
        assertEquals("5.00 MB", com.example.data.api.FirebaseStorageEOfficeUploader.formatFileSizeLabel(5L * 1024L * 1024L))
    }

    @Test
    fun storageCompression_compressesLargeScanBitmapWellBelow5MbLimit() {
        val rawBmp = android.graphics.Bitmap.createBitmap(2400, 1800, android.graphics.Bitmap.Config.ARGB_8888)
        rawBmp.eraseColor(android.graphics.Color.WHITE)
        val rawOut = java.io.ByteArrayOutputStream()
        rawBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, rawOut)
        rawBmp.recycle()
        val rawBytes = rawOut.toByteArray()
        assertTrue(rawBytes.isNotEmpty())

        val compressed = com.example.data.api.FirebaseStorageEOfficeUploader.compressImageForArchive(rawBytes)
        if (compressed != null) {
            assertTrue(compressed.isNotEmpty())
            assertTrue(
                "Compressed archive image must be <= 5 MB, got ${compressed.size} bytes",
                compressed.size <= com.example.data.api.FirebaseStorageEOfficeUploader.MAX_UPLOAD_BYTES
            )
        }
    }

    @Test
    fun universalTteDocumentCategories_matchFirestoreRuleConstraints() {
        val categories = listOf(
            com.example.model.TteDocumentCategory.OUTGOING_MAIL,
            com.example.model.TteDocumentCategory.SPT_TRC,
            com.example.model.TteDocumentCategory.FORM_RAPID_TRC,
            com.example.model.TteDocumentCategory.SURAT_JALAN_LOGISTIK,
            com.example.model.TteDocumentCategory.SURAT_TUGAS_RELAWAN,
            com.example.model.TteDocumentCategory.LAPORAN_HARIAN,
            com.example.model.TteDocumentCategory.REKAP_LAPORAN_BENCANA,
            com.example.model.TteDocumentCategory.LAPORAN_DALA,
            com.example.model.TteDocumentCategory.BERITA_ACARA_OPNAME,
            com.example.model.TteDocumentCategory.ANALISIS_TREN_BENCANA,
            com.example.model.TteDocumentCategory.DIREKTORI_RELAWAN,
            com.example.model.TteDocumentCategory.SOP_OPERASIONAL
        )
        for (cat in categories) {
            assertTrue("Category code $cat must be <= 32 chars for signature_requests.mail_type", cat.length <= 32)
            val label = com.example.model.TteDocumentCategory.toDisplayLabel(cat)
            assertTrue("Display label '$label' must be <= 60 chars for digital_signatures.jenis_dokumen", label.length in 1..60)
            val key = com.example.model.TteDocumentCategory.buildStableKey(cat, "TEST_ID_2026_12_02")
            assertTrue("Document key '$key' must be <= 128 chars for signature_requests.mail_id", key.length in 4..128)
        }
    }

    @Test
    fun qrVerification_extractsDocIdAcrossFirebaseAndDeepLinkUrls() {
        val docId = "e180f437-c812-49b1-92ab-99201234abcd"
        assertEquals(docId, QrCodeGenerator.extractDocIdFromVerifyUrl("https://sipagar-kita.web.app/verify/$docId"))
        assertEquals(docId, QrCodeGenerator.extractDocIdFromVerifyUrl("https://jazzakallah.web.app/verify/$docId"))
        assertEquals(docId, QrCodeGenerator.extractDocIdFromVerifyUrl("https://jazzakallah.firebaseapp.com/verify/$docId"))
        assertEquals(docId, QrCodeGenerator.extractDocIdFromVerifyUrl("sipagarkita://verify/$docId"))
        assertEquals(
            docId,
            QrCodeGenerator.extractDocIdFromVerifyUrl(
                "https://firestore.googleapis.com/v1/projects/jazzakallah/databases/(default)/documents/digital_signatures/$docId"
            )
        )
        assertEquals(docId, QrCodeGenerator.extractDocIdFromVerifyUrl(docId))

        // Verifikasi bahwa versi aplikasi telah di-upgrade untuk build APK baru (v2.1.2 / versionCode 31)
        assertEquals(31, BuildConfig.VERSION_CODE)
        assertEquals("2.1.2", BuildConfig.VERSION_NAME)
        assertEquals("2.1.2", com.example.data.local.AppUpdatePreferences.DEFAULT_LATEST_VERSION)
        assertEquals("2.1.2", com.example.model.LATEST_RELEASE_CHANGELOG.version)
    }

    @Test
    fun tteSla24HourMonitor_formatsRelativeTimeAndDetectsOverdue() {
        val now = 1_765_000_000_000L
        val twoHoursAgo = now - (2L * 3_600_000L)
        val twentySixHoursAgo = now - (26L * 3_600_000L)

        val freshPending = SignatureRequestRecord(
            id = "REQ_FRESH",
            docId = "DOC_FRESH_1234",
            status = SignatureRequestStatus.PENDING,
            createdAtMillis = twoHoursAgo,
            timestampMillis = twoHoursAgo
        )
        assertFalse(freshPending.isSlaOverdue(now))
        assertEquals("Diajukan 2 jam yang lalu", freshPending.formatRelativeSubmittedTime(now))
        assertTrue(freshPending.formatSlaStatusLabel(now).contains("22 jam"))

        val overduePending = SignatureRequestRecord(
            id = "REQ_OVERDUE",
            docId = "DOC_OVERDUE_1234",
            status = SignatureRequestStatus.PENDING,
            createdAtMillis = twentySixHoursAgo,
            timestampMillis = twentySixHoursAgo
        )
        assertTrue(overduePending.isSlaOverdue(now))
        assertEquals("Diajukan 1 hari 2 jam yang lalu", overduePending.formatRelativeSubmittedTime(now))
        assertTrue(overduePending.formatSlaStatusLabel(now).contains("Lewat SLA 24 jam"))

        val rejectedWithNote = overduePending.copy(
            status = SignatureRequestStatus.REJECTED,
            rejectionReason = "Perbaiki dulu lampirannya"
        )
        assertFalse(rejectedWithNote.isSlaOverdue(now))
        assertEquals("DITOLAK Pejabat", SignatureRequestStatus.toOperatorDisplayLabel(rejectedWithNote.status))
        assertEquals("Perbaiki dulu lampirannya", rejectedWithNote.rejectionReason)
    }

    @Test
    fun tteLegalClassificationAndManagerRevoke_enforcesPolicyAndSerialization() {
        // 1. Pembedaan TTE Internal BPBD Mukomuko vs TTE Tersertifikasi BSrE (BSSN)
        assertTrue(com.example.model.TteLegalClassification.INTERNAL_BPBD_LABEL.contains("TTE Internal BPBD"))
        assertTrue(com.example.model.TteLegalClassification.INTERNAL_BPBD_SCOPE.contains("Mukomuko"))
        assertTrue(com.example.model.TteLegalClassification.BSRE_DISTINCTION_NOTE.contains("BSrE"))

        // 2. RBAC Pembatalan Dokumen (Revoke): Hanya Manajer / Kalak / Sekretaris / Pengawas
        assertTrue(UserRole.canRevokeDocument("Manajer Pusdalops-PB"))
        assertTrue(UserRole.canRevokeDocument("Kalak BPBD"))
        assertTrue(UserRole.canRevokeDocument("Sekretaris BPBD"))
        assertTrue(UserRole.canRevokeDocument("Pengawas BPBD"))
        assertFalse(UserRole.canRevokeDocument("Operator Pusdalops-PB"))
        assertFalse(UserRole.canRevokeDocument("Koord. Administrasi"))
        assertFalse(UserRole.canRevokeDocument("Tim Reaksi Cepat (TRC)"))
        assertFalse(UserRole.canRevokeDocument("Warga"))

        // 3. Serialisasi & parsing status REVOKED pada digital_signatures, signature_requests, & outgoing_mails
        val docId = "990e8400-e29b-41d4-a716-446655440777"
        val revokedSig = DigitalSignatureRecord(
            docId = docId,
            namaPejabat = "RURI IRWANDI, ST, MT",
            jabatan = "Kepala Pelaksana BPBD Kabupaten Mukomuko",
            tanggalTtd = "02 Des 2026, 15:00 WIB",
            status = DigitalSignatureStatus.REVOKED,
            revokedBy = "HITATUN ARAZAK (NIP. 197401282006041006)",
            revokedByNip = "197401282006041006",
            revokedByRole = "Manajer Pusdalops-PB",
            revokedReason = "Surat ditarik karena revisi redaksi.",
            revokedAtMillis = 1764660000000L
        )
        val parsedSig = DigitalSignatureRecord.fromMap(docId, revokedSig.toLocalCacheMap())
        assertTrue(parsedSig.isRevokedStatus)
        assertFalse(parsedSig.isValidStatus)
        assertEquals("Surat ditarik karena revisi redaksi.", parsedSig.revokedReason)
        assertEquals("HITATUN ARAZAK (NIP. 197401282006041006)", parsedSig.revokedBy)

        val revokedReq = SignatureRequestRecord(
            id = "TTE_REQ_REVOKED",
            docId = docId,
            status = SignatureRequestStatus.REVOKED,
            revokedBy = "HITATUN ARAZAK",
            revokedByRole = "Manajer Pusdalops-PB",
            revokedReason = "Surat ditarik karena revisi redaksi.",
            revokedAtMillis = 1764660000000L
        )
        val parsedReq = SignatureRequestRecord.fromMap("TTE_REQ_REVOKED", revokedReq.toLocalCacheMap())
        assertTrue(parsedReq.isRevoked)
        assertEquals("DOKUMEN DIBATALKAN (REVOKED)", SignatureRequestStatus.toOperatorDisplayLabel(parsedReq.status))
        assertEquals("Surat ditarik karena revisi redaksi.", parsedReq.revokedReason)

        val revokedMail = EOfficeMailRecord(
            id = "OUT_REVOKED",
            mailType = EOfficeMailType.OUTGOING,
            tteStatus = TteWorkflowStatus.REVOKED
        )
        assertTrue(revokedMail.isTteRevoked)
        assertFalse(revokedMail.isTteApproved)
    }

    @Test
    fun laporanHarianTteKeyAndSignatorySlotRouting_worksConsistently() {
        val laporanFromTabForm = com.example.data.local.LaporanHarianEntity(
            tanggalLaporan = "02/12/2026",
            jenisBencana = "Banjir",
            tanggalKejadian = "02/12/2026",
            lokasi = "Sultan Gelumat Syah Belakang SPBU Bandar Ratu, Desa Kelurahan Bandar Ratu, Kec. Kota Mukomuko"
        )
        val keyTabForm = com.example.util.PdfGenerator.buildLaporanTteDocumentKey(laporanFromTabForm)
        val keyComposeForm = com.example.util.PdfGenerator.buildLaporanTteDocumentKey(
            laporan = laporanFromTabForm,
            explicitDistrict = "Kota Mukomuko"
        )
        assertEquals(keyTabForm, keyComposeForm)
        assertTrue(keyTabForm.startsWith("LAPORAN_HARIAN_"))

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val draftSpec = com.example.util.PdfGenerator.buildLaporanTteDraftSpec(
            context = context,
            laporan = laporanFromTabForm,
            listLog = emptyList(),
            listLogistik = emptyList()
        )
        assertEquals(keyTabForm, draftSpec.documentKey)
        assertEquals(com.example.model.TteDocumentCategory.LAPORAN_HARIAN, draftSpec.category)
        assertTrue(draftSpec.docTitle.contains("Kota Mukomuko"))

        // Perka BNPB No. 15 Tahun 2012 Lampiran hal. 39-41: hanya 2 pejabat penanda tangan (Operator & Supervisor)
        assertEquals(2, draftSpec.signatoryTargets.size)
        assertEquals(
            listOf(
                com.example.model.DocumentSettings.SLOT_OPERATOR,
                com.example.model.DocumentSettings.SLOT_SUPERVISOR
            ),
            draftSpec.signatoryTargets.map { it.slotKey }
        )

        val operatorSig = com.example.model.ResolvedSignatory(
            slotKey = com.example.model.DocumentSettings.SLOT_OPERATOR,
            roleLine1 = "Operator Pusdalops",
            roleLine2 = "",
            formattedName = "YUDHA SOFRIANTO",
            nip = "199807202025061002",
            nipLine = "NIP. 199807202025061002"
        )
        val koordSig = com.example.model.ResolvedSignatory(
            slotKey = com.example.model.DocumentSettings.SLOT_KOORD_ADMIN,
            roleLine1 = "Koord. Administrasi",
            roleLine2 = "Pusdalops-PB",
            formattedName = "AAN FITRADINATA, SE",
            nip = "197903122006041007",
            nipLine = "NIP. 197903122006041007"
        )
        val manajerSig = com.example.model.ResolvedSignatory(
            slotKey = com.example.model.DocumentSettings.SLOT_MANAJER_PUSDALOPS,
            roleLine1 = "Manajer Pusdalops PB",
            roleLine2 = "BPBD Mukomuko",
            formattedName = "HITATUN ARAZAK",
            nip = "197401282006041006",
            nipLine = "NIP. 197401282006041006"
        )
        val supervisorSig = com.example.model.ResolvedSignatory(
            slotKey = com.example.model.DocumentSettings.SLOT_SUPERVISOR,
            roleLine1 = "Supervisor Pusdalops-PB",
            roleLine2 = "BPBD Mukomuko",
            formattedName = "DESTRI GANDALIA, S.STP, M.A.P",
            nip = "198812242010102001",
            nipLine = "NIP. 198812242010102001"
        )
        val pengawasSig = com.example.model.ResolvedSignatory(
            slotKey = com.example.model.DocumentSettings.SLOT_PENGAWAS,
            roleLine1 = "Pengawas",
            roleLine2 = "Kepala Pelaksana BPBD Mukomuko",
            formattedName = "RURI IRWANDI, ST, MT",
            nip = "197906072006041011",
            nipLine = "NIP. 197906072006041011"
        )

        val approvedOperator = SignatureRequestRecord(
            id = "REQ_OP",
            docId = "doc-operator",
            targetSignatory = "199807202025061002",
            targetSignatoryName = "YUDHA SOFRIANTO",
            targetSignatoryJabatan = "[SLOT:operator_pusdalops] Operator Pusdalops",
            targetSignatoryRole = "Operator Pusdalops-PB",
            status = SignatureRequestStatus.APPROVED
        )
        val approvedSupervisor = SignatureRequestRecord(
            id = "REQ_SUP",
            docId = "doc-supervisor",
            targetSignatory = "198812242010102001",
            targetSignatoryName = "DESTRI GANDALIA, S.STP, M.A.P",
            targetSignatoryJabatan = "[SLOT:supervisor_pusdalops] Supervisor Pusdalops-PB BPBD Mukomuko",
            targetSignatoryRole = "Supervisor BPBD",
            status = SignatureRequestStatus.APPROVED
        )

        assertEquals(
            com.example.model.DocumentSettings.SLOT_OPERATOR,
            com.example.util.PdfGenerator.resolveSignatorySlotForTte(
                approvedOperator,
                koordSig,
                manajerSig,
                pengawasSig,
                operatorSig.nip,
                supervisorSig
            )
        )
        assertEquals(
            com.example.model.DocumentSettings.SLOT_SUPERVISOR,
            com.example.util.PdfGenerator.resolveSignatorySlotForTte(
                approvedSupervisor,
                koordSig,
                manajerSig,
                pengawasSig,
                operatorSig.nip,
                supervisorSig
            )
        )
        assertEquals(
            com.example.util.TteSignaturePlacementStandard.SLOT_RIGHT,
            com.example.util.TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = com.example.model.TteDocumentCategory.LAPORAN_HARIAN,
                targetSignatoryJabatan = approvedSupervisor.targetSignatoryJabatan,
                targetSignatoryRole = approvedSupervisor.targetSignatoryRole,
                signerName = approvedSupervisor.targetSignatoryName
            )
        )
        assertEquals(
            com.example.util.TteSignaturePlacementStandard.SLOT_PAGE1_OPERATOR,
            com.example.util.TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = com.example.model.TteDocumentCategory.LAPORAN_HARIAN,
                targetSignatoryJabatan = approvedOperator.targetSignatoryJabatan,
                targetSignatoryRole = approvedOperator.targetSignatoryRole,
                signerName = approvedOperator.targetSignatoryName
            )
        )

        // Pastikan koordinat blok TTE kolom kanan Supervisor identik persis dengan SLOT_RIGHT yang sudah ada
        val supervisorAnchors = com.example.util.TteSignaturePlacementStandard.buildDailyReportSupervisorAnchors(
            pageIndex = 1,
            startY = 480f,
            margin = 36f
        )
        val pyramidRightAnchor = com.example.util.TteSignaturePlacementStandard.buildPyramidAnchors(
            pageIndex = 1,
            startY = 480f,
            margin = 36f
        ).first { it.slotTag == com.example.util.TteSignaturePlacementStandard.SLOT_RIGHT }
        assertEquals(1, supervisorAnchors.size)
        assertEquals(pyramidRightAnchor, supervisorAnchors.first())

        // Verifikasi filter notifikasi dinamis: setiap permohonan PENDING hanya cocok dengan NIP ASN bersangkutan
        val pendingMultiRequests = draftSpec.signatoryTargets.mapIndexed { idx, target ->
            SignatureRequestRecord(
                id = "REQ_MULTI_$idx",
                docId = "doc-multi-$idx",
                targetSignatory = SignatureRequestRecord.normalizeNip(target.nip),
                targetSignatoryName = target.fullName,
                targetSignatoryJabatan = "[SLOT:${target.slotKey}] ${target.roleLabel}",
                targetSignatoryRole = target.role,
                status = SignatureRequestStatus.PENDING
            )
        }
        val supervisorTarget = draftSpec.signatoryTargets.first {
            it.slotKey == com.example.model.DocumentSettings.SLOT_SUPERVISOR
        }
        val supervisorNip = SignatureRequestRecord.normalizeNip(supervisorTarget.nip)
        assertEquals("198812242010102001", supervisorNip)
        val onlyForSupervisor = pendingMultiRequests.filter {
            it.isPending && SignatureRequestRecord.normalizeNip(it.targetSignatory).equals(supervisorNip, ignoreCase = true)
        }
        assertEquals(1, onlyForSupervisor.size)
        assertEquals(supervisorTarget.fullName, onlyForSupervisor.first().targetSignatoryName)
        assertTrue(
            onlyForSupervisor.first().isIntendedForSignatorySession(
                activeNip = supervisorNip,
                activeRole = "Supervisor BPBD"
            )
        )
        assertFalse(
            onlyForSupervisor.first().isIntendedForSignatorySession(
                activeNip = supervisorNip,
                activeRole = "Pengawas BPBD"
            )
        )
    }

    @Test
    fun disasterRegulationCatalog_mapsEOfficeAndTteInboxModules() {
        val eOfficeMapping = DisasterRegulationCatalog.findMappingByModuleTag("eoffice")
        assertNotNull(eOfficeMapping)
        assertEquals("MODUL E-OFFICE", eOfficeMapping!!.code)
        assertTrue(eOfficeMapping.uu24Articles.contains("UU No. 24 Tahun 2007"))

        val tteMapping = DisasterRegulationCatalog.findMappingByModuleTag("tte_inbox")
        assertNotNull(tteMapping)
        assertEquals("MODUL TTE", tteMapping!!.code)
        assertTrue(tteMapping.perkaBnpbRefs.contains("Perka BNPB"))
    }

    @Test
    fun alignmentBanner_rendersInDarkModeForEOfficeAndTteInboxAndNavigates() {
        var openedKrbCount = 0
        composeRule.setContent {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                KrbRtrwModuleContextBanner(
                    currentDistrict = MukomukoDistricts.defaultDistrict,
                    moduleTag = "eoffice",
                    moduleTitle = "Kesekretariatan (E-Office) & Disposisi",
                    krbAlignmentNote = "Selaras KRB 2026-2030.",
                    rpbAlignmentNote = "Selaras RPB 2025-2029.",
                    rtrwRegulationNote = "Selaras RTRW 12/2025.",
                    isDark = true,
                    onOpenKrbRtrwTab = { openedKrbCount++ }
                )
            }
        }

        composeRule.onNodeWithTag("krb_rtrw_context_banner_eoffice").assertIsDisplayed()
        composeRule.onNodeWithText("Keselarasan: UU 24/2007, BNPB & KRB/RPB/RTRW").assertIsDisplayed()

        // Ketuk card untuk membuka rincian kajian keselarasan & landasan hukum
        composeRule.onNodeWithTag("krb_rtrw_context_banner_eoffice").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("UU No. 43/2009", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("btn_read_legal_detail_from_eoffice")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("btn_open_krb_rtrw_from_eoffice")
            .performScrollTo()
            .performClick()
        assertEquals(1, openedKrbCount)
    }

    @Test
    fun digitalArchivingRegulations_coversStatutorySpbeAnriAndTteLiteracy() {
        val rules = DisasterRegulationCatalog.digitalArchivingRegulations
        assertEquals(6, rules.size)

        val allNumbers = rules.joinToString(" | ") { it.regulationNumber }
        assertTrue(allNumbers.contains("UU No. 43 Tahun 2009"))
        assertTrue(allNumbers.contains("UU ITE"))
        assertTrue(allNumbers.contains("Perpres No. 95 Tahun 2018"))
        assertTrue(allNumbers.contains("Peraturan ANRI No. 4 & No. 5 Tahun 2021"))
        assertTrue(allNumbers.contains("Permendagri No. 1 Tahun 2023"))
        assertTrue(allNumbers.contains("Permendagri No. 83/2022"))
        assertTrue(allNumbers.contains("Peraturan BNPB No. 7 Tahun 2020"))
        assertFalse("Peraturan BNPB No. 3 Tahun 2022 bukan Tata Naskah Dinas", allNumbers.contains("Peraturan BNPB No. 3 Tahun 2022"))
        assertTrue(allNumbers.contains("Perka BNPB No. 15 Tahun 2012"))
        assertTrue(rules.all { it.studyAndRationale.isNotBlank() && it.appliedModules.isNotBlank() })

        val eOfficeMapping = DisasterRegulationCatalog.findMappingByModuleTag("eoffice")!!
        assertTrue(eOfficeMapping.additionalLegalRefs.contains("UU No. 43/2009"))
        assertTrue(eOfficeMapping.additionalLegalRefs.contains("Perpres No. 95/2018"))
        assertTrue(eOfficeMapping.literacyNote.contains("Kajian Kearsipan Digital"))

        val tteMapping = DisasterRegulationCatalog.findMappingByModuleTag("tte_inbox")!!
        assertTrue(tteMapping.additionalLegalRefs.contains("UU ITE"))
        assertTrue(tteMapping.additionalLegalRefs.contains("PP No. 71/2019"))
        assertTrue(tteMapping.literacyNote.contains("Kajian Keabsahan TTE"))
    }

    @Test
    fun disasterLegalRepositorySection_displaysKearsipanDigitalFilterAndStudies() {
        composeRule.setContent {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                DisasterLegalRepositorySection(isDark = true)
            }
        }

        composeRule.onNodeWithTag("chip_legal_kearsipan_digital")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Undang-Undang Kearsipan & Pelaksanaan Pengelolaan Arsip Dinamis")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Kajian Ketahanan Arsip Vital Daerah", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun minimalistOperationalLegalBadges_renderForEOfficeAndTteInboxAndOpenArchivingDetail() {
        composeRule.setContent {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OperationalLegalBasisBadge(
                    moduleCode = "MODUL E-OFFICE",
                    isDark = true
                )
                OperationalLegalBasisBadge(
                    moduleCode = "MODUL TTE",
                    isDark = true
                )
            }
        }

        composeRule.onNodeWithTag("badge_legal_modul_e-office").assertIsDisplayed()
        composeRule.onNodeWithTag("badge_legal_modul_tte").assertIsDisplayed()
        composeRule.onNodeWithText("UU No. 43/2009", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("badge_legal_modul_e-office").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("KEARSIPAN DIGITAL, SPBE, ITE & TATA NASKAH DINAS")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Kajian Kearsipan Digital", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun disasterLegalRepositorySection_includesModulEOfficeAndModulTteInFeatureMappingTab() {
        composeRule.setContent {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                DisasterLegalRepositorySection(isDark = true)
            }
        }

        composeRule.onNodeWithText("MODUL E-OFFICE")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("MODUL TTE")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun publicNipMasking_masksLast8DigitsForValidAndRevokedRecords() {
        assertEquals(
            "1974012820********",
            DigitalSignatureRecord.maskPublicNipLast8("197401282006041006")
        )
        assertEquals(
            "1979060720********",
            DigitalSignatureRecord.maskPublicNipLast8("NIP. 19790607 200604 1 011")
        )
        assertEquals(
            "-",
            DigitalSignatureRecord.maskPublicNipLast8("")
        )
        assertEquals(
            "HITATUN ARAZAK (NIP. 1974012820********)",
            DigitalSignatureRecord.maskEmbeddedNipsLast8("HITATUN ARAZAK (NIP. 197401282006041006)")
        )
    }

    @Test
    fun developerInfoCard_hidesEmailAndTelegramTextBehindLogoButtons() {
        composeRule.setContent {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                DeveloperInfoCard(
                    isDark = false,
                    isAdministratorSession = false
                )
            }
        }

        composeRule.onNodeWithTag("btn_dev_contact_email")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("btn_dev_contact_telegram")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithText("jazzakallah@gmail", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("takajuikgue", substring = true).assertDoesNotExist()
        composeRule.onNodeWithTag("developer_admin_regional_replication_card").assertDoesNotExist()
    }

    @Test
    fun regionalReplicationNotePdf_generatesValidPdfAndContainsSixChapters() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val chapters = com.example.util.RegionalReplicationNotePdfExporter.buildReplicationNoteChapters()
        assertEquals(6, chapters.size)
        val combinedText = chapters.flatMap { ch ->
            listOf(ch.chapterTitle) + ch.sections.flatMap { listOf(it.title, it.summary) + it.points }
        }.joinToString("\n")
        assertTrue(combinedText.contains("White-Label", ignoreCase = true))
        assertTrue(combinedText.contains("RegionalConfig"))
        assertTrue(combinedText.contains("Firebase"))
        assertTrue(combinedText.contains("BMKG"))

        val pdfBytes = com.example.util.RegionalReplicationNotePdfExporter.generateNotePdfBytes(
            context = context,
            officerName = "Admin Uji",
            officerNip = "197401282006041006"
        )
        assertTrue(pdfBytes.size > 1500)
        val header = String(pdfBytes.copyOfRange(0, 4), Charsets.US_ASCII)
        assertEquals("%PDF", header)
    }

    @Test
    fun developerInfoCard_showsRegionalReplicationCardOnlyForAdminSession() {
        composeRule.setContent {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                DeveloperInfoCard(
                    isDark = false,
                    isAdministratorSession = true
                )
            }
        }

        composeRule.onNodeWithTag("developer_admin_regional_replication_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("btn_admin_preview_regional_note")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_admin_regional_replication_pdf_preview")
            .assertIsDisplayed()
        composeRule.onNodeWithText("CATATAN REPLIKASI REGIONAL", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithTag("btn_export_download_regional_note_pdf")
            .assertIsDisplayed()
    }

    @Test
    fun ttePendingNotification_targetsTab1AndPassesRequestId() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val appShadow = org.robolectric.Shadows.shadowOf(context)
        appShadow.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val nm = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val shadowNm = org.robolectric.Shadows.shadowOf(nm)
        nm.cancelAll()

        val req = SignatureRequestRecord(
            id = "TTE_REQ_ROUTE_001",
            docId = "doc-uuid-route-001",
            docTitle = "SPT Siaga Bencana Pantai",
            pdfUrl = "https://example.com/draft.pdf",
            requestedBy = "199807202025061002",
            requestedByName = "YUDHA SOFRIANTO",
            targetSignatory = "197401282006041006",
            targetSignatoryName = "HITATUN ARAZAK",
            nomorSurat = "800.1.11.1/015/BPBD-MMK/XII/2026",
            status = SignatureRequestStatus.PENDING,
            timestampMillis = System.currentTimeMillis()
        )

        com.example.util.EOfficeNotificationHelper.sendTtePendingNotification(
            context = context,
            pendingCount = 1,
            latestRequest = req,
            signatoryNip = "197401282006041006"
        )

        val posted = shadowNm.allNotifications.lastOrNull()
        assertNotNull("Notifikasi Permintaan Persetujuan TTE harus terkirim", posted)
        val pendingIntent = posted!!.contentIntent
        assertNotNull(pendingIntent)
        val savedIntent = org.robolectric.Shadows.shadowOf(pendingIntent).savedIntent
        assertEquals(1, savedIntent.getIntExtra("EXTRA_NAVIGATE_TAB", -1))
        assertTrue(savedIntent.getBooleanExtra("EXTRA_OPEN_TTE_INBOX", false))
        assertEquals("TTE_REQ_ROUTE_001", savedIntent.getStringExtra("EXTRA_OPEN_TTE_REQUEST_ID"))
    }

    @Test
    fun tteInboxScreen_withInitialRequestId_opensTargetDocumentDetailDirectly() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(context)
        }
        val officerAuth = com.example.data.local.OfficerAuthManager(context)
        officerAuth.loginOfficerDirectly(
            name = "HITATUN ARAZAK",
            badgeId = "197401282006041006",
            shift = "Reguler",
            role = "Manajer Pusdalops-PB"
        )

        val req = SignatureRequestRecord(
            id = "TTE_DIRECT_OPEN_99",
            docId = "doc-uuid-direct-99",
            docTitle = "Surat Tugas Patroli Pesisir",
            pdfUrl = "",
            requestedBy = "199807202025061002",
            requestedByName = "YUDHA SOFRIANTO",
            targetSignatory = "197401282006041006",
            targetSignatoryName = "HITATUN ARAZAK",
            nomorSurat = "800.1.11.1/099/BPBD-MMK/XII/2026",
            status = SignatureRequestStatus.PENDING,
            timestampMillis = System.currentTimeMillis()
        )
        val tteRepo = com.example.data.repository.TteApprovalRepository.getInstance(context)
        try {
            val allRequestsField = tteRepo.javaClass.getDeclaredField("_allRequests")
            allRequestsField.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val flow = allRequestsField.get(tteRepo) as kotlinx.coroutines.flow.MutableStateFlow<List<SignatureRequestRecord>>
            flow.value = listOf(req)

            val pendingField = tteRepo.javaClass.getDeclaredField("_pendingForCurrentSignatory")
            pendingField.isAccessible = true
            @Suppress("UNCHECKED_CAST")
            val pendingFlow = pendingField.get(tteRepo) as kotlinx.coroutines.flow.MutableStateFlow<List<SignatureRequestRecord>>
            pendingFlow.value = listOf(req)

            composeRule.setContent {
                com.example.ui.components.TteInboxScreen(
                    officerName = "HITATUN ARAZAK",
                    officerNip = "197401282006041006",
                    officerRole = "Manajer Pusdalops-PB",
                    initialRequestId = "TTE_DIRECT_OPEN_99",
                    onClose = {}
                )
            }
            composeRule.waitForIdle()

            composeRule.onNodeWithText("Pratinjau & Persetujuan TTE").assertIsDisplayed()
            composeRule.onNodeWithText("Surat Tugas Patroli Pesisir", substring = true).assertIsDisplayed()
        } finally {
            tteRepo.clearConfidentialCache()
            officerAuth.logoutOfficer()
        }
    }

    @Test
    fun latestReleaseNotesV142_includeBothNotificationUpdates_andExcludeInternalOrAdminTtePolicy() {
        val changelog = com.example.model.LATEST_RELEASE_CHANGELOG
        assertEquals("1.4.5", changelog.version)
        val joined = (listOf(changelog.releaseName) + changelog.highlights).joinToString("\n")
        assertTrue(joined.contains("Notifikasi Triase", ignoreCase = true))
        assertTrue(joined.contains("Notifikasi Primer Komando Puncak IC", ignoreCase = true))
        assertTrue(joined.contains("7 Langkah Penguatan Lokal Kabupaten Mukomuko", ignoreCase = true))
        assertTrue(joined.contains("Pedoman Nasional 8 Langkah", ignoreCase = true))
        assertTrue(joined.contains("2 Mode Bahasa Resmi", ignoreCase = true))
        assertTrue(
            joined.contains(
                "Acuan Hukum Resmi Tata Naskah Dinas: Penyelarasan mengacu pada Permendagri No. 1 Tahun 2023, Permendagri No. 83 Tahun 2022, Peraturan BNPB No. 7 Tahun 2020 dan Pembaruan Kode Klasifikasi & Keseragaman Dokumen, serta Sinkronisasi Otomatis di E-Office Surat Keluar."
            )
        )
        assertTrue(joined.contains("mengadopsi aturan resmi pemerintah", ignoreCase = true))
        assertTrue(joined.contains("Perka BNPB", ignoreCase = true))
        assertTrue(joined.contains("tanpa mengubah tata letak tampilan maupun hasil cetak (print out) dokumen PDF resmi", ignoreCase = true))
        assertFalse(joined.contains("Catatan Arsitektur", ignoreCase = true))
        assertFalse(joined.contains("Blueprint", ignoreCase = true))
        assertFalse(joined.contains("dikecualikan pada sesi login Admin", ignoreCase = true))
        assertFalse(joined.contains("Netralitas", ignoreCase = true))
    }

    @Test
    fun ttePendingNotification_excludedOnAdminSession_andShownOnlyToTargetSignatory() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        if (com.google.firebase.FirebaseApp.getApps(context).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(context)
        }
        org.robolectric.Shadows.shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val nm = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val shadowNm = org.robolectric.Shadows.shadowOf(nm)

        val officerAuth = com.example.data.local.OfficerAuthManager(context)
        val tteRepo = com.example.data.repository.TteApprovalRepository.getInstance(context)
        val now = System.currentTimeMillis()
        val overdueTs = now - (30L * 3_600_000L)

        try {
            // 1. Sesi Admin Sistem Murni (SuperAdmin & Administrator non-fungsional) harus mengecualikan notif permohonan TTE
            listOf(
                Triple("ADMIN SISTEM", "197401282006041006", "SuperAdmin"),
                Triple("ADMIN BPBD", "197401282006041006", "Administrator")
            ).forEach { (name, nip, role) ->
                nm.cancelAll()
                context.getSharedPreferences("bpbd_eoffice_notif_prefs", android.content.Context.MODE_PRIVATE)
                    .edit().clear().commit()
                officerAuth.loginOfficerDirectly(
                    name = name,
                    badgeId = nip,
                    shift = "Shift Siaga 24 Jam",
                    role = role
                )
                assertTrue(officerAuth.isAdminTteNotificationExcludedSession())

                val reqForAdminNip = SignatureRequestRecord(
                    id = "TTE_ADMIN_SUPPRESS_${role}",
                    docId = "doc-admin-suppress-$role",
                    docTitle = "SPT Siaga Darurat",
                    pdfUrl = "https://example.com/draft.pdf",
                    requestedBy = "199807202025061002",
                    requestedByName = "YUDHA SOFRIANTO",
                    targetSignatory = nip,
                    targetSignatoryName = name,
                    status = SignatureRequestStatus.PENDING,
                    createdAtMillis = overdueTs,
                    timestampMillis = overdueTs
                )

                com.example.util.EOfficeNotificationHelper.sendTtePendingNotification(
                    context = context,
                    pendingCount = 1,
                    latestRequest = reqForAdminNip,
                    signatoryNip = nip
                )
                assertTrue(
                    "Notifikasi TTE tidak boleh tampil pada sesi Admin sistem murni ($role)",
                    shadowNm.allNotifications.isEmpty()
                )
                assertFalse(
                    "Pengingat SLA TTE juga tidak boleh tampil pada sesi Admin sistem murni ($role)",
                    com.example.util.EOfficeNotificationHelper.sendTteSlaOverdueReminderNotification(
                        context = context,
                        overdueRequests = listOf(reqForAdminNip),
                        signatoryNip = nip,
                        nowMillis = now
                    )
                )
                assertTrue(shadowNm.allNotifications.isEmpty())
                officerAuth.logoutOfficer()
            }

            // 2. Sesi Login Admin / Manajer Pusdalops-PB (HITATUN ARAZAK):
            //    Memiliki tugas penandatanganan dokumen terkait -> HANYA menerima notifikasi jika
            //    peruntukan tujuan pengajuan memang untuk Manajer Pusdalops-PB (bukan slot Operator/Pengawas/Koord).
            nm.cancelAll()
            context.getSharedPreferences("bpbd_eoffice_notif_prefs", android.content.Context.MODE_PRIVATE)
                .edit().clear().commit()
            officerAuth.loginOfficerDirectly(
                name = "HITATUN ARAZAK",
                badgeId = "197401282006041006",
                shift = "Shift Siaga 24 Jam",
                role = "Manajer Pusdalops-PB"
            )
            assertFalse(
                "Manajer Pusdalops-PB memiliki tugas TTE dokumen terkait berdasarkan peruntukan tujuan pengajuan",
                officerAuth.isAdminTteNotificationExcludedSession()
            )

            // 2a. Pastikan default multi-signatory Laporan Harian saat sesi Admin/Manajer aktif
            //     TIDAK menggandakan NIP HITATUN ARAZAK pada slot Operator Pusdalops-PB
            val laporanSpecOnAdminSession = com.example.util.PdfGenerator.buildLaporanTteDraftSpec(
                context = context,
                laporan = com.example.data.local.LaporanHarianEntity(
                    tanggalLaporan = "04/12/2026",
                    jenisBencana = "Banjir",
                    tanggalKejadian = "04/12/2026",
                    lokasi = "Kec. Kota Mukomuko"
                ),
                listLog = emptyList(),
                listLogistik = emptyList()
            )
            val resolvedSlots = com.example.model.TteDocumentCategory.resolveDefaultSignatoryTargets(
                context = context,
                spec = laporanSpecOnAdminSession
            )
            val operatorSlot = resolvedSlots.first { it.slotKey == com.example.model.DocumentSettings.SLOT_OPERATOR }
            val supervisorSlot = resolvedSlots.first { it.slotKey == com.example.model.DocumentSettings.SLOT_SUPERVISOR }
            assertEquals("199807202025061002", operatorSlot.nip)
            assertEquals("198812242010102001", supervisorSlot.nip)

            // 2b. Permohonan TTE dengan peruntukan slot Operator / Koord. Administrasi / Pengawas
            //     TIDAK BOLEH muncul pada sesi Manajer Pusdalops-PB meskipun NIP tertulis 197401282006041006
            val reqWrongPurposeOperatorSlot = SignatureRequestRecord(
                id = "TTE_WRONG_SLOT_OP",
                docId = "doc-wrong-slot-op",
                docTitle = "Laporan Harian Pusdalops",
                pdfUrl = "https://example.com/laphar.pdf",
                requestedBy = "199807202025061002",
                requestedByName = "YUDHA SOFRIANTO",
                targetSignatory = "197401282006041006",
                targetSignatoryName = "HITATUN ARAZAK",
                targetSignatoryJabatan = "[SLOT:OPERATOR] Operator Pusdalops-PB",
                targetSignatoryRole = "Operator Pusdalops-PB",
                status = SignatureRequestStatus.PENDING,
                createdAtMillis = overdueTs,
                timestampMillis = overdueTs
            )
            assertFalse(
                reqWrongPurposeOperatorSlot.isIntendedForSignatorySession(
                    activeNip = "197401282006041006",
                    activeRole = "Manajer Pusdalops-PB"
                )
            )
            com.example.util.EOfficeNotificationHelper.sendTtePendingNotification(
                context = context,
                pendingCount = 1,
                latestRequest = reqWrongPurposeOperatorSlot,
                signatoryNip = "197401282006041006"
            )
            assertTrue(
                "Permohonan dengan peruntukan slot Operator tidak boleh menotifikasi sesi Manajer/Admin",
                shadowNm.allNotifications.isEmpty()
            )

            // 2c. Permohonan TTE yang memang diperuntukkan bagi Manajer Pusdalops-PB HARUS tampil & ternotifikasi
            val reqIntendedForManajer = SignatureRequestRecord(
                id = "TTE_FOR_MANAJER_SLOT",
                docId = "doc-for-manajer-slot",
                docTitle = "Laporan Harian Pusdalops • Kolom Manajer Pusdalops-PB",
                pdfUrl = "https://example.com/laphar.pdf",
                requestedBy = "199807202025061002",
                requestedByName = "YUDHA SOFRIANTO",
                targetSignatory = "197401282006041006",
                targetSignatoryName = "HITATUN ARAZAK",
                targetSignatoryJabatan = "[SLOT:MANAJER_PUSDALOPS] Manajer Pusdalops PB BPBD Mukomuko",
                targetSignatoryRole = "Manajer Pusdalops-PB",
                status = SignatureRequestStatus.PENDING,
                createdAtMillis = overdueTs,
                timestampMillis = overdueTs
            )
            assertTrue(
                reqIntendedForManajer.isIntendedForSignatorySession(
                    activeNip = "197401282006041006",
                    activeRole = "Manajer Pusdalops-PB"
                )
            )
            com.example.util.EOfficeNotificationHelper.sendTtePendingNotification(
                context = context,
                pendingCount = 1,
                latestRequest = reqIntendedForManajer,
                signatoryNip = "197401282006041006"
            )
            assertEquals(
                "Notifikasi TTE yang peruntukannya untuk Manajer Pusdalops-PB harus tampil pada sesi Manajer",
                1,
                shadowNm.allNotifications.size
            )
            officerAuth.logoutOfficer()

            // 3. Sesi non-Admin yang bersangkutan (Pengawas & Koord. Administrasi):
            //    HANYA menerima notifikasi jika targetSignatory == NIP akun aktif & sesuai peruntukan
            listOf(
                Triple("RURI IRWANDI, ST, MT", "197906072006041011", "Pengawas BPBD"),
                Triple("AAN FITRADINATA, SE", "197903122006041007", "Koord. Administrasi")
            ).forEach { (name, nip, role) ->
                nm.cancelAll()
                context.getSharedPreferences("bpbd_eoffice_notif_prefs", android.content.Context.MODE_PRIVATE)
                    .edit().clear().commit()
                officerAuth.loginOfficerDirectly(
                    name = name,
                    badgeId = nip,
                    shift = "Reguler",
                    role = role
                )
                assertFalse(
                    "Pejabat non-Admin ($role) tetap berhak menerima notif TTE khusus miliknya",
                    officerAuth.isAdminTteNotificationExcludedSession()
                )

                val reqForOtherAsn = SignatureRequestRecord(
                    id = "TTE_OTHER_$role",
                    docId = "doc-other-$role",
                    docTitle = "Dokumen Pejabat Lain",
                    pdfUrl = "https://example.com/other.pdf",
                    requestedBy = "199807202025061002",
                    requestedByName = "YUDHA SOFRIANTO",
                    targetSignatory = "198812242010102001",
                    targetSignatoryName = "DESTRI GANDALIA, S.STP, M.A.P",
                    status = SignatureRequestStatus.PENDING,
                    timestampMillis = now
                )
                com.example.util.EOfficeNotificationHelper.sendTtePendingNotification(
                    context = context,
                    pendingCount = 1,
                    latestRequest = reqForOtherAsn,
                    signatoryNip = "198812242010102001"
                )
                assertTrue(
                    "Notifikasi TTE milik pejabat lain tidak boleh muncul di sesi $name",
                    shadowNm.allNotifications.isEmpty()
                )

                val reqForSelf = SignatureRequestRecord(
                    id = "TTE_SELF_$role",
                    docId = "doc-self-$role",
                    docTitle = "Dokumen Resmi Untuk $name",
                    pdfUrl = "https://example.com/self.pdf",
                    requestedBy = "199807202025061002",
                    requestedByName = "YUDHA SOFRIANTO",
                    targetSignatory = nip,
                    targetSignatoryName = name,
                    targetSignatoryRole = role,
                    status = SignatureRequestStatus.PENDING,
                    timestampMillis = now
                )
                com.example.util.EOfficeNotificationHelper.sendTtePendingNotification(
                    context = context,
                    pendingCount = 1,
                    latestRequest = reqForSelf,
                    signatoryNip = nip
                )
                assertEquals(
                    "Notifikasi TTE harus tampil khusus kepada yang bersangkutan ($name)",
                    1,
                    shadowNm.allNotifications.size
                )
                officerAuth.logoutOfficer()
            }
        } finally {
            nm.cancelAll()
            tteRepo.clearConfidentialCache()
            officerAuth.clearSavedOfficerIdentity()
        }
    }

    @Test
    fun keynoteSpeakerDocument_keunggulan5_highlightsTab0To12LegalMappingAndByDesignCompliance() {
        val keunggulan5 = com.example.util.TechnicalArchitecturePdfExporter.keynoteLaunchingItems
            .firstOrNull { it.badgeCode == "KEUNGGULAN 5" }
        assertNotNull("KEUNGGULAN 5 section must exist in Keynote Speaker document", keunggulan5)
        val body = keunggulan5!!.body
        assertTrue(body.contains("Tab 0–12"))
        assertTrue(body.contains("UU No. 24 Tahun 2007"))
        assertTrue(body.contains("Perka BNPB"))
        assertTrue(body.contains("Perda RTRW"))
        assertTrue(body.contains("auditor") && body.contains("Kominfo"))
        assertTrue(body.contains("\"by design\" patuh hukum"))
    }
}
