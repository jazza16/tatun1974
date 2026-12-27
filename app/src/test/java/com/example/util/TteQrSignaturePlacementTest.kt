package com.example.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.TteApprovalRepository
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TteQrSignaturePlacementTest {

    @Test
    fun qrSlotDetection_placesQrStrictlyInsideSignatureBoxesAndColumnsAcrossAllDocumentLayouts() {
        val context = RuntimeEnvironment.getApplication()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val tteRepo = TteApprovalRepository.getInstance(context)
        tteRepo.clearConfidentialCache()
        val officerAuth = OfficerAuthManager(context)
        officerAuth.loginOfficerDirectly(
            name = "HITATUN ARAZAK",
            badgeId = "197401282006041006",
            shift = "Shift Siaga 24 Jam",
            role = "Manajer Pusdalops-PB"
        )

        val pageW = ReportExporter.A4_PAGE_WIDTH
        val pageH = ReportExporter.A4_PAGE_HEIGHT
        val renderScale = 1.55f
        val bmpW = (pageW * renderScale).toInt()
        val bmpH = (pageH * renderScale).toInt()

        fun renderPageBitmap(drawBlock: (Canvas) -> Unit): Bitmap {
            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)
            canvas.save()
            canvas.scale(renderScale, renderScale)
            drawBlock(canvas)
            canvas.restore()
            return bmp
        }

        try {
            // 1. TABEL PRAKIRAAN CUACA HARIAN BMKG (RIGHT_BOX):
            //    Kotak TTE berada di pojok kanan bawah (margin = 36, sigBox ~347..559 x ~690..806).
            //    QR WAJIB berada di DALAM sigBox (antara "Disahkan Oleh" dan "HITATUN ARAZAK / NIP."),
            //    BUKAN di luar/bawah kotak di atas footer.
            val bmkgBmp = renderPageBitmap { canvas ->
                ReportExporter.drawBmkgForecastPageToCanvas(
                    context = context,
                    canvas = canvas,
                    pageWidth = pageW,
                    pageHeight = pageH,
                    allDistrictsSummary = emptyList()
                )
            }
            val bmkgSlot = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(
                bitmap = bmkgBmp,
                pageWidth = pageW,
                pageHeight = pageH,
                preferredColumn = "RIGHT_BOX"
            )
            assertNotNull("Slot TTE pada Tabel Cuaca BMKG harus terdeteksi di dalam kotak pengesahan", bmkgSlot)
            bmkgSlot!!
            assertTrue("Pusat X QR BMKG harus berada di dalam sigBox kanan (${bmkgSlot.centerX})", bmkgSlot.centerX in 415f..490f)
            assertTrue("Batas atas QR BMKG (${bmkgSlot.topPt}) harus di bawah teks 'Disahkan Oleh'", bmkgSlot.topPt in 650f..710f)
            assertTrue("Batas bawah QR BMKG (${bmkgSlot.bottomPt}) TIDAK boleh keluar ke bawah kotak TTE", bmkgSlot.bottomPt <= 796f)
            assertTrue("Tinggi ruang QR BMKG (${bmkgSlot.heightPt}) harus cukup untuk merender QR jelas", bmkgSlot.heightPt >= 40f)

            // Verifikasi piksel aktual setelah stempel QR: QR berada di dalam kotak & tidak ada piksel QR di bawah kotak
            Canvas(bmkgBmp).apply {
                save()
                scale(renderScale, renderScale)
                SuratKeluarPdfGenerator.drawCenteredQrInSignatureSlot(
                    canvas = this,
                    slot = bmkgSlot,
                    verifyUrl = QrCodeGenerator.buildVerifyUrl("bmkg-verify-12345")
                )
                restore()
            }
            var darkInsideSlot = 0
            val slotX0 = ((bmkgSlot.centerX - 24f) * renderScale).toInt().coerceIn(0, bmpW - 1)
            val slotX1 = ((bmkgSlot.centerX + 24f) * renderScale).toInt().coerceIn(0, bmpW - 1)
            val slotY0 = ((bmkgSlot.topPt + 4f) * renderScale).toInt().coerceIn(0, bmpH - 1)
            val slotY1 = ((bmkgSlot.bottomPt - 4f) * renderScale).toInt().coerceIn(0, bmpH - 1)
            for (py in slotY0..slotY1) {
                for (px in slotX0..slotX1) {
                    val pixel = bmkgBmp.getPixel(px, py)
                    if (Color.red(pixel) < 80 && Color.green(pixel) < 80 && Color.blue(pixel) < 80) {
                        darkInsideSlot++
                    }
                }
            }
            assertTrue("Piksel hitam QR Code harus tergambar nyata di dalam kotak TTE BMKG ($darkInsideSlot)", darkInsideSlot > 80)

            var darkBelowBox = 0
            val belowY0 = ((bmkgSlot.bottomPt + 24f) * renderScale).toInt().coerceIn(0, bmpH - 1)
            val belowY1 = (810f * renderScale).toInt().coerceIn(belowY0, bmpH - 1)
            for (py in belowY0..belowY1) {
                for (px in slotX0..slotX1) {
                    val pixel = bmkgBmp.getPixel(px, py)
                    if (Color.red(pixel) < 80 && Color.green(pixel) < 80 && Color.blue(pixel) < 80) {
                        darkBelowBox++
                    }
                }
            }
            assertTrue("Tidak boleh ada piksel QR Code di luar bawah kotak TTE di atas footer ($darkBelowBox)", darkBelowBox == 0)
            bmkgBmp.recycle()

            // 2. PIRAMIDA TERBALIK 3 KOLOM (Laporan Harian Hal. 2/3, DaLA, Rekap Bencana):
            val pyramidTopY = 470f
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 9.5f
            }
            val pyramidBmp = renderPageBitmap { canvas ->
                canvas.drawText("PENUTUP & REKOMENDASI TINDAK LANJUT DARURAT BENCANA", 40f, 380f, textPaint)
                ReportExporter.drawBlokTandaTanganPiramidaTerbalik(
                    canvas = canvas,
                    pageWidth = pageW,
                    startY = pyramidTopY,
                    margin = 40f,
                    context = context
                )
            }
            val leftSlot = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(pyramidBmp, pageW, pageH, "LEFT")
            assertNotNull("Slot LEFT Piramida Terbalik harus terdeteksi", leftSlot)
            assertTrue("LEFT centerX (${leftSlot!!.centerX}) harus di kolom kiri", leftSlot.centerX in 95f..185f)
            assertTrue("LEFT Y (${leftSlot.topPt}..${leftSlot.bottomPt}) harus di baris 1 Piramida", leftSlot.topPt in 478f..545f && leftSlot.bottomPt <= 610f)

            val rightSlot = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(pyramidBmp, pageW, pageH, "RIGHT")
            assertNotNull("Slot RIGHT Piramida Terbalik harus terdeteksi", rightSlot)
            assertTrue("RIGHT centerX (${rightSlot!!.centerX}) harus di kolom kanan", rightSlot.centerX in 410f..500f)
            assertTrue("RIGHT Y (${rightSlot.topPt}..${rightSlot.bottomPt}) harus di baris 1 Piramida", rightSlot.topPt in 478f..545f && rightSlot.bottomPt <= 610f)

            Canvas(pyramidBmp).apply {
                save()
                scale(renderScale, renderScale)
                SuratKeluarPdfGenerator.drawCenteredQrInSignatureSlot(
                    canvas = this,
                    slot = leftSlot,
                    verifyUrl = QrCodeGenerator.buildVerifyUrl("doc-left-1111")
                )
                SuratKeluarPdfGenerator.drawCenteredQrInSignatureSlot(
                    canvas = this,
                    slot = rightSlot,
                    verifyUrl = QrCodeGenerator.buildVerifyUrl("doc-right-2222")
                )
                restore()
            }

            val centerSlot = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(pyramidBmp, pageW, pageH, "CENTER")
            assertNotNull("Slot CENTER Baris 2 Piramida Terbalik harus terdeteksi meski Baris 1 sudah bertanda tangan", centerSlot)
            assertTrue("CENTER centerX (${centerSlot!!.centerX}) harus di tengah halaman", centerSlot.centerX in 255f..340f)
            assertTrue("CENTER Y (${centerSlot.topPt}..${centerSlot.bottomPt}) harus di baris 2 Piramida", centerSlot.topPt in 600f..675f && centerSlot.bottomPt <= 750f)
            pyramidBmp.recycle()

            // 3. KOTAK PENGESAHAN KANAN BERBINGKAI DI ATAS TENGAH HALAMAN (Dokumen Teknis / SOP RIGHT_PANEL):
            val boxTop = 410f
            val boxBottom = 518f
            val techPanelBmp = renderPageBitmap { canvas ->
                val fillPaint = Paint().apply { color = Color.rgb(248, 250, 252) }
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(203, 213, 225)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                }
                val boxRect = RectF(330f, boxTop, 559f, boxBottom)
                canvas.drawRoundRect(boxRect, 6f, 6f, fillPaint)
                canvas.drawRoundRect(boxRect, 6f, 6f, strokePaint)
                val centered = Paint(textPaint).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 7.2f
                }
                canvas.drawText("Disahkan Oleh: Kepala Pelaksana BPBD Mukomuko", boxRect.centerX(), boxTop + 12f, centered)
                canvas.drawText("RURI IRWANDI, ST, MT", boxRect.centerX(), boxBottom - 14.5f, centered)
                canvas.drawText("NIP. 197906072006041011", boxRect.centerX(), boxBottom - 5.5f, centered)
            }
            val techSlot = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(techPanelBmp, pageW, pageH, "RIGHT_PANEL")
            assertNotNull("Slot RIGHT_PANEL berbingkai tipis #CBD5E1 harus terdeteksi", techSlot)
            assertTrue("CENTER X RIGHT_PANEL (${techSlot!!.centerX}) harus di tengah kotak", techSlot.centerX in 415f..475f)
            assertTrue("QR RIGHT_PANEL (${techSlot.topPt}..${techSlot.bottomPt}) harus di dalam kotak", techSlot.topPt >= boxTop + 10f && techSlot.bottomPt <= boxBottom - 12f)
            techPanelBmp.recycle()

            // 4. FORMASI 3+1 SURAT JALAN LOGISTIK (TOP_LEFT, TOP_MID, TOP_RIGHT, CENTER):
            val logisticsBmp = renderPageBitmap { canvas ->
                val cPaint = Paint(textPaint).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 8.4f
                }
                listOf(
                    Triple(pageW * 0.205f, "Otoritas Gudang", "PETUGAS GUDANG"),
                    Triple(pageW * 0.500f, "Penyalur / Kurir TRC", "KOMANDAN TRC"),
                    Triple(pageW * 0.795f, "Koordinator Posko", "KOORD. POSKO")
                ).forEach { (cx, role, name) ->
                    canvas.drawText(role, cx, 470f, cPaint)
                    canvas.drawText(name, cx, 560f, cPaint)
                }
                canvas.drawText("Mengetahui, Kepala Pelaksana BPBD", pageW * 0.50f, 610f, cPaint)
                canvas.drawText("RURI IRWANDI, ST, MT", pageW * 0.50f, 705f, cPaint)
            }
            val topLeft = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(logisticsBmp, pageW, pageH, "TOP_LEFT")
            val topMid = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(logisticsBmp, pageW, pageH, "TOP_MID")
            val topRight = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(logisticsBmp, pageW, pageH, "TOP_RIGHT")
            val bottomKalak = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(logisticsBmp, pageW, pageH, "CENTER")
            assertNotNull(topLeft)
            assertNotNull(topMid)
            assertNotNull(topRight)
            assertNotNull(bottomKalak)
            assertTrue(topLeft!!.centerX in 75f..165f && topLeft.bottomPt <= 575f)
            assertTrue(topMid!!.centerX in 255f..340f && topMid.bottomPt <= 575f)
            assertTrue(topRight!!.centerX in 430f..520f && topRight.bottomPt <= 575f)
            assertTrue(bottomKalak!!.centerX in 255f..340f && bottomKalak.topPt >= 605f)
            logisticsBmp.recycle()

            // 5. SURAT KELUAR / SPT TRC (RIGHT_STANDARD) DENGAN KOTAK ARSIP KIRI:
            val outgoingBmp = renderPageBitmap { canvas ->
                val infoRect = RectF(40f, 609f, 293.8f, 701f)
                canvas.drawRoundRect(infoRect, 5f, 5f, Paint().apply { color = Color.rgb(248, 250, 252) })
                canvas.drawRoundRect(infoRect, 5f, 5f, Paint().apply {
                    color = Color.rgb(203, 213, 225)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                })
                val sigCentered = Paint(textPaint).apply {
                    textAlign = Paint.Align.CENTER
                    textSize = 9.5f
                }
                val sigCx = 431.4f
                canvas.drawText("KEPALA PELAKSANA BPBD KABUPATEN MUKOMUKO", sigCx, 597f, sigCentered)
                canvas.drawText("RURI IRWANDI, ST, MT", sigCx, 697f, sigCentered)
                canvas.drawText("NIP. 197906072006041011", sigCx, 710f, sigCentered)
            }
            val outgoingSlot = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(outgoingBmp, pageW, pageH, "RIGHT_STANDARD")
            assertNotNull("Slot RIGHT_STANDARD Surat Keluar harus terdeteksi", outgoingSlot)
            assertTrue("Slot Surat Keluar (${outgoingSlot!!.centerX}) harus di tengah kolom tanda tangan kanan", outgoingSlot.centerX in 395f..475f)
            assertTrue("Slot Surat Keluar (${outgoingSlot.topPt}..${outgoingSlot.bottomPt}) harus di antara jabatan & nama", outgoingSlot.topPt in 595f..630f && outgoingSlot.bottomPt in 675f..705f)
            outgoingBmp.recycle()
        } finally {
            tteRepo.clearConfidentialCache()
            officerAuth.clearSavedOfficerIdentity()
        }
    }

    @Test
    fun rekapitulasiTableAbovePyramid_neverCapturesDataTableCellForLeftRightOrCenter() {
        val context = RuntimeEnvironment.getApplication()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val tteRepo = TteApprovalRepository.getInstance(context)
        tteRepo.clearConfidentialCache()
        val officerAuth = OfficerAuthManager(context)
        officerAuth.loginOfficerDirectly(
            name = "HITATUN ARAZAK",
            badgeId = "197401282006041006",
            shift = "Shift Siaga 24 Jam",
            role = "Manajer Pusdalops-PB"
        )

        val pageW = ReportExporter.A4_PAGE_WIDTH
        val pageH = ReportExporter.A4_PAGE_HEIGHT
        val renderScale = 1.55f
        val bmpW = (pageW * renderScale).toInt()
        val bmpH = (pageH * renderScale).toInt()

        try {
            val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(Color.WHITE)
            canvas.save()
            canvas.scale(renderScale, renderScale)

            val margin = 36f
            val contentW = pageW - (margin * 2f)
            val gridBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(180, 194, 210)
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            val headerFillPaint = Paint().apply { color = Color.rgb(241, 245, 249) }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(15, 23, 42)
                textSize = 8.0f
            }

            // Simulasikan header + tabel 6 kolom REKAPITULASI (kolom ke-6 lebar 146.4 pt tepat di x=412.6..559)
            // dengan beberapa baris tinggi (~90 pt per baris) sehingga meniru persis struktur yang memicu
            // Screenshot_20261207-094212 sebelum perbaikan.
            canvas.drawText("REKAPITULASI RESMI LAPORAN BENCANA WARGA TERVALIDASI", 120f, 128f, textPaint)
            val colWeights = floatArrayOf(0.055f, 0.125f, 0.16f, 0.255f, 0.125f, 0.28f)
            val colBounds = FloatArray(colWeights.size + 1)
            colBounds[0] = margin
            for (i in colWeights.indices) {
                colBounds[i + 1] = colBounds[i] + (contentW * colWeights[i])
            }
            var tableY = 148f
            canvas.drawRect(margin, tableY, pageW - margin, tableY + 19f, headerFillPaint)
            canvas.drawRect(margin, tableY, pageW - margin, tableY + 19f, gridBorderPaint)
            for (i in 1 until colWeights.size) {
                canvas.drawLine(colBounds[i], tableY, colBounds[i], tableY + 19f, gridBorderPaint)
            }
            tableY += 19f

            val rowHeights = listOf(96f, 88f, 82f)
            rowHeights.forEachIndexed { rIdx, rh ->
                canvas.drawRect(margin, tableY, pageW - margin, tableY + rh, gridBorderPaint)
                for (i in 1 until colWeights.size) {
                    canvas.drawLine(colBounds[i], tableY, colBounds[i], tableY + rh, gridBorderPaint)
                }
                canvas.drawText("Baris ${rIdx + 1}", colBounds[1] + 6f, tableY + 18f, textPaint)
                canvas.drawText("Catatan TRC baris ${rIdx + 1}", colBounds[5] + 6f, tableY + 18f, textPaint)
                tableY += rh
            }

            val pyramidTopY = tableY + 26f
            ReportExporter.drawBlokTandaTanganPiramidaTerbalik(
                canvas = canvas,
                pageWidth = pageW,
                startY = pyramidTopY,
                margin = margin,
                context = context
            )
            ReportExporter.drawFooterAtribusiResmi(canvas, pageW, pageH, margin)
            canvas.restore()

            val leftSlot = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(bmp, pageW, pageH, "LEFT")
            val rightSlot = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(bmp, pageW, pageH, "RIGHT")
            val centerSlot = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(bmp, pageW, pageH, "CENTER")

            assertNotNull("Slot LEFT harus terdeteksi pada blok Piramida bawah", leftSlot)
            assertNotNull("Slot RIGHT (Manajer Pusdalops-PB) harus terdeteksi pada blok Piramida bawah", rightSlot)
            assertNotNull("Slot CENTER (Pengawas) harus terdeteksi pada baris 2 Piramida bawah", centerSlot)

            assertTrue(
                "Slot LEFT (${leftSlot!!.topPt}..${leftSlot.bottomPt}) TIDAK boleh melenceng ke tabel di atas ($pyramidTopY)",
                leftSlot.topPt >= pyramidTopY && leftSlot.bottomPt <= pyramidTopY + 110f
            )
            assertTrue(
                "Slot RIGHT (${rightSlot!!.topPt}..${rightSlot.bottomPt}) TIDAK boleh melenceng ke sel Catatan TRC di atas ($pyramidTopY)",
                rightSlot.topPt >= pyramidTopY && rightSlot.bottomPt <= pyramidTopY + 110f &&
                    rightSlot.centerX in 410f..510f
            )
            assertTrue(
                "Slot CENTER (${centerSlot!!.topPt}..${centerSlot.bottomPt}) harus berada di baris 2 di atas footer (${TteSignaturePlacementStandard.FOOTER_LINE_Y})",
                centerSlot.topPt >= pyramidTopY + 125f &&
                    centerSlot.bottomPt <= TteSignaturePlacementStandard.FOOTER_LINE_Y - 12f
            )
            bmp.recycle()
        } finally {
            tteRepo.clearConfidentialCache()
            officerAuth.clearSavedOfficerIdentity()
        }
    }

    @Test
    fun logisticsWaybillThreePlusOne_withBorderedTableAbove_placesTopSlotsInRow1AndCenterInRow2() {
        val pageW = ReportExporter.A4_PAGE_WIDTH
        val pageH = ReportExporter.A4_PAGE_HEIGHT
        val renderScale = 1.55f
        val bmp = Bitmap.createBitmap((pageW * renderScale).toInt(), (pageH * renderScale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        canvas.save()
        canvas.scale(renderScale, renderScale)

        val margin = 36f
        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(160, 174, 192)
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.4f
        }

        // Gambar tabel barang logistik berbingkai di bagian atas (y = 120..360)
        val tableCols = floatArrayOf(36f, 80f, 240f, 360f, 460f, 559f)
        var ty = 120f
        repeat(3) {
            canvas.drawRect(margin, ty, pageW - margin, ty + 80f, gridPaint)
            for (cx in tableCols) {
                canvas.drawLine(cx, ty, cx, ty + 80f, gridPaint)
            }
            canvas.drawText("Komoditas Logistik", tableCols[1] + 6f, ty + 16f, textPaint)
            ty += 80f
        }

        // Gambar formasi tanda tangan 3+1 di bawah tabel (y = 445..710)
        val cPaint = Paint(textPaint).apply { textAlign = Paint.Align.CENTER }
        val cols = listOf(
            pageW * 0.205f to "OTORITAS GUDANG BPBD",
            pageW * 0.500f to "TIM REAKSI CEPAT (TRC)",
            pageW * 0.795f to "KOORDINATOR POSKO PENERIMA"
        )
        cols.forEach { (cx, role) ->
            canvas.drawText(role, cx, 456f, cPaint)
            canvas.drawText("PEJABAT BARIS SATU", cx, 528f, cPaint)
        }
        canvas.drawText("KEPALA PELAKSANA BPBD KABUPATEN MUKOMUKO", pageW * 0.50f, 590f, cPaint)
        canvas.drawText("RURI IRWANDI, ST, MT", pageW * 0.50f, 666f, cPaint)
        canvas.restore()

        val topLeft = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(bmp, pageW, pageH, "TOP_LEFT")
        val topMid = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(bmp, pageW, pageH, "TOP_MID")
        val topRight = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(bmp, pageW, pageH, "TOP_RIGHT")
        val center = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(bmp, pageW, pageH, "CENTER")

        assertNotNull(topLeft)
        assertNotNull(topMid)
        assertNotNull(topRight)
        assertNotNull(center)
        assertTrue("TOP_LEFT (${topLeft!!.topPt}) harus berada di baris 1 di bawah tabel", topLeft.topPt in 450f..485f && topLeft.bottomPt <= 535f)
        assertTrue("TOP_MID (${topMid!!.topPt}) harus berada di baris 1 di bawah tabel", topMid.topPt in 450f..485f && topMid.bottomPt <= 535f)
        assertTrue("TOP_RIGHT (${topRight!!.topPt}) harus berada di baris 1 di bawah tabel", topRight.topPt in 450f..485f && topRight.bottomPt <= 535f)
        assertTrue("CENTER (${center!!.topPt}) harus berada di baris 2 di bawah TOP_MID", center.topPt >= 585f && center.topPt > topMid.bottomPt)
        bmp.recycle()
    }

    @Test
    fun standardAnchorTrailer_roundTripsSafelyAndResolvesAllCategoriesDeterministically() {
        val context = RuntimeEnvironment.getApplication()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        // 1. Resolusi kolom standar untuk 14 kategori dokumen resmi
        org.junit.Assert.assertEquals(
            "RIGHT",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = "REKAP_LAPORAN_BENCANA",
                targetSignatoryJabatan = "Manajer Pusdalops-PB BPBD Mukomuko",
                signerName = "HITATUN ARAZAK"
            )
        )
        org.junit.Assert.assertEquals(
            "LEFT",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = com.example.model.TteDocumentCategory.REKAP_LAPORAN_BENCANA,
                targetSignatoryJabatan = "Koord. Administrasi Pusdalops-PB",
                signerName = "AAN FITRADINATA, SE"
            )
        )
        org.junit.Assert.assertEquals(
            "LEFT",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = com.example.model.TteDocumentCategory.REKAP_LAPORAN_BENCANA,
                targetSignatoryJabatan = "[SLOT:operator_pusdalops] Operator Pusdalops-PB",
                signerName = "YUDHA SOFRIANTO, S.A.P."
            )
        )
        org.junit.Assert.assertEquals(
            "RIGHT",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = com.example.model.TteDocumentCategory.REKAP_LAPORAN_BENCANA,
                targetSignatoryJabatan = "[SLOT:supervisor_pusdalops] Supervisor Pusdalops-PB BPBD Mukomuko",
                signerName = "DESTRI GANDALIA, S.STP, M.A.P"
            )
        )
        org.junit.Assert.assertEquals(
            "CENTER",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = com.example.model.TteDocumentCategory.REKAP_LAPORAN_BENCANA,
                targetSignatoryJabatan = "Pengawas Kepala Pelaksana BPBD Mukomuko",
                signerName = "RURI IRWANDI, ST, MT"
            )
        )
        org.junit.Assert.assertEquals(
            "PAGE1_OPERATOR",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = com.example.model.TteDocumentCategory.LAPORAN_HARIAN,
                targetSignatoryJabatan = "Operator Pusdalops-PB",
                signerName = "YUDHA SOFRIANTO, S.A.P."
            )
        )
        org.junit.Assert.assertEquals(
            "TOP_MID",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = com.example.model.TteDocumentCategory.SURAT_JALAN_LOGISTIK,
                targetSignatoryJabatan = "Penyalur / Kurir TRC"
            )
        )
        org.junit.Assert.assertEquals(
            "RIGHT_BOX",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = com.example.model.TteDocumentCategory.PETA_CUACA_15_KECAMATAN
            )
        )
        org.junit.Assert.assertEquals(
            "RIGHT_PANEL",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = com.example.model.TteDocumentCategory.SOP_OPERASIONAL
            )
        )
        org.junit.Assert.assertEquals(
            "RIGHT_STANDARD",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = com.example.model.TteDocumentCategory.SPT_TRC
            )
        )

        // Verifikasi Standar Baku Berjenjang J1–J4 (Pelapor di Kolom KIRI, Pejabat Mengetahui/Atasan di Kolom KANAN)
        org.junit.Assert.assertEquals(
            "LEFT",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = "LAPORAN_RESMI_BPBD",
                nomorSurat = "360/001/BPBD-MMK-LAP-J1/XII/2026",
                perihal = "[JENJANG I • PIKET -> MANAJER] Laporan Situasi",
                targetSignatoryJabatan = "OPERATOR PUSDALOPS BPBD KABUPATEN MUKOMUKO",
                signerName = "AINUN MARDIATI.S.Pd.SD"
            )
        )
        org.junit.Assert.assertEquals(
            "RIGHT",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = "LAPORAN_RESMI_BPBD",
                nomorSurat = "360/001/BPBD-MMK-LAP-J1/XII/2026",
                perihal = "[JENJANG I • PIKET -> MANAJER] Laporan Situasi",
                targetSignatoryJabatan = "MANAJER PUSDALOPS-PB BPBD KABUPATEN MUKOMUKO",
                signerName = "HITATUN ARAZAK"
            )
        )
        org.junit.Assert.assertEquals(
            "LEFT",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = "LAPORAN_RESMI_BPBD",
                nomorSurat = "360/002/BPBD-MMK-LAP-J2/XII/2026",
                perihal = "[JENJANG II • MANAJER -> KALAKSA] Laporan Situasi",
                targetSignatoryJabatan = "MANAJER PUSDALOPS-PB BPBD KABUPATEN MUKOMUKO",
                signerName = "HITATUN ARAZAK"
            )
        )
        org.junit.Assert.assertEquals(
            "RIGHT",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = "LAPORAN_RESMI_BPBD",
                nomorSurat = "360/002/BPBD-MMK-LAP-J2/XII/2026",
                perihal = "[JENJANG II • MANAJER -> KALAKSA] Laporan Situasi",
                targetSignatoryJabatan = "KEPALA PELAKSANA BPBD KABUPATEN MUKOMUKO",
                signerName = "RURI IRWANDI, ST, MT"
            )
        )
        org.junit.Assert.assertEquals(
            "RIGHT",
            TteSignaturePlacementStandard.resolvePreferredColumn(
                mailType = "LAPORAN_RESMI_BPBD",
                nomorSurat = "360/003/BPBD-MMK-LAP-J3/XII/2026",
                perihal = "[JENJANG III • KALAKSA -> BUPATI / SEKDA] Laporan Eksekutif",
                targetSignatoryJabatan = "KEPALA PELAKSANA BPBD KABUPATEN MUKOMUKO",
                signerName = "RURI IRWANDI, ST, MT"
            )
        )
        org.junit.Assert.assertEquals(
            "OPERATOR PUSDALOPS-PB BPBD KABUPATEN MUKOMUKO",
            com.example.data.local.OfficialAsnBpbdPersonnel.resolveOfficialNaskahJabatan(
                rawRole = "",
                rawNip = "198812302025212141",
                rawName = "AINUN MARDIATI.S.Pd.SD",
                uppercase = true
            )
        )

        // 2. Round-trip trailer PDF (%SIPAGAR_TTE_V1:...) tanpa merusak PDF & idempoten
        val samplePdf = "%PDF-1.4\n1 0 obj << /Type /Catalog >> endobj\n%%EOF\n".toByteArray(Charsets.US_ASCII)
        val anchors = TteSignaturePlacementStandard.buildPyramidAnchors(
            pageIndex = 1,
            pageWidth = 595,
            startY = 510f,
            margin = 36f
        )
        val tagged = TteSignaturePlacementStandard.appendAnchorsToPdfBytes(samplePdf, anchors)
        val taggedAgain = TteSignaturePlacementStandard.appendAnchorsToPdfBytes(tagged, anchors)
        org.junit.Assert.assertEquals("Appending trailer twice must remain idempotent", tagged.size, taggedAgain.size)

        val decoded = TteSignaturePlacementStandard.extractAnchorsFromPdfBytes(tagged)
        org.junit.Assert.assertEquals(3, decoded.size)
        val rightAnchor = TteSignaturePlacementStandard.resolveMatchingAnchor(decoded, "RIGHT")
        assertNotNull(rightAnchor)
        org.junit.Assert.assertEquals(1, rightAnchor!!.pageIndex)
        assertTrue("RIGHT anchor harus berada di dalam rentang baris 1 (top >= 520, bottom <= 610)", rightAnchor.topPt in 520f..540f && rightAnchor.bottomPt in 590f..605f)

        // 3. Rekapitulasi dengan 12 laporan memicu paginasi bersih (rekapReserveH = 248 pt) & menyematkan jangkar valid
        val officerAuth = OfficerAuthManager(context)
        officerAuth.loginOfficerDirectly(
            name = "HITATUN ARAZAK",
            badgeId = "197401282006041006",
            shift = "Shift Siaga 24 Jam",
            role = "Manajer Pusdalops-PB"
        )
        try {
            val reports = (1..12).map { idx ->
                com.example.model.CitizenDisasterReport(
                    id = "RPT-MMK-$idx",
                    disasterType = "Banjir / Genangan",
                    incidentTime = "07 Des 2026 08:0$idx",
                    incidentLocation = "Jl. Lintas Barat KM $idx",
                    district = "Kota Mukomuko",
                    village = "Bandar Ratu",
                    latitude = -2.5555,
                    longitude = 101.1234,
                    casualtiesDead = 0,
                    casualtiesInjured = 0,
                    casualtiesMissing = 0,
                    photoUri = "",
                    reporterName = "Warga $idx",
                    reporterPhone = "0812000000$idx",
                    additionalNotes = "Tim TRC melakukan pembersihan saluran tersumbat di lokasi kejadian.",
                    timestamp = System.currentTimeMillis(),
                    status = "Selesai"
                )
            }
            val exportedFile = ReportExporter.exportToPdf(
                context = context,
                reports = reports,
                officerName = "HITATUN ARAZAK",
                officerNip = "197401282006041006",
                shareAfterExport = false
            )
            assertNotNull("ReportExporter.exportToPdf harus menghasilkan berkas PDF valid", exportedFile)
            val fileAnchors = TteSignaturePlacementStandard.extractAnchorsFromPdfFile(exportedFile!!)
            org.junit.Assert.assertEquals(
                "Berkas Rekap PDF wajib memuat tepat 2 jangkar (Operator & Supervisor sesuai Perka BNPB No. 15/2012)",
                2,
                fileAnchors.size
            )
            val fileLeft = TteSignaturePlacementStandard.resolveMatchingAnchor(fileAnchors, "LEFT")
            val fileRight = TteSignaturePlacementStandard.resolveMatchingAnchor(fileAnchors, "RIGHT")
            assertNotNull("Berkas Rekap PDF wajib memuat jangkar standar LEFT (Operator)", fileLeft)
            assertNotNull("Berkas Rekap PDF wajib memuat jangkar standar RIGHT (Supervisor)", fileRight)
            assertTrue(
                "Berkas Rekap PDF tidak boleh memiliki jangkar CENTER (Pengawas ketiga)",
                fileAnchors.none { it.slotTag.equals("CENTER", ignoreCase = true) }
            )
            assertTrue(
                "Jangkar LEFT Operator (${fileLeft!!.bottomPt}) wajib aman di atas garis footer (${TteSignaturePlacementStandard.FOOTER_LINE_Y})",
                fileLeft.bottomPt <= TteSignaturePlacementStandard.FOOTER_LINE_Y - 20f
            )
            assertTrue(
                "Jangkar RIGHT Supervisor (${fileRight!!.bottomPt}) wajib aman di atas garis footer (${TteSignaturePlacementStandard.FOOTER_LINE_Y})",
                fileRight.bottomPt <= TteSignaturePlacementStandard.FOOTER_LINE_Y - 20f
            )
            val rekapTargets = com.example.model.TteDocumentCategory.resolveDefaultSignatoryTargets(
                context = context,
                spec = com.example.model.TteDocumentDraftSpec(
                    documentKey = "REKAP_TEST_2_SIGNER",
                    category = com.example.model.TteDocumentCategory.REKAP_LAPORAN_BENCANA,
                    nomorSurat = "300.2.6/001-REKAP-WARGA/BPBD-MMK/XII/2026",
                    docTitle = "Rekapitulasi Laporan Bencana Warga",
                    perihal = "Rekapitulasi Resmi Laporan Bencana Warga",
                    pengirimTujuan = "Arsip Pusdalops-PB",
                    generateDraftPdfFile = { exportedFile }
                )
            )
            org.junit.Assert.assertEquals(
                listOf(
                    com.example.model.DocumentSettings.SLOT_OPERATOR,
                    com.example.model.DocumentSettings.SLOT_SUPERVISOR
                ),
                rekapTargets.map { it.slotKey }
            )
            exportedFile.delete()
        } finally {
            officerAuth.clearSavedOfficerIdentity()
        }
    }

    @Test
    fun testWeatherMap15KecamatanFitsAllRowsAndTteBlockOnSinglePageAndHealsLegacyTruncatedPdf() {
        val context = RuntimeEnvironment.getApplication()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val officerAuth = OfficerAuthManager(context)
        officerAuth.loginOfficerDirectly(
            name = "HITATUN ARAZAK",
            badgeId = "197401282006041006",
            shift = "Shift Siaga 24 Jam",
            role = "Manajer Pusdalops-PB"
        )
        try {
            val items = ReportExporter.buildDefaultWeatherMapExportItems(context).mapIndexed { index, item ->
                if (index % 2 == 1) {
                    item.copy(
                        precipitation = 6.5,
                        weatherDesc = "Langit kelabu tertutup awan tebal, potensi hujan dalam beberapa jam ke depan."
                    )
                } else {
                    item
                }
            }
            assertTrue("Wajib memuat tepat 15 Kecamatan", items.size == 15)
            assertTrue("Kecamatan ke-15 wajib Air Manjunto", items.last().districtName.contains("Air Manjunto", ignoreCase = true))

            val pdfFile = ReportExporter.exportWeatherMapToPdf(
                context = context,
                items = items,
                activeLayerName = "Suhu Udara",
                shareAfterExport = false,
                overrideNomorSurat = "300.2.3/012-PETA-CUACA/BPBD-MMK/XII/2026"
            )
            assertNotNull("exportWeatherMapToPdf wajib menghasilkan file PDF", pdfFile)

            val anchors = TteSignaturePlacementStandard.extractAnchorsFromPdfFile(pdfFile)
            val rightBox = TteSignaturePlacementStandard.resolveMatchingAnchor(anchors, "RIGHT_BOX")
            assertNotNull("Buletin Peta Cuaca 15 Kecamatan wajib memiliki anchor RIGHT_BOX", rightBox)
            assertTrue(
                "Anchor RIGHT_BOX (${rightBox!!.topPt}..${rightBox.bottomPt}) wajib berada di dalam halaman A4 (<= 804pt di atas footer), tidak boleh terpotong di bawah halaman",
                rightBox.topPt >= 520f && rightBox.bottomPt <= 804f
            )

            // Uji mekanisme auto-heal untuk PDF PETA-CUACA lama yang terpotong (anchor bottomPt > 842pt)
            val legacyTruncatedFile = java.io.File(context.cacheDir, "legacy_truncated_peta_cuaca_test.pdf")
            legacyTruncatedFile.writeBytes("%PDF-1.4\n1 0 obj << /Type /Catalog >> endobj\n%%EOF\n".toByteArray(Charsets.US_ASCII))
            val offPageAnchor = TteSignaturePlacementStandard.StandardSignatureSlotAnchor(
                slotTag = TteSignaturePlacementStandard.SLOT_RIGHT_BOX,
                pageIndex = 0,
                centerXPt = 437.5f,
                topPt = 976f,
                bottomPt = 1041f,
                maxWidthPt = 217.5f,
                preferredQrSizePt = TteSignaturePlacementStandard.QR_SIZE_BOXED_PT
            )
            TteSignaturePlacementStandard.appendAnchorsToPdfFile(legacyTruncatedFile, listOf(offPageAnchor))

            val beforeHealAnchors = TteSignaturePlacementStandard.extractAnchorsFromPdfFile(legacyTruncatedFile)
            assertTrue("Sebelum heal, anchor lama berada di luar halaman (> 842pt)", beforeHealAnchors.first().bottomPt > 842f)

            val healedFile = ReportExporter.healLegacyTruncatedWeatherMapPdfIfNeeded(
                context = context,
                targetPdfFile = legacyTruncatedFile,
                sourceUrl = "https://vxkvpjaz.supabase.co/storage/v1/object/public/documents/BULETIN_PETA_CUACA_15_KECAMATAN_012.pdf"
            )
            assertTrue("File PDF PETA-CUACA lama yang terpotong harus berhasil di-heal otomatis", healedFile.exists() && healedFile.length() > 128L)

            val afterHealAnchors = TteSignaturePlacementStandard.extractAnchorsFromPdfFile(legacyTruncatedFile)
            val healedRightBox = TteSignaturePlacementStandard.resolveMatchingAnchor(afterHealAnchors, "RIGHT_BOX")
            assertNotNull("File hasil heal wajib memuat anchor RIGHT_BOX", healedRightBox)
            assertTrue(
                "Setelah heal, anchor RIGHT_BOX (${healedRightBox!!.bottomPt}) wajib masuk sepenuhnya ke dalam halaman A4 (<= 804pt)",
                healedRightBox.bottomPt <= 804f
            )

            pdfFile.delete()
            legacyTruncatedFile.delete()
        } finally {
            officerAuth.clearSavedOfficerIdentity()
        }
    }

    @Test
    fun testLaporanHarianPerkaBnpb15OnlyOperatorAndSupervisorAnchors() {
        val context = RuntimeEnvironment.getApplication()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val officerAuth = OfficerAuthManager(context)
        officerAuth.loginOfficerDirectly(
            name = "YUDHA SOFRIANTO, S.A.P.",
            badgeId = "199807202025061002",
            shift = "Shift Siaga 24 Jam",
            role = "Operator Pusdalops-PB"
        )
        try {
            val laporan = com.example.data.local.LaporanHarianEntity(
                tanggalLaporan = "23/12/2026",
                jenisBencana = "Banjir",
                tanggalKejadian = "23/12/2026",
                lokasi = "Kec. Kota Mukomuko"
            )
            val pageW = ReportExporter.A4_PAGE_WIDTH
            val pageH = ReportExporter.A4_PAGE_HEIGHT
            val renderScale = 1.55f
            val settings = com.example.data.repository.DocumentSettingsRepository.getCachedOrDefaultSettings(context)
            val anchors = mutableListOf<TteSignaturePlacementStandard.StandardSignatureSlotAnchor>()

            val page1Bmp = Bitmap.createBitmap((pageW * renderScale).toInt(), (pageH * renderScale).toInt(), Bitmap.Config.ARGB_8888)
            val page1Canvas = Canvas(page1Bmp)
            page1Canvas.drawColor(Color.WHITE)
            page1Canvas.save()
            page1Canvas.scale(renderScale, renderScale)
            PdfGenerator.drawPage1(
                context = context,
                canvas = page1Canvas,
                laporan = laporan,
                listLog = emptyList(),
                mapBitmap = null,
                evidencePhotoBitmap = null,
                settings = settings,
                approvedTteRecords = emptyList(),
                onOperatorSlotAnchor = { anchors.add(it) }
            )
            page1Canvas.restore()

            val page2Bmp = Bitmap.createBitmap((pageW * renderScale).toInt(), (pageH * renderScale).toInt(), Bitmap.Config.ARGB_8888)
            val page2Canvas = Canvas(page2Bmp)
            page2Canvas.drawColor(Color.WHITE)
            page2Canvas.save()
            page2Canvas.scale(renderScale, renderScale)
            val drawnOnPage2 = PdfGenerator.drawPage2(
                context = context,
                canvas = page2Canvas,
                laporan = laporan,
                listLogistik = emptyList(),
                trcProofPhotoBitmap = null,
                settings = settings,
                approvedTteRecords = emptyList(),
                onPyramidAnchors = { anchors.addAll(it) }
            )
            page2Canvas.restore()

            assertTrue("Blok tanda tangan Supervisor harus muat pada Halaman 2", drawnOnPage2)
            assertTrue(
                "Halaman 1 Laporan Harian wajib memiliki anchor PAGE1_OPERATOR",
                anchors.any { it.slotTag == TteSignaturePlacementStandard.SLOT_PAGE1_OPERATOR && it.pageIndex == 0 }
            )
            assertTrue(
                "Halaman 2 Laporan Harian wajib memiliki anchor RIGHT (Supervisor Pusdalops-PB)",
                anchors.any { it.slotTag == TteSignaturePlacementStandard.SLOT_RIGHT && it.pageIndex == 1 }
            )
            org.junit.Assert.assertFalse(
                "Koord. Administrasi (SLOT_LEFT) tidak boleh ada pada Laporan Harian Perka BNPB 15/2012",
                anchors.any { it.slotTag == TteSignaturePlacementStandard.SLOT_LEFT }
            )
            org.junit.Assert.assertFalse(
                "Pengawas / Kalaksa (SLOT_CENTER) tidak boleh ada pada Laporan Harian Perka BNPB 15/2012",
                anchors.any { it.slotTag == TteSignaturePlacementStandard.SLOT_CENTER }
            )

            // Verifikasi juga visual slot detector pada Halaman 2 tetap mendeteksi kolom kanan Supervisor
            val detectedRightSlot = SuratKeluarPdfGenerator.findSignatureColumnQrSlot(
                bitmap = page2Bmp,
                pageWidth = pageW,
                pageHeight = pageH,
                preferredColumn = TteSignaturePlacementStandard.SLOT_RIGHT
            )
            assertNotNull("Detektor visual wajib menemukan kolom kanan Supervisor pada Halaman 2", detectedRightSlot)
            val rightAnchor = anchors.first { it.slotTag == TteSignaturePlacementStandard.SLOT_RIGHT }
            assertTrue(
                "Pusat X deteksi visual (${detectedRightSlot!!.centerX}) harus sejajar dengan jangkar RIGHT (${rightAnchor.centerXPt})",
                kotlin.math.abs(detectedRightSlot.centerX - rightAnchor.centerXPt) <= 35f
            )

            page1Bmp.recycle()
            page2Bmp.recycle()
        } finally {
            officerAuth.clearSavedOfficerIdentity()
        }
    }
}
