package com.example.util

import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.TrcRapidAssessmentState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisasterStatusStatementDraftTest {

    @Test
    fun `fromSources populates Kabupaten Mukomuko CHOIRUL HUDA and TRC assessment impact`() {
        val command = IncidentCommandRecord(
            incidentName = "Banjir Bandang Sungai Air Majunto",
            location = "Kec. Air Manjunto",
            status = IncidentCommandRecord.STATUS_TANGGAP_DARURAT,
            skpdbActivatedAt = "2026-12-10",
            skSkpdbActiveDurationDays = 14
        )
        val assessment = TrcRapidAssessmentState(
            disasterType = "Banjir / Banjir Bandang",
            district = "Air Manjunto",
            villageLocation = "Desa Pondok Makmur",
            occurrenceTimeWib = "10 Desember 2026, 04:30 WIB",
            alertLevel = "TANGGAP DARURAT",
            dead = 0,
            missing = 1,
            heavyInjured = 2,
            totalEvacuees = 85,
            houseHeavy = 4,
            houseModerate = 10,
            houseLight = 20,
            schoolUnits = 1,
            bridgeUnits = 1
        )

        val draft = DisasterStatusStatementDraft.fromSources(command, assessment)

        assertEquals("Kabupaten Mukomuko", draft.regionName)
        assertEquals("Bupati Mukomuko", draft.headOfRegionTitle)
        assertEquals("CHOIRUL HUDA", draft.normalizedSignerName)
        assertEquals("Tanggap Darurat", draft.statusType)
        assertEquals("2026-12-10", draft.startDateIso)
        assertEquals("2026-12-23", draft.endDateIso)
        assertEquals(14, draft.durationDays)
        assertEquals(1, draft.incidentRows.size)

        val row = draft.incidentRows.first()
        assertEquals("10 Desember 2026, 04:30 WIB", row.waktuKejadian)
        assertTrue(row.lokasi.contains("Kec. Air Manjunto"))
        assertTrue(row.lokasi.contains("Desa Pondok Makmur"))
        assertEquals("Banjir / Banjir Bandang", row.jenisBencana)
        assertTrue(row.dampakSingkat.contains("1 Hilang"))
        assertTrue(row.dampakSingkat.contains("85 Pengungsi"))
        assertTrue(row.dampakSingkat.contains("34 unit"))
        assertTrue(row.dampakSingkat.contains("1 Jembatan"))
    }

    @Test
    fun `buildPlainTextDraft matches official Mukomuko template without reference brackets`() {
        val draft = DisasterStatusStatementDraft(
            letterNumber = "300.2.6/001-SPB/BUPATI-MMK/XII/2026",
            headOfRegionName = "H. Choirul Huda, S.H. NIP. 197001011990011001",
            incidentRows = listOf(
                DisasterStatusIncidentRow(
                    waktuKejadian = "12 Des 2026, 17:59 WIB",
                    lokasi = "Kec. Kota Mukomuko, Kel. Bandar Ratu",
                    jenisBencana = "Banjir",
                    dampakSingkat = "42 rumah terdampak, 120 warga mengungsi"
                )
            ),
            statusType = DisasterStatusStatementDraft.STATUS_SIAGA_DARURAT,
            startDateIso = "2026-12-12",
            durationDays = 7,
            placeName = "Mukomuko",
            issuedDateText = "12 Desember 2026",
            showMateraiPlaceholder = true
        )

        val text = draft.buildPlainTextDraft()

        assertTrue(text.startsWith("BUPATI MUKOMUKO"))
        assertTrue(text.contains("SURAT PERNYATAAN PENETAPAN STATUS KEADAAN DARURAT BENCANA"))
        assertTrue(text.contains("NOMOR: 300.2.6/001-SPB/BUPATI-MMK/XII/2026"))
        assertTrue(text.contains("Yang bertanda tangan di bawah ini:"))
        assertTrue(text.contains("Nama     : CHOIRUL HUDA"))
        assertTrue(text.contains("Jabatan  : Bupati Mukomuko"))
        assertTrue(text.contains("| 1 | 12 Des 2026, 17:59 WIB | Kec. Kota Mukomuko, Kel. Bandar Ratu | Banjir | 42 rumah terdampak, 120 warga mengungsi |"))
        assertTrue(text.contains("Menimbang:"))
        assertTrue(text.contains("UU No. 24 Tahun 2007 tentang Penanggulangan Bencana"))
        assertTrue(text.contains("Status Siaga Darurat Bencana di wilayah Kabupaten Mukomuko"))
        assertTrue(text.contains("Mukomuko, 12 Desember 2026"))
        assertTrue(text.contains("BUPATI MUKOMUKO,"))
        assertTrue(text.contains("(Materai / TTD / Stempel Basah)"))
        assertTrue(text.endsWith("CHOIRUL HUDA\n") || text.contains("\nCHOIRUL HUDA"))
        assertFalse(text.contains("[0.6."))
        assertFalse(text.contains("S.H."))
        assertFalse(text.contains("NIP"))

        val cleanDraftText = draft.copy(showMateraiPlaceholder = false).buildPlainTextDraft()
        assertFalse(cleanDraftText.contains("(Materai / TTD / Stempel Basah)"))
    }

    @Test
    fun `mapToStatementStatus and addDaysToIsoDate handle boundary transitions`() {
        assertEquals(
            DisasterStatusStatementDraft.STATUS_SIAGA_DARURAT,
            DisasterStatusStatementDraft.mapToStatementStatus("SIAGA", "SIAGA DARURAT")
        )
        assertEquals(
            DisasterStatusStatementDraft.STATUS_TRANSISI_DARURAT,
            DisasterStatusStatementDraft.mapToStatementStatus("TRANSISI DARURAT", "TANGGAP DARURAT")
        )
        assertEquals(
            "2027-01-01",
            DisasterStatusStatementDraft.addDaysToIsoDate("2026-12-30", 2)
        )
    }
}
