package com.example.util

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

/**
 * Standar Baku Penempatan Tanda Tangan Elektronik (TTE) QR Code SIPAGAR KITA.
 *
 * Menjamin dua lapis akurasi penempatan QR TTE pada seluruh 14 kategori dokumen resmi:
 * 1. Lapis Utama (Deterministik 100%): Setiap generator PDF menyematkan koordinat presisi
 *    ruang tanda tangan (antara baris jabatan dan baris nama pejabat) sebagai jangkar metadata
 *    komentar PDF (`%SIPAGAR_TTE_V1:...`) di bagian akhir berkas PDF. Saat pejabat menandatangani
 *    dokumen, `SuratKeluarPdfGenerator.stampQrOnExistingPdfAndSave` membaca koordinat jangkar ini
 *    secara langsung sehingga QR TTE tidak mungkin melenceng ke tabel data di atasnya.
 * 2. Lapis Cadangan (Visual Fallback Anti-Tabel): Untuk dokumen PDF lama yang belum memiliki
 *    jangkar metadata, pemindai piksel memisahkan tata letak kotak tunggal (`RIGHT_BOX`, `RIGHT_PANEL`,
 *    `PAGE1_OPERATOR`) dari tata letak kolom terbuka (`LEFT`, `RIGHT`, `CENTER`, `TOP_LEFT`, `TOP_MID`,
 *    `TOP_RIGHT`, `RIGHT_STANDARD`) serta mengabaikan seluruh baris tabel data berbingkai multi-kolom.
 */
object TteSignaturePlacementStandard {

    const val A4_WIDTH_PT = 595
    const val A4_HEIGHT_PT = 842
    const val FOOTER_LINE_Y = 815f
    const val SAFE_BOTTOM_ABOVE_FOOTER_Y = 788f

    // Tinggi reservasi standar sebelum menggambar blok tanda tangan agar tidak pernah memotong footer
    const val RESERVE_HEIGHT_PIRAMIDA_3_COL = 248f
    const val RESERVE_HEIGHT_LOGISTICS_3_PLUS_1 = 226f
    const val RESERVE_HEIGHT_DUAL_ROW = 132f
    const val RESERVE_HEIGHT_DUAL_COL = 132f
    const val RESERVE_HEIGHT_SINGLE_STANDARD = 136f

    // Jarak vertikal standar antara baris jabatan dan baris nama pejabat
    const val STANDARD_MULTI_COL_GAP_PT = 85f
    const val STANDARD_SINGLE_COL_GAP_PT = 85f

    // Ukuran QR standar (dalam satuan point PDF A4)
    const val QR_SIZE_BOXED_PT = 46f
    const val QR_SIZE_FOUR_COL_PT = 48f
    const val QR_SIZE_MULTI_COL_PT = 56f
    const val QR_SIZE_SINGLE_COL_PT = 60f

    // Identifier kolom standar
    const val SLOT_LEFT = "LEFT"
    const val SLOT_RIGHT = "RIGHT"
    const val SLOT_CENTER = "CENTER"
    const val SLOT_TOP_LEFT = "TOP_LEFT"
    const val SLOT_TOP_MID = "TOP_MID"
    const val SLOT_TOP_RIGHT = "TOP_RIGHT"
    const val SLOT_PAGE1_OPERATOR = "PAGE1_OPERATOR"
    const val SLOT_RIGHT_BOX = "RIGHT_BOX"
    const val SLOT_RIGHT_PANEL = "RIGHT_PANEL"
    const val SLOT_RIGHT_STANDARD = "RIGHT_STANDARD"

    private const val ANCHOR_MARKER_PREFIX = "%SIPAGAR_TTE_V1:"

    /**
     * Koordinat presisi ruang kosong QR TTE di antara baris jabatan (topPt) dan baris nama (bottomPt).
     */
    data class StandardSignatureSlotAnchor(
        val slotTag: String,
        val pageIndex: Int,
        val centerXPt: Float,
        val topPt: Float,
        val bottomPt: Float,
        val maxWidthPt: Float = 160f,
        val preferredQrSizePt: Float = QR_SIZE_MULTI_COL_PT
    ) {
        val centerYPt: Float
            get() = (topPt + bottomPt) * 0.5f

        val heightPt: Float
            get() = (bottomPt - topPt).coerceAtLeast(1f)
    }

    fun normalizeSlotTag(rawTag: String): String {
        return when (rawTag.trim().uppercase(Locale.ROOT)) {
            SLOT_LEFT, "KIRI" -> SLOT_LEFT
            SLOT_RIGHT, "KANAN" -> SLOT_RIGHT
            SLOT_CENTER, "MID", "MIDDLE", "TENGAH" -> SLOT_CENTER
            SLOT_TOP_LEFT -> SLOT_TOP_LEFT
            SLOT_TOP_MID -> SLOT_TOP_MID
            SLOT_TOP_RIGHT -> SLOT_TOP_RIGHT
            SLOT_PAGE1_OPERATOR, "OPERATOR" -> SLOT_PAGE1_OPERATOR
            SLOT_RIGHT_BOX, "BOX_RIGHT" -> SLOT_RIGHT_BOX
            SLOT_RIGHT_PANEL, "PANEL_RIGHT" -> SLOT_RIGHT_PANEL
            SLOT_RIGHT_STANDARD, "STANDARD_RIGHT" -> SLOT_RIGHT_STANDARD
            else -> SLOT_RIGHT_STANDARD
        }
    }

    /**
     * Apakah kode slot merupakan tata letak kotak pengesahan berbingkai tunggal?
     * Untuk slot non-kotak (Piramida 3 kolom, 3+1 Logistik, 2 kolom Stock Opname, Surat Keluar),
     * detektor DILARANG menggunakan detektor kotak berbingkai agar sel tabel data di atas blok
     * tanda tangan tidak pernah salah terdeteksi sebagai kotak tanda tangan.
     */
    fun isBoxedSignatureLayout(preferredColumn: String): Boolean {
        return when (normalizeSlotTag(preferredColumn)) {
            SLOT_RIGHT_BOX, SLOT_RIGHT_PANEL, SLOT_PAGE1_OPERATOR -> true
            else -> false
        }
    }

    /**
     * Menentukan apakah blok tanda tangan dengan kebutuhan tinggi [requiredHeightPt] masih muat
     * di halaman saat ini tanpa menabrak garis footer resmi (`FOOTER_LINE_Y = 815f`).
     */
    fun needsPageBreakForSignatureBlock(
        currentY: Float,
        requiredHeightPt: Float,
        pageHeight: Int = A4_HEIGHT_PT
    ): Boolean {
        val safeFooterLimit = (pageHeight - 30f).coerceAtMost(FOOTER_LINE_Y - 6f)
        return currentY + requiredHeightPt > safeFooterLimit
    }

    /**
     * Memetakan kategori dokumen (14 kategori TTE) dan jabatan/peran pejabat ke kode slot standar.
     */
    fun resolvePreferredColumn(
        mailType: String,
        nomorSurat: String = "",
        perihal: String = "",
        targetSignatoryJabatan: String = "",
        targetSignatoryRole: String = "",
        signerRole: String = "",
        signerName: String = "",
        actorRole: String = ""
    ): String {
        val typeNorm = mailType.trim().uppercase(Locale.ROOT)
        val nomorNorm = nomorSurat.trim().uppercase(Locale.ROOT)
        val perihalNorm = perihal.trim().uppercase(Locale.ROOT)
        val jabNorm = targetSignatoryJabatan.trim().lowercase(Locale.ROOT)
        val targetRoleNorm = targetSignatoryRole.trim().lowercase(Locale.ROOT)
        val roleNorm = signerRole.trim().lowercase(Locale.ROOT)
        val actorNorm = actorRole.trim().lowercase(Locale.ROOT)
        val nameNorm = signerName.trim().lowercase(Locale.ROOT)
        val combined = "$jabNorm $targetRoleNorm $roleNorm $actorNorm"

        // 1. SURAT JALAN LOGISTIK (Formasi 3+1: Otoritas Gudang, Kurir TRC, Koord Posko + Kalak)
        if (
            typeNorm == "SURAT_JALAN" ||
            typeNorm == "SURAT_JALAN_LOGISTIK" ||
            typeNorm.contains("SURAT_JALAN") ||
            typeNorm.contains("LOGISTIK") ||
            nomorNorm.contains("BA-LOG") ||
            perihalNorm.contains("SURAT JALAN LOGISTIK")
        ) {
            return when {
                combined.contains("kepala pelaksana") ||
                    combined.contains("kalak") ||
                    combined.contains("pengawas") ||
                    nameNorm.contains("ruri irwandi") -> SLOT_CENTER
                combined.contains("gudang") ||
                    combined.contains("logistik") ||
                    combined.contains("otoritas") -> SLOT_TOP_LEFT
                combined.contains("posko") ||
                    combined.contains("penerima") -> SLOT_TOP_RIGHT
                combined.contains("trc") ||
                    combined.contains("kurir") ||
                    combined.contains("penyalur") ||
                    combined.contains("komandan") -> SLOT_TOP_MID
                else -> SLOT_CENTER
            }
        }

        // 2. BERITA ACARA STOCK OPNAME POSKO (Formasi 2 Kolom Sejajar: Kiri = Kepala Posko, Kanan = Otoritas Gudang)
        if (
            typeNorm == "STOCK_OPNAME" ||
            typeNorm == "BERITA_ACARA_STOCK_OPNAME" ||
            typeNorm.contains("STOCK_OPNAME") ||
            perihalNorm.contains("STOCK OPNAME")
        ) {
            return when {
                combined.contains("gudang") ||
                    combined.contains("logistik") ||
                    combined.contains("otoritas") -> SLOT_RIGHT
                combined.contains("posko") ||
                    combined.contains("koordinator") ||
                    combined.contains("kepala posko") -> SLOT_LEFT
                else -> SLOT_RIGHT
            }
        }

        // 3. LAPORAN HARIAN PUSDALOPS, KAJIAN DALA, REKAP LAPORAN BENCANA, ANALITIK BULANAN
        //    (Formasi Piramida Terbalik 3 Kolom; khusus Laporan Harian Hal. 1 memiliki kotak Operator)
        if (
            typeNorm == "LAPORAN_HARIAN" ||
            typeNorm == "LAPORAN_DALA" ||
            typeNorm == "KAJIAN_DALA" ||
            typeNorm == "REKAP_LAPORAN" ||
            typeNorm == "REKAP_LAPORAN_BENCANA" ||
            typeNorm == "TREN_BENCANA" ||
            typeNorm == "ANALISIS_TREN_BENCANA" ||
            typeNorm == "ANALITIK_KEBENCANAAN_BULANAN" ||
            typeNorm.contains("DALA") ||
            typeNorm.contains("REKAP") ||
            typeNorm.contains("TREN") ||
            typeNorm.contains("ANALITIK") ||
            perihalNorm.contains("REKAPITULASI") ||
            perihalNorm.contains("LAPORAN HARIAN") ||
            perihalNorm.contains("KAJIAN DALA")
        ) {
            val targetCombined = "$jabNorm $targetRoleNorm $roleNorm"
            if (typeNorm == "LAPORAN_HARIAN" || perihalNorm.contains("LAPORAN HARIAN")) {
                when {
                    jabNorm.contains("[slot:operator_pusdalops]") || jabNorm.contains("[slot:operator]") ->
                        return SLOT_PAGE1_OPERATOR
                    jabNorm.contains("[slot:supervisor_pusdalops]") || jabNorm.contains("[slot:supervisor]") ->
                        return SLOT_RIGHT
                    jabNorm.contains("[slot:koord_admin]") ->
                        return SLOT_LEFT
                    jabNorm.contains("[slot:manajer_pusdalops]") ->
                        return SLOT_RIGHT
                    jabNorm.contains("[slot:pengawas]") ->
                        return SLOT_CENTER
                    targetCombined.contains("supervisor") || nameNorm.contains("destri") ->
                        return SLOT_RIGHT
                    targetCombined.contains("operator") || targetCombined.contains("petugas piket") || nameNorm.contains("yudha") ->
                        return SLOT_PAGE1_OPERATOR
                }
            }
            if (typeNorm == "REKAP_LAPORAN" || typeNorm == "REKAP_LAPORAN_BENCANA" || typeNorm.contains("REKAP") || perihalNorm.contains("REKAPITULASI")) {
                when {
                    jabNorm.contains("[slot:operator_pusdalops]") || jabNorm.contains("[slot:operator]") ||
                        targetCombined.contains("operator") || targetCombined.contains("petugas piket") || nameNorm.contains("yudha") ->
                        return SLOT_LEFT
                    jabNorm.contains("[slot:supervisor_pusdalops]") || jabNorm.contains("[slot:supervisor]") ||
                        targetCombined.contains("supervisor") || nameNorm.contains("destri") ->
                        return SLOT_RIGHT
                }
            }
            return when {
                targetCombined.contains("supervisor") ||
                    nameNorm.contains("destri") -> SLOT_RIGHT
                targetCombined.contains("manajer") ||
                    nameNorm.contains("hitatun") -> SLOT_RIGHT
                targetCombined.contains("administrasi") ||
                    targetCombined.contains("koord") ||
                    targetCombined.contains("koordinator") ||
                    nameNorm.contains("aan fitradinata") -> SLOT_LEFT
                targetCombined.contains("pengawas") ||
                    targetCombined.contains("kepala pelaksana") ||
                    targetCombined.contains("kalak") ||
                    targetCombined.contains("kabid") ||
                    nameNorm.contains("ruri irwandi") ||
                    nameNorm.contains("bujang wandi") ||
                    nameNorm.contains("ahmad hidayat") -> SLOT_CENTER
                else -> SLOT_CENTER
            }
        }

        // 4. LAPORAN RESMI RILIS & LAPORAN BERJENJANG BPBD (J1, J2, J3, J4 - mendukung 1 kolom atau 2 kolom berjenjang)
        //    Standar Baku Berjenjang J1–J4:
        //    - Kolom KIRI (SLOT_LEFT)  : Pejabat / Petugas Pelapor & Penyusun (Operator pada J1, Manajer pada J2)
        //    - Kolom KANAN (SLOT_RIGHT): Pejabat Mengetahui / Atasan Penerima Laporan (Manajer pada J1, Kepala Pelaksana BPBD pada J2–J4)
        if (
            typeNorm == "LAPORAN_RESMI_BPBD" ||
            typeNorm.contains("RILIS") ||
            nomorNorm.contains("RILIS-PB") ||
            nomorNorm.contains("-LAP-J1") ||
            nomorNorm.contains("-LAP-J2") ||
            nomorNorm.contains("-LAP-J3") ||
            nomorNorm.contains("-LAP-J4") ||
            perihalNorm.contains("[JENJANG ")
        ) {
            val isJ1Tier = nomorNorm.contains("-J1") || perihalNorm.contains("JENJANG I ") || perihalNorm.contains("JENJANG I•") || perihalNorm.contains("PIKET -> MANAJER")
            val isJ2Tier = nomorNorm.contains("-J2") || perihalNorm.contains("JENJANG II") || perihalNorm.contains("MANAJER -> KALAKSA")
            val signerIsKalaksa = combined.contains("kepala pelaksana") ||
                combined.contains("kalak") ||
                combined.contains("pengawas") ||
                nameNorm.contains("ruri irwandi")

            return when {
                // Jika penanda tangan adalah Kepala Pelaksana BPBD, selalu tempatkan di sebelah KANAN (SLOT_RIGHT)
                signerIsKalaksa -> SLOT_RIGHT
                combined.contains("mengetahui_kanan") ||
                    combined.contains("pelapor_kanan") -> SLOT_RIGHT
                combined.contains("pelapor_kiri") ||
                    combined.contains("mengetahui_kiri") -> SLOT_LEFT
                isJ1Tier -> when {
                    // Pada J1 (Operator -> Manajer): Operator/Pelapor di KIRI (SLOT_LEFT), Manajer/Mengetahui di KANAN (SLOT_RIGHT)
                    combined.contains("manajer") || nameNorm.contains("hitatun") -> SLOT_RIGHT
                    else -> SLOT_LEFT
                }
                isJ2Tier -> {
                    // Pada J2 (Manajer -> Kalaksa): Pelapor (Manajer) di KIRI (SLOT_LEFT), Kalaksa di KANAN (SLOT_RIGHT)
                    SLOT_LEFT
                }
                else -> SLOT_RIGHT
            }
        }

        // 5. PETA CUACA 15 KECAMATAN & TABEL PRAKIRAAN CUACA BMKG (Kotak Pengesahan Kanan Bawah)
        if (
            typeNorm == "PETA_CUACA" ||
            typeNorm == "PRAKIRAAN_BMKG" ||
            typeNorm == "PETA_CUACA_15_KECAMATAN" ||
            typeNorm == "TABEL_PRAKIRAAN_CUACA_BMKG" ||
            typeNorm.contains("CUACA") ||
            typeNorm.contains("BMKG")
        ) {
            return SLOT_RIGHT_BOX
        }

        // 6. DOKUMEN PANEL PENGESAHAN BERBINGKAI KANAN (Direktori Relawan, SOP, Panduan Teknis, Proposal, Presentasi, Hukum, Keynote)
        if (
            typeNorm == "DIREKTORI_RELAWAN" ||
            typeNorm == "SOP_OPERASIONAL" ||
            typeNorm == "DOK_TEKNIS" ||
            typeNorm == "DOKUMEN_TEKNIS_LITERASI" ||
            typeNorm == "PROPOSAL_KERJASAMA_DEV" ||
            typeNorm == "NASKAH_PRESENTASI_DEV" ||
            typeNorm == "PANDUAN_TEKNIS_ARSITEKTUR" ||
            typeNorm == "DOKUMEN_ HUKUM_LITERASI" ||
            typeNorm == "DOKUMEN_HUKUM_LITERASI" ||
            typeNorm == "NASKAH_KEYNOTE_LAUNCHING" ||
            typeNorm.contains("DOK_TEKNIS") ||
            typeNorm.contains("KEYNOTE")
        ) {
            return SLOT_RIGHT_PANEL
        }

        // 7. SURAT KELUAR SEKRETARIAT, SPT TRC, SURAT TUGAS RELAWAN, FORM RAPID TRC (Kolom Tanda Tangan Standar Kanan)
        if (
            typeNorm == "OUTGOING" ||
            typeNorm == "SURAT_KELUAR_SEKRETARIAT" ||
            typeNorm == "SPT_TRC" ||
            typeNorm == "SURAT_TUGAS_RELAWAN" ||
            typeNorm == "FORM_RAPID_TRC" ||
            typeNorm.contains("FORM_RAPID")
        ) {
            return SLOT_RIGHT_STANDARD
        }

        // Fallback berdasarkan kata kunci jabatan bila kategori surat bersifat umum
        return when {
            combined.contains("operator") -> SLOT_PAGE1_OPERATOR
            combined.contains("supervisor") || nameNorm.contains("destri") -> SLOT_RIGHT
            combined.contains("manajer") || nameNorm.contains("hitatun") -> SLOT_RIGHT
            combined.contains("administrasi") || nameNorm.contains("aan fitradinata") -> SLOT_LEFT
            else -> SLOT_RIGHT_STANDARD
        }
    }

    /**
     * Menghitung jangkar standar kolom kanan (Supervisor Pusdalops-PB) untuk Laporan Harian
     * dengan koordinat yang identik persis dengan [SLOT_RIGHT] pada blok tanda tangan yang sudah ada.
     */
    fun buildDailyReportSupervisorAnchors(
        pageIndex: Int,
        pageWidth: Int = A4_WIDTH_PT,
        startY: Float,
        margin: Float
    ): List<StandardSignatureSlotAnchor> {
        return buildPyramidAnchors(
            pageIndex = pageIndex,
            pageWidth = pageWidth,
            startY = startY,
            margin = margin
        ).filter { it.slotTag == SLOT_RIGHT }
    }

    /**
     * Menghitung 2 jangkar standar sejajar untuk dokumen Pusdalops sesuai Perka BNPB No. 15/2012:
     * - Kolom KIRI ([SLOT_LEFT]): Operator Pusdalops-PB
     * - Kolom KANAN ([SLOT_RIGHT]): Supervisor Pusdalops-PB BPBD Mukomuko
     */
    fun buildDualOperatorSupervisorAnchors(
        pageIndex: Int,
        pageWidth: Int = A4_WIDTH_PT,
        startY: Float,
        margin: Float
    ): List<StandardSignatureSlotAnchor> {
        return buildPyramidAnchors(
            pageIndex = pageIndex,
            pageWidth = pageWidth,
            startY = startY,
            margin = margin
        ).filter { it.slotTag == SLOT_LEFT || it.slotTag == SLOT_RIGHT }
    }

    /**
     * Menghitung 3 jangkar standar untuk Blok Tanda Tangan Piramida Terbalik 3 Kolom
     * (Koord. Administrasi di Kiri Baris 1, Manajer Pusdalops-PB di Kanan Baris 1,
     * dan Pengawas di Tengah Baris 2).
     */
    fun buildPyramidAnchors(
        pageIndex: Int,
        pageWidth: Int = A4_WIDTH_PT,
        startY: Float,
        margin: Float
    ): List<StandardSignatureSlotAnchor> {
        val usableWidth = pageWidth - (margin * 2f)
        val colWidth = usableWidth / 3f
        val sideBoxMaxW = (colWidth + 24f).coerceIn(180f, 214f)
        val centerBoxMaxW = 216f.coerceAtMost(usableWidth * 0.58f)

        val leftCenterX = margin + (colWidth * 0.55f)
        val midCenterX = pageWidth / 2f
        val rightCenterX = pageWidth - margin - (colWidth * 0.55f)

        val row1Role2Y = startY + 12.5f
        val row1NameY = row1Role2Y + STANDARD_MULTI_COL_GAP_PT
        val row1SlotTop = row1Role2Y + 6f
        val row1SlotBottom = row1NameY - 11f
        val row1NipY = row1NameY + 12.5f

        val row2Role1Y = row1NipY + 16f
        val row2Role2Y = row2Role1Y + 12.5f
        val row2NameY = row2Role2Y + STANDARD_MULTI_COL_GAP_PT
        val row2SlotTop = row2Role2Y + 6f
        val row2SlotBottom = row2NameY - 11f

        return listOf(
            StandardSignatureSlotAnchor(
                slotTag = SLOT_LEFT,
                pageIndex = pageIndex,
                centerXPt = leftCenterX,
                topPt = row1SlotTop,
                bottomPt = row1SlotBottom,
                maxWidthPt = sideBoxMaxW,
                preferredQrSizePt = QR_SIZE_MULTI_COL_PT
            ),
            StandardSignatureSlotAnchor(
                slotTag = SLOT_RIGHT,
                pageIndex = pageIndex,
                centerXPt = rightCenterX,
                topPt = row1SlotTop,
                bottomPt = row1SlotBottom,
                maxWidthPt = sideBoxMaxW,
                preferredQrSizePt = QR_SIZE_MULTI_COL_PT
            ),
            StandardSignatureSlotAnchor(
                slotTag = SLOT_CENTER,
                pageIndex = pageIndex,
                centerXPt = midCenterX,
                topPt = row2SlotTop,
                bottomPt = row2SlotBottom,
                maxWidthPt = centerBoxMaxW,
                preferredQrSizePt = QR_SIZE_MULTI_COL_PT
            )
        )
    }

    /**
     * Menggambar QR Code TTE secara terpusat di dalam slot [topPt..bottomPt] sekitar [centerXPt]
     * dengan lencana putih bersih berbingkai tipis agar mudah dipindai kamera.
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
        val availableHeight = (bottomPt - topPt).coerceAtLeast(30f)
        val maxSizeByHeight = (availableHeight - 6f).coerceIn(28f, 64f)
        val maxSizeByWidth = (maxWidthPt * 0.56f).coerceIn(28f, 64f)
        val qrSizePt = minOf(preferredQrSizePt, maxSizeByHeight, maxSizeByWidth).coerceIn(28f, 62f)
        val centerY = (topPt + bottomPt) * 0.5f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
        }

        val half = qrSizePt * 0.5f
        val badgeRect = RectF(
            centerXPt - half - 2.2f,
            centerY - half - 2.2f,
            centerXPt + half + 2.2f,
            centerY + half + 2.2f
        )
        canvas.drawRoundRect(badgeRect, 3.5f, 3.5f, bgPaint)
        canvas.drawRoundRect(badgeRect, 3.5f, 3.5f, borderPaint)

        QrCodeGenerator.drawQrVectorOnCanvas(
            canvas = canvas,
            content = verifyUrl,
            left = centerXPt - half,
            top = centerY - half,
            sizePt = qrSizePt
        )
    }

    /**
     * Menyematkan daftar jangkar slot tanda tangan ke bagian komentar trailer PDF (`%SIPAGAR_TTE_V1:...`).
     * Komentar PDF yang diawali `%` sepenuhnya valid menurut spesifikasi ISO 32000 (PDF 1.4/1.7)
     * dan diabaikan oleh pembaca PDF biasa, tetapi dapat dibaca instan oleh mesin stempel TTE.
     */
    fun appendAnchorsToPdfBytes(
        pdfBytes: ByteArray,
        anchors: List<StandardSignatureSlotAnchor>
    ): ByteArray {
        if (pdfBytes.isEmpty() || anchors.isEmpty()) return pdfBytes

        // Cegah duplikasi trailer jika pdfBytes sudah memiliki trailer yang sama
        val existing = extractAnchorsFromPdfBytes(pdfBytes)
        val mergedMap = linkedMapOf<String, StandardSignatureSlotAnchor>()
        existing.forEach { a -> mergedMap["${a.pageIndex}:${a.slotTag.uppercase(Locale.ROOT)}"] = a }
        anchors.forEach { a -> mergedMap["${a.pageIndex}:${a.slotTag.uppercase(Locale.ROOT)}"] = a }

        val cleanBytes = stripAnchorTrailerFromPdfBytes(pdfBytes)
        val payload = mergedMap.values.joinToString(";") { a ->
            String.format(
                Locale.US,
                "%s@%d=%.1f,%.1f,%.1f,%.1f,%.1f",
                a.slotTag.uppercase(Locale.ROOT),
                a.pageIndex,
                a.centerXPt,
                a.topPt,
                a.bottomPt,
                a.maxWidthPt,
                a.preferredQrSizePt
            )
        }
        val trailerComment = "\n$ANCHOR_MARKER_PREFIX$payload\n"
        val trailerBytes = trailerComment.toByteArray(Charsets.US_ASCII)

        val out = ByteArrayOutputStream(cleanBytes.size + trailerBytes.size)
        out.write(cleanBytes)
        out.write(trailerBytes)
        return out.toByteArray()
    }

    fun appendAnchorsToPdfFile(
        pdfFile: File?,
        anchors: List<StandardSignatureSlotAnchor>
    ) {
        if (pdfFile == null || !pdfFile.exists() || anchors.isEmpty()) return
        runCatching {
            val bytes = pdfFile.readBytes()
            val updated = appendAnchorsToPdfBytes(bytes, anchors)
            pdfFile.writeBytes(updated)
        }
    }

    fun extractAnchorsFromPdfFile(pdfFile: File?): List<StandardSignatureSlotAnchor> {
        if (pdfFile == null || !pdfFile.exists() || pdfFile.length() <= 0L) return emptyList()
        return runCatching {
            val len = pdfFile.length().toInt()
            val tailSize = minOf(len, 4096)
            val bytes = pdfFile.inputStream().use { input ->
                if (len > tailSize) {
                    input.skip((len - tailSize).toLong())
                }
                input.readBytes()
            }
            extractAnchorsFromTailString(String(bytes, Charsets.ISO_8859_1))
        }.getOrDefault(emptyList())
    }

    fun extractAnchorsFromPdfBytes(pdfBytes: ByteArray): List<StandardSignatureSlotAnchor> {
        if (pdfBytes.isEmpty()) return emptyList()
        val tailSize = minOf(pdfBytes.size, 4096)
        val tailStr = String(
            pdfBytes,
            pdfBytes.size - tailSize,
            tailSize,
            Charsets.ISO_8859_1
        )
        return extractAnchorsFromTailString(tailStr)
    }

    /**
     * Mencari jangkar yang cocok dengan [preferredColumn] dari daftar jangkar dokumen.
     */
    fun resolveMatchingAnchor(
        anchors: List<StandardSignatureSlotAnchor>,
        preferredColumn: String,
        targetPageIndex: Int? = null
    ): StandardSignatureSlotAnchor? {
        if (anchors.isEmpty()) return null
        val pref = preferredColumn.trim().uppercase(Locale.ROOT)
        val candidates = if (targetPageIndex != null) {
            anchors.filter { it.pageIndex == targetPageIndex }
        } else {
            anchors
        }
        if (candidates.isEmpty()) return null

        // 1. Exact slot tag match (prioritaskan halaman terakhir bila ada beberapa halaman kecuali PAGE1_OPERATOR)
        val exactMatches = candidates.filter { it.slotTag.equals(pref, ignoreCase = true) }
        if (exactMatches.isNotEmpty()) {
            return if (pref == SLOT_PAGE1_OPERATOR) {
                exactMatches.minByOrNull { it.pageIndex }
            } else {
                exactMatches.maxByOrNull { it.pageIndex }
            }
        }

        // 2. Kompatibilitas alias antar-slot kanan (RIGHT_STANDARD <-> RIGHT_BOX <-> RIGHT_PANEL <-> RIGHT)
        val compatibleTags = when (pref) {
            SLOT_RIGHT_STANDARD -> listOf(SLOT_RIGHT, SLOT_RIGHT_PANEL, SLOT_RIGHT_BOX)
            SLOT_RIGHT_PANEL -> listOf(SLOT_RIGHT_BOX, SLOT_RIGHT_STANDARD, SLOT_RIGHT)
            SLOT_RIGHT_BOX -> listOf(SLOT_RIGHT_PANEL, SLOT_RIGHT_STANDARD, SLOT_RIGHT)
            SLOT_RIGHT -> listOf(SLOT_RIGHT_STANDARD, SLOT_RIGHT_PANEL, SLOT_RIGHT_BOX)
            SLOT_CENTER -> listOf(SLOT_RIGHT_STANDARD, SLOT_RIGHT)
            else -> emptyList()
        }
        for (alias in compatibleTags) {
            val aliasMatches = candidates.filter { it.slotTag.equals(alias, ignoreCase = true) }
            if (aliasMatches.isNotEmpty()) {
                return aliasMatches.maxByOrNull { it.pageIndex }
            }
        }

        return null
    }

    private fun stripAnchorTrailerFromPdfBytes(pdfBytes: ByteArray): ByteArray {
        val tailSize = minOf(pdfBytes.size, 4096)
        val offset = pdfBytes.size - tailSize
        val tailStr = String(pdfBytes, offset, tailSize, Charsets.ISO_8859_1)
        val markerIdx = tailStr.indexOf("\n$ANCHOR_MARKER_PREFIX")
        if (markerIdx < 0) {
            val directIdx = tailStr.indexOf(ANCHOR_MARKER_PREFIX)
            if (directIdx < 0) return pdfBytes
            return pdfBytes.copyOf(offset + directIdx)
        }
        return pdfBytes.copyOf(offset + markerIdx)
    }

    private fun extractAnchorsFromTailString(tailStr: String): List<StandardSignatureSlotAnchor> {
        val idx = tailStr.lastIndexOf(ANCHOR_MARKER_PREFIX)
        if (idx < 0) return emptyList()
        val lineEnd = tailStr.indexOf('\n', idx).let { if (it < 0) tailStr.length else it }
        val payload = tailStr.substring(idx + ANCHOR_MARKER_PREFIX.length, lineEnd).trim()
        if (payload.isEmpty()) return emptyList()

        val result = mutableListOf<StandardSignatureSlotAnchor>()
        for (entry in payload.split(";")) {
            val trimmed = entry.trim()
            if (trimmed.isEmpty()) continue
            val eqIdx = trimmed.indexOf('=')
            val atIdx = trimmed.indexOf('@')
            if (eqIdx <= 0 || atIdx <= 0 || atIdx >= eqIdx) continue

            val slotTag = trimmed.substring(0, atIdx).trim().uppercase(Locale.ROOT)
            val pageIndex = trimmed.substring(atIdx + 1, eqIdx).trim().toIntOrNull() ?: continue
            val coords = trimmed.substring(eqIdx + 1).split(",").mapNotNull { it.trim().toFloatOrNull() }
            if (coords.size < 3) continue

            val centerX = coords[0]
            val top = coords[1]
            val bottom = coords[2]
            val maxW = coords.getOrElse(3) { 160f }
            val prefQr = coords.getOrElse(4) { QR_SIZE_MULTI_COL_PT }

            if (bottom > top && centerX > 0f) {
                result.add(
                    StandardSignatureSlotAnchor(
                        slotTag = slotTag,
                        pageIndex = pageIndex,
                        centerXPt = centerX,
                        topPt = top,
                        bottomPt = bottom,
                        maxWidthPt = maxW,
                        preferredQrSizePt = prefQr
                    )
                )
            }
        }
        return result
    }
}
