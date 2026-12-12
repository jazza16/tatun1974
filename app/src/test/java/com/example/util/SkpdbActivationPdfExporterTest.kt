package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.repository.IncidentCommandRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SkpdbActivationPdfExporterTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `skpdb pdf exporter is active and garuda drawable decodes with transparent corners`() {
        assertFalse(SkpdbActivationPdfExporter.IS_SK_SKPDB_ON_HOLD)

        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeResource(context.resources, R.drawable.ic_garuda_pancasila, opts)
        assertNotNull("Drawable ic_garuda_pancasila wajib tersedia", bmp)
        bmp!!
        assertTrue(bmp.width > 100 && bmp.height > 100)
        // Sudut gambar harus transparan (alpha == 0), bebas kotak checkerboard
        val topLeftAlpha = (bmp.getPixel(0, 0) ushr 24) and 0xFF
        assertEquals(0, topLeftAlpha)
    }

    @Test
    fun `pasal 44 ayat 1 perbup 16 2024 formats bupati signatory uppercase without academic or religious titles`() {
        assertEquals("CHOIRUL HUDA", SkpdbActivationPdfExporter.stripTitlesForDecree("H. Choirul Huda, S.H."))
        assertEquals("SAPUAN", SkpdbActivationPdfExporter.stripTitlesForDecree("Drs. H. Sapuan, S.E., M.M., Ak., CA., CPA"))
        assertEquals("CHOIRUL HUDA", SkpdbActivationPdfExporter.stripTitlesForDecree("Choirul Huda"))

        val bupatiIcRecord = IncidentCommandRecord(
            icName = "H. Choirul Huda, S.H.",
            icTitleAgency = "Bupati Mukomuko / Incident Commander (IC)"
        )
        assertEquals("CHOIRUL HUDA", SkpdbActivationPdfExporter.resolveBupatiSignerName(bupatiIcRecord))

        // Jika IC bukan Bupati (mis. Kalaksa/Dandim), penanda tangan SK SKPDB tetap Bupati Mukomuko tanpa gelar
        val kalaksaIcRecord = IncidentCommandRecord(
            icName = "Ruri Irwandi, ST, MT",
            icTitleAgency = "Kepala Pelaksana BPBD Kab. Mukomuko"
        )
        assertEquals("CHOIRUL HUDA", SkpdbActivationPdfExporter.resolveBupatiSignerName(kalaksaIcRecord))
    }

    @Test
    fun `legacy BPBD-MMK skpdb number migrates cleanly to BUPATI-MMK`() {
        assertEquals(
            IncidentCommandRecord.DEFAULT_SK_SKPDB_NUMBER,
            IncidentCommandRecord.normalizeLegacySkSkpdbNumber(IncidentCommandRecord.LEGACY_DEFAULT_SK_SKPDB_NUMBER)
        )
        assertTrue(IncidentCommandRecord.DEFAULT_SK_SKPDB_NUMBER.contains("BUPATI-MMK"))
    }

    @Test
    fun `buildSkpdbActivationPdfBytes renders valid PDF for compliant record and rejects invalid record`() {
        val compliantRecord = IncidentCommandRecord()
        val pdfBytes = SkpdbActivationPdfExporter.buildSkpdbActivationPdfBytes(
            context = context,
            record = compliantRecord,
            officersDirectory = emptyList()
        )
        assertTrue("Hasil PDF harus tidak kosong", pdfBytes.isNotEmpty())
        val header = String(pdfBytes.copyOfRange(0, 5), Charsets.US_ASCII)
        assertEquals("%PDF-", header)
        val ascii = String(pdfBytes, Charsets.US_ASCII)
        assertTrue("Harus mencantumkan jumlah halaman ter-render", ascii.contains("pages)"))

        val invalidRecord = compliantRecord.copy(deputyCommander = "")
        val failure = runCatching {
            SkpdbActivationPdfExporter.buildSkpdbActivationPdfBytes(
                context = context,
                record = invalidRecord,
                officersDirectory = emptyList()
            )
        }.exceptionOrNull()
        assertNotNull(failure)
        assertTrue(failure!!.message.orEmpty().contains("ATURAN MUTLAK SKPDB"))
    }
}
