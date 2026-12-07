package com.example.util

import android.graphics.Canvas
import com.example.model.TteDocumentCategory
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Standar Nasional Tata Naskah Dinas & Penempatan Tanda Tangan Elektronik (TTE) QR Code
 * pada seluruh dokumen PDF resmi SIPAGAR KITA — Pusdalops-PB BPBD Kabupaten Mukomuko.
 *
 * Dua Lapisan Jaminan Presisi:
 * 1. **Lapisan Deterministik (Standard Slot Anchors)**:
 *    Setiap generator PDF resmi mendaftarkan koordinat presisi kolom tanda tangan (`pageIndex`,
 *    `centerXPt`, `topPt`, `bottomPt`, `maxWidthPt`, `preferredQrSizePt`) dalam kontrak standar
 *    yang disematkan ringkas pada trailer PDF (`%SIPAGAR_TTE_V1:...`) tanpa mengubah struktur xref.
 *    Saat Pejabat menyetujui TTE, `SuratKeluarPdfGenerator.stampQrOnExistingPdfAndSave` membaca
 *    jangkar persis ini terlebih dahulu sehingga QR TTE selalu tertanam tepat di tengah kolomnya.
 * 2. **Lapisan Visual Fallback (Table-Immune Slot Detection)**:
 *    Untuk PDF eksternal atau draf lama tanpa trailer jangkar, pendeteksi visual memisahkan
 *    secara ketat tata letak berbingkai (`RIGHT_BOX`, `RIGHT_PANEL`, `PAGE1_OPERATOR`) dari tata
 *    letak kolom terbuka (`LEFT`, `RIGHT`, `CENTER`, `TOP_LEFT`, `TOP_MID`, `TOP_RIGHT`,
 *    `RIGHT_STANDARD`) serta menolak sel tabel data di atas blok tanda tangan.
 */
object TteSignaturePlacementStandard {

    const val A4_WIDTH = 595
    const val A4_HEIGHT = 842
    const val STANDARD_MARGIN = 36f
    const val FOOTER_LINE_Y = 814f
    const val SAFE_CONTENT_BOTTOM_Y = 804f

    // Ukuran QR Code standar (point) per kelas tata letak kolom
    const val QR_SIZE_SINGLE_COL_PT = 64f
    const val QR_SIZE_MULTI_COL_PT = 58f
    const val QR_SIZE_FOUR_COL_PT = 50f
    const val QR_SIZE_BOXED_PT = 54f

    // Tinggi cadangan minimal (point) agar blok TTD tidak pernah menabrak footer halaman
    const val RESERVE_HEIGHT_PIRAMIDA_3_COL = 248f
    const val RESERVE_HEIGHT_LOGISTICS_3_PLUS_1 = 226f
    const val RESERVE_HEIGHT_DUAL_COL = 152f
    const val RESERVE_HEIGHT_SINGLE_COL = 156f
    const val RESERVE_HEIGHT_BOXED_PANEL = 112f

    // Ruang vertikal bersih minimal antara baris jabatan dan garis nama pejabat
    const val STANDARD_MULTI_COL_GAP_PT = 85f
    const val STANDARD_SINGLE_COL_GAP_PT = 88f

    const val SLOT_LEFT = "LEFT"
    const val SLOT_RIGHT = "RIGHT"
    const val SLOT_CENTER = "CENTER"
    const val SLOT_TOP_LEFT = "TOP_LEFT"
    const val SLOT_TOP_MID = "TOP_MID"
    const val SLOT_TOP_RIGHT = "TOP_RIGHT"
    const val SLOT_RIGHT_STANDARD = "RIGHT_STANDARD"
    const val SLOT_RIGHT_BOX = "RIGHT_BOX"
    const val SLOT_RIGHT_PANEL = "RIGHT_PANEL"
    const val SLOT_PAGE1_OPERATOR = "PAGE1_OPERATOR"

    private const val ANCHOR_MARKER = "%SIPAGAR_TTE_V1:"

    data class StandardSignatureSlotAnchor(
        val slotTag: String,
        val pageIndex: Int,
        val centerXPt: Float,
        val topPt: Float,
        val bottomPt: Float,
        val maxWidthPt: Float = 190f,
        val preferredQrSizePt: Float = QR_SIZE_MULTI_COL_PT
    ) {
        val normalizedTag: String get() = normalizeSlotTag(slotTag)
        val heightPt: Float get() = (bottomPt - topPt).coerceAtLeast(0f)

        fun isValid(): Boolean =
            normalizedTag.isNotBlank() &&
                pageIndex >= 0 &&
                centerXPt in 40f..(A4_WIDTH - 40f) &&
                topPt in 60f..(A4_HEIGHT - 55f) &&
                bottomPt in (topPt + 32f)..(A4_HEIGHT - 28f) &&
                maxWidthPt >= 60f
    }

    fun normalizeSlotTag(raw: String): String {
        return when (val upper = raw.trim().uppercase(Locale.ROOT)) {
            "MID" -> SLOT_CENTER
            else -> upper
        }
    }

    /**
     * Hanya layout bertipe kotak pengesahan berbingkai yang boleh mengaktifkan pencarian
     * kotak garis vertikal (`findEnclosedSignatureBox`). Semua blok tanda tangan terbuka
     * (`LEFT`, `RIGHT`, `CENTER`, `TOP_LEFT`, `TOP_MID`, `TOP_RIGHT`, `RIGHT_STANDARD`)
     * WAJIB menonaktifkan pencarian kotak agar sel tabel data di atasnya tidak pernah tertangkap.
     */
    fun isBoxedSignatureLayout(preferredColumn: String): Boolean {
        return when (normalizeSlotTag(preferredColumn)) {
            SLOT_PAGE1_OPERATOR, SLOT_RIGHT_BOX, SLOT_RIGHT_PANEL -> true
            else -> false
        }
    }

    /**
     * Resolusi standar & terpusat kolom penempatan TTE QR berdasarkan kategori dokumen,
     * nomor/perihal surat, dan metadata pejabat penandatangan (`[SLOT:...]`, jabatan, nama, role).
     */
    fun resolvePreferredColumn(
        mailType: String,
        nomorSurat: String = "",
        perihal: String = "",
        targetSignatoryJabatan: String = "",
        targetSignatoryRole: String = "",
        signerName: String = "",
        actorRole: String = ""
    ): String {
        val signerMeta = listOf(targetSignatoryJabatan, targetSignatoryRole, signerName, actorRole)
            .joinToString(" ")
            .lowercase(Locale.ROOT)
        val cleanType = mailType.trim().uppercase(Locale.ROOT)

        return when {
            cleanType == TteDocumentCategory.LAPORAN_HARIAN -> when {
                signerMeta.contains("[slot:operator_pusdalops]") ||
                    targetSignatoryJabatan.contains("operator", ignoreCase = true) ||
                    targetSignatoryRole.equals("Operator Pusdalops-PB", ignoreCase = true) -> SLOT_PAGE1_OPERATOR
                signerMeta.contains("[slot:koord_admin]") ||
                    signerMeta.contains("koord") ||
                    signerMeta.contains("administrasi") ||
                    signerMeta.contains("fitradinata") -> SLOT_LEFT
                signerMeta.contains("[slot:manajer_pusdalops]") ||
                    signerMeta.contains("manajer") ||
                    signerMeta.contains("hitatun") -> SLOT_RIGHT
                else -> SLOT_CENTER
            }

            cleanType == TteDocumentCategory.LAPORAN_DALA ||
                cleanType == TteDocumentCategory.REKAP_LAPORAN_BENCANA ||
                cleanType == "REKAP_LAPORAN_BENCANA" -> when {
                signerMeta.contains("[slot:koord_admin]") ||
                    signerMeta.contains("koord") ||
                    signerMeta.contains("administrasi") ||
                    signerMeta.contains("fitradinata") -> SLOT_LEFT
                signerMeta.contains("[slot:manajer_pusdalops]") ||
                    signerMeta.contains("manajer") ||
                    signerMeta.contains("hitatun") -> SLOT_RIGHT
                else -> SLOT_CENTER
            }

            cleanType == TteDocumentCategory.SURAT_JALAN_LOGISTIK -> when {
                signerMeta.contains("[slot:otoritas_gudang]") || signerMeta.contains("gudang") -> SLOT_TOP_LEFT
                signerMeta.contains("[slot:kurir_trc]") || signerMeta.contains("penyalur") || signerMeta.contains("trc") -> SLOT_TOP_MID
                signerMeta.contains("[slot:koordinator_posko]") || signerMeta.contains("posko") -> SLOT_TOP_RIGHT
                else -> SLOT_CENTER
            }

            cleanType == TteDocumentCategory.BERITA_ACARA_OPNAME -> when {
                signerMeta.contains("[slot:pengawas]") ||
                    signerMeta.contains("kepala pelaksana") ||
                    signerMeta.contains("kalak") ||
                    signerMeta.contains("ruri") -> SLOT_LEFT
                else -> SLOT_RIGHT
            }

            cleanType == TteDocumentCategory.BULETIN_CUACA_BMKG ||
                cleanType == TteDocumentCategory.PETA_CUACA_15_KECAMATAN ||
                cleanType == TteDocumentCategory.ANALISIS_TREN_BENCANA -> SLOT_RIGHT_BOX

            cleanType == TteDocumentCategory.DOKUMEN_TEKNIS_LITERASI ||
                cleanType == TteDocumentCategory.SOP_OPERASIONAL ||
                cleanType == TteDocumentCategory.DIREKTORI_RELAWAN -> SLOT_RIGHT_PANEL

            cleanType == TteDocumentCategory.SPT_TRC ||
                cleanType == TteDocumentCategory.SURAT_TUGAS_RELAWAN -> SLOT_RIGHT_STANDARD

            nomorSurat.contains("-J1/", ignoreCase = true) ||
                perihal.contains("Jenjang I ", ignoreCase = true) ||
                perihal.contains("Jenjang I•", ignoreCase = true) ||
                perihal.contains("Jenjang I •", ignoreCase = true) -> when {
                signerMeta.contains("[slot:pelapor_kanan]") -> SLOT_RIGHT
                signerMeta.contains("[slot:mengetahui_kiri]") -> SLOT_LEFT
                signerMeta.contains("operator") || signerMeta.contains("yudha") -> SLOT_RIGHT
                else -> SLOT_LEFT
            }

            nomorSurat.contains("-J2/", ignoreCase = true) ||
                perihal.contains("Jenjang II", ignoreCase = true) -> when {
                signerMeta.contains("[slot:mengetahui_kiri]") -> SLOT_LEFT
                signerMeta.contains("[slot:pelapor_kanan]") -> SLOT_RIGHT
                signerMeta.contains("kepala pelaksana") ||
                    signerMeta.contains("kalak") ||
                    signerMeta.contains("ruri") ||
                    signerMeta.contains("pengawas") -> SLOT_LEFT
                else -> SLOT_RIGHT
            }

            nomorSurat.contains("-J3/", ignoreCase = true) ||
                nomorSurat.contains("-J4/", ignoreCase = true) ||
                perihal.contains("Jenjang III", ignoreCase = true) ||
                perihal.contains("Jenjang IV", ignoreCase = true) -> SLOT_RIGHT

            else -> SLOT_RIGHT_STANDARD
        }
    }

    /**
     * Menghitung koordinat jangkar standar untuk 3 kolom Piramida Terbalik
     * (`LEFT` Koord. Admin, `RIGHT` Manajer Pusdalops-PB, `CENTER` Pengawas / Kalaksa).
     */
    fun buildPyramidAnchors(
        pageIndex: Int,
        pageWidth: Int,
        startY: Float,
        margin: Float = STANDARD_MARGIN
    ): List<StandardSignatureSlotAnchor> {
        val usableWidth = pageWidth - (margin * 2f)
        val colWidth = usableWidth / 3f
        val sideBoxMaxW = (colWidth + 24f).coerceIn(180f, 214f)
        val centerBoxMaxW = 216f.coerceAtMost(usableWidth * 0.58f)

        val leftColCenterX = margin + (colWidth * 0.55f)
        val centerColCenterX = pageWidth / 2f
        val rightColCenterX = pageWidth - margin - (colWidth * 0.55f)

        val row1Role2Y = startY + 12.5f
        val row1NameY = row1Role2Y + STANDARD_MULTI_COL_GAP_PT
        val row1SlotTop = row1Role2Y + 6f
        val row1SlotBottom = row1NameY - 11f

        val row1NipY = row1NameY + 12.5f
        val row2StartY = row1NipY + 16f
        val row2Role2Y = row2StartY + 12.5f
        val row2NameY = row2Role2Y + STANDARD_MULTI_COL_GAP_PT
        val row2SlotTop = row2Role2Y + 6f
        val row2SlotBottom = row2NameY - 11f

        return listOf(
            StandardSignatureSlotAnchor(
                slotTag = SLOT_LEFT,
                pageIndex = pageIndex,
                centerXPt = leftColCenterX,
                topPt = row1SlotTop,
                bottomPt = row1SlotBottom,
                maxWidthPt = sideBoxMaxW,
                preferredQrSizePt = QR_SIZE_MULTI_COL_PT
            ),
            StandardSignatureSlotAnchor(
                slotTag = SLOT_RIGHT,
                pageIndex = pageIndex,
                centerXPt = rightColCenterX,
                topPt = row1SlotTop,
                bottomPt = row1SlotBottom,
                maxWidthPt = sideBoxMaxW,
                preferredQrSizePt = QR_SIZE_MULTI_COL_PT
            ),
            StandardSignatureSlotAnchor(
                slotTag = SLOT_CENTER,
                pageIndex = pageIndex,
                centerXPt = centerColCenterX,
                topPt = row2SlotTop,
                bottomPt = row2SlotBottom,
                maxWidthPt = centerBoxMaxW,
                preferredQrSizePt = QR_SIZE_MULTI_COL_PT
            )
        )
    }

    /**
     * Menghitung dan menggambar QR Code tepat di tengah jangkar/slot standar tanpa menimpa teks.
     */
    fun drawQrCenteredInBounds(
        canvas: Canvas,
        centerXPt: Float,
        topPt: Float,
        bottomPt: Float,
        maxWidthPt: Float,
        verifyUrl: String,
        preferredQrSizePt: Float = QR_SIZE_MULTI_COL_PT
    ) {
        val padVertical = 3f
        val availH = ((bottomPt - topPt) - padVertical * 2f).coerceAtLeast(24f)
        val maxAllowedW = (maxWidthPt - 8f).coerceAtLeast(24f)
        val qrSize = availH.coerceIn(24f, minOf(preferredQrSizePt, maxAllowedW))
        val qrTop = topPt + (((bottomPt - topPt) - qrSize) / 2f).coerceAtLeast(padVertical)
        val qrLeft = centerXPt - (qrSize / 2f)
        QrCodeGenerator.drawQrVectorOnCanvas(
            canvas = canvas,
            content = verifyUrl,
            left = qrLeft,
            top = qrTop,
            sizePt = qrSize
        )
    }

    fun resolveMatchingAnchor(
        anchors: List<StandardSignatureSlotAnchor>,
        preferredColumn: String
    ): StandardSignatureSlotAnchor? {
        if (anchors.isEmpty()) return null
        val normPref = normalizeSlotTag(preferredColumn)
        if (normPref.isBlank()) return null
        return anchors.firstOrNull { it.normalizedTag == normPref && it.isValid() }
    }

    fun encodeAnchorsComment(anchors: List<StandardSignatureSlotAnchor>): String {
        val valid = anchors.filter { it.isValid() }.distinctBy { "${it.pageIndex}:${it.normalizedTag}" }
        if (valid.isEmpty()) return ""
        val serialized = valid.joinToString(";") { anchor ->
            listOf(
                anchor.pageIndex.toString(),
                anchor.normalizedTag,
                (anchor.centerXPt * 10f).roundToInt().toString(),
                (anchor.topPt * 10f).roundToInt().toString(),
                (anchor.bottomPt * 10f).roundToInt().toString(),
                (anchor.maxWidthPt * 10f).roundToInt().toString(),
                (anchor.preferredQrSizePt * 10f).roundToInt().toString()
            ).joinToString(",")
        }
        return "\n$ANCHOR_MARKER$serialized\n"
    }

    fun appendAnchorsToPdfBytes(
        pdfBytes: ByteArray,
        anchors: List<StandardSignatureSlotAnchor>
    ): ByteArray {
        val comment = encodeAnchorsComment(anchors)
        if (comment.isBlank() || pdfBytes.isEmpty()) return pdfBytes
        val tailLen = minOf(pdfBytes.size, 1536)
        val tailStr = String(pdfBytes, pdfBytes.size - tailLen, tailLen, Charsets.ISO_8859_1)
        if (tailStr.contains(ANCHOR_MARKER)) return pdfBytes
        val commentBytes = comment.toByteArray(Charsets.US_ASCII)
        val out = ByteArray(pdfBytes.size + commentBytes.size)
        System.arraycopy(pdfBytes, 0, out, 0, pdfBytes.size)
        System.arraycopy(commentBytes, 0, out, pdfBytes.size, commentBytes.size)
        return out
    }

    fun appendAnchorsToPdfFile(
        pdfFile: File,
        anchors: List<StandardSignatureSlotAnchor>
    ) {
        val comment = encodeAnchorsComment(anchors)
        if (comment.isBlank() || !pdfFile.exists() || pdfFile.length() <= 0L) return
        val existingTail = extractRawAnchorLineFromFile(pdfFile)
        if (!existingTail.isNullOrBlank()) return
        FileOutputStream(pdfFile, true).use { fos ->
            fos.write(comment.toByteArray(Charsets.US_ASCII))
            fos.flush()
        }
    }

    fun extractAnchorsFromPdfFile(pdfFile: File): List<StandardSignatureSlotAnchor> {
        if (!pdfFile.exists() || pdfFile.length() <= 0L) return emptyList()
        val line = extractRawAnchorLineFromFile(pdfFile) ?: return emptyList()
        return parseAnchorsPayload(line)
    }

    fun extractAnchorsFromPdfBytes(pdfBytes: ByteArray): List<StandardSignatureSlotAnchor> {
        if (pdfBytes.isEmpty()) return emptyList()
        val tailLen = minOf(pdfBytes.size, 1536)
        val tail = String(pdfBytes, pdfBytes.size - tailLen, tailLen, Charsets.ISO_8859_1)
        val idx = tail.lastIndexOf(ANCHOR_MARKER)
        if (idx < 0) return emptyList()
        val payload = tail.substring(idx + ANCHOR_MARKER.length).lineSequence().firstOrNull().orEmpty().trim()
        return parseAnchorsPayload(payload)
    }

    private fun extractRawAnchorLineFromFile(pdfFile: File): String? {
        return runCatching {
            val len = pdfFile.length()
            val readLen = minOf(len, 1536L).toInt()
            val buf = ByteArray(readLen)
            java.io.RandomAccessFile(pdfFile, "r").use { raf ->
                raf.seek(len - readLen)
                raf.readFully(buf)
            }
            val tail = String(buf, Charsets.ISO_8859_1)
            val idx = tail.lastIndexOf(ANCHOR_MARKER)
            if (idx < 0) null
            else tail.substring(idx + ANCHOR_MARKER.length).lineSequence().firstOrNull()?.trim()
        }.getOrNull()
    }

    private fun parseAnchorsPayload(payload: String): List<StandardSignatureSlotAnchor> {
        if (payload.isBlank()) return emptyList()
        return payload.split(';').mapNotNull { entry ->
            val parts = entry.split(',')
            if (parts.size < 6) return@mapNotNull null
            val pageIdx = parts[0].toIntOrNull() ?: return@mapNotNull null
            val tag = normalizeSlotTag(parts[1])
            val cx = parts[2].toFloatOrNull()?.div(10f) ?: return@mapNotNull null
            val top = parts[3].toFloatOrNull()?.div(10f) ?: return@mapNotNull null
            val bottom = parts[4].toFloatOrNull()?.div(10f) ?: return@mapNotNull null
            val maxW = parts[5].toFloatOrNull()?.div(10f) ?: return@mapNotNull null
            val qrSize = parts.getOrNull(6)?.toFloatOrNull()?.div(10f) ?: QR_SIZE_MULTI_COL_PT
            StandardSignatureSlotAnchor(
                slotTag = tag,
                pageIndex = pageIdx,
                centerXPt = cx,
                topPt = top,
                bottomPt = bottom,
                maxWidthPt = maxW,
                preferredQrSizePt = qrSize
            ).takeIf { it.isValid() }
        }
    }
}
