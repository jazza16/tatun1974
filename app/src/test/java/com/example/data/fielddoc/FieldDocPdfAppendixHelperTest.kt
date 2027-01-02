package com.example.data.fielddoc

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.test.core.app.ApplicationProvider
import com.example.model.DocumentSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FieldDocPdfAppendixHelperTest {

    @Test
    fun calculateAppendixPageCount_packsUpToFourPhotosPerPage() {
        assertEquals(0, FieldDocPdfAppendixHelper.calculateAppendixPageCount(0))
        assertEquals(1, FieldDocPdfAppendixHelper.calculateAppendixPageCount(1))
        assertEquals(1, FieldDocPdfAppendixHelper.calculateAppendixPageCount(2))
        assertEquals(1, FieldDocPdfAppendixHelper.calculateAppendixPageCount(3))
        assertEquals(1, FieldDocPdfAppendixHelper.calculateAppendixPageCount(4))
        assertEquals(2, FieldDocPdfAppendixHelper.calculateAppendixPageCount(5))
        assertEquals(2, FieldDocPdfAppendixHelper.calculateAppendixPageCount(8))
        assertEquals(3, FieldDocPdfAppendixHelper.calculateAppendixPageCount(9))
    }

    @Test
    fun computeCardRect_createsNonOverlappingTwoByTwoGridInsideA4Margins() {
        val rects = (0 until FieldDocPdfAppendixHelper.MAX_PHOTOS_PER_PAGE).map {
            FieldDocPdfAppendixHelper.computeCardRect(slotIndex = it)
        }

        rects.forEach { r ->
            assertTrue("Left margin violated: ${r.left}", r.left >= 36f)
            assertTrue("Right margin violated: ${r.right}", r.right <= 559f)
            assertTrue("Top margin violated: ${r.top}", r.top >= 88f)
            assertTrue("Bottom margin violated: ${r.bottom}", r.bottom <= 800f)
            assertTrue("Card width too narrow: ${r.width()}", r.width() > 240f)
            assertTrue("Card height too short: ${r.height()}", r.height() > 330f)
        }

        for (i in rects.indices) {
            for (j in i + 1 until rects.size) {
                val overlaps = rects[i].left < rects[j].right &&
                    rects[i].right > rects[j].left &&
                    rects[i].top < rects[j].bottom &&
                    rects[i].bottom > rects[j].top
                assertFalse("Card $i overlaps card $j", overlaps)
            }
        }
    }

    @Test
    fun computeCardRect_hasSymmetricTwoByTwoAlignmentAndGaps() {
        val topLeft = FieldDocPdfAppendixHelper.computeCardRect(0)
        val topRight = FieldDocPdfAppendixHelper.computeCardRect(1)
        val bottomLeft = FieldDocPdfAppendixHelper.computeCardRect(2)
        val bottomRight = FieldDocPdfAppendixHelper.computeCardRect(3)

        assertEquals(topLeft.width(), topRight.width(), 0.01f)
        assertEquals(topLeft.width(), bottomLeft.width(), 0.01f)
        assertEquals(topLeft.width(), bottomRight.width(), 0.01f)
        assertEquals(topLeft.height(), topRight.height(), 0.01f)
        assertEquals(topLeft.height(), bottomLeft.height(), 0.01f)
        assertEquals(topLeft.height(), bottomRight.height(), 0.01f)

        assertEquals(topLeft.top, topRight.top, 0.01f)
        assertEquals(bottomLeft.top, bottomRight.top, 0.01f)
        assertEquals(topLeft.left, bottomLeft.left, 0.01f)
        assertEquals(topRight.left, bottomRight.left, 0.01f)

        assertEquals(10f, topRight.left - topLeft.right, 0.01f)
        assertEquals(10f, bottomLeft.top - topLeft.bottom, 0.01f)
    }

    @Test
    fun drawAppendixPages_emptyDocsReturnsStartPageNumUnchanged() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdf = PdfDocument()
        try {
            val nextPage = FieldDocPdfAppendixHelper.drawAppendixPages(
                pdfDocument = pdf,
                context = context,
                startPageNum = 3,
                docs = emptyList(),
                settings = DocumentSettings(),
                setActivePage = {}
            )
            assertEquals(3, nextPage)
        } finally {
            pdf.close()
        }
    }

    @Test
    fun chunking_assignsFiveDocsAcrossTwoPagesWithFourThenOne() {
        val docs5 = (1..5).map { buildDoc(it, "/tmp/sample_$it.jpg") }
        val pages = docs5.chunked(FieldDocPdfAppendixHelper.MAX_PHOTOS_PER_PAGE)
        assertEquals(2, pages.size)
        assertEquals(4, pages[0].size)
        assertEquals(1, pages[1].size)
        assertEquals("doc-5", pages[1].first().docId)
    }

    private fun buildDoc(index: Int, photoPath: String): FieldDocumentationEntity {
        val activities = listOf("RAPAT", "LAINNYA", "POSKO", "EVAKUASI", "DISTRIBUSI")
        return FieldDocumentationEntity(
            docId = "doc-$index",
            incidentId = "LH-2027-01-02",
            kegiatan = activities[(index - 1) % activities.size],
            judul = "Dokumentasi Lapangan #$index",
            deskripsi = "Pengujian cetak lampiran 4 foto dalam 1 halaman A4",
            fotoPath = photoPath,
            fotoHash = "a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c6d7e8f90",
            fotoSize = 12345L,
            latitude = -2.58123,
            longitude = 101.12345,
            akurasiGps = 5.0f,
            petugasNip = "199001012020121001",
            petugasName = "HITATUN ARAZAK",
            petugasRole = "Operator Pusdalops-PB",
            timestamp = 1798873140000L,
            syncStatus = if (index % 2 == 0) FieldDocSyncManager.SYNC_SENT_CLOUD else "PENDING_RELAY"
        )
    }
}
