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

    @Test
    fun `blank state has no dummy data and Opsi 1 toggles ICS SKPDB conditionally`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val blankAssessment = TrcRapidAssessmentState()
        assertFalse("Default Rapid TRC harus Pra-Penetapan (isSkpdbActive = false)", blankAssessment.isSkpdbActive)
        assertEquals("", blankAssessment.disasterType)
        assertEquals("", blankAssessment.alertLevel)
        assertEquals("", blankAssessment.district)
        assertEquals("", blankAssessment.villageLocation)
        assertEquals("", blankAssessment.coordinates)
        assertEquals("", blankAssessment.occurrenceTimeWib)
        assertEquals("", blankAssessment.weatherCondition)
        assertEquals("", blankAssessment.accessStatus)
        assertEquals(0, blankAssessment.affectedFamilies)
        assertEquals(0, blankAssessment.affectedPopulation)
        assertEquals(0, blankAssessment.totalEvacuees)
        assertEquals(0, blankAssessment.totalHousesDamaged)
        assertEquals(0L, blankAssessment.estimatedLossIdr)
        assertFalse(blankAssessment.poskoActivated)
        assertTrue(blankAssessment.disruptedServices.isEmpty())
        assertTrue(blankAssessment.crossSectorPartners.isEmpty())
        assertTrue(blankAssessment.urgentNeeds.isEmpty())

        val staleCommand = IncidentCommandRecord(
            id = "CMD-OLD",
            incidentName = "Arsip Lama",
            location = "Kab. Mukomuko",
            status = "Kondusif",
            icName = "CHOIRUL HUDA",
            poskoUtamaName = "Pos Komando Utama",
            skSkpdbNumber = "300.2.6/001-SKPDB/BUPATI-MMK/XII/2026"
        )

        val preDecreeSummary = TrcRapidAssessmentPdfExporter.buildPlainTextSummary(
            assessment = blankAssessment,
            commandRecord = staleCommand,
            officerName = "",
            officerNip = ""
        )
        assertTrue(preDecreeSummary.contains("Belum Dibentuk (Pra-Penetapan", ignoreCase = true))
        assertFalse(
            "Mode Pra-Penetapan tidak boleh membocorkan nama IC lama",
            preDecreeSummary.contains("CHOIRUL HUDA", ignoreCase = true)
        )
        assertFalse(
            "Mode Pra-Penetapan tidak boleh membocorkan nomor SK SKPDB lama",
            preDecreeSummary.contains("300.2.6/001-SKPDB", ignoreCase = true)
        )

        val blankPdfBytes = TrcRapidAssessmentPdfExporter.buildRapidAssessmentPdfBytes(
            context = context,
            assessment = blankAssessment,
            commandRecord = staleCommand,
            officerName = "",
            officerNip = "",
            officerRole = ""
        )
        val blankHeader = blankPdfBytes.take(8).toByteArray().toString(Charsets.US_ASCII)
        assertTrue("PDF blank state tetap harus valid %PDF-", blankHeader.startsWith("%PDF-"))

        val activeAssessment = blankAssessment.copy(
            isSkpdbActive = true,
            disasterType = "Tanah Longsor",
            district = "Ipuh",
            chronologyAndCause = "Hujan deras memicu longsoran tebing jalan",
            affectedFamilies = 12,
            affectedPopulation = 45,
            evacuationLocations = "Balai Desa Ipuh",
            worshipAndOtherPublicUnits = 1,
            secondaryHazardRisk = "Potensi longsor susulan saat hujan malam",
            suggestedDurationDays = 7
        )
        val activeSummary = TrcRapidAssessmentPdfExporter.buildPlainTextSummary(
            assessment = activeAssessment,
            commandRecord = staleCommand,
            officerName = "KETUA TRC",
            officerNip = "TRC-01"
        )
        assertTrue(activeSummary.contains("SKPDB AKTIF", ignoreCase = true))
        assertTrue(activeSummary.contains("CHOIRUL HUDA", ignoreCase = true))
        assertTrue(activeSummary.contains("300.2.6/001-SKPDB", ignoreCase = true))
        assertTrue(activeSummary.contains("Hujan deras memicu longsoran tebing jalan"))
        assertTrue(activeSummary.contains("12 KK / 45 Jiwa"))
        assertTrue(activeSummary.contains("Balai Desa Ipuh"))
        assertTrue(activeSummary.contains("Ibadah/Lainnya 1"))
        assertTrue(activeSummary.contains("Potensi longsor susulan saat hujan malam"))
        assertTrue(activeSummary.contains("7 hari"))
    }

    @Test
    fun `multi-district selection and dynamic disaster effects serialize and format cleanly`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val all15 = listOf(
            "Kota Mukomuko", "XIV Koto", "Lubuk Pinang", "Air Manjuto", "V Koto",
            "Teramang Jaya", "Pondok Suguh", "Sungai Rumbai", "Ipuh", "Air Rami",
            "Malin Deman", "Penarik", "Terunjam", "Selagan Raya", "Air Dikit"
        )

        val single = TrcRapidAssessmentState(districts = listOf("Ipuh"))
        assertEquals("Kecamatan Ipuh", single.formattedDistrictsLabel(totalCatalogCount = 15))

        val multi = TrcRapidAssessmentState(
            disasterType = "Banjir / Banjir Bandang",
            districts = listOf("Ipuh", "Malin Deman", "Air Rami"),
            disasterEffects = listOf("Terendam", "Terdampak", "Mengungsi", "Listrik & Komunikasi Padam"),
            disasterEffectsOther = "Tanggul sungai retak",
            floodWaterDepthCm = 85
        )
        assertEquals(
            "Kecamatan Ipuh, Malin Deman, dan Air Rami (3 Kecamatan)",
            multi.formattedDistrictsLabel(totalCatalogCount = 15)
        )
        assertEquals("Ipuh, Malin Deman, Air Rami", multi.formattedDistrictsCompact())
        assertTrue(multi.formattedEffectsSummary().contains("Terendam"))
        assertTrue(multi.formattedEffectsSummary().contains("Tinggi Genangan/TMA: 85 cm"))
        assertTrue(multi.formattedEffectsSummary().contains("Tanggul sungai retak"))

        val roundTripped = TrcRapidAssessmentState.fromJson(multi.toJson())
        assertEquals(listOf("Ipuh", "Malin Deman", "Air Rami"), roundTripped.districts)
        assertEquals("Ipuh, Malin Deman, Air Rami", roundTripped.district)
        assertEquals(85, roundTripped.floodWaterDepthCm)
        assertEquals(4, roundTripped.disasterEffects.size)
        assertEquals("Tanggul sungai retak", roundTripped.disasterEffectsOther)

        val allDistrictsState = TrcRapidAssessmentState(districts = all15)
        assertEquals(
            "Seluruh Wilayah Kabupaten Mukomuko (15 Kecamatan)",
            allDistrictsState.formattedDistrictsLabel(totalCatalogCount = 15)
        )

        // Legacy JSON containing only comma-separated `district` parses cleanly into `districts`
        val legacyJson = multi.toJson().apply { remove("districts") }
        val fromLegacy = TrcRapidAssessmentState.fromJson(legacyJson)
        assertEquals(listOf("Ipuh", "Malin Deman", "Air Rami"), fromLegacy.districts)

        val summary = TrcRapidAssessmentPdfExporter.buildPlainTextSummary(
            assessment = multi,
            commandRecord = IncidentCommandRecord(
                id = "CMD-02",
                incidentName = "Banjir Lintas Kecamatan",
                location = "Kab. Mukomuko",
                status = "Kondusif",
                icName = "CHOIRUL HUDA",
                poskoUtamaName = "Posko Utama",
                skSkpdbNumber = "SK-1"
            ),
            officerName = "KETUA TRC",
            officerNip = "TRC-01"
        )
        assertTrue(summary.contains("Kecamatan Ipuh, Malin Deman, dan Air Rami (3 Kecamatan)"))
        assertTrue(summary.contains("Tinggi Genangan/TMA: 85 cm"))
        assertTrue(summary.contains("Akibat / Efek"))
        assertTrue(summary.contains("Tanggul sungai retak"))

        val pdfBytes = TrcRapidAssessmentPdfExporter.buildRapidAssessmentPdfBytes(
            context = context,
            assessment = multi,
            commandRecord = IncidentCommandRecord(
                id = "CMD-02",
                incidentName = "Banjir Lintas Kecamatan",
                location = "Kab. Mukomuko",
                status = "Kondusif",
                icName = "CHOIRUL HUDA",
                poskoUtamaName = "Posko Utama",
                skSkpdbNumber = "SK-1"
            ),
            officerName = "KETUA TRC",
            officerNip = "TRC-01",
            officerRole = "Ketua TRC"
        )
        assertTrue(pdfBytes.take(8).toByteArray().toString(Charsets.US_ASCII).startsWith("%PDF-"))

        // Verify all 7 hazards including Kekeringan have tailored effects
        assertEquals(7, com.example.data.repository.TrcStandards.HYDROMETEORO_HAZARDS.size)
        com.example.data.repository.TrcStandards.HYDROMETEORO_HAZARDS.forEach { hazard ->
            val effects = com.example.data.repository.TrcStandards.disasterEffectsForHazard(hazard)
            assertTrue("Hazard $hazard wajib memiliki daftar akibat spesifik", effects.size >= 5)
        }
        assertTrue(
            com.example.data.repository.TrcStandards
                .disasterEffectsForHazard("Kekeringan / Krisis Air Bersih")
                .contains("Krisis Air Bersih / Minum")
        )
    }
}
