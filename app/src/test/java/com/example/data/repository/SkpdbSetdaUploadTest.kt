package com.example.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Unit test untuk fitur unggah berkas SK Aktivasi SKPDB Resmi dari Sekretariat Daerah (Setda):
 * - Memastikan otorisasi RBAC (`Manajer`, `Pusdalops`, `IC`, `SKPDB`) ditegakkan.
 * - Memastikan validasi tautan HTTPS, tipe MIME (PDF/gambar), dan batas ukuran maksimal 2 MB.
 * - Memastikan metadata berkas SK Setda tersimpan ke Firestore map dan tidak hilang saat form lain disimpan.
 * - Memastikan penghapusan berkas mengembalikan mode aktif ke `SISTEM`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SkpdbSetdaUploadTest {

    private lateinit var context: Context
    private lateinit var repo: IncidentCommandRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("bpbd_incident_command_ics_v1", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        repo = IncidentCommandRepository.getInstance(context)
        repo.clearUploadedSetdaSk(
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
    }

    @Test
    fun attachUploadedSetdaSk_authorizedOfficer_persistsMetadataAndFirestoreMap() {
        val sampleUrl = "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/e_office_mails%2Fsk_skpdb_setda%2Fsk_setda.pdf?alt=media"
        val res = repo.attachUploadedSetdaSk(
            downloadUrl = sampleUrl,
            fileName = "SK_Bupati_SKPDB_Setda_2026.pdf",
            mimeType = "application/pdf",
            sizeBytes = 640_000L,
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )

        assertTrue("Manajer Pusdalops-PB harus diizinkan melampirkan SK Setda", res.isSuccess)
        val record = res.getOrThrow()
        assertTrue(record.hasUploadedSetdaSk)
        assertEquals(IncidentCommandRecord.SK_SOURCE_SETDA, record.skSkpdbSource)
        assertEquals(sampleUrl, record.uploadedSkSetdaUrl)
        assertEquals("SK_Bupati_SKPDB_Setda_2026.pdf", record.uploadedSkSetdaFileName)
        assertEquals("application/pdf", record.uploadedSkSetdaMimeType)
        assertEquals(640_000L, record.uploadedSkSetdaSizeBytes)
        assertEquals("HITATUN ARAZAK", record.uploadedSkSetdaUploadedBy)
        assertTrue(record.uploadedSkSetdaUploadedAt > 0L)

        val firestoreMap = record.toFirestoreMap()
        assertEquals("SETDA", firestoreMap["skSkpdbSource"])
        assertEquals(sampleUrl, firestoreMap["uploadedSkSetdaUrl"])
        assertEquals("SK_Bupati_SKPDB_Setda_2026.pdf", firestoreMap["uploadedSkSetdaFileName"])
        assertEquals("application/pdf", firestoreMap["uploadedSkSetdaMimeType"])
        assertEquals(640_000L, firestoreMap["uploadedSkSetdaSizeBytes"])
    }

    @Test
    fun attachUploadedSetdaSk_rejectsUnauthorizedRolesAndInvalidPayloads() {
        val validUrl = "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/sk.pdf?alt=media"

        // 1. Warga ditolak
        val wargaRes = repo.attachUploadedSetdaSk(
            downloadUrl = validUrl,
            fileName = "sk.pdf",
            mimeType = "application/pdf",
            sizeBytes = 100_000L,
            officerName = "Warga",
            officerNip = "",
            officerRole = "Warga"
        )
        assertTrue("Warga wajib ditolak", wargaRes.isFailure)

        // 2. Staf TRC (bukan Manajer/Pusdalops/IC/SKPDB) ditolak
        val trcRes = repo.attachUploadedSetdaSk(
            downloadUrl = validUrl,
            fileName = "sk.pdf",
            mimeType = "application/pdf",
            sizeBytes = 100_000L,
            officerName = "Anggota TRC",
            officerNip = "198001012010011001",
            officerRole = "Tim Reaksi Cepat (TRC)"
        )
        assertTrue("Anggota TRC tanpa kewenangan IC/SKPDB wajib ditolak", trcRes.isFailure)

        // 3. URL non-HTTPS ditolak
        val nonHttpsRes = repo.attachUploadedSetdaSk(
            downloadUrl = "http://insecure.example.com/sk.pdf",
            fileName = "sk.pdf",
            mimeType = "application/pdf",
            sizeBytes = 100_000L,
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue("URL non-HTTPS wajib ditolak", nonHttpsRes.isFailure)

        // 4. MIME tidak diizinkan ditolak
        val badMimeRes = repo.attachUploadedSetdaSk(
            downloadUrl = validUrl,
            fileName = "sk.exe",
            mimeType = "application/x-msdownload",
            sizeBytes = 100_000L,
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue("Format non-PDF/gambar wajib ditolak", badMimeRes.isFailure)

        // 5. Ukuran > 2 MB ditolak
        val oversizedRes = repo.attachUploadedSetdaSk(
            downloadUrl = validUrl,
            fileName = "sk_besar.pdf",
            mimeType = "application/pdf",
            sizeBytes = IncidentCommandRecord.MAX_SETDA_SK_SIZE_BYTES + 1L,
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue("Ukuran file > 2 MB wajib ditolak", oversizedRes.isFailure)
    }

    @Test
    fun saveFullIncidentCommand_preservesUploadedSetdaSkAndClearRevertsToSystem() {
        val sampleUrl = "https://firebasestorage.googleapis.com/v0/b/sipagar.firebasestorage.app/o/sk_setda.jpg?alt=media"
        val attachRes = repo.attachUploadedSetdaSk(
            downloadUrl = sampleUrl,
            fileName = "Scan_SK_Setda_Bupati.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 420_000L,
            officerName = "YUDHA SOFRIANTO, S.A.P.",
            officerNip = "199807202025061002",
            officerRole = "SKPDB"
        )
        assertTrue(attachRes.isSuccess)

        // Simpan perubahan form lain tidak boleh menghapus lampiran SK Resmi Setda
        val draftWithoutAttachment = repo.incidentCommand.value.copy(
            location = "Kec. Kota Mukomuko, Air Dikit & XIV Koto",
            uploadedSkSetdaUrl = "",
            uploadedSkSetdaFileName = "",
            skSkpdbSource = IncidentCommandRecord.SK_SOURCE_SYSTEM
        )
        val saveRes = repo.saveFullIncidentCommand(
            draft = draftWithoutAttachment,
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue(saveRes.isSuccess)
        val afterSave = saveRes.getOrThrow()
        assertTrue("Lampiran SK Setda wajib tetap dipertahankan", afterSave.hasUploadedSetdaSk)
        assertEquals(sampleUrl, afterSave.uploadedSkSetdaUrl)
        assertEquals(IncidentCommandRecord.SK_SOURCE_SETDA, afterSave.skSkpdbSource)

        // Hapus oleh TRC ditolak
        val unauthorizedClear = repo.clearUploadedSetdaSk(
            officerName = "TRC",
            officerNip = "198001012010011001",
            officerRole = "Tim Reaksi Cepat (TRC)"
        )
        assertTrue(unauthorizedClear.isFailure)

        // Hapus oleh pejabat berwenang mengembalikan ke mode SISTEM
        val clearRes = repo.clearUploadedSetdaSk(
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue(clearRes.isSuccess)
        val afterClear = clearRes.getOrThrow()
        assertFalse(afterClear.hasUploadedSetdaSk)
        assertEquals(IncidentCommandRecord.SK_SOURCE_SYSTEM, afterClear.skSkpdbSource)
        assertEquals("", afterClear.uploadedSkSetdaUrl)
    }

    @Test
    fun bupatiName_defaultsAndNormalizesToUppercaseWithoutTitlesOrNip() {
        assertEquals("CHOIRUL HUDA", IncidentCommandRecord.DEFAULT_BUPATI_IC_NAME)
        assertEquals("CHOIRUL HUDA", IncidentCommandRecord.normalizeLegacyBupatiIcName("H. Choirul Huda, S.H."))
        assertEquals("CHOIRUL HUDA", IncidentCommandRecord.normalizeLegacyBupatiIcName("Choirul Huda"))
        assertEquals("CHOIRUL HUDA", IncidentCommandRecord.normalizeLegacyBupatiIcName("H. CHOIRUL HUDA, SH (NIP. 123)"))
        assertEquals("CHOIRUL HUDA - RAHMADI AB", IncidentCommandRecord.normalizeLegacyBupatiIcName("CHOIRUL HUDA - RAHMADI AB"))

        val updateRes = repo.updateIncidentCommanderAndSk(
            icName = "H. Choirul Huda, S.H.",
            icTitleAgency = "Bupati Mukomuko / Incident Commander (IC)",
            skNumber = "100.3.3/312/KPTS/BUPATI-MMK/2026",
            skDate = "2026-11-29",
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue(updateRes.isSuccess)
        assertEquals("CHOIRUL HUDA", updateRes.getOrThrow().icName)
    }
}
