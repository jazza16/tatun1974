package com.example.util

import android.graphics.Rect
import com.google.mlkit.vision.text.Text
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/**
 * Kotak pembatas teks OCR murni Kotlin agar mudah diuji pada JVM maupun di perangkat.
 */
data class OcrBox(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    fun height(): Int = (bottom - top).coerceAtLeast(0)
    fun centerY(): Int = (top + bottom) / 2
}

private fun Rect.toOcrBox(): OcrBox = OcrBox(left = left, top = top, right = right, bottom = bottom)

/**
 * Representasi satu baris teks hasil OCR beserta koordinat spasialnya (jika tersedia)
 * untuk mencocokkan kolom kiri ("NIK", "Nama") dengan kolom kanan pada e-KTP Indonesia.
 */
data class OcrTextLineItem(
    val text: String,
    val boundingBox: OcrBox? = null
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
    val headerIndicatesMukomuko: Boolean = false,
    val confidenceScore: Int = 0
)

/**
 * Parser cerdas e-KTP Indonesia yang dirancang khusus untuk kondisi lapangan darurat ("chaos"):
 * - Memperbaiki salah baca karakter khas OCR font e-KTP (O→0, I/l→1, S→5, B→8, b/G→6, Z→2).
 * - Memvalidasi setiap kandidat terhadap struktur resmi Kemendagri (170601–170615 Mukomuko & nasional).
 * - Mencocokkan kolom label "Nama" dan nilai nama di kolom KANAN berbasis geometri e-KTP serta menolak
 *   seluruh label standar e-KTP (termasuk variasi OCR seperti "Tempat Tg Lahir", "Jenis kelamin", dll.).
 * - Mendeteksi otomatis perkiraan usia Lansia (>= 60 tahun) dari struktur tanggal lahir NIK.
 */
object KtpOcrParser {

    /**
     * Kata-kata label/field wajib e-KTP yang TIDAK BOLEH muncul sebagai nama pemilik e-KTP.
     */
    private val STRICT_KTP_LABEL_WORDS = setOf(
        "PROVINSI", "KABUPATEN", "KOTA", "NIK", "NAMA", "NARNA", "NEMA", "NANA",
        "TEMPAT", "TMPT", "TMP", "TGL", "TG", "LAHIR", "LAHR",
        "JENIS", "KELAMIN", "KELAMN", "GOL", "DARAH", "ALAMAT", "ALM",
        "KELURAHAN", "DESA", "KECAMATAN", "AGAMA", "STATUS",
        "PERKAWINAN", "PEKERJAAN", "KEWARGANEGARAAN", "BERLAKU", "HINGGA",
        "SEUMUR", "HIDUP", "GOLONGAN"
    )

    private val NON_NAME_KEYWORDS = STRICT_KTP_LABEL_WORDS + setOf(
        "MUKOMUKO", "BENGKULU", "LAKI", "PEREMPUAN", "RT", "RW", "KEL",
        "ISLAM", "KRISTEN", "KATOLIK", "HINDU", "BUDDHA", "KONGHUCU",
        "KAWIN", "BELUM", "CERAI", "WNI",
        "PETANI", "PEKEBUN", "PELAJAR", "MAHASISWA", "SWASTA", "WIRASWASTA",
        "MENGURUS", "RUMAH", "TANGGA", "PNS", "ASN", "TNI", "POLRI", "BURUH",
        "PEGAWAI", "NEGERI", "SIPIL"
    )

    private val FORBIDDEN_PHRASE_REGEX = Regex(
        "(?i).*(\\bTEMPAT\\b|\\bTGL\\b|\\bTG\\b|\\bLAHIR\\b|\\bJENIS\\b|\\bKELAMIN\\b|" +
            "\\bGOL\\s*DARAH\\b|\\bALAMAT\\b|\\bSTATUS\\b|\\bPERKAWINAN\\b|\\bPEKERJAAN\\b|" +
            "\\bKEWARGANEGARAAN\\b|\\bBERLAKU\\b|\\bSEUMUR\\s*HIDUP\\b|\\bPROVINSI\\b|" +
            "\\bKABUPATEN\\b|\\bKECAMATAN\\b|\\bKEL/DESA\\b|\\bRT/RW\\b|\\bPEGAWAI\\s+NEGERI\\b).*"
    )

    fun parseFromMlKitText(visionText: Text): KtpOcrExtractionResult? {
        val lines = mutableListOf<OcrTextLineItem>()
        for (block in visionText.textBlocks) {
            for (line in block.lines) {
                val cleaned = line.text.trim()
                if (cleaned.isNotEmpty()) {
                    lines.add(OcrTextLineItem(text = cleaned, boundingBox = line.boundingBox?.toOcrBox()))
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

        val headerIndicatesMukomuko = sortedLines.take(6).any { line ->
            val upper = line.text.uppercase(Locale.ROOT)
            upper.contains("KABUPATEN MUKOMUKO") ||
                upper.contains("KAB. MUKOMUKO") ||
                (upper.contains("MUKOMUKO") && !upper.contains(",") && !upper.contains(":"))
        }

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
            headerIndicatesMukomuko = headerIndicatesMukomuko,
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

    private fun isBirthPlaceDateLabel(text: String): Boolean {
        val upper = text.uppercase(Locale.ROOT)
        return upper.contains("TEMPAT") || upper.contains("LAHIR") || upper.contains("TGL")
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
        val nikItem = if (nikLineIndex in sortedLines.indices) sortedLines[nikLineIndex] else null
        val nikBox = nikItem?.boundingBox

        // Strategi 1: Cari baris yang mengandung label "Nama"
        val namaLabelIdx = sortedLines.indexOfFirst { isNamaLabel(it.text) }
        if (namaLabelIdx >= 0) {
            val labelLine = sortedLines[namaLabelIdx]

            // 1a. Nilai nama berada di baris yang sama setelah "Nama :"
            val inlineCandidate = labelLine.text
                .replace(Regex("(?i)^.*?(NAMA|NARNA|NEMA|NANA)\\s*[:;.]?\\s*"), "")
                .trim()
            sanitizeExtractedName(inlineCandidate)?.let { return it }

            // 1b. Nilai nama berada di kolom KANAN pada pita vertikal (Y) yang sama dengan label "Nama"
            // Penting: wajib di sebelah kanan akhir kata "Nama" (labelBox.right) agar tidak mengambil "Tempat/Tgl Lahir" di bawahnya!
            val labelBox = labelLine.boundingBox
            if (labelBox != null) {
                val labelCenterY = (labelBox.top + labelBox.bottom) / 2
                val minRightX = labelBox.right - (labelBox.height() * 0.2f).toInt()
                val rightCandidates = sortedLines
                    .filterIndexed { idx, other ->
                        val box = other.boundingBox ?: return@filterIndexed false
                        val startsWithColon = other.text.trim().startsWith(":") || other.text.trim().startsWith(";")
                        idx != namaLabelIdx &&
                            (box.left >= minRightX || (startsWithColon && box.left > labelBox.left)) &&
                            isSameHorizontalBand(labelBox, box, toleranceMultiplier = 1.05f)
                    }
                    .sortedWith(
                        compareBy<OcrTextLineItem>(
                            { item ->
                                val b = item.boundingBox!!
                                abs(((b.top + b.bottom) / 2) - labelCenterY)
                            },
                            { it.boundingBox?.left ?: Int.MAX_VALUE }
                        )
                    )

                for (cand in rightCandidates) {
                    sanitizeExtractedName(cand.text)?.let { return it }
                }
            }

            // 1c. Fallback jika tidak ada boundingBox atau baris tepat di bawah label "Nama" adalah nilainya
            if (namaLabelIdx + 1 < sortedLines.size) {
                val nextLine = sortedLines[namaLabelIdx + 1]
                val nextBox = nextLine.boundingBox
                val isNextInValueColumn = labelBox == null || nextBox == null ||
                    nextLine.text.trim().startsWith(":") ||
                    nextBox.left >= (labelBox.right - (labelBox.height() * 0.2f).toInt())
                if (isNextInValueColumn) {
                    sanitizeExtractedName(nextLine.text)?.let { return it }
                }
            }
        }

        // Strategi 2: Geometri kolom nilai e-KTP tepat di antara baris NIK dan baris Tempat/Tgl Lahir
        if (nikBox != null) {
            val ttlLabelBox = sortedLines.firstOrNull { isBirthPlaceDateLabel(it.text) }?.boundingBox
            val nikHeight = nikBox.height().coerceAtLeast(18)
            val maxBottomSearch = ttlLabelBox?.bottom?.plus(nikHeight / 2)
                ?: (nikBox.bottom + (nikHeight * 3.0f).toInt())

            val betweenCandidates = sortedLines
                .filterIndexed { idx, item ->
                    val box = item.boundingBox ?: return@filterIndexed false
                    val centerY = (box.top + box.bottom) / 2
                    val startsWithColon = item.text.trim().startsWith(":") || item.text.trim().startsWith(";")
                    idx != nikLineIndex &&
                        centerY > nikBox.bottom - (nikHeight * 0.15f) &&
                        centerY <= maxBottomSearch &&
                        (box.left >= nikBox.left - (nikHeight * 2.5f) || startsWithColon)
                }
                .sortedBy { it.boundingBox?.top ?: Int.MAX_VALUE }

            for (cand in betweenCandidates) {
                if (isNamaLabel(cand.text) || isBirthPlaceDateLabel(cand.text)) continue
                sanitizeExtractedName(cand.text)?.let { return it }
            }
        }

        // Strategi 3: Fallback berurutan tanpa koordinat (mis. teks polos) 1–3 baris di bawah NIK
        if (nikLineIndex >= 0) {
            for (offset in 1..3) {
                val idx = nikLineIndex + offset
                if (idx < sortedLines.size) {
                    val candidateText = sortedLines[idx].text
                    if (!isNamaLabel(candidateText) && !isBirthPlaceDateLabel(candidateText)) {
                        sanitizeExtractedName(candidateText)?.let { return it }
                    }
                }
            }
        }

        return ""
    }

    private fun isSameHorizontalBand(
        a: OcrBox,
        b: OcrBox,
        toleranceMultiplier: Float = 0.85f
    ): Boolean {
        val centerA = a.centerY()
        val centerB = b.centerY()
        val avgHeight = ((a.height() + b.height()) / 2).coerceAtLeast(24)
        return abs(centerA - centerB) <= (avgHeight * toleranceMultiplier)
    }

    internal fun sanitizeExtractedName(raw: String): String? {
        val trimmedRaw = raw.trim()
        // Nama di e-KTP tidak pernah berisi angka maupun garis miring (tidak seperti Tempat/Tgl Lahir, RT/RW, Kel/Desa)
        if (trimmedRaw.any { it.isDigit() } || trimmedRaw.contains('/')) return null
        if (FORBIDDEN_PHRASE_REGEX.matches(trimmedRaw)) return null

        val stripped = trimmedRaw
            .replace(Regex("^[:;.,\\-\\s]+"), "")
            .replace(Regex("[^A-Za-z'.,\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (stripped.length < 3 || stripped.length > 60) return null

        val tokens = stripped.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null

        // Tolak bila mengandung kata label wajib e-KTP atau seluruh token adalah kata kunci KTP
        val upperTokens = tokens.map { it.uppercase(Locale.ROOT).trim('.', ',', '\'') }
        if (upperTokens.any { it in STRICT_KTP_LABEL_WORDS }) return null
        val nonKeywordTokens = upperTokens.filter { it !in NON_NAME_KEYWORDS }
        if (nonKeywordTokens.isEmpty()) return null

        // Format Title Case rapi (mis. "HITATUN" -> "Hitatun", "RAHMAT HIDAYAT" -> "Rahmat Hidayat")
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
 * Pelacak konsensus multi-frame untuk mencegah salah baca 1–2 frame akibat silau/getaran
 * dalam antrian distribusi bantuan yang ramai ("chaos"):
 * - Mewajibkan 3 frame identik (atau 4 frame jika header KTP terbaca Mukomuko namun NIK terdeteksi non-1706 akibat silau pada digit ke-4).
 * - Memprioritaskan penguncian saat Nama pemilik e-KTP juga sudah ikut tertangkap dengan benar.
 */
class KtpFrameConsensusTracker(
    private val requiredMatches: Int = 3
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

        val resolvedName = bestNameForNik.ifBlank { result.extractedName }
        // Kunci Anti-Kecurangan: karena kolom NIK & Nama dikunci (non-manual),
        // pemindai wajib memastikan Nama pemilik e-KTP juga terbaca sebelum mengunci frame.
        if (resolvedName.length < 3) {
            return null
        }

        // Jika header jelas bertuliskan KABUPATEN MUKOMUKO tetapi OCR membaca non-1706 (rawan salah baca 6↔1/0),
        // naikkan ambang konsensus menjadi 4 frame agar tidak terburu-buru mengunci digit yang silau.
        val effectiveThreshold = if (result.headerIndicatesMukomuko && !result.nikValidation.isMukomukoResident) {
            maxOf(requiredMatches + 1, 4)
        } else {
            requiredMatches
        }

        return if (consecutiveCount >= effectiveThreshold) {
            result.copy(extractedName = resolvedName)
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
