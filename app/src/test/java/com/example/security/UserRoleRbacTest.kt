package com.example.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pengujian unit menyeluruh untuk Sistem Role-Based Access Control (RBAC) Bertingkat (Multi-Tier)
 * sesuai struktur jabatan resmi BPBD Kabupaten Mukomuko.
 */
class UserRoleRbacTest {

    @Test
    fun tier1_manajer_hasFullAccessIncludingPersonnelSettingsAndDelete() {
        val manajerRoles = listOf("Manajer", "manajer", "  Manajer  ", "Manajer Pusdalops-PB")

        manajerRoles.forEach { role ->
            assertEquals("Role '$role' harus dipetakan ke MANAJER", UserRole.MANAJER, UserRole.fromRoleString(role))
            assertEquals(1, UserRole.fromRoleString(role).tierNumber)
            assertTrue("isManajer('$role') harus true", UserRole.isManajer(role))
            assertFalse("isPengawasOrKoordinator('$role') harus false", UserRole.isPengawasOrKoordinator(role))
            assertFalse("isOperatorOrFieldStaff('$role') harus false", UserRole.isOperatorOrFieldStaff(role))

            // Hak akses penuh Tier 1
            assertTrue("Manajer harus bisa Kelola Personil", UserRole.canManagePersonnel(role))
            assertTrue("Manajer harus bisa Pengaturan Sistem", UserRole.canAccessSystemSettings(role))
            assertTrue("Manajer harus bisa Hapus Laporan", UserRole.canDeleteReports(role))
            assertTrue("Manajer harus bisa Validasi Laporan", UserRole.canValidateReports(role))
            assertTrue("Manajer harus bisa Selesai Laporan", UserRole.canCompleteReports(role))
            assertTrue("Manajer harus bisa lihat Statistik", UserRole.canViewStatistics(role))
            assertTrue("Manajer harus bisa Ekspor Laporan", UserRole.canExportReports(role))
            assertTrue("Manajer harus bisa akses menu operasional", UserRole.canAccessOperationalMenus(role))
        }
    }

    @Test
    fun tier2_pengawasSupervisorKoordAdministrasi_hasHighAccessWithoutPersonnelSettingsOrDelete() {
        val tier2Roles = listOf(
            "Pengawas",
            "Pengawas BPBD",
            "Supervisor",
            "Supervisor BPBD",
            "Koord. Administrasi",
            "Koordinator Administrasi"
        )

        tier2Roles.forEach { role ->
            assertEquals("Role '$role' harus dipetakan ke PENGAWAS_KOORDINATOR", UserRole.PENGAWAS_KOORDINATOR, UserRole.fromRoleString(role))
            assertEquals(2, UserRole.fromRoleString(role).tierNumber)
            assertFalse("isManajer('$role') harus false", UserRole.isManajer(role))
            assertTrue("isPengawasOrKoordinator('$role') harus true", UserRole.isPengawasOrKoordinator(role))
            assertFalse("isOperatorOrFieldStaff('$role') harus false", UserRole.isOperatorOrFieldStaff(role))

            // Menu tersembunyi untuk Tier 2 (eksklusif Manajer)
            assertFalse("Tier 2 ('$role') TIDAK boleh melihat Kelola Personil", UserRole.canManagePersonnel(role))
            assertFalse("Tier 2 ('$role') TIDAK boleh melihat Pengaturan Sistem", UserRole.canAccessSystemSettings(role))
            assertFalse("Tier 2 ('$role') TIDAK boleh melihat Hapus Laporan", UserRole.canDeleteReports(role))

            // Menu aktif untuk Tier 2
            assertTrue("Tier 2 ('$role') HARUS bisa Validasi Laporan", UserRole.canValidateReports(role))
            assertTrue("Tier 2 ('$role') HARUS bisa Selesai Laporan", UserRole.canCompleteReports(role))
            assertTrue("Tier 2 ('$role') HARUS bisa melihat Statistik", UserRole.canViewStatistics(role))
            assertTrue("Tier 2 ('$role') HARUS bisa Ekspor Laporan", UserRole.canExportReports(role))
            assertTrue("Tier 2 ('$role') HARUS bisa akses menu operasional (DALA, Laporan Warga, Peta)", UserRole.canAccessOperationalMenus(role))
        }
    }

    @Test
    fun tier3_operatorLogistikTrcAndNull_hasOperationalOnlyAccess() {
        val tier3Roles: List<String?> = listOf(
            "Operator",
            "Operator Pusdalops",
            "Logistik",
            "Staf Logistik/TRC",
            "TRC",
            "Petugas Lapangan TRC / Logistik",
            "Petugas Jaga Siaga / Piket",
            null,
            "",
            "   ",
            "JabatanTidakDikenal"
        )

        tier3Roles.forEach { role ->
            assertEquals("Role '$role' harus dipetakan ke OPERATOR_LAPANGAN (Tier 3)", UserRole.OPERATOR_LAPANGAN, UserRole.fromRoleString(role))
            assertEquals(3, UserRole.fromRoleString(role).tierNumber)
            assertFalse("isManajer('$role') harus false", UserRole.isManajer(role))
            assertFalse("isPengawasOrKoordinator('$role') harus false", UserRole.isPengawasOrKoordinator(role))
            assertTrue("isOperatorOrFieldStaff('$role') harus true", UserRole.isOperatorOrFieldStaff(role))

            // Menu yang WAJIB disembunyikan untuk Tier 3
            assertFalse("Tier 3 ('$role') TIDAK boleh melihat Kelola Personil", UserRole.canManagePersonnel(role))
            assertFalse("Tier 3 ('$role') TIDAK boleh melihat Pengaturan Sistem", UserRole.canAccessSystemSettings(role))
            assertFalse("Tier 3 ('$role') TIDAK boleh melihat Hapus Laporan", UserRole.canDeleteReports(role))
            assertFalse("Tier 3 ('$role') TIDAK boleh melihat Validasi Laporan", UserRole.canValidateReports(role))
            assertFalse("Tier 3 ('$role') TIDAK boleh melihat Selesai Laporan", UserRole.canCompleteReports(role))
            assertFalse("Tier 3 ('$role') TIDAK boleh melihat Statistik", UserRole.canViewStatistics(role))
            assertFalse("Tier 3 ('$role') TIDAK boleh Ekspor Laporan", UserRole.canExportReports(role))

            // Menu operasional tetap aktif untuk Tier 3
            assertTrue("Tier 3 ('$role') HARUS bisa akses menu operasional (Laporan Warga, Form Harian/DALA, Peta)", UserRole.canAccessOperationalMenus(role))
        }
    }

    @Test
    fun kelolaPersonilButton_strictlyVisibleOnlyForManajer() {
        val allRoles = listOf(
            "Manajer",
            "Pengawas",
            "Supervisor",
            "Koord. Administrasi",
            "Operator",
            "Logistik",
            "TRC",
            null,
            ""
        )

        val rolesWithPersonnelAccess = allRoles.filter { UserRole.canManagePersonnel(it) }
        assertEquals(listOf("Manajer"), rolesWithPersonnelAccess)
    }

    @Test
    fun shareReportAsJpg_accessibleForTier1Tier2AndOnlyOperatorPusdalopsInTier3() {
        val allowedRoles = listOf(
            "Operator Pusdalops",
            "Operator Pusdalops-PB",
            "operator_pusdalops",
            "Manajer",
            "Manajer Pusdalops-PB",
            "Pengawas",
            "Pengawas BPBD",
            "Supervisor",
            "Supervisor BPBD",
            "Koord. Administrasi",
            "Sekretaris",
            "Kabid KL",
            "Kabid RR"
        )
        allowedRoles.forEach { role ->
            assertTrue(
                "Jabatan '$role' HARUS memiliki akses fitur Bagikan ke WA (JPG)",
                UserRole.canShareReportAsJpg(role)
            )
        }

        val deniedRoles: List<String?> = listOf(
            "Petugas Jaga Siaga / Piket",
            "Piket",
            "Petugas Lapangan TRC / Logistik",
            "Staf Logistik/TRC",
            "Logistik",
            "TRC",
            "Petugas Posko",
            "petugas_posko",
            "Petugas DaLA",
            "petugas_dala",
            "Operator",
            "Warga",
            "Masyarakat",
            "Tamu",
            "Relawan",
            null,
            "",
            "   "
        )
        deniedRoles.forEach { role ->
            assertFalse(
                "Jabatan '$role' TIDAK boleh mengakses fitur Bagikan ke WA (JPG)",
                UserRole.canShareReportAsJpg(role)
            )
        }
    }

    @Test
    fun canRequestTte_strictlyAllowedOnlyForOperatorRoles() {
        val operatorRoles = listOf(
            "Operator",
            "operator",
            "Operator Pusdalops",
            "Operator Pusdalops-PB",
            "operator_pusdalops"
        )
        operatorRoles.forEach { role ->
            assertTrue(
                "Jabatan '$role' HARUS diizinkan mengajukan QR TTE",
                UserRole.canRequestTte(role)
            )
        }

        val nonOperatorRoles: List<String?> = listOf(
            "Manajer",
            "Manajer Pusdalops-PB",
            "Pengawas",
            "Pengawas BPBD",
            "Kalaksa",
            "Kepala Pelaksana",
            "Supervisor",
            "Supervisor BPBD",
            "Koord. Administrasi",
            "Sekretaris",
            "Kabid KL",
            "Kabid RR",
            "Staf Logistik/TRC",
            "Logistik",
            "TRC",
            "Petugas Posko",
            "Petugas DaLA",
            "Kaji Cepat",
            "Admin",
            "SuperAdmin",
            "Relawan",
            "Warga",
            "Masyarakat",
            "Tamu",
            null,
            "",
            "   "
        )
        nonOperatorRoles.forEach { role ->
            assertFalse(
                "Jabatan '$role' TIDAK boleh mengakses tombol pengajuan QR TTE (tertib administrasi Operator only)",
                UserRole.canRequestTte(role)
            )
        }
    }

    @Test
    fun perka15PusdalopsAuthorities_matchRespectiveRolesAndRestrictions() {
        // 1. Operator Pusdalops-PB: 7 tugas pokok Operator (Bab II.C.4), pengajuan QR TTE, tidak tanda tangan blok Supervisor
        val operatorRole = "Operator Pusdalops-PB"
        assertTrue(UserRole.isOperatorPusdalops(operatorRole))
        assertTrue(UserRole.canMonitorAndCrossCheckEarlyWarning(operatorRole))
        assertTrue(UserRole.canPrepareThematicMapsAndDatabase(operatorRole))
        assertTrue(UserRole.canPerformMinorIctAndEquipmentMaintenance(operatorRole))
        assertTrue(UserRole.canPrepareDailyAndSpecialReports(operatorRole))
        assertTrue(UserRole.canRequestTte(operatorRole))
        assertFalse(UserRole.canSignAndVerifyDailyReportAsSupervisor(operatorRole))
        assertFalse(UserRole.canManageShiftRosterAndAdmin(operatorRole))
        assertFalse(UserRole.canActivatePoskoTanggapDarurat(operatorRole))
        assertTrue(UserRole.describePusdalopsAuthority(operatorRole).contains("Pemantauan"))

        // 2. Supervisor Pusdalops-PB: Pimpinan regu, verifikasi & tanda tangan Blok Supervisor Laporan Harian Hal. 2
        val supervisorRole = "Supervisor"
        assertFalse(UserRole.isOperatorPusdalops(supervisorRole))
        assertTrue(UserRole.canMonitorAndCrossCheckEarlyWarning(supervisorRole))
        assertTrue(UserRole.canPrepareThematicMapsAndDatabase(supervisorRole))
        assertTrue(UserRole.canPrepareDailyAndSpecialReports(supervisorRole))
        assertTrue(UserRole.canSignAndVerifyDailyReportAsSupervisor(supervisorRole))
        assertTrue(UserRole.canActivatePoskoTanggapDarurat(supervisorRole))
        assertFalse(UserRole.canManageShiftRosterAndAdmin(supervisorRole))
        assertFalse(UserRole.canRequestTte(supervisorRole))
        assertTrue(UserRole.describePusdalopsAuthority(supervisorRole).contains("Supervisor") ||
            UserRole.describePusdalopsAuthority(supervisorRole).contains("Laporan Harian"))

        // 3. Koordinator Administrasi: Jadwal piket 24/7, SDM, sarpras; bukan penandatangan Blok Supervisor
        val koordRole = "Koord. Administrasi"
        assertFalse(UserRole.isOperatorPusdalops(koordRole))
        assertTrue(UserRole.canManageShiftRosterAndAdmin(koordRole))
        assertTrue(UserRole.canPerformMinorIctAndEquipmentMaintenance(koordRole))
        assertFalse(UserRole.canSignAndVerifyDailyReportAsSupervisor(koordRole))
        assertFalse(UserRole.canActivatePoskoTanggapDarurat(koordRole))
        assertFalse(UserRole.canRequestTte(koordRole))
        assertTrue(UserRole.describePusdalopsAuthority(koordRole).contains("24/7"))

        // 4. Manajer Pusdalops-PB: Kendali operasional, aktivasi Posko TD, manajemen shift
        val manajerRole = "Manajer Pusdalops-PB"
        assertFalse(UserRole.isOperatorPusdalops(manajerRole))
        assertTrue(UserRole.canManageShiftRosterAndAdmin(manajerRole))
        assertTrue(UserRole.canActivatePoskoTanggapDarurat(manajerRole))
        assertTrue(UserRole.canSignAndVerifyDailyReportAsSupervisor(manajerRole))
        assertFalse(UserRole.canRequestTte(manajerRole))
        assertTrue(UserRole.describePusdalopsAuthority(manajerRole).contains("Posko TD"))

        // 5. Pengawas (Kalaksa BPBD)
        val pengawasRole = "Pengawas BPBD"
        assertTrue(UserRole.canActivatePoskoTanggapDarurat(pengawasRole))
        assertTrue(UserRole.canSignAndVerifyDailyReportAsSupervisor(pengawasRole))
        assertTrue(UserRole.describePusdalopsAuthority(pengawasRole).contains("Pengawasan"))

        // 6. TRC / Logistik / Warga / Null tidak dihitung Operator Pusdalops atau pimpinan Pusdalops
        listOf("TRC", "Staf Logistik/TRC", "Warga", "Relawan", null, "").forEach { nonOp ->
            assertFalse("'$nonOp' bukan Operator Pusdalops", UserRole.isOperatorPusdalops(nonOp))
            assertFalse("'$nonOp' tidak boleh tanda tangan Supervisor", UserRole.canSignAndVerifyDailyReportAsSupervisor(nonOp))
            assertFalse("'$nonOp' tidak boleh aktivasi Posko TD", UserRole.canActivatePoskoTanggapDarurat(nonOp))
            assertFalse("'$nonOp' tidak boleh kelola roster 24/7", UserRole.canManageShiftRosterAndAdmin(nonOp))
        }
        assertFalse(UserRole.canMonitorAndCrossCheckEarlyWarning("Warga"))
        assertFalse(UserRole.canMonitorAndCrossCheckEarlyWarning("Relawan"))
        assertFalse(UserRole.canMonitorAndCrossCheckEarlyWarning(null))
        assertTrue(UserRole.canMonitorAndCrossCheckEarlyWarning("TRC"))
    }

    @Test
    fun canRequestTteForDocument_laporanHarianOpenedForAdminAuditSessionOnly() {
        val laporanHarianCategory = com.example.model.TteDocumentCategory.LAPORAN_HARIAN

        // 1. Operator Pusdalops & Sesi Admin diizinkan pada Laporan Harian Pusdalops
        val allowedAdminAndOperatorOnDaily = listOf(
            "Operator",
            "Operator Pusdalops",
            "Operator Pusdalops-PB",
            "Manajer",
            "Manajer Pusdalops-PB",
            "Admin",
            "Administrator",
            "SuperAdmin",
            "Admin IT",
            "Admin Sistem"
        )
        allowedAdminAndOperatorOnDaily.forEach { role ->
            assertTrue(
                "Jabatan '$role' HARUS diizinkan mengajukan QR TTE pada Laporan Harian Pusdalops",
                UserRole.canRequestTteForDocument(
                    role = role,
                    category = laporanHarianCategory
                )
            )
        }

        // Sesi Master Admin aktif tetap boleh mengajukan Audit QR TTE khusus Laporan Harian
        assertTrue(
            UserRole.canRequestTteForDocument(
                role = "Supervisor BPBD",
                category = laporanHarianCategory,
                isAdminSessionActive = true,
                isMasterAdminLoggedIn = true
            )
        )
        assertTrue(
            UserRole.canRequestTteForDocument(
                role = null,
                category = laporanHarianCategory,
                isAdminSessionActive = true,
                isMasterAdminLoggedIn = true
            )
        )

        // 2. Non-Admin (Koord. Administrasi, Supervisor, Pengawas, TRC, Logistik, Warga, Relawan) tetap ditolak jika bukan Sesi Admin
        val deniedNonAdminOnDaily: List<String?> = listOf(
            "Koord. Administrasi",
            "Koordinator Administrasi",
            "Supervisor",
            "Supervisor BPBD",
            "Pengawas",
            "Pengawas BPBD",
            "Kalaksa",
            "TRC",
            "Staf Logistik/TRC",
            "Logistik",
            "Warga",
            "Masyarakat",
            "Tamu",
            "Relawan",
            null,
            ""
        )
        deniedNonAdminOnDaily.forEach { role ->
            assertFalse(
                "Jabatan non-Admin '$role' TIDAK boleh mengajukan QR TTE Laporan Harian tanpa Sesi Admin",
                UserRole.canRequestTteForDocument(
                    role = role,
                    category = laporanHarianCategory,
                    isAdminSessionActive = false,
                    isMasterAdminLoggedIn = false
                )
            )
        }

        // Warga/Relawan tetap ditolak meskipun flag sesi admin aktif
        listOf("Warga", "Relawan", "Masyarakat", "Tamu").forEach { publicRole ->
            assertFalse(
                UserRole.isAdminTteAuditRequester(role = publicRole, isAdminSessionActive = true)
            )
        }

        // 3. Dokumen umum selain Laporan Harian kembali terbuka bagi seluruh Petugas Resmi BPBD (dan tetap menutup Warga/Relawan)
        val nonDailyCategories = listOf(
            com.example.model.TteDocumentCategory.SPT_TRC,
            com.example.model.TteDocumentCategory.SURAT_JALAN_LOGISTIK,
            com.example.model.TteDocumentCategory.OUTGOING_MAIL,
            com.example.model.TteDocumentCategory.LAPORAN_DALA,
            com.example.model.TteDocumentCategory.REKAP_LAPORAN_BENCANA,
            com.example.model.TteDocumentCategory.BERITA_ACARA_OPNAME,
            com.example.model.TteDocumentCategory.ANALISIS_TREN_BENCANA,
            com.example.model.TteDocumentCategory.BULETIN_CUACA_BMKG
        )
        val allowedOfficialRoles = listOf(
            "Operator Pusdalops-PB",
            "Manajer Pusdalops-PB",
            "Admin",
            "Administrator",
            "SuperAdmin",
            "Koord. Administrasi",
            "Supervisor BPBD",
            "Pengawas BPBD",
            "TRC",
            "Petugas Posko & Logistik"
        )
        val deniedPublicRoles = listOf("Warga", "Masyarakat", "Tamu", "Relawan")

        nonDailyCategories.forEach { cat ->
            allowedOfficialRoles.forEach { officerRole ->
                assertTrue(
                    "Petugas Resmi BPBD '$officerRole' harus bisa mengajukan QR TTE pada kategori non-Harian $cat",
                    UserRole.canRequestTteForDocument(
                        role = officerRole,
                        category = cat,
                        isAdminSessionActive = false,
                        isMasterAdminLoggedIn = false
                    )
                )
            }
            assertTrue(
                "Sesi Master Admin harus bisa mengajukan QR TTE pada kategori non-Harian $cat",
                UserRole.canRequestTteForDocument(
                    role = "Admin",
                    category = cat,
                    isAdminSessionActive = true,
                    isMasterAdminLoggedIn = true
                )
            )
            deniedPublicRoles.forEach { publicRole ->
                assertFalse(
                    "Peran publik/relawan '$publicRole' TIDAK boleh mengajukan QR TTE pada kategori non-Harian $cat",
                    UserRole.canRequestTteForDocument(
                        role = publicRole,
                        category = cat,
                        isAdminSessionActive = true,
                        isMasterAdminLoggedIn = true
                    )
                )
            }
        }
    }
}


