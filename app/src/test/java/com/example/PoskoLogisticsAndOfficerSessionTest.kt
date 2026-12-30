package com.example

import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.data.local.OfficerRoles
import com.example.data.repository.PoskoLogisticCommodity
import com.example.data.repository.PoskoLogisticsRepository
import com.example.security.UserRole
import com.example.util.PoskoStockOpnameExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mandatory Regression Test Suite: Officer Login Session & Post-Login Modules.
 * Wajib dijalankan setiap kali ada penambahan modul, fitur, atau fungsi baru pada SIPAGAR KITA
 * untuk memastikan 100% sesi login Petugas Pusdalops/TRC/Posko bebas dari Force Close.
 */
class PoskoLogisticsAndOfficerSessionTest {

    @Test
    fun mandatoryOfficerLoginSessionSmokeTest_allRolesAndPostLoginModules_100PercentSuccess() {
        // 1. Verifikasi seluruh Role RBAC Petugas (Tier 1 Manajer, Tier 2 Koordinator/Pengawas, Tier 3 Operator/TRC/Posko)
        val allRolesToVerify = listOf(
            "Manajer Pusdalops-PB",
            "Pengawas BPBD",
            "Supervisor BPBD",
            "Koord. Administrasi",
            "Operator",
            "Logistik",
            "TRC",
            OfficerRoles.PETUGAS_JAGA,
            "petugas_posko",
            "operator_pusdalops",
            "kepala_pusdalops",
            "kalak"
        )
        for (roleName in allRolesToVerify) {
            val resolvedRole = UserRole.fromRoleString(roleName)
            assertNotNull("Role $roleName wajib terpetakan dengan aman tanpa exception", resolvedRole)
            assertTrue(resolvedRole.tierCode.isNotBlank())
            assertTrue(resolvedRole.tierDisplayName.isNotBlank())
        }

        // 2. Verifikasi Roster Personil Resmi ASN/TRC BPBD Mukomuko saat sesi Login Petugas
        val officialRoster = OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL
        assertTrue("Roster personil resmi BPBD tidak boleh kosong", officialRoster.isNotEmpty())
        val firstOfficer = officialRoster.first()
        assertTrue(firstOfficer.nip.isNotBlank())
        assertTrue(firstOfficer.name.isNotBlank())

        // 3. Verifikasi Inisialisasi Modul Posko, Pengungsi, & Logistik tepat saat isOfficerLoggedIn == true
        val repository = PoskoLogisticsRepository.createForInMemoryTest()
        assertTrue(repository.poskoUnits.value.isNotEmpty())
        assertTrue(repository.logisticStocks.value.isNotEmpty())
        assertTrue(repository.distributionLedger.value.isNotEmpty())

        val firstPosko = repository.poskoUnits.value.first()

        // 4. Verifikasi Validasi Ketat Pengungsi: (Lansia + Ibu Hamil + Balita + Disabilitas) <= Total Jiwa
        val invalidResult = repository.validateAndUpdatePoskoRefugees(
            poskoId = firstPosko.poskoId,
            totalJiwa = 50,
            lansia = 20,
            ibuHamil = 10,
            balita = 15,
            disabilitas = 10, // Total rentan = 55 > 50 (Wajib ditolak)
            officerName = firstOfficer.name
        )
        assertTrue(invalidResult.isFailure)

        val validResult = repository.validateAndUpdatePoskoRefugees(
            poskoId = firstPosko.poskoId,
            totalJiwa = 100,
            lansia = 20,
            ibuHamil = 5,
            balita = 15,
            disabilitas = 5, // Total rentan = 45 <= 100 (Wajib diterima)
            officerName = firstOfficer.name
        )
        assertTrue(validResult.isSuccess)

        // 5. Verifikasi Indikator Stok Kritis (< 10) & FEFO
        val criticalItems = repository.logisticStocks.value.filter { it.isCritical }
        assertTrue(criticalItems.isNotEmpty())
        assertFalse(
            PoskoLogisticCommodity(
                code = "TEST-10",
                name = "Beras Cadangan",
                category = "PANGAN",
                unit = "Paket",
                currentStock = 10,
                minThreshold = 10,
                expiryDateIso = "2027-01-01",
                poskoCode = firstPosko.poskoCode
            ).isCritical
        )

        // 6. Verifikasi Distribusi Bantuan Berbasis NIK 16 Digit (Kunci Scan e-KTP & Anti-Data Ganda)
        val targetItem = repository.logisticStocks.value.first { it.currentStock >= 5 }
        val validMukomukoTestNik = "1706011505800001"
        val distributeWithoutKtpScan = repository.distributeLogisticToNik(
            recipientNik = validMukomukoTestNik,
            recipientNoKk = "1706010000111122",
            recipientName = "Warga Uji",
            vulnerabilityGroup = "Lansia",
            commodityCode = targetItem.code,
            quantity = 1,
            poskoCode = targetItem.poskoCode,
            officerName = firstOfficer.name,
            isVerifiedByKtpScan = false
        )
        assertTrue(distributeWithoutKtpScan.isFailure)

        val distributeSuccess = repository.distributeLogisticToNik(
            recipientNik = validMukomukoTestNik,
            recipientNoKk = "1706010000111122",
            recipientName = "Warga Uji",
            vulnerabilityGroup = "Lansia",
            commodityCode = targetItem.code,
            quantity = 2,
            poskoCode = targetItem.poskoCode,
            officerName = firstOfficer.name,
            isVerifiedByKtpScan = true,
            ktpScanSource = "TEST_E_KTP_SCAN"
        )
        assertTrue(distributeSuccess.isSuccess)

        val distributeDuplicate = repository.distributeLogisticToNik(
            recipientNik = validMukomukoTestNik,
            recipientNoKk = "1706010000111122",
            recipientName = "Warga Uji",
            vulnerabilityGroup = "Lansia",
            commodityCode = targetItem.code,
            quantity = 1,
            poskoCode = targetItem.poskoCode,
            officerName = firstOfficer.name,
            isVerifiedByKtpScan = true,
            ktpScanSource = "TEST_E_KTP_SCAN"
        )
        assertTrue(distributeDuplicate.isFailure)

        // 7. Verifikasi Auto-Populate & Kunci Snapshot Posko ke DaLA
        val snapshot = repository.captureAndLockDalaSnapshot(
            officerName = firstOfficer.name
        )
        assertNotNull(snapshot)
        assertTrue(snapshot.isLocked)
        assertEquals(snapshot.totalJiwa, repository.dalaLockedSnapshot.value?.totalJiwa)

        // 8. Verifikasi Fungsi Unduh Dokumen Resmi (BA Stock Opname, LPJ Mutasi, & BA Rekonsiliasi Aset BMN/BMD)
        // beserta Kop Surat Standar Resmi dan Footer Standar
        val csvBaStockOpname = PoskoStockOpnameExporter.buildStockOpnameCsvString(
            stocks = repository.logisticStocks.value,
            poskoUnits = repository.poskoUnits.value,
            distributionLedger = repository.distributionLedger.value,
            officerName = firstOfficer.name,
            officerNip = firstOfficer.nip,
            officerRole = firstOfficer.role,
            documentPurpose = PoskoStockOpnameExporter.OFFICIAL_REPORT_PURPOSES[0]
        )
        assertTrue(csvBaStockOpname.contains(com.example.model.DocumentSettings.DEFAULT_KOP_LINE_1))
        assertTrue(csvBaStockOpname.contains(com.example.model.DocumentSettings.DEFAULT_KOP_LINE_2))
        assertTrue(csvBaStockOpname.contains("BERITA ACARA STOCK OPNAME LOGISTIK & TATA KELOLA BARANG MILIK NEGARA / DAERAH (BMN/BMD)"))
        assertTrue(csvBaStockOpname.contains(com.example.model.DocumentSettings.DEFAULT_FOOTER_TEXT))
        assertTrue(csvBaStockOpname.contains("LOG-SEMBAKO"))
        assertTrue(csvBaStockOpname.contains(validMukomukoTestNik))

        val csvLpjMutasi = PoskoStockOpnameExporter.buildStockOpnameCsvString(
            stocks = repository.logisticStocks.value,
            poskoUnits = repository.poskoUnits.value,
            distributionLedger = repository.distributionLedger.value,
            officerName = firstOfficer.name,
            officerNip = firstOfficer.nip,
            officerRole = firstOfficer.role,
            documentPurpose = PoskoStockOpnameExporter.OFFICIAL_REPORT_PURPOSES[1]
        )
        assertTrue(csvLpjMutasi.contains("LAPORAN PERTANGGUNGJAWABAN MUTASI PERSEDIAAN & DISTRIBUSI BANTUAN (BMN/BMD)"))
        assertTrue(csvLpjMutasi.contains(com.example.model.DocumentSettings.DEFAULT_FOOTER_TEXT))

        val csvRekonsiliasi = PoskoStockOpnameExporter.buildStockOpnameCsvString(
            stocks = repository.logisticStocks.value,
            poskoUnits = repository.poskoUnits.value,
            distributionLedger = repository.distributionLedger.value,
            officerName = firstOfficer.name,
            officerNip = firstOfficer.nip,
            officerRole = firstOfficer.role,
            documentPurpose = PoskoStockOpnameExporter.OFFICIAL_REPORT_PURPOSES[2]
        )
        assertTrue(csvRekonsiliasi.contains("BERITA ACARA REKONSILIASI ASET KEBENCANAAN & TATA KELOLA BMN / BMD"))
        assertTrue(csvRekonsiliasi.contains(com.example.model.DocumentSettings.DEFAULT_FOOTER_TEXT))

        // 9. Verifikasi Presisi Jarak Tabel ke Blok Pejabat Penanda Tangan (tanpa pemborosan ruang kosong)
        assertEquals(454f, PoskoStockOpnameExporter.computeSignatureBlockTopY(440f), 0.1f)
        assertEquals(646f, PoskoStockOpnameExporter.computeSignatureBlockTopY(760f), 0.1f)

        // 10. Verifikasi Standarisasi Kertas Kerja ISO A4 & Margin Simetris pada Seluruh Output PDF
        assertEquals(595, com.example.util.ReportExporter.A4_PAGE_WIDTH)
        assertEquals(842, com.example.util.ReportExporter.A4_PAGE_HEIGHT)
        assertEquals(36f, com.example.util.ReportExporter.STANDARD_MARGIN, 0.01f)
        assertEquals(523f, com.example.util.ReportExporter.STANDARD_CONTENT_WIDTH, 0.01f)
        assertEquals(297.5f, com.example.util.ReportExporter.A4_CENTER_X, 0.01f)
    }

    @Test
    fun all15DistrictPoskoAndWmsSupplyChainOperations_workEndToEnd() {
        val repository = PoskoLogisticsRepository.createForInMemoryTest()

        // 1. Seluruh 15 Posko Kecamatan Kabupaten Mukomuko wajib tampil otomatis pada Manajemen Posko
        val allPosko = repository.poskoUnits.value
        assertTrue("Minimal 15 Posko Kecamatan wajib tampil", allPosko.size >= 15)
        val distinctDistricts = allPosko.map { it.district.lowercase() }.toSet()
        assertEquals("Seluruh 15 kecamatan wajib terwakili di Manajemen Posko", 15, distinctDistricts.size)
        assertTrue(allPosko.any { it.district.equals("Penarik", ignoreCase = true) })
        assertTrue(allPosko.any { it.district.equals("Air Manjunto", ignoreCase = true) })

        // 2. Verifikasi KPI Analitik Gudang, Slotting Zona A-D, FEFO Picking Queue & Rekomendasi ROP
        val analytics = repository.getWarehouseAnalytics()
        assertTrue(analytics.totalSku >= 4)
        assertTrue(analytics.zoneSummaries.size >= 4)
        assertTrue(analytics.criticalCount >= 2)
        assertTrue(analytics.belowRopCount >= 1)

        val fefoQueue = repository.getFefoPickingQueue()
        assertTrue(fefoQueue.isNotEmpty())
        assertEquals("LOG-OBAT", fefoQueue.first().code) // Exp 2026-12-10 prioritas FEFO pertama

        val reorderRecs = repository.getReorderRecommendations()
        assertTrue(reorderRecs.any { it.commodity.code == "LOG-TENDA" })
        assertTrue(reorderRecs.any { it.commodity.code == "LOG-SELIMUT" })

        // 3. Verifikasi Inbound Receiving (Put-away ke Zona, Rak/Bin, Batch & FEFO)
        val beforeTenda = repository.logisticStocks.value.first { it.code == "LOG-TENDA" }.currentStock
        val inboundRes = repository.receiveInboundStock(
            commodityCode = "LOG-TENDA",
            quantity = 15,
            batchNumber = "BCH-2026-BNPB99",
            expiryDateIso = null,
            warehouseZone = com.example.data.repository.WarehouseStandards.ZONE_C_HUNIAN,
            rackBinLocation = "PALET-C1-05",
            sourceFund = "BNPB Pusat",
            referenceDocNo = "BAST-2026-099",
            notes = "Tambahan tenda keluarga BNPB",
            officerName = "Pengurus Barang BPBD"
        )
        assertTrue(inboundRes.isSuccess)
        val updatedTenda = repository.logisticStocks.value.first { it.code == "LOG-TENDA" }
        assertEquals(beforeTenda + 15, updatedTenda.currentStock)
        assertEquals("PALET-C1-05", updatedTenda.rackBinLocation)
        assertEquals("BCH-2026-BNPB99", updatedTenda.batchNumber)

        // 4. Verifikasi Outbound Dispatch / Droping ke Posko Kecamatan Penarik (dan tolak jika melebihi stok)
        val penarikPosko = allPosko.first { it.district.equals("Penarik", ignoreCase = true) }
        val overDispatch = repository.dispatchStockToPosko(
            commodityCode = "LOG-TENDA",
            quantity = 999,
            destinationPoskoCode = penarikPosko.poskoCode,
            destinationPoskoName = penarikPosko.poskoName,
            notes = "Uji melebihi stok",
            officerName = "Operator Gudang"
        )
        assertTrue("Pengiriman melebihi stok wajib ditolak", overDispatch.isFailure)

        val validDispatch = repository.dispatchStockToPosko(
            commodityCode = "LOG-TENDA",
            quantity = 5,
            destinationPoskoCode = penarikPosko.poskoCode,
            destinationPoskoName = penarikPosko.poskoName,
            notes = "Droping tanggap darurat Penarik",
            officerName = "Operator Gudang"
        )
        assertTrue(validDispatch.isSuccess)
        assertEquals(beforeTenda + 10, repository.logisticStocks.value.first { it.code == "LOG-TENDA" }.currentStock)
        assertTrue(validDispatch.getOrThrow().referenceDocNo.startsWith("SJ-MMK-"))

        // 5. Verifikasi Stock Opname Fisik & Rekonsiliasi Selisih
        val opnameRes = repository.recordStockOpnameAdjustment(
            commodityCode = "LOG-AIR",
            physicalCount = 60,
            itemCondition = "BAIK",
            reasonNotes = "Hitung fisik berkala (5 galon bocor/disusutkan)",
            officerName = "Tim Stock Opname"
        )
        assertTrue(opnameRes.isSuccess)
        assertEquals(60, repository.logisticStocks.value.first { it.code == "LOG-AIR" }.currentStock)
        assertEquals(-5, opnameRes.getOrThrow().quantityDelta)

        // 6. Verifikasi Buku Besar Mutasi mencatat seluruh transaksi INBOUND, OUTBOUND_POSKO & ADJUSTMENT_OPNAME
        val movements = repository.movementLedger.value
        assertTrue(movements.any { it.movementType == "INBOUND" && it.referenceDocNo == "BAST-2026-099" })
        assertTrue(movements.any { it.movementType == "OUTBOUND_POSKO" && it.sourceOrDestination.contains(penarikPosko.poskoCode) })
        assertTrue(movements.any { it.movementType == "ADJUSTMENT_OPNAME" && it.commodityCode == "LOG-AIR" })
    }

    @Test
    fun emergencyInitialActionDistribution_withoutKtpScan_succeedsWithUrgencyAuditAndUpdatesStock() {
        val repository = PoskoLogisticsRepository.createForInMemoryTest()
        val sembako = repository.logisticStocks.value.first { it.code == "LOG-SEMBAKO" }
        val stockBefore = sembako.currentStock
        val posko = repository.poskoUnits.value.first()

        // 1. Menolak jika alasan mendesak kosong/terlalu singkat
        val missingReason = repository.distributeEmergencyRapidAid(
            recipientName = "Siti Aminah",
            beneficiaryAddressOrDesa = "Desa Pondok Batu",
            vulnerabilityGroup = "Balita",
            recipientCountPersons = 4,
            commodityCode = "LOG-SEMBAKO",
            quantity = 1,
            poskoCode = posko.poskoCode,
            urgencyReason = "ok",
            officerName = "Petugas TRC"
        )
        assertTrue(missingReason.isFailure)

        // 2. Berhasil menyalurkan bantuan darurat tindakan awal TANPA scan e-KTP dengan alasan mendesak
        val urgencyReason = "Korban kehilangan / tidak membawa e-KTP saat evakuasi banjir"
        val res = repository.distributeEmergencyRapidAid(
            recipientName = "Siti Aminah (KK Terdampak)",
            recipientNikOptional = "",
            beneficiaryAddressOrDesa = "Desa Pondok Batu, Tenda 2",
            vulnerabilityGroup = "Balita",
            recipientCountPersons = 4,
            commodityCode = "LOG-SEMBAKO",
            quantity = 2,
            poskoCode = posko.poskoCode,
            urgencyReason = urgencyReason,
            officerName = "Petugas TRC"
        )
        assertTrue("Distribusi darurat tanpa e-KTP wajib berhasil", res.isSuccess)
        val rec = res.getOrThrow()
        assertEquals("DARURAT-NON-KTP", rec.recipientNik)
        assertFalse(rec.isVerifiedByKtpScan)
        assertTrue(rec.isEmergencyInitialAction)
        assertEquals(urgencyReason, rec.emergencyUrgencyReason)
        assertEquals("Desa Pondok Batu, Tenda 2", rec.beneficiaryVillageOrAddress)
        assertEquals(4, rec.recipientCountPersons)

        // 3. Stok berkurang dan mutasi DISTRIBUSI_DARURAT tercatat di buku besar gudang
        val stockAfter = repository.logisticStocks.value.first { it.code == "LOG-SEMBAKO" }.currentStock
        assertEquals(stockBefore - 2, stockAfter)
        assertTrue(
            repository.movementLedger.value.any {
                it.movementType == "DISTRIBUSI_DARURAT" &&
                    it.referenceDocNo == rec.distributionId &&
                    it.notes.contains(urgencyReason)
            }
        )

        // 4. Ekspor CSV tetap menjaga seluruh metadata audit darurat non-scan
        val csv = PoskoStockOpnameExporter.buildStockOpnameCsvString(
            stocks = repository.logisticStocks.value,
            poskoUnits = repository.poskoUnits.value,
            distributionLedger = repository.distributionLedger.value,
            officerName = "Petugas TRC",
            officerNip = "198501012010011001",
            officerRole = "TRC",
            documentPurpose = PoskoStockOpnameExporter.OFFICIAL_REPORT_PURPOSES[1]
        )
        assertTrue(csv.contains("DARURAT NON-SCAN e-KTP"))
        assertTrue(csv.contains(urgencyReason))
    }

    @Test
    fun unregisteredEmergencyItemDistribution_withoutWarehouseStockDeduction_recordsAuditAndCsv() {
        val repository = PoskoLogisticsRepository.createForInMemoryTest()
        val stocksSnapshotBefore = repository.logisticStocks.value.associate { it.code to it.currentStock }
        val posko = repository.poskoUnits.value.first()

        // 1. Menolak item non-register dengan nama kosong/terlalu singkat
        val invalidCustomItem = repository.distributeEmergencyRapidAid(
            recipientName = "Budi Santoso",
            beneficiaryAddressOrDesa = "Desa Tanah Rekah",
            vulnerabilityGroup = "Umum / KK Terdampak",
            recipientCountPersons = 3,
            commodityCode = "",
            quantity = 4,
            poskoCode = posko.poskoCode,
            urgencyReason = "Kondisi mendesak kebutuhan pangan / air bersih / medis awal",
            officerName = "Petugas Posko",
            isUnregisteredItem = true,
            customItemName = "ab",
            customItemUnit = "Bungkus",
            unregisteredItemSource = "Belanja Mendesak Lapangan / BTT"
        )
        assertTrue(invalidCustomItem.isFailure)

        // 2. Berhasil menyalurkan item non-register tanpa mengubah stok gudang terdaftar
        val customSource = "Dapur Umum / Stok Non-Register Posko"
        val res = repository.distributeEmergencyRapidAid(
            recipientName = "Budi Santoso (Posko Dapur Umum)",
            recipientNikOptional = "",
            beneficiaryAddressOrDesa = "Desa Tanah Rekah, Tenda Pengungsi 1",
            vulnerabilityGroup = "Umum / KK Terdampak",
            recipientCountPersons = 5,
            commodityCode = "",
            quantity = 12,
            poskoCode = posko.poskoCode,
            urgencyReason = "Kebutuhan makan siang pengungsi mendesak",
            officerName = "Petugas Posko",
            isUnregisteredItem = true,
            customItemName = "Nasi Bungkus Siap Saji",
            customItemUnit = "Bungkus",
            unregisteredItemSource = customSource
        )
        assertTrue("Distribusi item non-register wajib berhasil", res.isSuccess)
        val rec = res.getOrThrow()
        assertTrue(rec.isEmergencyInitialAction)
        assertTrue(rec.isUnregisteredEmergencyItem)
        assertTrue(rec.commodityCode.startsWith("NON-REG-"))
        assertEquals("Nasi Bungkus Siap Saji", rec.commodityName)
        assertEquals("Bungkus", rec.unit)
        assertEquals(customSource, rec.unregisteredItemSource)

        // 3. Stok gudang terdaftar tidak berkurang sama sekali
        val stocksSnapshotAfter = repository.logisticStocks.value.associate { it.code to it.currentStock }
        assertEquals(stocksSnapshotBefore, stocksSnapshotAfter)

        // 4. Buku Besar Mutasi mencatat DISTRIBUSI_DARURAT_NON_REG dengan delta 0 (non-register)
        assertTrue(
            repository.movementLedger.value.any {
                it.movementType == "DISTRIBUSI_DARURAT_NON_REG" &&
                    it.referenceDocNo == rec.distributionId &&
                    it.quantityDelta == 0 &&
                    it.notes.contains(customSource)
            }
        )

        // 5. Ekspor CSV memuat penanda [NON-REGISTER] dan sumber bantuan
        val csv = PoskoStockOpnameExporter.buildStockOpnameCsvString(
            stocks = repository.logisticStocks.value,
            poskoUnits = repository.poskoUnits.value,
            distributionLedger = repository.distributionLedger.value,
            officerName = "Petugas Posko",
            officerNip = "198501012010011001",
            officerRole = "Operator",
            documentPurpose = PoskoStockOpnameExporter.OFFICIAL_REPORT_PURPOSES[1]
        )
        assertTrue(csv.contains("[NON-REGISTER] Nasi Bungkus Siap Saji"))
        assertTrue(csv.contains(customSource))
    }

    @Test
    fun multiItemEmergencyRapidAidBatch_validatesAtomicallyAndRecordsAllCommodities() {
        val repository = PoskoLogisticsRepository.createForInMemoryTest()
        val posko = repository.poskoUnits.value.first()
        val stocksSnapshotBefore = repository.logisticStocks.value.associate { it.code to it.currentStock }
        val ledgerSizeBefore = repository.distributionLedger.value.size

        // 1. Gagal atomik jika item #2 tidak valid — item #1 tidak boleh tercatat
        val invalidBatch = repository.distributeEmergencyRapidAidBatch(
            recipientName = "Sari Wulandari",
            beneficiaryAddressOrDesa = "Desa Air Manjuto",
            vulnerabilityGroup = "Balita",
            recipientCountPersons = 4,
            poskoCode = posko.poskoCode,
            urgencyReason = "Kebutuhan darurat bayi dan makanan siap saji",
            officerName = "Petugas Posko",
            items = listOf(
                PoskoLogisticsRepository.EmergencyRapidAidItemInput(
                    isUnregisteredItem = true,
                    customItemName = "Nasi Bungkus Siap Saji",
                    customItemUnit = "Bungkus",
                    quantity = 6,
                    unregisteredItemSource = "Dapur Umum Posko"
                ),
                PoskoLogisticsRepository.EmergencyRapidAidItemInput(
                    isUnregisteredItem = true,
                    customItemName = "x",
                    customItemUnit = "Paket",
                    quantity = 1,
                    unregisteredItemSource = "Dapur Umum Posko"
                )
            )
        )
        assertTrue(invalidBatch.isFailure)
        assertEquals(ledgerSizeBefore, repository.distributionLedger.value.size)

        // 2. Berhasil mencatat 2 komoditas non-register sekaligus tanpa memotong stok gudang
        val nonRegBatch = repository.distributeEmergencyRapidAidBatch(
            recipientName = "Sari Wulandari",
            beneficiaryAddressOrDesa = "Desa Air Manjuto",
            vulnerabilityGroup = "Balita",
            recipientCountPersons = 4,
            poskoCode = posko.poskoCode,
            urgencyReason = "Kebutuhan darurat bayi dan makanan siap saji",
            officerName = "Petugas Posko",
            items = listOf(
                PoskoLogisticsRepository.EmergencyRapidAidItemInput(
                    isUnregisteredItem = true,
                    customItemName = "Nasi Bungkus Siap Saji",
                    customItemUnit = "Bungkus",
                    quantity = 6,
                    unregisteredItemSource = "Dapur Umum Posko"
                ),
                PoskoLogisticsRepository.EmergencyRapidAidItemInput(
                    isUnregisteredItem = true,
                    customItemName = "Pampers Bayi",
                    customItemUnit = "Paket",
                    quantity = 2,
                    unregisteredItemSource = "Dapur Umum Posko"
                )
            )
        )
        assertTrue(nonRegBatch.isSuccess)
        val savedNonReg = nonRegBatch.getOrThrow()
        assertEquals(2, savedNonReg.size)
        assertEquals(ledgerSizeBefore + 2, repository.distributionLedger.value.size)
        assertTrue(savedNonReg.all { it.isUnregisteredEmergencyItem && it.isEmergencyInitialAction })
        assertEquals(
            stocksSnapshotBefore,
            repository.logisticStocks.value.associate { it.code to it.currentStock }
        )

        // 3. Menolak duplikat komoditas pada satu batch non-register
        val dupNonRegBatch = repository.distributeEmergencyRapidAidBatch(
            recipientName = "Sari Wulandari",
            beneficiaryAddressOrDesa = "Desa Air Manjuto",
            vulnerabilityGroup = "Balita",
            recipientCountPersons = 4,
            poskoCode = posko.poskoCode,
            urgencyReason = "Kebutuhan darurat tambahan",
            officerName = "Petugas Posko",
            items = listOf(
                PoskoLogisticsRepository.EmergencyRapidAidItemInput(
                    isUnregisteredItem = true,
                    customItemName = "Terpal Darurat",
                    customItemUnit = "Lembar",
                    quantity = 1
                ),
                PoskoLogisticsRepository.EmergencyRapidAidItemInput(
                    isUnregisteredItem = true,
                    customItemName = "terpal darurat",
                    customItemUnit = "Lembar",
                    quantity = 2
                )
            )
        )
        assertTrue(dupNonRegBatch.isFailure)

        // 4. Multi-item dari Stok Gudang terdaftar memotong masing-masing stok secara akurat
        val sembakoBefore = repository.logisticStocks.value.first { it.code == "LOG-SEMBAKO" }.currentStock
        val airBefore = repository.logisticStocks.value.first { it.code == "LOG-AIR" }.currentStock
        val regBatch = repository.distributeEmergencyRapidAidBatch(
            recipientName = "Rizal Effendi",
            beneficiaryAddressOrDesa = "Desa Pondok Batu",
            vulnerabilityGroup = "Lansia",
            recipientCountPersons = 3,
            poskoCode = posko.poskoCode,
            urgencyReason = "Evakuasi banjir mendadak tanpa membawa e-KTP",
            officerName = "Petugas TRC",
            items = listOf(
                PoskoLogisticsRepository.EmergencyRapidAidItemInput(
                    commodityCode = "LOG-SEMBAKO",
                    quantity = 2,
                    isUnregisteredItem = false
                ),
                PoskoLogisticsRepository.EmergencyRapidAidItemInput(
                    commodityCode = "LOG-AIR",
                    quantity = 3,
                    isUnregisteredItem = false
                )
            )
        )
        assertTrue(regBatch.isSuccess)
        assertEquals(2, regBatch.getOrThrow().size)
        assertEquals(sembakoBefore - 2, repository.logisticStocks.value.first { it.code == "LOG-SEMBAKO" }.currentStock)
        assertEquals(airBefore - 3, repository.logisticStocks.value.first { it.code == "LOG-AIR" }.currentStock)
    }
}
