package com.example.security

/**
 * Sistem Role-Based Access Control (RBAC) Bertingkat (Multi-Tier)
 * yang disesuaikan dengan struktur jabatan resmi BPBD Kabupaten Mukomuko.
 *
 * Pemetaan Hak Akses:
 * - Tier 1 (FULL_ACCESS / Manajer):
 *   role == "Manajer" (termasuk "Manajer Pusdalops-PB").
 *   Akses penuh seluruh menu, termasuk "Kelola Personil", "Pengaturan Sistem",
 *   "Validasi Laporan", dan "Hapus Laporan".
 *
 * - Tier 2 (HIGH_ACCESS / Pengawas & Koordinator):
 *   role == "Pengawas" ATAU "Supervisor" ATAU "Koord. Administrasi"
 *   (termasuk "Pengawas BPBD", "Supervisor BPBD").
 *   Akses Dashboard, Laporan Warga, DALA, Statistik, dan tombol "Validasi Laporan".
 *   Menyembunyikan menu "Kelola Personil", "Pengaturan Sistem", dan "Hapus Laporan".
 *
 * - Tier 3 (STANDARD_ACCESS / Operator & Lapangan):
 *   role == "Operator" ATAU "Logistik" ATAU "TRC" ATAU role bernilai null / kosong.
 *   Hanya menampilkan menu operasional (Laporan Warga, Input Form Harian / DALA, Peta).
 *   Menyembunyikan menu Validasi Laporan, Statistik, Kelola Personil, Pengaturan Sistem, dan Hapus Laporan.
 */
enum class UserRole(
    val tierNumber: Int,
    val tierCode: String,
    val tierDisplayName: String,
    val badgeColorHex: Long,
    val canManagePersonnel: Boolean,
    val canAccessSystemSettings: Boolean,
    val canDeleteReports: Boolean,
    val canValidateReports: Boolean,
    val canCompleteReports: Boolean,
    val canViewStatistics: Boolean,
    val canExportReports: Boolean,
    val canAccessOperationalMenus: Boolean
) {
    MANAJER(
        tierNumber = 1,
        tierCode = "TIER 1 • FULL ACCESS",
        tierDisplayName = "Manajer (Full Access)",
        badgeColorHex = 0xFFDC2626,
        canManagePersonnel = true,
        canAccessSystemSettings = true,
        canDeleteReports = true,
        canValidateReports = true,
        canCompleteReports = true,
        canViewStatistics = true,
        canExportReports = true,
        canAccessOperationalMenus = true
    ),
    PENGAWAS_KOORDINATOR(
        tierNumber = 2,
        tierCode = "TIER 2 • HIGH ACCESS",
        tierDisplayName = "Pengawas / Koordinator (High Access)",
        badgeColorHex = 0xFFD97706,
        canManagePersonnel = false,
        canAccessSystemSettings = false,
        canDeleteReports = false,
        canValidateReports = true,
        canCompleteReports = true,
        canViewStatistics = true,
        canExportReports = true,
        canAccessOperationalMenus = true
    ),
    OPERATOR_LAPANGAN(
        tierNumber = 3,
        tierCode = "TIER 3 • STANDARD ACCESS",
        tierDisplayName = "Operator / Lapangan (Standard Operational)",
        badgeColorHex = 0xFF0284C7,
        canManagePersonnel = false,
        canAccessSystemSettings = false,
        canDeleteReports = false,
        canValidateReports = false,
        canCompleteReports = false,
        canViewStatistics = false,
        canExportReports = false,
        canAccessOperationalMenus = true
    );

    companion object {
        /**
         * Memetakan string field `role` (termasuk `null` atau jabatan resmi BPBD Mukomuko)
         * ke tier RBAC [UserRole].
         */
        fun fromRoleString(role: String?): UserRole {
            val normalized = role?.trim().orEmpty()
            if (normalized.isBlank()) {
                return OPERATOR_LAPANGAN
            }

            // Tier 1: Full Access (Khusus Manajer)
            if (isManajer(normalized)) {
                return MANAJER
            }

            // Tier 2: High Access (Pengawas, Supervisor, Koord. Administrasi)
            if (isPengawasOrKoordinator(normalized)) {
                return PENGAWAS_KOORDINATOR
            }

            // Tier 3: Standard Access (Operator, Logistik, TRC, atau fallback standar operasional)
            return OPERATOR_LAPANGAN
        }

        /**
         * Pengecekan sederhana Tier 1: Khusus Manajer / Administrator.
         * Mengembalikan true jika role == "Manajer" (atau variasi resmi "Manajer Pusdalops-PB" / "Administrator").
         */
        fun isManajer(role: String?): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.isBlank()) return false
            return clean.equals("Manajer", ignoreCase = true) ||
                clean.startsWith("Manajer ", ignoreCase = true) ||
                clean.startsWith("Manajer-", ignoreCase = true) ||
                clean.contains("Manajer", ignoreCase = true) ||
                clean.equals("Admin", ignoreCase = true) ||
                clean.equals("Administrator", ignoreCase = true) ||
                clean.startsWith("Admin ", ignoreCase = true) ||
                clean.startsWith("Administrator", ignoreCase = true)
        }

        /**
         * Pengecekan spesifik untuk jabatan Koord. Administrasi Pusdalops-PB.
         */
        fun isKoordAdministrasi(role: String?): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.isBlank() || isManajer(clean)) return false
            return clean.equals("Koord. Administrasi", ignoreCase = true) ||
                clean.contains("Koord. Administrasi", ignoreCase = true) ||
                clean.contains("Koordinator Administrasi", ignoreCase = true) ||
                clean.contains("Koord Administrasi", ignoreCase = true)
        }

        /**
         * Pengecekan spesifik untuk jabatan Pengawas / Kalak / Sekretaris / Kabid / Supervisor (Tier 2 non-Koord. Administrasi).
         */
        fun isPengawas(role: String?): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.isBlank() || isManajer(clean) || isKoordAdministrasi(clean)) return false
            return clean.equals("Pengawas", ignoreCase = true) ||
                clean.equals("Sekretaris", ignoreCase = true) ||
                clean.equals("Kabid KL", ignoreCase = true) ||
                clean.equals("Kabid RR", ignoreCase = true) ||
                clean.equals("Supervisor", ignoreCase = true) ||
                clean.contains("Pengawas", ignoreCase = true) ||
                clean.contains("Kalak", ignoreCase = true) ||
                clean.contains("Kepala Pelaksana", ignoreCase = true) ||
                clean.contains("Sekretaris", ignoreCase = true) ||
                clean.contains("Kabid", ignoreCase = true) ||
                clean.contains("Supervisor", ignoreCase = true) ||
                com.example.data.local.OfficerRoles.isIcRole(clean) ||
                com.example.data.local.OfficerRoles.isSkpdbRole(clean)
        }

        /**
         * Pengecekan spesifik untuk jabatan Supervisor Pusdalops-PB / Supervisor BPBD.
         */
        fun isSupervisor(role: String?): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.isBlank() || isManajer(clean) || isKoordAdministrasi(clean)) return false
            return clean.equals("Supervisor", ignoreCase = true) ||
                clean.contains("Supervisor", ignoreCase = true)
        }

        /**
         * Pengecekan sederhana Tier 2: Pengawas, Sekretaris, Kabid KL, Kabid RR, Supervisor, atau Koord. Administrasi.
         */
        fun isPengawasOrKoordinator(role: String?): Boolean {
            return isPengawas(role) || isKoordAdministrasi(role)
        }

        /**
         * Pengecekan sederhana Tier 3: Operator, Logistik, TRC, atau role null/kosong.
         */
        fun isOperatorOrFieldStaff(role: String?): Boolean {
            return fromRoleString(role) == OPERATOR_LAPANGAN
        }

        /**
         * Tombol & Menu "Kelola Personil" HANYA boleh tampil untuk Tier 1 (Manajer / Administrator).
         */
        fun canManagePersonnel(role: String?): Boolean = fromRoleString(role).canManagePersonnel

        /**
         * Menu "Pengaturan Sistem" (Sync/Keamanan Perangkat/Database Explorer) HANYA untuk Tier 1 (Manajer / Administrator).
         */
        fun canAccessSystemSettings(role: String?): Boolean = fromRoleString(role).canAccessSystemSettings

        /**
         * Dokumen Teknis Arsitektur & Alur Pelaporan (PDF) HANYA tampil pada sesi login Administrator / Manajer (Tier 1).
         */
        fun canAccessTechnicalArchitectureDoc(role: String?): Boolean = isManajer(role) || fromRoleString(role).canAccessSystemSettings

        /**
         * Tombol "Hapus Laporan" HANYA untuk Tier 1 (Manajer).
         */
        fun canDeleteReports(role: String?): Boolean = fromRoleString(role).canDeleteReports

        /**
         * Tombol "Validasi Laporan" tampil untuk Tier 1 (Manajer) & Tier 2 (Pengawas/Supervisor/Koord. Administrasi).
         * Disembunyikan untuk Tier 3 (Operator/Logistik/TRC/null).
         */
        fun canValidateReports(role: String?): Boolean = fromRoleString(role).canValidateReports

        /**
         * Tombol "Selesai" tampil untuk Tier 1 & Tier 2, disembunyikan untuk Tier 3.
         */
        fun canCompleteReports(role: String?): Boolean = fromRoleString(role).canCompleteReports

        /**
         * Menu Statistik / Tren Bulanan tampil untuk Tier 1 & Tier 2, disembunyikan untuk Tier 3.
         */
        fun canViewStatistics(role: String?): Boolean = fromRoleString(role).canViewStatistics

        /**
         * Ekspor laporan resmi (PDF/CSV) untuk Tier 1 & Tier 2.
         */
        fun canExportReports(role: String?): Boolean = fromRoleString(role).canExportReports

        /**
         * Hak akses fitur "Bagikan ke WA (JPG)" (konversi PDF laporan resmi menjadi gambar JPG
         * resolusi tinggi untuk pengiriman cepat ke WhatsApp Pimpinan / Masyarakat):
         * - Tier 1 (Manajer / Manajer Pusdalops-PB / Administrator) -> DIIZINKAN
         * - Tier 2 (Pengawas / Kalaksa / Sekretaris / Kabid / Supervisor / Koord. Administrasi) -> DIIZINKAN
         * - Tier 3 -> HANYA berlaku untuk penugasan **Operator Pusdalops** ("Operator Pusdalops",
         *   "Operator Pusdalops-PB", "operator_pusdalops").
         *
         * Tier 3 lainnya (Petugas Jaga Siaga / Piket, Staf Logistik / TRC, Petugas Lapangan,
         * Petugas Posko, Petugas DaLA, role generik/kosong) serta Warga dan Relawan DITOLAK.
         */
        fun canShareReportAsJpg(role: String?): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.isBlank()) return false

            val compact = clean.lowercase()
                .replace(".", "")
                .replace("-", "")
                .replace("_", "")
                .replace(" ", "")

            // Tolak eksplisit non-petugas (Warga / Relawan)
            if (clean.contains("warga", ignoreCase = true) ||
                clean.contains("tamu", ignoreCase = true) ||
                clean.contains("masyarakat", ignoreCase = true) ||
                clean.contains("relawan", ignoreCase = true) ||
                clean.contains("volunteer", ignoreCase = true)
            ) {
                return false
            }

            // Tier 1 (Manajer) dan Tier 2 (Pengawas / Koordinator) memiliki akses penuh
            val tier = fromRoleString(clean)
            if (tier == MANAJER || tier == PENGAWAS_KOORDINATOR) {
                return true
            }

            // Tier 3: Tolak eksplisit penugasan non-Operator Pusdalops (Piket, Jaga, Logistik, TRC, Lapangan, Posko, DaLA, Gudang)
            if (clean.contains("piket", ignoreCase = true) ||
                clean.contains("jaga", ignoreCase = true) ||
                clean.contains("logistik", ignoreCase = true) ||
                clean.contains("gudang", ignoreCase = true) ||
                clean.contains("trc", ignoreCase = true) ||
                clean.contains("lapangan", ignoreCase = true) ||
                clean.contains("posko", ignoreCase = true) ||
                clean.contains("dala", ignoreCase = true) ||
                clean.contains("kaji cepat", ignoreCase = true)
            ) {
                return false
            }

            // Tier 3: HANYA izinkan penugasan Operator Pusdalops
            return clean.contains("operator pusdalops", ignoreCase = true) ||
                compact.startsWith("operatorpusdalops")
        }

        /**
         * Menu operasional (Laporan Warga, Input Form Harian/DALA, Peta) tersedia untuk semua tier petugas.
         */
        fun canAccessOperationalMenus(role: String?): Boolean = fromRoleString(role).canAccessOperationalMenus

        /**
         * Hak membuat draf aktivasi Sirene Otoritas Berlapis (Four-Eyes Principle):
         * Tersedia untuk seluruh petugas BPBD (Operator Pusdalops, Manajer, Pengawas, Kalaksa).
         */
        fun canCreateSirenDraft(role: String?): Boolean {
            return PrdOperationalRole.fromRoleString(role).canCreateSirenDraft
        }

        /**
         * Hak menyetujui & mengaktifkan Sirene Otoritas Berlapis (Four-Eyes Principle):
         * HANYA untuk Kepala Pusdalops / Manajer (Tier 1) atau Kalaksa / Pengawas / Supervisor (Tier 2).
         * Operator / TRC / Logistik / Warga TIDAK dapat menyetujui aktivasi sirene.
         */
        fun canApproveSirenActivation(role: String?): Boolean {
            val tier = fromRoleString(role)
            if (tier == MANAJER || tier == PENGAWAS_KOORDINATOR) return true
            return PrdOperationalRole.fromRoleString(role).canApproveSirenActivation
        }

        /**
         * Hak menerbitkan / men-generate Surat Perintah Tugas (SPT) TRC ber-otorisasi Kalaksa BPBD:
         * HANYA dapat diakses oleh Pejabat Tier 1 (Manajer Pusdalops-PB) dan Tier 2
         * (Pengawas/Kalaksa, Sekretaris, Kabid, Supervisor, Koord. Administrasi)
         * guna mencegah penyalahgunaan tugas dan kewenangan oleh akun Tier 3 (Operator/TRC/Logistik).
         */
        fun canGenerateTrcAssignmentOrder(role: String?): Boolean {
            val tier = fromRoleString(role)
            if (tier == MANAJER || tier == PENGAWAS_KOORDINATOR) return true
            val prdRole = PrdOperationalRole.fromRoleString(role)
            return prdRole == PrdOperationalRole.KEPALA_PUSDALOPS || prdRole == PrdOperationalRole.KALAK
        }

        /**
         * Hak mengedit data Penunjukan Incident Commander (IC) — Nama IC, Jabatan/Instansi IC,
         * Nomor SK Penunjukan, dan Tanggal SK pada koleksi `incident_commands`:
         * HANYA user dengan role Manajer (Tier 1) ATAU pemegang akun Pusdalops
         * (misal "Manajer Pusdalops-PB", "Kepala Pusdalops", "Operator Pusdalops", "Pusdalops")
         * yang dapat mengubah data IC dan Nomor SK ini.
         */
        fun canEditIncidentCommanderAndSk(role: String?): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.isBlank()) return false
            if (isManajer(clean)) return true
            return clean.contains("pusdalops", ignoreCase = true) ||
                com.example.data.local.OfficerRoles.isIcRole(clean) ||
                com.example.data.local.OfficerRoles.isSkpdbRole(clean)
        }

        /**
         * Hak mengakses modul Kesekretariatan (E-Office): melihat & mengarsipkan surat.
         * Tersedia untuk Manajer, Sekretaris, Kalak, Pengawas, Koord. Administrasi, dan Operator.
         */
        fun canAccessEOffice(role: String?): Boolean {
            val prdRole = PrdOperationalRole.fromRoleString(role)
            return prdRole.isOfficerTier
        }

        /**
         * Hak menambah arsip Surat Masuk & Surat Keluar pada modul E-Office.
         * Tersedia untuk Manajer/Sekretaris/Kalak serta Koord. Administrasi/Operator.
         */
        fun canCreateEOfficeMail(role: String?): Boolean = canAccessEOffice(role)

        /**
         * Hak memberikan Disposisi surat masuk (`Baru` -> `Didisposisi`).
         * HANYA untuk Manajer / Sekretaris / Kalak / Pengawas / Kabid.
         * Koord. Administrasi, Operator, TRC, dan Logistik TIDAK dapat memberi disposisi.
         */
        fun canIssueEOfficeDisposition(role: String?): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.isBlank()) return false
            if (isManajer(clean)) return true
            if (clean.contains("koord", ignoreCase = true) ||
                clean.contains("operator", ignoreCase = true)
            ) {
                return false
            }
            return clean.contains("sekretaris", ignoreCase = true) ||
                clean.contains("kalak", ignoreCase = true) ||
                clean.contains("kepala pelaksana", ignoreCase = true) ||
                clean.contains("pengawas", ignoreCase = true) ||
                clean.contains("supervisor", ignoreCase = true) ||
                clean.contains("kabid", ignoreCase = true) ||
                clean.contains("kepala pusdalops", ignoreCase = true) ||
                com.example.data.local.OfficerRoles.isIcRole(clean) ||
                com.example.data.local.OfficerRoles.isSkpdbRole(clean)
        }

        /**
         * Hak mengubah status surat / disposisi menjadi "Selesai" setelah dilaksanakan.
         * Tersedia untuk Koord. Administrasi, Operator, petugas penerima disposisi,
         * serta Manajer / Sekretaris / Kalak.
         */
        fun canCompleteEOfficeMail(role: String?): Boolean = canAccessEOffice(role)

        /**
         * Ketentuan RBAC E-Office: Koord. Administrasi / Operator tidak dapat menghapus data arsip surat,
         * dan arsip persuratan dinas dijaga immutable di database.
         */
        fun canDeleteEOfficeMail(role: String?): Boolean {
            val unused = role
            return false
        }

        /**
         * Hak menyetujui & menandatangani dokumen secara elektronik (TTE QR Code) pada kolom tanda tangan yang ditugaskan:
         * Tersedia untuk seluruh ASN / Petugas resmi BPBD (Manajer, Kalak/Kalaksa, Pengawas, Sekretaris, Kabid,
         * Supervisor, Koord. Administrasi, Operator Pusdalops-PB, TRC, dan Petugas Posko/Logistik) ketika NIP akunnya
         * menjadi `target_signatory` pada dokumen terkait. Relawan dan Warga tidak berhak menandatangani TTE.
         */
        fun canSignTte(role: String?): Boolean = canAccessEOffice(role)

        /**
         * Hak mengajukan permohonan Tanda Tangan Elektronik (QR TTE) ke Pejabat Penandatangan:
         * Sesuai arahan pimpinan untuk tertib administrasi Pusdalops, tombol & fungsi pengajuan QR TTE
         * HANYA dapat diakses oleh **Operator** (`Operator Pusdalops`, `Operator Pusdalops-PB`,
         * `operator_pusdalops`, atau `Operator`).
         *
         * Manajer, Pengawas/Kalaksa, Sekretaris, Kabid, Supervisor, Koord. Administrasi,
         * Admin/SuperAdmin, Staf Logistik/TRC, Petugas Posko/DaLA, Relawan, dan Warga
         * TIDAK diizinkan mengajukan permohonan QR TTE.
         */
        fun canRequestTte(role: String?): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.isBlank()) return false
            if (clean.contains("warga", ignoreCase = true) ||
                clean.contains("tamu", ignoreCase = true) ||
                clean.contains("masyarakat", ignoreCase = true) ||
                clean.contains("relawan", ignoreCase = true) ||
                clean.contains("volunteer", ignoreCase = true)
            ) {
                return false
            }
            if (isManajer(clean) || isPengawasOrKoordinator(clean)) {
                return false
            }
            if (clean.contains("superadmin", ignoreCase = true) ||
                clean.contains("admin", ignoreCase = true) ||
                clean.contains("trc", ignoreCase = true) ||
                clean.contains("logistik", ignoreCase = true) ||
                clean.contains("gudang", ignoreCase = true) ||
                clean.contains("posko", ignoreCase = true) ||
                clean.contains("dala", ignoreCase = true) ||
                clean.contains("kaji cepat", ignoreCase = true)
            ) {
                return false
            }
            val compact = clean.lowercase()
                .replace(".", "")
                .replace("-", "")
                .replace("_", "")
                .replace(" ", "")
            return clean.contains("operator", ignoreCase = true) ||
                compact.startsWith("operator")
        }

        /**
         * Memeriksa apakah peran / sesi aktif berhak menjadi pengaju (requester) QR TTE
         * dalam mode Sesi Admin untuk keperluan Audit (khusus Laporan Harian Pusdalops):
         * Master Admin, SuperAdmin, Manajer / Manajer Pusdalops-PB, Admin / Administrator Sistem.
         * Tidak mencakup `Koord. Administrasi`, `Supervisor`, `Pengawas`, staf lapangan, Relawan, maupun Warga.
         */
        fun isAdminTteAuditRequester(
            role: String?,
            isAdminSessionActive: Boolean = false
        ): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.contains("warga", ignoreCase = true) ||
                clean.contains("tamu", ignoreCase = true) ||
                clean.contains("masyarakat", ignoreCase = true) ||
                clean.contains("relawan", ignoreCase = true) ||
                clean.contains("volunteer", ignoreCase = true)
            ) {
                return false
            }
            if (isAdminSessionActive) return true
            if (clean.isBlank()) return false
            if (isManajer(clean)) return true
            val compact = clean.replace(" ", "").replace("_", "").replace("-", "")
            return clean.equals("Admin", ignoreCase = true) ||
                clean.equals("Administrator", ignoreCase = true) ||
                clean.startsWith("Admin ", ignoreCase = true) ||
                clean.startsWith("Administrator", ignoreCase = true) ||
                compact.equals("SuperAdmin", ignoreCase = true) ||
                clean.contains("Admin IT", ignoreCase = true) ||
                clean.contains("Admin Sistem", ignoreCase = true)
        }

        /**
         * Hak mengajukan permohonan QR TTE berdasarkan kategori dokumen:
         * - Khusus Laporan Harian Pusdalops (`LAPORAN_HARIAN`): Operator Pusdalops ([canRequestTte])
         *   **DAN** Sesi Admin ([isAdminTteAuditRequester]) untuk keperluan Audit.
         * - Seluruh dokumen lainnya (Surat Keluar E-Office, SPT TRC, Surat Jalan Logistik,
         *   Berita Acara Stock Opname, Laporan DaLA, Rekap Laporan, Tren Bencana, Prakiraan/Peta Cuaca,
         *   Relawan, Form Rapid TRC, dan Dokumen Teknis/SOP): kembali ke pengaturan semula,
         *   yaitu terbuka untuk seluruh peran petugas resmi BPBD ([canAccessEOffice]) dan
         *   tertutup bagi Warga/Tamu/Masyarakat/Relawan.
         */
        fun canRequestTteForDocument(
            role: String?,
            category: String?,
            isAdminSessionActive: Boolean = false,
            isMasterAdminLoggedIn: Boolean = false
        ): Boolean {
            val cleanCategory = category?.trim()?.uppercase().orEmpty()
            if (cleanCategory == com.example.model.TteDocumentCategory.LAPORAN_HARIAN) {
                return canRequestTte(role) ||
                    isAdminTteAuditRequester(
                        role = role,
                        isAdminSessionActive = isAdminSessionActive || isMasterAdminLoggedIn
                    )
            }
            return canAccessEOffice(role)
        }

        /**
         * Hak membatalkan/menarik dokumen resmi bertanda tangan QR TTE (status `digital_signatures` -> `REVOKED`):
         * HANYA untuk Manajer / Kalak / Sekretaris / Pengawas / Kepala Pusdalops.
         * Operator, Koord. Administrasi, TRC, Logistik, Relawan, dan Warga dilarang membatalkan dokumen.
         */
        fun canRevokeDocument(role: String?): Boolean = canIssueEOfficeDisposition(role)

        /**
         * Hak mengakses tombol & formulir:
         * 1. "Pemberitahuan & Rilis Resmi"
         * 2. "Laporan & Saran Tindak Pimpinan"
         * (Form Kop Resmi BPBD yang terpusat di Form Laporan Harian Pusdalops maupun E-Office).
         *
         * Diselaraskan penuh dengan aturan akses "Bagikan ke WA (JPG)" ([canShareReportAsJpg]):
         * - Tier 1: Manajer / Manajer Pusdalops-PB / Kepala Pusdalops / Administrator -> DIIZINKAN
         * - Tier 2: Pengawas/Kalaksa, Sekretaris, Kabid KL, Kabid RR, Supervisor, Koord. Administrasi -> DIIZINKAN
         * - Tier 3: HANYA penugasan Operator Pusdalops ("Operator Pusdalops", "Operator Pusdalops-PB", "operator_pusdalops") -> DIIZINKAN
         *
         * Tier 3 lainnya (Petugas Jaga/Piket, Staf Logistik/TRC, Petugas Lapangan, Petugas Posko,
         * Petugas DaLA, role generik/kosong) serta Relawan dan Warga DITOLAK.
         */
        fun canAccessOfficialReleaseAndLeadershipReport(role: String?): Boolean {
            return canShareReportAsJpg(role)
        }

        /**
         * Menentukan apakah peran adalah Operator Pusdalops-PB sesuai Perka BNPB No. 15 Tahun 2012
         * (Bab I.D.26 & Bab II.C.4), terpisah dari jabatan staf TRC/Logistik/Posko umum.
         */
        fun isOperatorPusdalops(role: String?): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.isBlank()) return false
            if (isManajer(clean) || isPengawasOrKoordinator(clean)) return false
            if (clean.contains("warga", ignoreCase = true) ||
                clean.contains("tamu", ignoreCase = true) ||
                clean.contains("masyarakat", ignoreCase = true) ||
                clean.contains("relawan", ignoreCase = true) ||
                clean.contains("volunteer", ignoreCase = true)
            ) {
                return false
            }
            if (clean.contains("trc", ignoreCase = true) ||
                clean.contains("logistik", ignoreCase = true) ||
                clean.contains("gudang", ignoreCase = true) ||
                clean.contains("posko", ignoreCase = true) ||
                clean.contains("dala", ignoreCase = true) ||
                clean.contains("kaji cepat", ignoreCase = true)
            ) {
                return false
            }
            return clean.contains("operator", ignoreCase = true)
        }

        /**
         * Perka BNPB No. 15/2012 Bab II.C.4 huruf a–c:
         * Hak memantau BMKG/PVMBG/InaTEWS/LAPAN/media, mencatat Log Book, serta melakukan komunikasi
         * verifikasi, cross-check, & diseminasi peringatan dini terverifikasi kepada pejabat berwenang.
         */
        fun canMonitorAndCrossCheckEarlyWarning(role: String?): Boolean {
            val clean = role?.trim().orEmpty()
            if (clean.isBlank()) return false
            val prd = PrdOperationalRole.fromRoleString(clean)
            return prd.isOfficerTier
        }

        /**
         * Perka BNPB No. 15/2012 Bab II.C.4 huruf d:
         * Kewenangan Operator Pusdalops-PB (beserta Supervisor, Manajer, dan DaLA) memproduksi
         * peta tematik kebencanaan dan mengelola database kebencanaan daerah.
         */
        fun canPrepareThematicMapsAndDatabase(role: String?): Boolean {
            val tier = fromRoleString(role)
            if (tier == MANAJER || tier == PENGAWAS_KOORDINATOR) return true
            if (isOperatorPusdalops(role)) return true
            return PrdOperationalRole.fromRoleString(role).canManageDalaAssessment
        }

        /**
         * Perka BNPB No. 15/2012 Bab II.C.4 huruf e–f:
         * Kewenangan Operator Pusdalops-PB (beserta Koord. Administrasi, Supervisor, dan Manajer)
         * mengatasi gangguan minor TIK serta melakukan perawatan harian sarana dan peralatan kerja.
         */
        fun canPerformMinorIctAndEquipmentMaintenance(role: String?): Boolean {
            val tier = fromRoleString(role)
            return tier == MANAJER || tier == PENGAWAS_KOORDINATOR || isOperatorPusdalops(role)
        }

        /**
         * Perka BNPB No. 15/2012 Bab II.C.4 huruf g & Bab VI (Lampiran I–IV):
         * Kewenangan menyiapkan draf Log Book Bencana, SMS Berita, Laporan Harian, dan Laporan Khusus.
         * Operator Pusdalops menyiapkan dan mengajukan QR TTE; Supervisor/Manajer memeriksa & mengesahkan.
         */
        fun canPrepareDailyAndSpecialReports(role: String?): Boolean {
            val tier = fromRoleString(role)
            return tier == MANAJER || tier == PENGAWAS_KOORDINATOR || isOperatorPusdalops(role)
        }

        /**
         * Perka BNPB No. 15/2012 Bab II.C.3 & Lampiran III hal. 39–41:
         * Kewenangan memeriksa, merangkum, dan menandatangani Laporan Harian pada Blok Supervisor
         * (dan memeriksa Laporan Khusus) serta mengkoordinir serah terima piket.
         * Operator Pusdalops menandatangani Blok Operator (Halaman 1) dan TIDAK menandatangani sebagai Supervisor.
         */
        fun canSignAndVerifyDailyReportAsSupervisor(role: String?): Boolean {
            val tier = fromRoleString(role)
            return tier == MANAJER || isPengawas(role)
        }

        /**
         * Perka BNPB No. 15/2012 Bab II.C.2:
         * Kewenangan mengatur jadwal piket 24/7 (3 shift normal / 2 shift tanggap darurat),
         * SDM, keuangan, dan ketersediaan sarpras Pusdalops-PB.
         */
        fun canManageShiftRosterAndAdmin(role: String?): Boolean {
            return isManajer(role) || isKoordAdministrasi(role)
        }

        /**
         * Perka BNPB No. 15/2012 Bab II.C.2 & Bab V.D:
         * Kewenangan menetapkan peningkatan fungsi / aktivasi Pusdalops-PB menjadi Posko Tanggap Darurat.
         */
        fun canActivatePoskoTanggapDarurat(role: String?): Boolean {
            return isManajer(role) || isPengawas(role)
        }

        /**
         * Ringkasan singkat kewenangan operasional sesuai Perka BNPB No. 15 Tahun 2012
         * untuk ditampilkan di Kartu Identitas Petugas Ruang Kerja.
         */
        fun describePusdalopsAuthority(role: String?): String {
            return when {
                isManajer(role) ->
                    com.example.model.Perka15PusdalopsStandard.PusdalopsRoleKey.MANAJER.tierLabel
                isKoordAdministrasi(role) ->
                    com.example.model.Perka15PusdalopsStandard.PusdalopsRoleKey.KOORD_ADMINISTRASI.tierLabel
                isSupervisor(role) ->
                    com.example.model.Perka15PusdalopsStandard.PusdalopsRoleKey.SUPERVISOR.tierLabel
                isPengawas(role) ->
                    com.example.model.Perka15PusdalopsStandard.PusdalopsRoleKey.PENGAWAS.tierLabel
                isOperatorPusdalops(role) ->
                    com.example.model.Perka15PusdalopsStandard.PusdalopsRoleKey.OPERATOR_PUSDALOPS.tierLabel
                else ->
                    "Pelaksana Lapangan TRC / Logistik / Posko (Pendukung SKPDB)"
            }
        }
    }
}

/**
 * Pemetaan 8 Role Operasional sesuai Master PRD SIPAGAR KITA (BAB 1):
 * `warga`, `operator_pusdalops`, `kepala_pusdalops`, `kalak`, `trc`,
 * `petugas_posko`, `petugas_dala`, dan `relawan`.
 *
 * Setiap role operasional dipetakan ke salah satu tier RBAC [UserRole] agar
 * kompatibel penuh dengan kontrol akses ruang kerja serta otoritas Four-Eyes.
 */
enum class PrdOperationalRole(
    val code: String,
    val displayName: String,
    val isOfficerTier: Boolean,
    val mappedTier: UserRole?,
    val canCreateSirenDraft: Boolean,
    val canApproveSirenActivation: Boolean,
    val canManagePoskoLogistics: Boolean,
    val canManageDalaAssessment: Boolean
) {
    WARGA(
        code = "warga",
        displayName = "Warga / Masyarakat Umum",
        isOfficerTier = false,
        mappedTier = null,
        canCreateSirenDraft = false,
        canApproveSirenActivation = false,
        canManagePoskoLogistics = false,
        canManageDalaAssessment = false
    ),
    OPERATOR_PUSDALOPS(
        code = "operator_pusdalops",
        displayName = "Operator Pusdalops-PB",
        isOfficerTier = true,
        mappedTier = UserRole.OPERATOR_LAPANGAN,
        canCreateSirenDraft = true,
        canApproveSirenActivation = false,
        canManagePoskoLogistics = true,
        canManageDalaAssessment = true
    ),
    KEPALA_PUSDALOPS(
        code = "kepala_pusdalops",
        displayName = "Kepala / Manajer Pusdalops-PB",
        isOfficerTier = true,
        mappedTier = UserRole.MANAJER,
        canCreateSirenDraft = true,
        canApproveSirenActivation = true,
        canManagePoskoLogistics = true,
        canManageDalaAssessment = true
    ),
    KALAK(
        code = "kalak",
        displayName = "Kalaksa / Pengawas BPBD",
        isOfficerTier = true,
        mappedTier = UserRole.PENGAWAS_KOORDINATOR,
        canCreateSirenDraft = true,
        canApproveSirenActivation = true,
        canManagePoskoLogistics = true,
        canManageDalaAssessment = true
    ),
    TRC(
        code = "trc",
        displayName = "Tim Reaksi Cepat (TRC)",
        isOfficerTier = true,
        mappedTier = UserRole.OPERATOR_LAPANGAN,
        canCreateSirenDraft = true,
        canApproveSirenActivation = false,
        canManagePoskoLogistics = true,
        canManageDalaAssessment = true
    ),
    PETUGAS_POSKO(
        code = "petugas_posko",
        displayName = "Petugas Posko & Logistik",
        isOfficerTier = true,
        mappedTier = UserRole.OPERATOR_LAPANGAN,
        canCreateSirenDraft = false,
        canApproveSirenActivation = false,
        canManagePoskoLogistics = true,
        canManageDalaAssessment = false
    ),
    PETUGAS_DALA(
        code = "petugas_dala",
        displayName = "Petugas Kaji Cepat (DaLA)",
        isOfficerTier = true,
        mappedTier = UserRole.OPERATOR_LAPANGAN,
        canCreateSirenDraft = false,
        canApproveSirenActivation = false,
        canManagePoskoLogistics = false,
        canManageDalaAssessment = true
    ),
    RELAWAN(
        code = "relawan",
        displayName = "Relawan Kebencanaan",
        isOfficerTier = false,
        mappedTier = null,
        canCreateSirenDraft = false,
        canApproveSirenActivation = false,
        canManagePoskoLogistics = false,
        canManageDalaAssessment = false
    );

    companion object {
        fun fromRoleString(rawRole: String?): PrdOperationalRole {
            val clean = rawRole?.trim().orEmpty().lowercase()
            if (clean.isBlank()) return OPERATOR_PUSDALOPS
            return when {
                clean.contains("warga") || clean.contains("tamu") || clean.contains("masyarakat") -> WARGA
                clean.contains("relawan") || clean.contains("volunteer") -> RELAWAN
                clean == "kepala_pusdalops" || clean.contains("manajer") || clean.contains("kepala pusdalops") -> KEPALA_PUSDALOPS
                clean == "kalak" || clean.contains("kalaksa") || clean.contains("pengawas") ||
                    clean.contains("sekretaris") || clean.contains("kabid") || clean.contains("supervisor") ||
                    clean.contains("koord") ||
                    com.example.data.local.OfficerRoles.isIcRole(rawRole) ||
                    com.example.data.local.OfficerRoles.isSkpdbRole(rawRole) -> KALAK
                clean == "petugas_posko" || clean.contains("posko") || clean.contains("logistik") -> PETUGAS_POSKO
                clean == "petugas_dala" || clean.contains("dala") || clean.contains("kaji cepat") -> PETUGAS_DALA
                clean == "trc" || clean.contains("reaksi cepat") -> TRC
                else -> OPERATOR_PUSDALOPS
            }
        }
    }
}
