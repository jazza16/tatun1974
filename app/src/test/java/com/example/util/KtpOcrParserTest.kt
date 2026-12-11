package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KtpOcrParserTest {

    @Test
    fun parseKtpSplitColumns_extractsHitatunAndNeverTempatTgLahir() {
        val lines = listOf(
            OcrTextLineItem("PROVINSI BENGKULU", OcrBox(220, 40, 620, 75)),
            OcrTextLineItem("KABUPATEN MUKOMUKO", OcrBox(190, 78, 650, 112)),
            OcrTextLineItem("NIK", OcrBox(40, 130, 110, 162)),
            OcrTextLineItem(": 1706022910740001", OcrBox(240, 128, 640, 165)),
            OcrTextLineItem("Nama", OcrBox(40, 185, 115, 210)),
            OcrTextLineItem("Tempat Tg Lahir", OcrBox(42, 215, 210, 240)),
            OcrTextLineItem(": HITATUN", OcrBox(242, 184, 390, 211)),
            OcrTextLineItem(": MUKOMUKO, 29-01-1974", OcrBox(242, 214, 520, 240)),
            OcrTextLineItem("Jenis kelamin", OcrBox(40, 245, 195, 268)),
            OcrTextLineItem(": LAKI-LAKI", OcrBox(242, 245, 380, 268))
        )

        val result = KtpOcrParser.parseFromLines(lines)
        assertNotNull(result)
        assertEquals("1706022910740001", result!!.nik)
        assertEquals("Hitatun", result.extractedName)
        assertTrue(result.headerIndicatesMukomuko)
        assertTrue(result.nikValidation.isMukomukoResident)
    }

    @Test
    fun parseKtpInlineNamaAndColonValue_extractsFullNameCleanly() {
        val lines = listOf(
            OcrTextLineItem("PROVINSI BENGKULU"),
            OcrTextLineItem("KABUPATEN MUKOMUKO"),
            OcrTextLineItem("NIK : 1706021503600004"),
            OcrTextLineItem("Nama : RAHMAT HIDAYAT"),
            OcrTextLineItem("Tempat/Tgl Lahir : MUKOMUKO, 15-03-1960")
        )

        val result = KtpOcrParser.parseFromLines(lines)
        assertNotNull(result)
        assertEquals("1706021503600004", result!!.nik)
        assertEquals("Rahmat Hidayat", result.extractedName)
        assertTrue(result.isLikelySenior)
    }

    @Test
    fun parseKtpMissingNamaLabel_extractsRightColumnBetweenNikAndTtl() {
        val lines = listOf(
            OcrTextLineItem("1706022910740001", OcrBox(240, 128, 640, 165)),
            OcrTextLineItem("Tempat Tg Lahir", OcrBox(42, 215, 210, 240)),
            OcrTextLineItem(": HITATUN", OcrBox(242, 184, 390, 211)),
            OcrTextLineItem(": MUKOMUKO, 29-01-1974", OcrBox(242, 214, 520, 240))
        )

        val result = KtpOcrParser.parseFromLines(lines)
        assertNotNull(result)
        assertEquals("Hitatun", result!!.extractedName)
    }

    @Test
    fun sanitizeExtractedName_rejectsKtpLabelsAndDates() {
        assertNull(KtpOcrParser.sanitizeExtractedName("Tempat Tg Lahir"))
        assertNull(KtpOcrParser.sanitizeExtractedName("Tempat/Tgl Lahir"))
        assertNull(KtpOcrParser.sanitizeExtractedName("Jenis kelamin"))
        assertNull(KtpOcrParser.sanitizeExtractedName("MUKOMUKO, 29-01-1974"))
        assertNull(KtpOcrParser.sanitizeExtractedName("PEGAWAI NEGERI SIPIL"))
        assertEquals("Hitatun", KtpOcrParser.sanitizeExtractedName(": HITATUN"))
    }
}
