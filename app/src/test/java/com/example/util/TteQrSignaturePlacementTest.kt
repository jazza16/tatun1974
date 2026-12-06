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
@Config(sdk = [34])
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
}
