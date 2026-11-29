package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.data.repository.PoskoLogisticsRepository
import com.example.data.repository.TrcAssignmentOrder
import com.example.data.repository.TrcRapidAssessmentRepository
import com.example.data.repository.TrcStandards
import com.example.model.DalaAssessmentState
import com.example.model.DocumentSettings
import com.example.model.UrgentNeedCategory
import com.example.model.UrgentNeedStatus
import com.example.util.TrcAssignmentPdfGenerator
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
@Config(sdk = [36])
class TrcRapidAssessmentAndAssignmentTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TrcRapidAssessmentRepository.resetForTesting()
        context.getSharedPreferences("sipagar_trc_rapid_assessment_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("bpbd_dala_autosave_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `loadAllAsnTrcRoster reads all official ASN personnel with Perka BNPB 9 2008 authority mapping`() {
        val poskoRepo = PoskoLogisticsRepository.createForInMemoryTest()
        val trcRepo = TrcRapidAssessmentRepository.createForInMemoryTest(poskoRepository = poskoRepo, context = context)

        val roster = trcRepo.loadAllAsnTrcRoster()
        assertTrue(
            "Seluruh daftar ASN resmi BPBD (${OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.size}) wajib terbaca otomatis",
            roster.size >= OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.size
        )

        val kalaksa = roster.find { it.nip == "197906072006041011" }
        assertNotNull("Kalaksa BPBD wajib terdata di roster ASN TRC", kalaksa)
        assertEquals("Pimpinan", kalaksa?.authorityGroup)
        assertTrue(kalaksa?.trcAuthorityTitle?.contains("Otorisator", ignoreCase = true) == true)

        val manajer = roster.find { it.officialRole.contains("Manajer", ignoreCase = true) }
        assertNotNull("Manajer Pusdalops wajib terdata sebagai Komandan Lapangan TRC", manajer)
        assertEquals("Pimpinan", manajer?.authorityGroup)

        val operator = roster.find { it.officialRole.contains("Operator", ignoreCase = true) }
        assertNotNull("Operator Pusdalops wajib terpetakan ke Tim Kaji Cepat", operator)
        assertEquals("Kaji Cepat", operator?.authorityGroup)

        val trcField = roster.find { it.authorityGroup == "TRC Lapangan" }
        assertNotNull("Staf Logistik & TRC wajib terpetakan ke TRC Lapangan", trcField)
    }

    @Test
    fun `rapid assessment syncs bidirectionally with Form DALA and Posko Logistics and validates vulnerable totals`() {
        val poskoRepo = PoskoLogisticsRepository.createForInMemoryTest()
        val trcRepo = TrcRapidAssessmentRepository.createForInMemoryTest(poskoRepository = poskoRepo, context = context)

        // 1. Validasi ketat menolak jika jumlah kelompok rentan melebihi total pengungsi
        trcRepo.updateAssessment {
            it.copy(
                district = "Penarik",
                villageLocation = "Desa Lubuk Mukti",
                disasterType = "Banjir / Banjir Bandang",
                alertLevel = "TANGGAP DARURAT",
                totalEvacuees = 30,
                lansia = 15,
                ibuHamil = 5,
                balita = 15,
                disabilitas = 5, // 40 > 30
                activatedPoskoName = "Posko TRC Balai Desa Lubuk Mukti"
            )
        }
        val rejectedSync = trcRepo.syncToDalaAndPoskoLogistics(
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006"
        )
        assertTrue("Sinkronisasi wajib menolak bila total rentan > total pengungsi", rejectedSync.isFailure)

        // 2. Data valid wajib tersinkron ke bpbd_dala_autosave_prefs & PoskoLogisticsRepository
        trcRepo.updateAssessment {
            it.copy(
                totalEvacuees = 145,
                lansia = 18,
                ibuHamil = 6,
                balita = 24,
                disabilitas = 3, // 51 <= 145
                houseHeavy = 11,
                houseModerate = 22,
                houseLight = 40,
                estimatedLossIdr = 2_450_000_000L
            )
        }
        trcRepo.addUrgentNeed(
            category = UrgentNeedCategory.TENDA,
            quantity = 4,
            unit = "Unit",
            status = UrgentNeedStatus.MENDESAK,
            notes = "Tenda keluarga darurat untuk pengungsi Desa Lubuk Mukti"
        )

        val syncRes = trcRepo.syncToDalaAndPoskoLogistics(
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006"
        )
        assertTrue("Sinkronisasi TRC -> DALA & Posko wajib berhasil", syncRes.isSuccess)
        val syncData = syncRes.getOrThrow()

        // Verifikasi Form DALA otomatis terisi di SharedPreferences resmi
        val rawDalaJson = context.getSharedPreferences("bpbd_dala_autosave_prefs", Context.MODE_PRIVATE)
            .getString("dala_assessment_draft_json", null)
        assertNotNull("Draft DALA harus tersimpan di bpbd_dala_autosave_prefs", rawDalaJson)
        val restoredDala = DalaAssessmentState.fromJson(rawDalaJson!!)
        assertNotNull(restoredDala)
        assertEquals("Kec. Penarik", restoredDala!!.district)
        assertEquals(145, restoredDala.casualties.totalEvacuees)
        assertEquals(11, restoredDala.damages.houseHeavy)
        assertEquals(2_450_000_000L, restoredDala.damages.estimatedLossIdr)
        assertTrue(restoredDala.casualties.evacuationSites.any { it.locationName.contains("Lubuk Mukti") })

        // Verifikasi Posko baru TRC muncul di Manajemen Posko & Logistik
        val syncedPosko = poskoRepo.poskoUnits.value.firstOrNull {
            it.poskoName.contains("Lubuk Mukti", ignoreCase = true)
        }
        assertNotNull("Posko aktivasi TRC wajib otomatis muncul di Manajemen Posko", syncedPosko)
        assertEquals(145, syncedPosko!!.totalEvacuees)
        assertEquals(18, syncedPosko.lansiaCount)
        assertEquals(24, syncedPosko.balitaCount)
        assertTrue(syncData.matchingWarehouseItems.isNotEmpty())

        // 3. Verifikasi Rekomendasi Kebutuhan TRC masuk sebagai antrean MENUNGGU_DROPING dan hanya dieksekusi oleh Otoritas Gudang
        val followUps = poskoRepo.trcFollowUpRequests.value
        assertTrue("Rekomendasi kebutuhan TRC wajib masuk ke antrean tindak lanjut Gudang", followUps.isNotEmpty())
        val firstReq = followUps.first()
        assertTrue(firstReq.isPending)
        val beforeReqSku = poskoRepo.logisticStocks.value.first { it.code == firstReq.commodityCode }.currentStock
        val fulfillRes = poskoRepo.fulfillTrcFollowUpRequest(
            requestId = firstReq.requestId,
            officerName = "Petugas Gudang Logistik BPBD"
        )
        assertTrue("Eksekusi droping oleh Petugas Logistik/Gudang wajib berhasil", fulfillRes.isSuccess)
        assertEquals(
            beforeReqSku - firstReq.requestedQuantity,
            poskoRepo.logisticStocks.value.first { it.code == firstReq.commodityCode }.currentStock
        )
        val updatedReq = poskoRepo.trcFollowUpRequests.value.first { it.requestId == firstReq.requestId }
        assertFalse("Status rekomendasi TRC wajib berubah menjadi selesai didroping", updatedReq.isPending)
        assertTrue(updatedReq.fulfilledRefDocNo.startsWith("SJ-MMK-"))

        // 4. Verifikasi Tarik 2-Arah (Import dari Form DALA kembali ke TRC)
        val modifiedDala = restoredDala.copy(
            casualties = restoredDala.casualties.copy(totalEvacuees = 190, dead = 1),
            damages = restoredDala.damages.copy(houseHeavy = 15)
        )
        context.getSharedPreferences("bpbd_dala_autosave_prefs", Context.MODE_PRIVATE)
            .edit().putString("dala_assessment_draft_json", modifiedDala.toJson()).commit()

        assertTrue(trcRepo.importFromExistingDalaDraft())
        assertEquals(190, trcRepo.assessment.value.totalEvacuees)
        assertEquals(1, trcRepo.assessment.value.dead)
        assertEquals(15, trcRepo.assessment.value.houseHeavy)
    }

    @Test
    fun `kalaksa authorized TRC assignment PDF includes standard KOP Perka BNPB 9 2008 and assigned ASN personnel`() {
        val poskoRepo = PoskoLogisticsRepository.createForInMemoryTest()
        val trcRepo = TrcRapidAssessmentRepository.createForInMemoryTest(poskoRepository = poskoRepo, context = context)

        val roster = trcRepo.loadAllAsnTrcRoster()
        val selectedAsn = roster.take(6)
        assertEquals(6, selectedAsn.size)

        val (kalaksaName, kalaksaNip) = TrcAssignmentPdfGenerator.resolveKalaksaIdentity(context)
        assertTrue("Nama Kalaksa wajib terselesaikan dari DocumentSettingsRepository", kalaksaName.isNotBlank())
        assertTrue("NIP Kalaksa wajib terselesaikan", kalaksaNip.isNotBlank())

        val letterNo = TrcAssignmentPdfGenerator.buildOfficialLetterNumber(sequenceTail = "009")
        assertTrue(letterNo.startsWith("800/SPT-TRC/BPBD-MMK/"))

        val order = TrcAssignmentOrder(
            orderId = "SPT-TEST-009",
            letterNumber = letterNo,
            incidentCode = trcRepo.assessment.value.incidentCode,
            disasterTitle = "Tanah Longsor & Pohon Tumbang",
            locationDistrict = "Teramang Jaya",
            locationDetail = "Desa Pasar Bantal & Jalan Lintas Barat",
            startDate = "28 November 2026",
            endDate = "30 November 2026",
            missionSummary = "Kaji cepat, pembukaan akses jalan & aktivasi posko lapangan",
            alertLevel = "TANGGAP DARURAT",
            assignedPersonnel = selectedAsn,
            kalaksaName = kalaksaName,
            kalaksaNip = kalaksaNip,
            issuedAtWib = "28 Nov 2026, 13:00 WIB"
        )

        val pdfBytes = TrcAssignmentPdfGenerator.buildAssignmentPdfBytes(context = context, order = order)
        val pdfText = String(pdfBytes, Charsets.UTF_8)

        assertTrue("Header berkas wajib format PDF valid (%PDF-)", pdfText.startsWith("%PDF-"))
        assertTrue("Wajib memuat Kop Surat Resmi baris 1", pdfText.contains(DocumentSettings.DEFAULT_KOP_LINE_1))
        assertTrue("Wajib memuat Kop Surat Resmi baris 2", pdfText.contains(DocumentSettings.DEFAULT_KOP_LINE_2))
        assertTrue("Wajib memuat acuan Perka BNPB No. 9 Tahun 2008", pdfText.contains(TrcStandards.LEGAL_BASIS))
        assertTrue("Wajib memuat nomor SPT resmi", pdfText.contains(letterNo))
        assertTrue("Wajib memuat otorisasi Kalaksa BPBD", pdfText.contains(kalaksaName))
        assertTrue("Wajib memuat NIP Kalaksa BPBD", pdfText.contains(kalaksaNip))
        assertTrue("Wajib memuat footer standar aplikasi", pdfText.contains(DocumentSettings.DEFAULT_FOOTER_TEXT))

        selectedAsn.forEach { asn ->
            assertTrue("Nama ASN ${asn.fullName} wajib tercetak dalam SPT", pdfText.contains(asn.fullName))
            assertTrue("NIP ASN ${asn.nip} wajib tercetak dalam SPT", pdfText.contains(asn.nip))
            assertTrue("Kewenangan TRC ASN wajib tercetak dalam SPT", pdfText.contains(asn.trcAuthorityTitle))
        }

        // Verifikasi log laporan berkala ke Pimpinan BPBD
        val emptyLog = trcRepo.addPeriodicReportLog("   ", "Petugas TRC")
        assertFalse(emptyLog.isSuccess)
        val okLog = trcRepo.addPeriodicReportLog("Posko lapangan aktif, evakuasi 12 KK selesai.", "YUDHA SOFRIANTO, S.A.P.")
        assertTrue(okLog.isSuccess)
        assertTrue(trcRepo.periodicLogs.value.any { it.summary.contains("evakuasi 12 KK") })

        // Verifikasi Pembatasan RBAC: Fungsi Generate Surat Tugas TRC HANYA untuk Tier 1 & Tier 2 (Tier 3 wajib ditolak)
        assertFalse(com.example.security.UserRole.canGenerateTrcAssignmentOrder("Operator Pusdalops"))
        assertFalse(com.example.security.UserRole.canGenerateTrcAssignmentOrder("Staf Logistik & TRC"))
        assertFalse(com.example.security.UserRole.canGenerateTrcAssignmentOrder("TRC"))
        assertFalse(com.example.security.UserRole.canGenerateTrcAssignmentOrder("Logistik"))
        assertFalse(com.example.security.UserRole.canGenerateTrcAssignmentOrder(""))

        val rejectedTier3 = trcRepo.issueAssignmentOrderAuthorized(
            officerRole = "Operator Pusdalops",
            order = order
        )
        assertTrue("Tier 3 (Operator/TRC/Logistik) wajib ditolak saat mencoba menerbitkan SPT TRC", rejectedTier3.isFailure)
        assertTrue(trcRepo.assignmentOrders.value.none { it.orderId == "SPT-TEST-009" })

        assertTrue(com.example.security.UserRole.canGenerateTrcAssignmentOrder("Manajer Pusdalops-PB"))
        assertTrue(com.example.security.UserRole.canGenerateTrcAssignmentOrder("Pengawas BPBD"))
        assertTrue(com.example.security.UserRole.canGenerateTrcAssignmentOrder("Supervisor BPBD"))
        assertTrue(com.example.security.UserRole.canGenerateTrcAssignmentOrder("Koord. Administrasi"))

        val approvedTier1 = trcRepo.issueAssignmentOrderAuthorized(
            officerRole = "Manajer Pusdalops-PB",
            order = order
        )
        assertTrue("Tier 1 (Manajer) wajib diizinkan menerbitkan SPT TRC", approvedTier1.isSuccess)
        assertTrue(trcRepo.assignmentOrders.value.any { it.orderId == "SPT-TEST-009" })

        val approvedTier2 = trcRepo.issueAssignmentOrderAuthorized(
            officerRole = "Pengawas BPBD",
            order = order.copy(orderId = "SPT-TEST-010")
        )
        assertTrue("Tier 2 (Pengawas/Kalaksa) wajib diizinkan menerbitkan SPT TRC", approvedTier2.isSuccess)
        assertTrue(trcRepo.assignmentOrders.value.any { it.orderId == "SPT-TEST-010" })
    }
}
