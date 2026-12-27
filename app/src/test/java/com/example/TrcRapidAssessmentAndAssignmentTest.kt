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
                poskoActivated = true,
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
        assertEquals(145, syncedPosko!!.totalJiwa)
        assertEquals(18, syncedPosko.lansia)
        assertEquals(24, syncedPosko.balita)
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
        assertTrue(letterNo.startsWith("800.1.11.1/SPT-TRC-009/BPBD-MMK/"))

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

        // Verifikasi Opsi Pilihan Surat Perintah Tugas Pelaksanaan DALA (Perka BNPB No. 15/2011) & Gabungan TRC+DALA
        val dalaLetterNo = TrcAssignmentPdfGenerator.buildOfficialLetterNumber(
            sequenceTail = "011",
            assignmentType = TrcStandards.SPT_TYPE_DALA
        )
        assertTrue("Nomor SPT Pelaksanaan DALA wajib berformat 800.1.11.1/SPT-DALA-...", dalaLetterNo.startsWith("800.1.11.1/SPT-DALA-011/BPBD-MMK/"))

        val combinedLetterNo = TrcAssignmentPdfGenerator.buildOfficialLetterNumber(
            sequenceTail = "012",
            assignmentType = TrcStandards.SPT_TYPE_TRC_AND_DALA
        )
        assertTrue("Nomor SPT Gabungan TRC & DALA wajib berformat 800.1.11.1/SPT-TRC-DALA-...", combinedLetterNo.startsWith("800.1.11.1/SPT-TRC-DALA-012/BPBD-MMK/"))

        val dalaOrder = order.copy(
            orderId = "SPT-DALA-011",
            letterNumber = dalaLetterNo,
            assignmentType = TrcStandards.SPT_TYPE_DALA
        )
        val approvedDalaOrder = trcRepo.issueAssignmentOrderAuthorized(
            officerRole = "Manajer Pusdalops-PB",
            order = dalaOrder
        )
        assertTrue("Penerbitan SPT Pelaksanaan DALA oleh Tier 1/2 wajib berhasil", approvedDalaOrder.isSuccess)
        assertEquals("SPT PELAKSANAAN DALA", dalaOrder.assignmentTypeBadge)

        val restoredDalaOrder = TrcAssignmentOrder.fromJson(dalaOrder.toJson())
        assertEquals(TrcStandards.SPT_TYPE_DALA, restoredDalaOrder.assignmentType)

        val dalaPdfBytes = TrcAssignmentPdfGenerator.buildAssignmentPdfBytes(context = context, order = dalaOrder)
        val dalaPdfText = String(dalaPdfBytes, Charsets.UTF_8)
        assertTrue("PDF SPT Pelaksanaan DALA wajib memuat Perka BNPB No. 15 Tahun 2011", dalaPdfText.contains(TrcStandards.DALA_LEGAL_BASIS))
        assertTrue("PDF SPT Pelaksanaan DALA wajib memuat Nomor SPT-DALA", dalaPdfText.contains(dalaLetterNo))
        assertTrue("PDF SPT Pelaksanaan DALA wajib memuat badge SPT PELAKSANAAN DALA", dalaPdfText.contains("SPT PELAKSANAAN DALA"))
        assertTrue("PDF SPT Pelaksanaan DALA wajib memuat mandat verifikasi By Name By Address", dalaPdfText.contains("By Name By Address"))

        // Verifikasi 4 Aspek Perbedaan Mendasar Pedoman BNPB: Kaji Cepat (TRC) vs Kaji Mendalam / DaLA (Jitupasna)
        val matrix = TrcStandards.TRC_VS_DALA_COMPARISON_MATRIX
        assertEquals("Matriks pedoman BNPB wajib memuat 4 aspek perbedaan utama", 4, matrix.size)
        assertEquals("Waktu Pelaksanaan", matrix[0].aspectTitle)
        assertTrue(matrix[0].trcRapidAssessment.contains("1x24 jam", ignoreCase = true))
        assertTrue(matrix[0].dalaInDepthAssessment.contains("transisi darurat ke pemulihan", ignoreCase = true))

        assertEquals("Tujuan Utama", matrix[1].aspectTitle)
        assertTrue(matrix[1].trcRapidAssessment.contains("penetapan status darurat", ignoreCase = true))
        assertTrue(matrix[1].dalaInDepthAssessment.contains("rehabilitasi dan rekonstruksi", ignoreCase = true))

        assertEquals("Sifat & Akurasi Data", matrix[2].aspectTitle)
        assertTrue(matrix[2].trcRapidAssessment.contains("estimasi awal", ignoreCase = true))
        assertTrue(matrix[2].dalaInDepthAssessment.contains("by name by address", ignoreCase = true))

        assertEquals("Metode & Pelaksana", matrix[3].aspectTitle)
        assertTrue(matrix[3].trcRapidAssessment.contains("drone", ignoreCase = true))
        assertTrue(matrix[3].dalaInDepthAssessment.contains("lintas OPD", ignoreCase = true))
    }

    @Test
    fun `incidentCommandSystem enforces Manajer and Pusdalops RBAC on IC and SK while syncing sections and timeline`() {
        context.getSharedPreferences("bpbd_incident_command_ics_v1", Context.MODE_PRIVATE).edit().clear().commit()
        val icsRepo = com.example.data.repository.IncidentCommandRepository.getInstance(context)

        // 1. Verifikasi Hak Akses (RBAC): Hanya Manajer atau pemegang akun Pusdalops yang bisa mengedit IC dan Nomor SK
        assertTrue(com.example.security.UserRole.canEditIncidentCommanderAndSk("Manajer"))
        assertTrue(com.example.security.UserRole.canEditIncidentCommanderAndSk("Manajer Pusdalops-PB"))
        assertTrue(com.example.security.UserRole.canEditIncidentCommanderAndSk("Operator Pusdalops-PB"))
        assertTrue(com.example.security.UserRole.canEditIncidentCommanderAndSk("Kepala Pusdalops"))
        assertFalse(com.example.security.UserRole.canEditIncidentCommanderAndSk("Staf Logistik & TRC"))
        assertFalse(com.example.security.UserRole.canEditIncidentCommanderAndSk("Tim Reaksi Cepat (TRC)"))
        assertFalse(com.example.security.UserRole.canEditIncidentCommanderAndSk("Petugas Posko"))
        assertFalse(com.example.security.UserRole.canEditIncidentCommanderAndSk("Relawan"))
        assertFalse(com.example.security.UserRole.canEditIncidentCommanderAndSk(""))

        // 2. Role non-Manajer / non-Pusdalops ditolak saat mencoba mengubah Nama IC & Nomor SK
        val deniedIcUpdate = icsRepo.updateIncidentCommanderAndSk(
            icName = "Petugas Tanpa Wewenang",
            icTitleAgency = "Anggota Lapangan",
            skNumber = "SK-ILEGAL-001",
            skDate = "2026-11-29",
            officerName = "Petugas TRC",
            officerNip = "199001012020121001",
            officerRole = "Staf Logistik & TRC"
        )
        assertTrue("Non-Manajer/Non-Pusdalops wajib ditolak mengedit IC & Nomor SK", deniedIcUpdate.isFailure)

        // 3. Manajer / Pusdalops dapat menunjuk IC secara dinamis dari luar instansi BPBD (misal Bupati / Kapolres / Dandim)
        val approvedByManajer = icsRepo.updateIncidentCommanderAndSk(
            icName = "AKBP Yana Supriatna, S.I.K., M.Si.",
            icTitleAgency = "Kapolres Mukomuko",
            skNumber = "100.3.3/319/KPTS/BUPATI-MMK/2026",
            skDate = "2026-11-30",
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue("Manajer Pusdalops wajib diizinkan mengubah IC & Nomor SK", approvedByManajer.isSuccess)
        assertEquals("AKBP Yana Supriatna, S.I.K., M.Si.", icsRepo.incidentCommand.value.icName)
        assertEquals("Kapolres Mukomuko", icsRepo.incidentCommand.value.icTitleAgency)
        assertEquals("100.3.3/319/KPTS/BUPATI-MMK/2026", icsRepo.incidentCommand.value.skNumber)
        assertEquals("2026-11-30", icsRepo.incidentCommand.value.skDate)

        // 4. Pemegang akun Pusdalops (Operator Pusdalops) juga diizinkan mengedit data IC & Nomor SK
        val approvedByPusdalops = icsRepo.updateIncidentCommanderAndSk(
            icName = "H. Choirul Huda, S.H.",
            icTitleAgency = "Bupati Mukomuko",
            skNumber = "100.3.3/325/KPTS/BUPATI-MMK/2026",
            skDate = "2026-12-01",
            officerName = "YUDHA SOFRIANTO, S.A.P.",
            officerNip = "199807202025061002",
            officerRole = "Operator Pusdalops-PB"
        )
        assertTrue("Pemegang akun Pusdalops wajib diizinkan mengedit IC & Nomor SK", approvedByPusdalops.isSuccess)
        assertEquals("100.3.3/325/KPTS/BUPATI-MMK/2026", icsRepo.incidentCommand.value.skNumber)

        // 5. Verifikasi daftar petugas dari database officers untuk 4 Struktur Seksi
        val officersList = icsRepo.refreshOfficersDirectory()
        assertTrue("Database officers wajib memuat daftar petugas resmi", officersList.isNotEmpty())

        val sectionRes = icsRepo.updateSectionOfficers(
            sectionOperationsOfficer = officersList.first().dropdownDisplayLabel,
            sectionPlanningOfficer = officersList.getOrElse(1) { officersList.first() }.dropdownDisplayLabel,
            sectionLogisticsOfficer = officersList.getOrElse(2) { officersList.first() }.dropdownDisplayLabel,
            sectionAdminOfficer = officersList.getOrElse(3) { officersList.first() }.dropdownDisplayLabel,
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue(sectionRes.isSuccess)

        // 6. Verifikasi Header & Status Bencana (Siaga / Tanggap Darurat / Pemulihan) + Timeline Instruksi IC
        icsRepo.updateIncidentHeaderAndStatus(
            incidentName = "Banjir Bandang & Longsor Air Dikit",
            location = "Kec. Air Dikit & Kota Mukomuko",
            status = com.example.data.repository.IncidentCommandRecord.STATUS_PEMULIHAN,
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertEquals("Pemulihan", icsRepo.incidentCommand.value.status)

        val insRes = icsRepo.addIcInstruction(
            instructionText = "Laksanakan verifikasi DaLA rumah ke rumah pasca tanggap darurat bersama tim lintas OPD.",
            priority = "PEMULIHAN DALA",
            officerName = "HITATUN ARAZAK",
            officerNip = "197401282006041006",
            officerRole = "Manajer Pusdalops-PB"
        )
        assertTrue(insRes.isSuccess)
        assertTrue(icsRepo.incidentCommand.value.icInstructions.first().instructionText.contains("verifikasi DaLA"))

        // 7. Verifikasi struktur dokumen untuk koleksi `incident_commands` di Firestore
        val firestoreMap = icsRepo.incidentCommand.value.toFirestoreMap()
        assertEquals("Banjir Bandang & Longsor Air Dikit", firestoreMap["incidentName"])
        assertEquals("Pemulihan", firestoreMap["status"])
        assertEquals("CHOIRUL HUDA", firestoreMap["icName"])
        assertEquals("100.3.3/325/KPTS/BUPATI-MMK/2026", firestoreMap["skNumber"])
    }
}

