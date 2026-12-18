package com.example.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.TrcRapidAssessmentState
import com.example.model.TteDocumentCategory
import com.example.model.UrgentNeedCategory
import com.example.model.UrgentNeedItem
import com.example.model.UrgentNeedStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrcRapidAssessmentPdfExporterTest {

    @Test
    fun `buildRapidAssessmentPdfBytes and file export generate valid PDF for Bupati emergency status evidence`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val assessment = TrcRapidAssessmentState(
            incidentCode = "TRC-MMK-2026-09",
            disasterType = "Banjir / Banjir Bandang",
            alertLevel = "TANGGAP DARURAT",
            district = "Teramang Jaya",
            villageLocation = "Desa Pasar Bantal & Sungai Ipuh",
            coordinates = "-2.7012, 101.2940",
            occurrenceTimeWib = "18 Des 2026, 19:30 WIB",
            weatherCondition = "Hujan Lebat",
            accessStatus = "Terputus Total (Butuh Alat Berat / Perahu LCR)",
            dead = 0,
            missing = 1,
            heavyInjured = 3,
            lightInjured = 12,
            totalEvacuees = 240,
            lansia = 30,
            ibuHamil = 8,
            balita = 42,
            disabilitas = 4,
            houseHeavy = 15,
            houseModerate = 28,
            houseLight = 54,
            schoolUnits = 2,
            puskesmasUnits = 1,
            roadMeters = 450,
            bridgeUnits = 1,
            estimatedLossIdr = 3_200_000_000L,
            disruptedServices = listOf("Listrik (PLN)", "Air Bersih / PDAM", "Akses Jalan & Jembatan Utama"),
            urgentNeeds = listOf(
                UrgentNeedItem(
                    category = UrgentNeedCategory.LOGISTIK,
                    quantity = 200,
                    unit = "Paket",
                    status = UrgentNeedStatus.MENDESAK,
                    notes = "Paket sembako darurat & air minum"
                ),
                UrgentNeedItem(
                    category = UrgentNeedCategory.TENDA,
                    quantity = 6,
                    unit = "Unit",
                    status = UrgentNeedStatus.MENDESAK,
                    notes = "Tenda pengungsi keluarga"
                )
            ),
            recommendationToKalaksa = "Merekomendasikan Bupati Mukomuko menetapkan Status Tanggap Darurat Bencana selama 14 hari.",
            leadOfficerName = "KOMANDAN REGU TRC-01",
            leadOfficerNip = "TRC-MMK-001"
        )
        val commandRecord = IncidentCommandRecord(
            id = "CMD-01",
            incidentName = "Banjir Bandang Teramang Jaya",
            location = "Kec. Teramang Jaya, Kab. Mukomuko",
            status = "Tanggap Darurat",
            icName = "CHOIRUL HUDA",
            poskoUtamaName = "Posko Utama Pusdalops Mukomuko",
            skSkpdbNumber = "300.2.6/001-SKPDB/BUPATI-MMK/XII/2026"
        )

        val pdfBytes = TrcRapidAssessmentPdfExporter.buildRapidAssessmentPdfBytes(
            context = context,
            assessment = assessment,
            commandRecord = commandRecord,
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        val header = pdfBytes.take(8).toByteArray().toString(Charsets.US_ASCII)
        assertTrue("Output PDF wajib diawali header %PDF-", header.startsWith("%PDF-"))

        val anchors = TteSignaturePlacementStandard.extractAnchorsFromPdfBytes(pdfBytes)
        assertEquals("Form Rapid wajib menyematkan 1 jangkar slot TTE standar kanan", 1, anchors.size)
        assertEquals(TteSignaturePlacementStandard.SLOT_RIGHT_STANDARD, anchors.first().slotTag)
        assertEquals(
            TteSignaturePlacementStandard.SLOT_RIGHT_STANDARD,
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = TteDocumentCategory.FORM_RAPID_TRC,
                targetSignatoryJabatan = TteDocumentCategory.KETUA_TRC_JABATAN_LABEL,
                targetSignatoryRole = TteDocumentCategory.KETUA_TRC_JABATAN_LABEL
            )
        )

        val outFile = TrcRapidAssessmentPdfExporter.generateAndShareRapidAssessmentPdf(
            context = context,
            assessment = assessment,
            commandRecord = commandRecord,
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB",
            launchShareIntent = false
        )
        assertTrue("Berkas PDF Form Rapid wajib terbuat di filesDir", outFile.exists() && outFile.length() > 0L)

        val summary = TrcRapidAssessmentPdfExporter.buildPlainTextSummary(
            assessment = assessment,
            commandRecord = commandRecord,
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        val pengesahanSection = summary.substringAfter("V. PENGESAHAN")
        assertTrue(summary.contains("FORM RAPID TRC", ignoreCase = true))
        assertTrue(summary.contains("Bupati Mukomuko", ignoreCase = true))
        assertTrue(summary.contains("Teramang Jaya", ignoreCase = true))
        assertTrue(summary.contains("300.2.6/", ignoreCase = true))
        assertTrue(
            "Kolom TTE Form Rapid wajib mencantumkan Ketua TRC BPBD Kabupaten Mukomuko",
            pengesahanSection.contains("Ketua TRC BPBD Kabupaten Mukomuko")
        )
        assertTrue(pengesahanSection.contains("KOMANDAN REGU TRC-01"))
        assertFalse(
            "Kolom TTE Form Rapid tidak boleh mencantumkan Kalaksa BPBD atau ASN Tier 1/2/3",
            pengesahanSection.contains("Kalaksa BPBD", ignoreCase = true) ||
                pengesahanSection.contains("Manajer Pusdalops", ignoreCase = true) ||
                pengesahanSection.contains("Kepala Pelaksana BPBD", ignoreCase = true)
        )
    }
}
