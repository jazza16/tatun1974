package com.example.model

/**
 * Kunci modul utama SIPAGAR KITA untuk fitur In-App SOP & Panduan Kontekstual.
 */
enum class SopModuleKey(val tag: String) {
    LAPORAN_WARGA("laporan_warga"),
    LOGISTIK("logistik"),
    SIRENE("sirene"),
    ICS("ics"),
    DALA("dala"),
    LAPORAN_HARIAN("laporan_harian"),
    KESEKRETARIATAN("kesekretariatan"),
    RELAWAN("relawan"),
    KARHUTLA("karhutla")
}

/**
 * Struktur data konten SOP kontekstual per modul.
 */
data class ContextualSopContent(
    val key: SopModuleKey,
    val judul: String,
    val subJudulPeran: String,
    val nomorSop: String,
    val poinSop: List<String>,
    val catatanPenting: String? = null
)

/**
 * Repositori teks SOP & Panduan Kontekstual terpisah dari kode UI.
 * Selaras dengan Dokumen SOP Operasional SIPAGAR KITA BPBD Kabupaten Mukomuko.
 */
object SopContextualCatalog {

    val sopByModule: Map<SopModuleKey, ContextualSopContent> = mapOf(
        SopModuleKey.LAPORAN_WARGA to ContextualSopContent(
            key = SopModuleKey.LAPORAN_WARGA,
            judul = "SOP Penerimaan Laporan Warga",
            subJudulPeran = "Operator Pusdalops-PB & Pelapor Warga (Perka BNPB No. 15/2012)",
            nomorSop = "SOP-01 • Validasi & Cross-Check",
            poinSop = listOf(
                "Operator memantau dan mencatat laporan warga beserta foto bukti, kronologi, serta koordinat GPS ke Log Book Bencana (Perka 15/2012 Bab II.C.4 & Lampiran I).",
                "Lakukan komunikasi verifikasi & cross-check ke Kades/Lurah/Camat (Bab II.C.4.b). Jika valid, klik \"DARI WARGA\" pada Form Laporan Harian untuk autofill.",
                "Jika palsu setelah cross-check, klik \"Tandai HOAX\" (identitas pelapor tetap dilindungi; akun penyalahguna dapat diblokir).",
                "Teruskan laporan terverifikasi kepada Supervisor/Manajer/Kalaksa untuk pengerahan TRC, kaji cepat, dan unggah foto bukti GPS.",
                "Setiap pembaruan status (Menunggu, Divalidasi, Diproses TRC, Selesai) otomatis tampil real-time pada pelacakan warga."
            ),
            catatanPenting = "Setiap tindakan verifikasi, cross-check, maupun penandaan HOAX tercatat dalam Audit Trail lengkap dengan identitas NIP Operator Pusdalops."
        ),

        SopModuleKey.LOGISTIK to ContextualSopContent(
            key = SopModuleKey.LOGISTIK,
            judul = "SOP Manajemen Posko & Logistik (FEFO)",
            subJudulPeran = "Petugas Gudang, Posko & Bidang Logistik",
            nomorSop = "SOP-02 • Gudang & Posko",
            poinSop = listOf(
                "Terapkan prinsip FEFO (First Expired, First Out): prioritaskan pengeluaran stok dengan masa kedaluwarsa paling dekat.",
                "Pantau alarm stok kritis (< 10 unit) dan segera ajukan pengadaan ulang (Restock) sebelum komoditas darurat habis.",
                "Wajib catat NIK 16 digit penerima bantuan atau penanggung jawab posko pada setiap transaksi keluar untuk mencegah duplikasi.",
                "Klik tombol \"Snapshot DaLA\" setelah memperbarui data pengungsi & kelompok rentan agar otomatis terkunci untuk Tim DALA.",
                "Cetak laporan Stock Opname BMN/BMD dan Surat Jalan resmi sebagai arsip pertanggungjawaban administrasi."
            ),
            catatanPenting = "Komoditas yang melewati tanggal kedaluwarsa otomatis berstatus Karantina dan dilarang keras didistribusikan ke posko."
        ),

        SopModuleKey.SIRENE to ContextualSopContent(
            key = SopModuleKey.SIRENE,
            judul = "SOP Aktivasi Sirene (Four-Eyes)",
            subJudulPeran = "Operator, Supervisor & Manajer Pusdalops / Kalaksa (Perka 15/2012)",
            nomorSop = "SOP-03 • Peringatan Dini",
            poinSop = listOf(
                "Operator memantau BMKG/PVMBG/InaTEWS/LAPAN, memverifikasi peringatan dini (Bab II.C.4.c), membuat draf teks peringatan, dan menentukan kecamatan terdampak.",
                "Supervisor/Manajer Pusdalops/Kalaksa WAJIB menyetujui aktivasi melalui PIN/Biometrik (prinsip Four-Eyes; NIP penyetuju wajib berbeda dari Operator pembuat draf).",
                "Pengecualian Darurat: Peringatan Gempa Bumi kuat (M ≥ 5.0) & Tsunami otomatis berbunyi langsung melalui sensor resmi BMKG.",
                "Segera nonaktifkan sirene dan catat pengembalian ke situasi normal apabila ancaman bahaya telah berakhir (Perka 15/2012 Bab V.E)."
            ),
            catatanPenting = "Prinsip Four-Eyes melarang pembuat draf menyetujui drafnya sendiri dan selaras dengan alur verifikasi berlapis Perka BNPB No. 15/2012."
        ),

        SopModuleKey.ICS to ContextualSopContent(
            key = SopModuleKey.ICS,
            judul = "SOP Sistem Komando Darurat (ICS)",
            subJudulPeran = "Kepala Daerah, Kalaksa BPBD, Manajer Pusdalops & IC",
            nomorSop = "SOP-04 • Insiden Komando",
            poinSop = listOf(
                "Penetapan status bencana (Siaga / Tanggap Darurat) didasarkan pada hasil Kaji Cepat (Rapid Assessment) TRC beserta Nama Insiden dan cakupan lokasi wilayah terdampak.",
                "Penunjukan Incident Commander (IC) mutlak kewenangan Kepala Daerah (Bupati), sedangkan Kalaksa BPBD hanya mengusulkan; catat nama IC beserta Nomor dan Tanggal SK Penetapan Komando dari Kepala Daerah.",
                "Lengkapi pejabat Posko Utama, Staf Komando (Wadan, Safety, PIO, LO), dan 4 Seksi Komando dari personil ASN resmi: Seksi Operasi (TRC), Perencanaan (DALA), Logistik, dan Administrasi.",
                "Terbitkan instruksi resmi melalui papan mandat IC agar seluruh unsur lapangan bergerak dalam komando satu pintu."
            ),
            catatanPenting = "Penunjukan IC mutlak merupakan kewenangan Kepala Daerah (Kalaksa hanya mengusulkan) dan penetapan status darurat wajib berdasar hasil Kaji Cepat TRC. Pencatatan/pengubahan data IC dan Nomor SK Kepala Daerah di sistem hanya terbuka bagi pejabat berwenang (Manajer Pusdalops / Kalaksa)."
        ),

        SopModuleKey.DALA to ContextualSopContent(
            key = SopModuleKey.DALA,
            judul = "SOP Penanganan Lapangan (DALA & TRC)",
            subJudulPeran = "Tim Reaksi Cepat (TRC) & Petugas DALA",
            nomorSop = "SOP-05 • Kaji Cepat & DALA",
            poinSop = listOf(
                "TRC WAJIB upload foto bukti penanganan (kamera GPS watermark) sebelum mengubah status laporan menjadi \"Selesai\".",
                "Petugas DALA otomatis menarik data dari Posko — DILARANG input ulang data pengungsi secara manual agar data tetap sinkron.",
                "Klasifikasikan kerusakan permukiman dan infrastruktur secara akurat: Rusak Berat (RB), Rusak Sedang (RS), dan Rusak Ringan (RR).",
                "Lakukan sinkronisasi 2-arah kebutuhan mendesak ke Gudang Logistik dan cetak laporan PDF standar BNPB berkop resmi."
            ),
            catatanPenting = "Seluruh isian kaji cepat tersimpan otomatis (autosave) secara lokal sehingga aman meskipun koneksi internet lapangan terputus."
        ),

        SopModuleKey.LAPORAN_HARIAN to ContextualSopContent(
            key = SopModuleKey.LAPORAN_HARIAN,
            judul = "SOP Form Laporan Harian Pusdalops (Perka 15/2012)",
            subJudulPeran = "Operator Pusdalops (Penyiap) & Supervisor (Pemeriksa/Penandatangan)",
            nomorSop = "SOP-06 • Lampiran III & IV Perka 15/2012",
            poinSop = listOf(
                "Operator menyiapkan Laporan Harian 24 jam (Lampiran III: kejadian, cuaca/hujan, gelombang, Log Komunikasi radio & tindak lanjut); biarkan \"Tidak Ada Bencana (Kondusif)\" bila 15 kecamatan aman.",
                "Gunakan \"DARI WARGA\" atau \"Tindak Lanjuti\" Karhutla untuk autofill data terverifikasi Log Book beserta foto satelit, GPS pelapor, dan Proof of Work TRC (Bagian V).",
                "Khusus Operator Pusdalops: ajukan QR TTE untuk menandatangani Blok Operator (Halaman 1) dan meneruskan ke Blok Supervisor (Halaman 2) sesuai Lampiran III hal. 39–41.",
                "Untuk kejadian besar berdampak luas, siapkan Laporan Khusus (Lampiran IV) melalui Rilis & Saran Tindak Pimpinan untuk diperiksa Supervisor -> Manajer & Kalaksa."
            ),
            catatanPenting = "Sesuai Perka BNPB No. 15/2012 Lampiran hal. 39–41, Laporan Harian ditandatangani oleh 2 pejabat resmi: Operator dan Supervisor; pengajuan QR TTE dikhususkan bagi Operator."
        ),

        SopModuleKey.KESEKRETARIATAN to ContextualSopContent(
            key = SopModuleKey.KESEKRETARIATAN,
            judul = "SOP Kesekretariatan & E-Office",
            subJudulPeran = "Admin Sekretariat, Sekretaris & Kalaksa",
            nomorSop = "SOP-07 • Tata Naskah E-Office",
            poinSop = listOf(
                "Registrasikan setiap Surat Masuk dan Surat Keluar lengkap dengan nomor klasifikasi dinas dan lampiran berkas digital.",
                "Pimpinan memberikan Disposisi berjenjang kepada pejabat/staf pelaksana beserta catatan instruksi dan target penyelesaian.",
                "Proses penandatanganan dokumen melalui Kotak Masuk TTE dengan otentikasi PIN/Biometrik pejabat penandatangan.",
                "Gunakan tombol Verifikasi QR Code TTE untuk memastikan keaslian dokumen dan mengecek status pencabutan (revoked)."
            ),
            catatanPenting = "Dokumen bertanda tangan elektronik QR Code tercatat di server; pencabutan dokumen hanya dapat dilakukan oleh pejabat berwenang."
        ),

        SopModuleKey.RELAWAN to ContextualSopContent(
            key = SopModuleKey.RELAWAN,
            judul = "SOP Registrasi, Privasi & SPT Relawan",
            subJudulPeran = "Relawan Kebencanaan & Admin Pusdalops",
            nomorSop = "SOP-08 • Koordinasi Relawan",
            poinSop = listOf(
                "Registrasi relawan bekerja Offline-First (tersimpan di SQLite lokal dan otomatis sinkron ke Cloud Firestore saat online).",
                "NIK 16 digit menjadi Primary Key anti data ganda; pendaftaran NIK yang sudah tercatat otomatis ditolak sistem.",
                "Perlindungan Ruang Publik: NIK dan Nomor HP relawan disamarkan (1706********) di mode publik dan hanya terbuka utuh bagi Admin Pusdalops.",
                "Akses SPT Pribadi & Check-in/Check-out Posko dikunci dengan ID Perangkat (Device-ID): hanya perangkat pendaftar yang cocok atau Admin Pusdalops yang dapat mengakses SPT."
            ),
            catatanPenting = "Apabila relawan mengganti perangkat HP dan perlu mengunduh ulang SPT, harap hubungi Admin Pusdalops-PB untuk bantuan verifikasi."
        ),

        SopModuleKey.KARHUTLA to ContextualSopContent(
            key = SopModuleKey.KARHUTLA,
            judul = "SOP Pemantauan Hotspot & Karhutla",
            subJudulPeran = "Operator Pusdalops & Tim Patroli Karhutla",
            nomorSop = "SOP-09 • Karhutla & Sipongi",
            poinSop = listOf(
                "Pantau sebaran titik panas gabungan satelit NASA FIRMS (VIIRS/MODIS) dan Rilis Resmi Hotspot BMKG / Sipongi secara berkala.",
                "Aktifkan chip filter \"Hanya Tampilkan High Conf (>80%)\" untuk memprioritaskan titik panas kategori Tinggi yang rawan kebakaran aktif.",
                "Klik tombol aksi cepat \"Tindak Lanjuti\" (tampil khusus pada sesi login Petugas) pada kecamatan dominan untuk autofill langsung ke Form Laporan atau Laporan Harian BPBD.",
                "Gunakan peta ber-cache lokal hemat kuota dan aktifkan \"Temukan Lokasi Saya\" hanya saat melakukan verifikasi lapangan (groundcheck)."
            ),
            catatanPenting = "Segera eskalasi ke TRC, Manggala Agni, TNI/Polri, dan Call Center 117 jika terdeteksi hotspot High Confidence (>80%) mendekati pemukiman."
        )
    )

    fun get(key: SopModuleKey): ContextualSopContent =
        sopByModule[key] ?: sopByModule.getValue(SopModuleKey.LAPORAN_WARGA)
}
