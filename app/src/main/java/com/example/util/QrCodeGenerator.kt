package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import kotlin.math.abs

data class QrMatrix(
    val version: Int,
    val size: Int,
    val modules: BooleanArray
) {
    fun get(x: Int, y: Int): Boolean = modules[y * size + x]
}

/**
 * Generator QR Code mandiri standar ISO/IEC 18004 (Byte Mode, Error Correction Level M, Versi 1–10)
 * beserta helper URL verifikasi Tanda Tangan Elektronik (TTE) SIPAGAR KITA BPBD Mukomuko.
 */
object QrCodeGenerator {

    const val VERIFY_BASE_URL = "https://sipagar-kita.web.app/verify/"
    const val DEEP_LINK_SCHEME = "sipagarkita"
    const val DEEP_LINK_HOST = "verify"

    fun buildVerifyUrl(docId: String): String {
        val clean = docId.trim()
        return "$VERIFY_BASE_URL$clean"
    }

    /**
     * Mengekstrak `doc_id` dari URL verifikasi (`https://sipagar-kita.web.app/verify/[doc_id]`,
     * `https://jazzakallah.web.app/verify/[doc_id]`, `sipagarkita://verify/[doc_id]`,
     * tautan dokumen Cloud Firestore `.../digital_signatures/[doc_id]`) ataupun input UUID / ID dokumen langsung.
     */
    fun extractDocIdFromVerifyUrl(rawInput: String?): String? {
        val trimmed = rawInput?.trim().orEmpty()
        if (trimmed.isBlank()) return null

        val candidate = if (trimmed.contains("://") || trimmed.contains("/verify/") || trimmed.contains("/digital_signatures/")) {
            val parsed = runCatching { Uri.parse(trimmed) }.getOrNull()
            val segments = parsed?.pathSegments.orEmpty()
            val verifyIdx = segments.indexOfFirst { it.equals("verify", ignoreCase = true) }
            val sigCollectionIdx = segments.indexOfFirst { it.equals("digital_signatures", ignoreCase = true) }
            when {
                verifyIdx >= 0 && verifyIdx + 1 < segments.size -> segments[verifyIdx + 1]
                sigCollectionIdx >= 0 && sigCollectionIdx + 1 < segments.size -> segments[sigCollectionIdx + 1]
                parsed?.scheme.equals(DEEP_LINK_SCHEME, ignoreCase = true) &&
                    parsed?.host.equals(DEEP_LINK_HOST, ignoreCase = true) ->
                    segments.firstOrNull()
                trimmed.contains("/verify/", ignoreCase = true) ->
                    trimmed.substringAfterLast("/verify/", "").substringBefore('?').substringBefore('#')
                trimmed.contains("/digital_signatures/", ignoreCase = true) ->
                    trimmed.substringAfterLast("/digital_signatures/", "").substringBefore('?').substringBefore('#')
                else -> ""
            }
        } else {
            trimmed
        }?.trim().orEmpty()

        return candidate.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]{4,128}$")) }
    }

    fun encodeMatrix(content: String): QrMatrix {
        val bytes = content.toByteArray(Charsets.UTF_8)
        val spec = VERSION_SPECS_EC_M.firstOrNull { bytes.size <= it.maxByteCapacity }
            ?: throw IllegalArgumentException("Teks QR melebihi kapasitas maksimal (${bytes.size} byte).")

        val codewords = buildDataCodewords(bytes, spec)
        val finalBits = interleaveAndAppendEc(codewords, spec)

        val size = spec.version * 4 + 17
        val isFunction = BooleanArray(size * size)
        val grid = BooleanArray(size * size)

        placeFinderAndSeparator(grid, isFunction, size, 0, 0)
        placeFinderAndSeparator(grid, isFunction, size, size - 7, 0)
        placeFinderAndSeparator(grid, isFunction, size, 0, size - 7)
        placeAlignmentPatterns(grid, isFunction, size, spec.version)
        placeTimingPatterns(grid, isFunction, size)

        // Dark module (ISO/IEC 18004 section 7.9)
        setFunctionModule(grid, isFunction, size, 8, 4 * spec.version + 9, true)

        // Reserve format info & optional version info areas
        reserveFormatInfo(isFunction, size)
        if (spec.version >= 7) {
            placeVersionInfo(grid, isFunction, size, spec.version)
        }

        // Place data bits in zig-zag order
        placeDataBits(grid, isFunction, size, finalBits)

        // Evaluate all 8 mask patterns and apply best penalty score
        var bestMask = 0
        var lowestPenalty = Int.MAX_VALUE
        for (mask in 0..7) {
            val candidate = grid.copyOf()
            applyMask(candidate, isFunction, size, mask)
            placeFormatInfo(candidate, size, mask)
            val penalty = computePenalty(candidate, size)
            if (penalty < lowestPenalty) {
                lowestPenalty = penalty
                bestMask = mask
            }
        }

        applyMask(grid, isFunction, size, bestMask)
        placeFormatInfo(grid, size, bestMask)
        return QrMatrix(version = spec.version, size = size, modules = grid)
    }

    fun generateBitmap(
        content: String,
        sizePx: Int = 360,
        quietZoneModules: Int = 2
    ): Bitmap {
        val matrix = encodeMatrix(content)
        val totalModules = matrix.size + quietZoneModules * 2
        val targetSize = sizePx.coerceAtLeast(totalModules)
        val scale = (targetSize / totalModules).coerceAtLeast(1)
        val bmpSize = totalModules * scale

        val pixels = IntArray(bmpSize * bmpSize) { Color.WHITE }
        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (matrix.get(x, y)) {
                    val startX = (x + quietZoneModules) * scale
                    val startY = (y + quietZoneModules) * scale
                    for (dy in 0 until scale) {
                        val rowOffset = (startY + dy) * bmpSize + startX
                        for (dx in 0 until scale) {
                            pixels[rowOffset + dx] = Color.BLACK
                        }
                    }
                }
            }
        }
        val rawBmp = Bitmap.createBitmap(bmpSize, bmpSize, Bitmap.Config.ARGB_8888)
        rawBmp.setPixels(pixels, 0, bmpSize, 0, 0, bmpSize, bmpSize)
        return if (bmpSize != targetSize) {
            Bitmap.createScaledBitmap(rawBmp, targetSize, targetSize, false).also {
                if (it !== rawBmp) rawBmp.recycle()
            }
        } else {
            rawBmp
        }
    }

    /**
     * Menggambar QR Code secara vektor presisi ke Canvas PDF (`PdfDocument`)
     * sehingga tajam tanpa pikselasi pada pembesaran berapapun.
     */
    fun drawQrVectorOnCanvas(
        canvas: Canvas,
        content: String,
        left: Float,
        top: Float,
        sizePt: Float,
        quietZoneModules: Int = 2
    ) {
        val matrix = encodeMatrix(content)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val modulePaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
            isAntiAlias = false
        }
        canvas.drawRect(left, top, left + sizePt, top + sizePt, bgPaint)

        val totalModules = matrix.size + quietZoneModules * 2
        val cell = sizePt / totalModules.toFloat()
        val bleed = 0.12f
        for (y in 0 until matrix.size) {
            for (x in 0 until matrix.size) {
                if (matrix.get(x, y)) {
                    val rx = left + (x + quietZoneModules) * cell
                    val ry = top + (y + quietZoneModules) * cell
                    canvas.drawRect(
                        rx,
                        ry,
                        rx + cell + bleed,
                        ry + cell + bleed,
                        modulePaint
                    )
                }
            }
        }

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }
        canvas.drawRect(RectF(left, top, left + sizePt, top + sizePt), borderPaint)
    }

    // --- ISO/IEC 18004 Internals (EC Level M, Versions 1..10) ---

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val dataCodewords: Int,
        val ecPerBlock: Int,
        val g1Blocks: Int,
        val g1DataLen: Int,
        val g2Blocks: Int,
        val g2DataLen: Int,
        val remainderBits: Int
    ) {
        val maxByteCapacity: Int
            get() = dataCodewords - if (version <= 9) 2 else 3
    }

    private val VERSION_SPECS_EC_M = listOf(
        VersionSpec(1, 26, 16, 10, 1, 16, 0, 0, 0),
        VersionSpec(2, 44, 28, 16, 1, 28, 0, 0, 7),
        VersionSpec(3, 70, 44, 26, 1, 44, 0, 0, 7),
        VersionSpec(4, 100, 64, 18, 2, 32, 0, 0, 7),
        VersionSpec(5, 134, 86, 24, 2, 43, 0, 0, 7),
        VersionSpec(6, 172, 108, 16, 4, 27, 0, 0, 7),
        VersionSpec(7, 196, 124, 18, 4, 31, 0, 0, 0),
        VersionSpec(8, 242, 154, 22, 2, 38, 2, 39, 0),
        VersionSpec(9, 292, 182, 22, 3, 36, 2, 37, 0),
        VersionSpec(10, 346, 216, 26, 4, 43, 1, 44, 0)
    )

    private val ALIGNMENT_POSITIONS = mapOf(
        1 to intArrayOf(),
        2 to intArrayOf(6, 18),
        3 to intArrayOf(6, 22),
        4 to intArrayOf(6, 26),
        5 to intArrayOf(6, 30),
        6 to intArrayOf(6, 34),
        7 to intArrayOf(6, 22, 38),
        8 to intArrayOf(6, 24, 42),
        9 to intArrayOf(6, 26, 46),
        10 to intArrayOf(6, 28, 50)
    )

    // Precomputed BCH(15,5) Format Strings for EC Level M (indicator 00) XOR 0x5412
    private val FORMAT_INFO_EC_M = intArrayOf(
        0x5412, 0x5125, 0x5E7C, 0x5B4B, 0x45F9, 0x40CE, 0x4F97, 0x4AA0
    )

    // Precomputed BCH(18,6) Version Strings for Versions 7..10
    private val VERSION_INFO_BITS = mapOf(
        7 to 0x07C94,
        8 to 0x085BC,
        9 to 0x09A99,
        10 to 0x0A4D3
    )

    private val GF_EXP = IntArray(512)
    private val GF_LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            GF_EXP[i] = x
            GF_LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) {
            GF_EXP[i] = GF_EXP[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return GF_EXP[GF_LOG[a] + GF_LOG[b]]
    }

    private fun rsComputeRemainder(data: IntArray, ecCount: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until ecCount) {
            val next = IntArray(gen.size + 1)
            val root = GF_EXP[i]
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], root)
            }
            gen = next
        }
        val rem = IntArray(ecCount)
        for (b in data) {
            val factor = b xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecCount - 1)
            rem[ecCount - 1] = 0
            for (j in 0 until ecCount) {
                rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
            }
        }
        return rem
    }

    private fun buildDataCodewords(bytes: ByteArray, spec: VersionSpec): IntArray {
        val bits = ArrayList<Int>(spec.dataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add((value ushr i) and 1)
            }
        }

        // Byte mode = 0100
        appendBits(0b0100, 4)
        val charCountBits = if (spec.version <= 9) 8 else 16
        appendBits(bytes.size, charCountBits)
        for (b in bytes) {
            appendBits(b.toInt() and 0xFF, 8)
        }

        val totalDataBits = spec.dataCodewords * 8
        val terminator = minOf(4, totalDataBits - bits.size)
        repeat(terminator) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val codewords = IntArray(spec.dataCodewords)
        val byteCount = bits.size / 8
        for (i in 0 until byteCount) {
            var v = 0
            for (j in 0 until 8) {
                v = (v shl 1) or bits[i * 8 + j]
            }
            codewords[i] = v
        }
        var padIdx = byteCount
        var toggle = true
        while (padIdx < spec.dataCodewords) {
            codewords[padIdx++] = if (toggle) 0xEC else 0x11
            toggle = !toggle
        }
        return codewords
    }

    private fun interleaveAndAppendEc(dataCodewords: IntArray, spec: VersionSpec): BooleanArray {
        val dataBlocks = ArrayList<IntArray>()
        val ecBlocks = ArrayList<IntArray>()
        var offset = 0

        for (i in 0 until spec.g1Blocks) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.g1DataLen)
            offset += spec.g1DataLen
            dataBlocks.add(block)
            ecBlocks.add(rsComputeRemainder(block, spec.ecPerBlock))
        }
        for (i in 0 until spec.g2Blocks) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.g2DataLen)
            offset += spec.g2DataLen
            dataBlocks.add(block)
            ecBlocks.add(rsComputeRemainder(block, spec.ecPerBlock))
        }

        val stream = ArrayList<Int>(spec.totalCodewords)
        val maxDataLen = maxOf(spec.g1DataLen, spec.g2DataLen)
        for (col in 0 until maxDataLen) {
            for (block in dataBlocks) {
                if (col < block.size) stream.add(block[col])
            }
        }
        for (col in 0 until spec.ecPerBlock) {
            for (ec in ecBlocks) {
                stream.add(ec[col])
            }
        }

        val bitResult = BooleanArray(stream.size * 8 + spec.remainderBits)
        var bitPos = 0
        for (cw in stream) {
            for (b in 7 downTo 0) {
                bitResult[bitPos++] = ((cw ushr b) and 1) == 1
            }
        }
        return bitResult
    }

    private fun setFunctionModule(
        grid: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        x: Int,
        y: Int,
        value: Boolean
    ) {
        if (x in 0 until size && y in 0 until size) {
            val idx = y * size + x
            grid[idx] = value
            isFunction[idx] = true
        }
    }

    private fun placeFinderAndSeparator(
        grid: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        startX: Int,
        startY: Int
    ) {
        for (dy in -1..7) {
            for (dx in -1..7) {
                val x = startX + dx
                val y = startY + dy
                if (x !in 0 until size || y !in 0 until size) continue
                val dark = dx in 0..6 && dy in 0..6 && (
                    dx == 0 || dx == 6 || dy == 0 || dy == 6 ||
                        (dx in 2..4 && dy in 2..4)
                    )
                setFunctionModule(grid, isFunction, size, x, y, dark)
            }
        }
    }

    private fun placeAlignmentPatterns(
        grid: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        version: Int
    ) {
        val centers = ALIGNMENT_POSITIONS[version] ?: return
        for (cy in centers) {
            for (cx in centers) {
                if ((cx == 6 && cy == 6) ||
                    (cx == 6 && cy == size - 7) ||
                    (cx == size - 7 && cy == 6)
                ) {
                    continue
                }
                for (dy in -2..2) {
                    for (dx in -2..2) {
                        val dark = maxOf(abs(dx), abs(dy)) != 1
                        setFunctionModule(grid, isFunction, size, cx + dx, cy + dy, dark)
                    }
                }
            }
        }
    }

    private fun placeTimingPatterns(grid: BooleanArray, isFunction: BooleanArray, size: Int) {
        for (i in 8 until size - 8) {
            val dark = (i % 2) == 0
            setFunctionModule(grid, isFunction, size, i, 6, dark)
            setFunctionModule(grid, isFunction, size, 6, i, dark)
        }
    }

    private fun reserveFormatInfo(isFunction: BooleanArray, size: Int) {
        for (i in 0..8) {
            if (i != 6) {
                isFunction[8 * size + i] = true
                isFunction[i * size + 8] = true
            }
        }
        for (i in 0..7) {
            isFunction[8 * size + (size - 1 - i)] = true
            isFunction[(size - 1 - i) * size + 8] = true
        }
    }

    private fun placeVersionInfo(grid: BooleanArray, isFunction: BooleanArray, size: Int, version: Int) {
        val bits = VERSION_INFO_BITS[version] ?: return
        for (i in 0 until 18) {
            val dark = ((bits ushr i) and 1) == 1
            val a = size - 11 + (i % 3)
            val b = i / 3
            setFunctionModule(grid, isFunction, size, a, b, dark)
            setFunctionModule(grid, isFunction, size, b, a, dark)
        }
    }

    private fun placeDataBits(
        grid: BooleanArray,
        isFunction: BooleanArray,
        size: Int,
        bits: BooleanArray
    ) {
        var bitIdx = 0
        var upward = true
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right--
            for (vert in 0 until size) {
                val y = if (upward) size - 1 - vert else vert
                for (j in 0..1) {
                    val x = right - j
                    val idx = y * size + x
                    if (!isFunction[idx]) {
                        grid[idx] = bitIdx < bits.size && bits[bitIdx]
                        bitIdx++
                    }
                }
            }
            upward = !upward
            right -= 2
        }
    }

    private fun applyMask(grid: BooleanArray, isFunction: BooleanArray, size: Int, mask: Int) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val idx = y * size + x
                if (isFunction[idx]) continue
                val invert = when (mask) {
                    0 -> (y + x) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (y + x) % 3 == 0
                    4 -> ((y / 2) + (x / 3)) % 2 == 0
                    5 -> ((y * x) % 2) + ((y * x) % 3) == 0
                    6 -> (((y * x) % 2) + ((y * x) % 3)) % 2 == 0
                    else -> (((y + x) % 2) + ((y * x) % 3)) % 2 == 0
                }
                if (invert) grid[idx] = !grid[idx]
            }
        }
    }

    private fun placeFormatInfo(grid: BooleanArray, size: Int, mask: Int) {
        val bits = FORMAT_INFO_EC_M[mask]
        for (i in 0..14) {
            val dark = ((bits ushr i) and 1) == 1
            // Copy 1: top-left around finder
            when {
                i < 6 -> grid[8 * size + i] = dark
                i == 6 -> grid[8 * size + 7] = dark
                i == 7 -> grid[8 * size + 8] = dark
                i == 8 -> grid[7 * size + 8] = dark
                else -> grid[(14 - i) * size + 8] = dark
            }
            // Copy 2: bottom-left & top-right
            if (i < 8) {
                grid[8 * size + (size - 1 - i)] = dark
            } else {
                grid[(size - 15 + i) * size + 8] = dark
            }
        }
    }

    private fun computePenalty(grid: BooleanArray, size: Int): Int {
        var penalty = 0
        // N1: 5+ consecutive same-color modules in row or col
        for (y in 0 until size) {
            var runColor = grid[y * size]
            var runLen = 1
            for (x in 1 until size) {
                val c = grid[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        for (x in 0 until size) {
            var runColor = grid[x]
            var runLen = 1
            for (y in 1 until size) {
                val c = grid[y * size + x]
                if (c == runColor) {
                    runLen++
                } else {
                    if (runLen >= 5) penalty += 3 + (runLen - 5)
                    runColor = c
                    runLen = 1
                }
            }
            if (runLen >= 5) penalty += 3 + (runLen - 5)
        }
        // N2: 2x2 same-color blocks
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val c = grid[y * size + x]
                if (grid[y * size + x + 1] == c &&
                    grid[(y + 1) * size + x] == c &&
                    grid[(y + 1) * size + x + 1] == c
                ) {
                    penalty += 3
                }
            }
        }
        // N4: dark module ratio deviation from 50%
        var darkCount = 0
        for (m in grid) if (m) darkCount++
        val total = size * size
        val k = abs((darkCount * 20) - (total * 10)) / total
        penalty += k * 10
        return penalty
    }
}
