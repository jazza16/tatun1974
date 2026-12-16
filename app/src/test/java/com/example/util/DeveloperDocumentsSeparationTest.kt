package com.example.util

import com.example.model.SignatureRequestRecord
import com.example.model.TteDocumentCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeveloperDocumentsSeparationTest {

    @Test
    fun `tte categories and display labels satisfy firestore rule length bounds`() {
        val categories = listOf(
            TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
            TteDocumentCategory.SOP_OPERASIONAL,
            TteDocumentCategory.PROPOSAL_KERJASAMA_DEV,
            TteDocumentCategory.NASKAH_PRESENTASI_DEV
        )

        categories.forEach { cat ->
            assertTrue("Category '$cat' exceeds 32 chars", cat.length <= 32)
            val label = TteDocumentCategory.toDisplayLabel(cat)
            assertTrue("Label '$label' exceeds 60 chars", label.length <= 60)
            assertTrue("Label '$label' should reference Arsitek Sistem", label.contains("Arsitek Sistem"))
            val stableKey = TteDocumentCategory.buildStableKey(cat, "SAMPLE_KEY_01")
            assertTrue("Stable key '$stableKey' exceeds 128 chars", stableKey.length <= 128)
        }
    }

    @Test
    fun `isDeveloperDocumentKey separates 5 dev docs from official BPBD dinas docs`() {
        val devPairs = listOf(
            TteDocumentCategory.buildStableKey(
                TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                "DOK_TEKNIS_ALUR_SIPAGAR"
            ) to TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
            TteDocumentCategory.buildStableKey(
                TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
                "KEYNOTE_LAUNCHING_SIPAGAR"
            ) to TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI,
            TteDocumentCategory.buildStableKey(
                TteDocumentCategory.SOP_OPERASIONAL,
                "BPBD_MUKOMUKO_V1"
            ) to TteDocumentCategory.SOP_OPERASIONAL,
            TteDocumentCategory.buildStableKey(
                TteDocumentCategory.PROPOSAL_KERJASAMA_DEV,
                "PROPOSAL_KERJASAMA_MANDIRI_SIPAGAR"
            ) to TteDocumentCategory.PROPOSAL_KERJASAMA_DEV,
            TteDocumentCategory.buildStableKey(
                TteDocumentCategory.NASKAH_PRESENTASI_DEV,
                "NASKAH_PRESENTASI_PIMPINAN_SIPAGAR"
            ) to TteDocumentCategory.NASKAH_PRESENTASI_DEV
        )

        devPairs.forEach { (key, cat) ->
            assertTrue(
                "Expected developer document for key=$key cat=$cat",
                TteDocumentCategory.isDeveloperDocumentKey(key, cat)
            )
        }

        val dinasPairs = listOf(
            TteDocumentCategory.buildStableKey(TteDocumentCategory.SPT_TRC, "SPT_001") to TteDocumentCategory.SPT_TRC,
            TteDocumentCategory.buildStableKey(TteDocumentCategory.LAPORAN_HARIAN, "LH_001") to TteDocumentCategory.LAPORAN_HARIAN,
            TteDocumentCategory.buildStableKey(TteDocumentCategory.OUTGOING_MAIL, "OUT_001") to TteDocumentCategory.OUTGOING_MAIL,
            TteDocumentCategory.buildStableKey(TteDocumentCategory.SURAT_JALAN_LOGISTIK, "SJ_001") to TteDocumentCategory.SURAT_JALAN_LOGISTIK,
            TteDocumentCategory.buildStableKey(TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI, "DOKUMEN_HUKUM_LITERASI") to TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI
        )

        dinasPairs.forEach { (key, cat) ->
            assertFalse(
                "Official BPBD doc key=$key cat=$cat must NOT be treated as developer doc",
                TteDocumentCategory.isDeveloperDocumentKey(key, cat)
            )
        }
    }

    @Test
    fun `developer signature box renders ARSITEK SISTEM without Manajer Pusdalops or ASN NIP`() {
        val draftState = ReportExporter.resolveDeveloperDocumentSignatureBoxState(approvedTte = null)
        assertEquals("Ditandatangani Oleh: ARSITEK SISTEM", draftState.headerText)
        assertEquals(TteDocumentCategory.DEVELOPER_PERSONAL_NAME, draftState.primaryText)
        assertEquals(TteDocumentCategory.DEVELOPER_IDENTITY_SUB, draftState.secondaryText)
        assertFalse(draftState.headerText.contains("Manajer Pusdalops", ignoreCase = true))
        assertFalse(draftState.secondaryText.contains("NIP.", ignoreCase = true))

        val approvedRecord = SignatureRequestRecord(
            id = "req_dev_1",
            docId = "doc_dev_1",
            docTitle = "Proposal Kerja Sama Mandiri",
            status = com.example.model.SignatureRequestStatus.APPROVED,
            targetSignatory = "197401282006041006",
            targetSignatoryName = "HITATUN ARAZAK",
            targetSignatoryJabatan = TteDocumentCategory.DEVELOPER_JABATAN_LABEL,
            targetSignatoryRole = "ARSITEK SISTEM"
        )
        assertTrue(
            approvedRecord.isIntendedForSignatorySession(
                activeNip = "197401282006041006",
                activeRole = "Manajer Pusdalops-PB"
            )
        )
        val approvedState = ReportExporter.resolveDeveloperDocumentSignatureBoxState(approvedTte = approvedRecord)
        assertEquals("Ditandatangani Oleh: ARSITEK SISTEM", approvedState.headerText)
        assertEquals("HITATUN ARAZAK", approvedState.primaryText)
        assertEquals(approvedRecord, approvedState.approvedTte)
    }

    @Test
    fun `doc 1 to 5 metadata and chapters separate personal Dev initiative from Dinas BPBD`() {
        // Doc 1 & 2 reference numbers use DEV-ARST, not BPBD-MMK agency numbering
        assertTrue(TechnicalArchitecturePdfExporter.DEV_TECH_DOCUMENT_NUMBER.startsWith("DEV-ARST/"))
        assertTrue(TechnicalArchitecturePdfExporter.DEV_KEYNOTE_DOCUMENT_NUMBER.startsWith("DEV-ARST/"))
        assertFalse(TechnicalArchitecturePdfExporter.DEV_TECH_DOCUMENT_NUMBER.contains("BPBD-MMK"))
        assertFalse(TechnicalArchitecturePdfExporter.DEV_KEYNOTE_DOCUMENT_NUMBER.contains("BPBD-MMK"))

        val techText = TechnicalArchitecturePdfExporter.warRoomFeatures.joinToString("\n") { it.body }
        assertTrue(techText.contains("berdasarkan hasil kaji cepat TRC, melalui Kalaksa BPBD (Bupati, Dandim, Kapolres, atau Kalaksa BPBD)"))
        assertFalse(techText.contains("atas usulan Kalaksa BPBD"))

        val keynoteText = TechnicalArchitecturePdfExporter.keynoteLaunchingItems.joinToString("\n") { it.body }
        assertTrue(keynoteText.contains("berdasarkan hasil kaji cepat TRC, melalui Kalaksa BPBD (Bupati, Dandim, Kapolres, atau Kalaksa BPBD)"))
        assertFalse(keynoteText.contains("atas usulan Kalaksa BPBD"))

        // Doc 3 SOP
        assertTrue(SopOperasionalSipagarPdfExporter.DOCUMENT_NUMBER.startsWith("DEV-ARST/"))
        assertTrue(SopOperasionalSipagarPdfExporter.DOCUMENT_SUBTITLE.contains("ARSITEK SISTEM"))
        assertFalse(SopOperasionalSipagarPdfExporter.DOCUMENT_NUMBER.contains("BPBD-MMK"))
        val sopText = SopOperasionalSipagarPdfExporter.buildOfficialSopChapters().flatMap { ch ->
            ch.sections.flatMap { sub -> listOf(sub.title, sub.summary) + sub.details }
        }.joinToString("\n")
        assertTrue(sopText.contains("berdasarkan hasil kaji cepat TRC, melalui Kalaksa BPBD (Bupati, Dandim, Kapolres, atau Kalaksa BPBD)"))
        assertFalse(sopText.contains("Kalaksa BPBD hanya mengusulkan"))

        // Doc 4 Proposal Penawaran Kerja Sama Mandiri & Catatan Replikasi (preserving 6 chapters & core tokens)
        assertTrue(RegionalReplicationNotePdfExporter.DOCUMENT_TITLE.contains("PROPOSAL PENAWARAN KERJA SAMA MANDIRI"))
        assertTrue(RegionalReplicationNotePdfExporter.DOCUMENT_SUBTITLE.contains("ARSITEK SISTEM"))
        assertTrue(RegionalReplicationNotePdfExporter.DOCUMENT_NUMBER.startsWith("DEV-ARST/PROP-004"))
        assertFalse(RegionalReplicationNotePdfExporter.DOCUMENT_NUMBER.contains("BPBD-MMK"))

        val chapters = RegionalReplicationNotePdfExporter.buildReplicationNoteChapters()
        assertEquals(6, chapters.size)
        val chapterText = chapters.flatMap { ch ->
            listOf(ch.chapterTitle) + ch.sections.flatMap { listOf(it.title, it.summary) + it.points }
        }.joinToString("\n")
        assertTrue(chapterText.contains("White-Label", ignoreCase = true))
        assertTrue(chapterText.contains("RegionalConfig"))
        assertTrue(chapterText.contains("Firebase"))
        assertTrue(chapterText.contains("BMKG"))
        assertTrue(chapterText.contains("Proposal Penawaran Kerja Sama Mandiri", ignoreCase = true))
        assertTrue(chapterText.contains("Kepentingan Developer", ignoreCase = true))
        assertFalse(chapterText.contains("S.Kom", ignoreCase = true))

        // Doc 5 Executive Summary Presentation
        assertTrue(ExecutiveSummaryPresentationPdfExporter.DOCUMENT_NUMBER.startsWith("DEV-ARST/PRES-005"))
        assertTrue(ExecutiveSummaryPresentationPdfExporter.DOCUMENT_UNIT.contains("ARSITEK SISTEM"))
        assertFalse(ExecutiveSummaryPresentationPdfExporter.DOCUMENT_NUMBER.contains("BPBD-MMK"))
        val execText = ExecutiveSummaryPresentationPdfExporter.buildExecutiveSections().joinToString("\n") { sec ->
            "${sec.numberTitle} ${sec.leadParagraph.orEmpty()} ${sec.closingQuote.orEmpty()} " +
                sec.points.joinToString("\n") { "${it.label} ${it.description}" }
        }
        assertTrue(execText.contains("ARSITEK SISTEM"))
        assertTrue(execText.contains("Pemisahan Peran Dev vs Dinas"))
        assertTrue(execText.contains("berdasarkan hasil kaji cepat TRC, melalui Kalaksa BPBD (Bupati, Dandim, Kapolres, atau Kalaksa)"))
        assertFalse(execText.contains("atas usulan Kalaksa BPBD"))
        assertFalse(execText.contains("CHOIRUL HUDA, Dandim"))
    }
}
