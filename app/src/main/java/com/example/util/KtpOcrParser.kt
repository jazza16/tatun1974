package com.example.util

import android.graphics.Rect
import com.google.mlkit.vision.text.Text
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Representasi satu baris teks hasil OCR beserta koordinat spasialnya (jika tersedia)
 * untuk mencocokkan kolom kiri ("NIK", "Nama") dengan kolom kanan pada e-KTP Indonesia.
 */
data class OcrTextLineItem(
    val text: String,
    val boundingBox: Rect? = null
)

/**
 * Hasil ekstraksi cerdas e-KTP Indonesia (100% On-Device Offline).
 */
data class KtpOcrExtractionResult(
    val nik: String,
    val nikValidation: NikValidationResult,
    val extractedName: String = "",
    val estimatedAgeYears: Int? = null,
    val isLikelySenior: Boolean = false,
    val confidenceScore: Int = 0
)

/**
 * Parser cerdas e-KTP Indonesia yang dirancang khusus untuk kondisi lapangan darurat ("chaos"):
 * - Memperbaiki salah baca karakter khas OCR font e-KTP (O→0, I/l→1, S→5, B→8, b/G→6, Z→2).
 * - Memvalidasi setiap kandidat terhadap struktur resmi Kemendagri (170601–170615 Mukomuko & nasional).
 * - Mencocokkan kolom label "Nama" dan nilai nama berbasis posisi spasial (Y-band) maupun baris berurutan.
 * - Mendeteksi otomatis perkiraan usia Lansia (>= 60 tahun) dari struktur tanggal lahir NIK.
 */
object KtpOcrParser {

    private val NON_NAME_KEYWORDS = setOf(
        "PROVINSI", "KABUPATEN", "KOTA", "MUKOMUKO", "BENGKULU",
        "NIK", "NAMA", "NARNA", "NEMA", "TEMPAT", "TGL", "LAHIR",
        "JENIS", "KELAMIN", "LAKI", "PEREMPUAN", "GOL", "DARAH",
        "ALAMAT", "RT", "RW", "KEL", "DESA", "KECAMATAN", "AGAMA",
        "ISLAM", "KRISTEN", "KATOLIK", "HINDU", "BUDDHA", "KONGHUCU",
        "STATUS", "PERKAWINAN", "KAWIN", "BELUM", "CERAI", "PEKERJAAN",
        "KEWARGANEGARAAN", "WNI", "BERLAKU", "HINGGA", "SEUMUR", "HIDUP",
        "PETANI", "PEKEBUN", "PELAJAR", "MAHASISWA", "SWASTA", "WIRASWASTA",
        "MENGURUS", "RUMAH", "TANGGA", "PNS", "ASN", "TNI", "POLRI", "BURUH"
    )

    fun parseFromMlKitText(visionText: Text): KtpOcrExtractionResult? {
        val lines = mutableListOf<OcrTextLineItem>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val cleaned = line.text.trim()
                if (cleaned.isNotEmpty()) {
                    lines.add(OcrTextLineItem(text = cleaned, boundingBox = line.boundingBox))
                }
            }
        }
        return parseFromLines(lines)
    }

    fun parseFromLines(rawLines: List<OcrTextLineItem>): KtpOcrExtractionResult? {
        if (rawLines.isEmpty()) return null

        // Urutkan baris dari atas ke bawah, lalu kiri ke kanan berdasarkan boundingBox
        val sortedLines = rawLines.sortedWith(
            compareBy<OcrTextLineItem>(
                { it.boundingBox?.top ?: Int.MAX_VALUE },
                { it.boundingBox?.left ?: Int.MAX_VALUE }
            )
        )

        var bestNik: String? = null
        var bestValidation: NikValidationResult? = null
        var bestScore = -1
        var bestNikLineIndex = -1

        sortedLines.forEachIndexed { index, item ->
            val upper = item.text.uppercase(Locale.ROOT)
            val isNikLabeledLine = upper.contains("NIK") || upper.contains("N1K") || upper.contains("HIK")
            val prevIsNikLabel = index > 0 && isStandaloneNikLabel(sortedLines[index - 1].text)
            val sameBandAsNikLabel = item.boundingBox != null && sortedLines.any { other ->
                other !== item &&
                    isStandaloneNikLabel(other.text) &&
                    other.boundingBox != null &&
                    isSameHorizontalBand(other.boundingBox, item.boundingBox)
            }

            val candidates = extractNikCandidatesFromLine(item.text, stripNikLabel = isNikLabeledLine)
            for ((candidateNik, repairedCount) in candidates) {
                val validation = MukomukoNikValidator.verifyNikStructure(candidateNik)
                if (!validation.isValidStructure) continue

                var score = when (validation.status) {
                    NikRegionStatus.VALID_MUKOMUKO -> 100
                    NikRegionStatus.VALID_OUTSIDE_MUKOMUKO -> 70
                    else -> 0
                }
                if (isNikLabeledLine || prevIsNikLabel || sameBandAsNikLabel) score += 25
                if (repairedCount == 0) score += 15 else score -= (repairedCount * 3)

                if (score > bestScore) {
                    bestScore = score
                    bestNik = candidateNik
                    bestValidation = validation
                    bestNikLineIndex = index
                }
            }
        }

        val resolvedNik = bestNik ?: return null
        val resolvedValidation = bestValidation ?: return null

        val extractedName = extractNameFromLines(sortedLines, bestNikLineIndex)
        val age = estimateAgeFromNik(resolvedNik)

        return KtpOcrExtractionResult(
            nik = resolvedNik,
            nikValidation = resolvedValidation,
            extractedName = extractedName,
            estimatedAgeYears = age,
            isLikelySenior = age != null && age >= 60,
            confidenceScore = bestScore
        )
    }

    private fun isStandaloneNikLabel(text: String): Boolean {
        val compact = text.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]"), "")
        return compact == "NIK" || compact == "N1K" || compact == "NIKKTP"
    }

    private fun isNamaLabel(text: String): Boolean {
        val upper = text.uppercase(Locale.ROOT)
        return Regex("\\b(NAMA|NARNA|NEMA|NANA)\\b").containsMatchIn(upper)
    }

    /**
     * Mengekstrak kandidat 16 digit NIK dari satu baris OCR dengan koreksi karakter khas font e-KTP.
     * Mengembalikan pasangan (candidateNik16, jumlahKarakterDiperbaiki).
     */
    private fun extractNikCandidatesFromLine(
        rawLine: String,
        stripNikLabel: Boolean
    ): List<Pair<String, Int>> {
        val results = LinkedHashMap<String, Int>()
        val working = if (stripNikLabel) {
            rawLine.replace(Regex("(?i)^.*?N[I1L]K\\s*[:;.]?\\s*"), "")
        } else {
            rawLine
        }

        // 1. Cek langsung angka murni 16 digit (tanpa perbaikan)
        val compactDigitsOnly = working.filter { it.isDigit() }
        if (compactDigitsOnly.length == 16) {
            results[compactDigitsOnly] = 0
        } else if (compactDigitsOnly.length in 17..20) {
            for (i in 0..(compactDigitsOnly.length - 16)) {
                val window = compactDigitsOnly.substring(i, i + 16)
                results.putIfAbsent(window, 0)
            }
        }

        // 2. Perbaikan karakter OCR khas e-KTP hanya pada token yang mayoritas berupa angka (>= 11 digit asli)
        val strippedSeparators = working.replace(Regex("[\\s\\-.:;/]"), "")
        val rawDigitCount = strippedSeparators.count { it.isDigit() }
        if (rawDigitCount >= 11 && strippedSeparators.length in 16..22) {
            val repairedChars = StringBuilder()
            var repairCount = 0
            for (ch in strippedSeparators) {
                if (ch.isDigit()) {
                    repairedChars.append(ch)
                } else {
                    val mapped = mapOcrConfusableToDigit(ch)
                    if (mapped != null) {
                        repairedChars.append(mapped)
                        repairCount++
                    }
                }
            }
            val repairedStr = repairedChars.toString()
            if (repairedStr.length >= 16) {
                for (i in 0..(repairedStr.length - 16)) {
                    val window = repairedStr.substring(i, i + 16)
                    val existing = results[window]
                    if (existing == null || repairCount < existing) {
                        results[window] = repairCount
                    }
                }
            }
        }

        return results.entries.map { it.key to it.value }
    }

    private fun mapOcrConfusableToDigit(ch: Char): Char? = when (ch) {
        'O', 'o', 'D', 'Q' -> '0'
        'I', 'i', 'l', 'L', '|', '!' -> '1'
        'Z', 'z' -> '2'
        'S', 's' -> '5'
        'b', 'G' -> '6'
        '?' -> '7'
        'B' -> '8'
        'g', 'q' -> '9'
        else -> null
    }

    private fun extractNameFromLines(
        sortedLines: List<OcrTextLineItem>,
        nikLineIndex: Int
    ): String {
        // Strategi 1: Cari baris yang mengandung label "Nama"
        val namaLabelIdx = sortedLines.indexOfFirst { isNamaLabel(it.text) }
        if (namaLabelIdx >= 0) {
            val labelLine = sortedLines[namaLabelIdx]

            // 1a. Nilai nama berada di baris yang sama setelah "Nama :"
            val inlineCandidate = labelLine.text
                .replace(Regex("(?i)^.*?(NAMA|NARNA|NEMA|NANA)\\s*[:;.]?\\s*"), "")
                .trim()
            sanitizeExtractedName(inlineCandidate)?.let { return it }

            // 1b. Nilai nama berada di blok kanan pada pita vertikal (Y) yang sama dengan label "Nama"
            val labelBox = labelLine.boundingBox
            if (labelBox != null) {
                val rightCandidates = sortedLines
                    .filterIndexed { idx, other ->
                        idx != namaLabelIdx &&
                            other.boundingBox != null &&
                            other.boundingBox.left >= labelBox.left &&
                            isSameHorizontalBand(labelBox, other.boundingBox)
                    }
                    .sortedBy { it.boundingBox?.left ?: Int.MAX_VALUE }

                for (cand in rightCandidates) {
                    sanitizeExtractedName(cand.text)?.let { return it }
                }
            }

            // 1c. Nilai nama berada tepat 1 baris di bawah label "Nama"
            if (namaLabelIdx + 1 < sortedLines.size) {
                sanitizeExtractedName(sortedLines[namaLabelIdx + 1].text)?.let { return it }
            }
        }

        // Strategi 2: Jika label "Nama" terpotong, cek 1–2 baris tepat di bawah baris NIK
        if (nikLineIndex >= 0) {
            for (offset in 1..2) {
                val idx = nikLineIndex + offset
                if (idx < sortedLines.size) {
                    val candidateText = sortedLines[idx].text
                    if (!isNamaLabel(candidateText)) {
                        sanitizeExtractedName(candidateText)?.let { return it }
                    }
                }
            }
        }

        return ""
    }

    private fun isSameHorizontalBand(a: Rect, b: Rect): Boolean {
        val centerA = (a.top + a.bottom) / 2
        val centerB = (b.top + b.bottom) / 2
        val avgHeight = ((a.height() + b.height()) / 2).coerceAtLeast(24)
        return abs(centerA - centerB) <= (avgHeight * 0.85f)
    }

    private fun sanitizeExtractedName(raw: String): String? {
        val stripped = raw
            .replace(Regex("^[:;.,\\-\\s]+"), "")
            .replace(Regex("[^A-Za-z'.,\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (stripped.length < 3 || stripped.length > 60) return null

        val tokens = stripped.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null

        // Tolak jika seluruh atau mayoritas kata adalah kata kunci header/field e-KTP
        val upperTokens = tokens.map { it.uppercase(Locale.ROOT).trim('.', ',', '\'') }
        val nonKeywordTokens = upperTokens.filter { it !in NON_NAME_KEYWORDS }
        if (nonKeywordTokens.isEmpty()) return null
        if (upperTokens.first() in NON_NAME_KEYWORDS && upperTokens.size <= 2) return null

        // Format Title Case rapi (mis. "RAHMAT HIDAYAT" -> "Rahmat Hidayat")
        return tokens.joinToString(" ") { word ->
            val cleanWord = word.trim()
            if (cleanWord.length <= 2 && cleanWord.endsWith(".")) {
                cleanWord.uppercase(Locale.ROOT)
            } else {
                cleanWord.lowercase(Locale.ROOT).replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                }
            }
        }
    }

    private fun estimateAgeFromNik(nik16: String): Int? {
        if (nik16.length != 16) return null
        val yy = nik16.substring(10, 12).toIntOrNull() ?: return null
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val currentYy = currentYear % 100
        val birthYear = if (yy <= currentYy) 2000 + yy else 1900 + yy
        val age = currentYear - birthYear
        return if (age in 0..115) age else null
    }
}

/**
 * Pelacak konsensus multi-frame untuk mencegah salah baca 1 frame saat tangan bergetar
 * dalam antrian distribusi bantuan yang ramai ("chaos").
 */
class KtpFrameConsensusTracker(
    private val requiredMatches: Int = 2
) {
    private var lastNik: String? = null
    private var consecutiveCount: Int = 0
    private var bestNameForNik: String = ""

    fun pushFrameResult(result: KtpOcrExtractionResult): KtpOcrExtractionResult? {
        if (result.nik == lastNik) {
            consecutiveCount++
            if (result.extractedName.length > bestNameForNik.length) {
                bestNameForNik = result.extractedName
            }
        } else {
            lastNik = result.nik
            consecutiveCount = 1
            bestNameForNik = result.extractedName
        }

        return if (consecutiveCount >= requiredMatches) {
            result.copy(
                extractedName = bestNameForNik.ifBlank { result.extractedName }
            )
        } else {
            null
        }
    }

    fun reset() {
        lastNik = null
        consecutiveCount = 0
        bestNameForNik = ""
    }
}
