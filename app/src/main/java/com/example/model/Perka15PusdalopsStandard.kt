package com.example.model

/**
 * Standar Baku Pusat Pengendalian Operasi Penanggulangan Bencana (Pusdalops-PB)
 * berdasarkan Peraturan Kepala BNPB Nomor 15 Tahun 2012 (ditetapkan 6 Desember 2012).
 *
 * Menjadi sumber acuan tunggal (Single Source of Truth) untuk:
 * - Kedudukan, prinsip kerja, dan 4 fungsi utama Pusdalops-PB (Bab I–II)
 * - Matriks tugas & kewenangan Operator, Supervisor, Koordinator Administrasi,
 *   Manajer Pusdalops-PB, dan Pengawas (Bab II.C.1–4 & Bab II.D.3)
 * - Pembagian 4 Operator per regu & mekanisme piket 24/7 Normal vs Tanggap Darurat (Bab IV.E & Bab V)
 * - 4 Bentuk Laporan Baku: Log Book, SMS Berita, Laporan Harian, & Laporan Khusus (Bab VI & Lampiran I–IV)
 */
object Perka15PusdalopsStandard {

    const val LEGAL_BASIS = "Perka BNPB No. 15 Tahun 2012 tentang Pedoman Pusdalops-PB"
    const val POSITIONING_BPBD =
        "Bertanggung jawab langsung kepada Kepala Pelaksana (Kalaksa) BPBD (Perka BNPB No. 15 Tahun 2012)."

    val WORK_PRINCIPLES: List<String> = listOf(
        "Cepat dan tepat",
        "Akurat",
        "Koordinatif",
        "Kooperatif",
        "Transparansi",
        "Akuntabel"
    )

    val FOUR_MAIN_FUNCTIONS: List<String> = listOf(
        "Penerima, pengolah, dan pendistribusi informasi kebencanaan (Bab II.B.1).",
        "Penerima, pengolah, dan penerus peringatan dini kepada instansi terkait dan masyarakat (Bab II.B.2).",
        "Dukungan tanggap darurat sebagai fasilitator pengerahan sumber daya ke Posko TD (Bab II.B.3).",
        "Koordinasi, komunikasi, dan sinkronisasi pelaksanaan penanggulangan bencana (Bab II.B.4)."
    )

    val OPERATOR_SEVEN_DUTIES: List<String> = listOf(
        "(a) Memantau kejadian bencana, cuaca, titik api, TMA, tinggi gelombang, gempa bumi, dan tsunami (BMKG, PVMBG, LAPAN, Kemenhut, InaTEWS, NOAA, PTWC) lalu mencatatnya ke Log Book (Lampiran I).",
        "(b1) Memantau situs web, tayangan TV, dan siaran radio media elektronik/cetak terkait kebencanaan dan mencatat ke Log Book.",
        "(b2) Melakukan komunikasi dengan Pusdalops-PB BPBD & K/L terkait untuk verifikasi, cross-check, dan pemutakhiran data melalui radio komunikasi, telepon, atau alat komunikasi lainnya.",
        "(c) Menerima, menyiapkan berita/informasi (SMS Berita Lampiran II) dan menginformasikan secepatnya mengenai peringatan dini dan perkembangan kondisi mutakhir PB setelah diverifikasi kepada pejabat berwenang.",
        "(d) Memproduksi peta-peta tematik dan database kebencanaan sesuai kebutuhan operasional.",
        "(e) Mengatasi permasalahan minor sarana informasi dan komunikasi (TIK) Pusdalops-PB.",
        "(f) Melakukan perawatan harian sarana dan peralatan kerja Pusdalops-PB.",
        "(g) Menyiapkan Laporan Harian (Lampiran III) dan Laporan Khusus (Lampiran IV) untuk diperiksa & ditandatangani Supervisor serta diteruskan ke Manajer dan Kepala BPBD."
    )

    val OPERATOR_TEAM_FOUR_ROLES: List<String> = listOf(
        "1 Operator Komunikasi Radio (VHF/HF SSB, telepon darurat, & jejaring lintas instansi)",
        "1 Operator Operasi & Perawatan TI/TIK (jaringan, sensor BMKG/InaTEWS, pemeliharaan perangkat)",
        "2 Operator Database & Pelaporan (Log Book, SMS Berita, Laporan Harian, Laporan Khusus, peta tematik)"
    )

    val SHIFT_PRESETS_NORMAL_AND_EMERGENCY: List<String> = listOf(
        "Shift Pagi (08.00 – 16.00 WIB • Normal)",
        "Shift Sore (16.00 – 24.00 WIB • Normal)",
        "Shift Malam (24.00 – 08.00 WIB • Normal)",
        "Shift Darurat Siang (08.00 – 20.00 WIB • Tanggap Darurat)",
        "Shift Darurat Malam (20.00 – 08.00 WIB • Tanggap Darurat)",
        "Jam Kerja Kantor (08.00 – 16.00 WIB • Manajer/Admin)",
        "Shift Siaga 24 Jam"
    )

    enum class PusdalopsRoleKey(
        val title: String,
        val tierLabel: String,
        val chapterRef: String,
        val dutiesSummary: String
    ) {
        PENGAWAS(
            title = "Pengawas Pusdalops-PB (Kalaksa BPBD)",
            tierLabel = "Pengawasan Manajemen (Bab II.C.1)",
            chapterRef = "Bab II.C.1",
            dutiesSummary = "Pengawasan sistematis terhadap kinerja, rencana, dan pencapaian tujuan manajemen Pusdalops-PB."
        ),
        MANAJER(
            title = "Manajer Pusdalops-PB",
            tierLabel = "Kendali Operasional & Aktivasi Posko TD (Bab II.C.2)",
            chapterRef = "Bab II.C.2",
            dutiesSummary = "Memberi arahan anggota, monev operasional, memeriksa & menyetujui laporan ke Kalaksa, koordinasi lintas instansi, serta menetapkan aktivasi Pusdalops-PB menjadi Posko TD."
        ),
        KOORD_ADMINISTRASI(
            title = "Koordinator Administrasi",
            tierLabel = "Administrasi, SDM & Jadwal 24/7 (Bab II.C.2)",
            chapterRef = "Bab II.C.2",
            dutiesSummary = "Mengelola administrasi umum, SDM, keuangan, pengaturan jadwal operasional piket 24/7 (3 shift normal / 2 shift darurat), ketersediaan sarpras, dan pengendalian intern."
        ),
        SUPERVISOR(
            title = "Supervisor Pusdalops-PB",
            tierLabel = "Pimpinan Regu & Penandatangan Laporan Harian (Bab II.C.3)",
            chapterRef = "Bab II.C.3 & Lampiran III",
            dutiesSummary = "Memimpin & mengevaluasi kerja 4 Operator regu, analisa kejadian bencana, memeriksa/merangkum/menandatangani Laporan Harian & Laporan Khusus, serta mengkoordinir serah terima piket."
        ),
        OPERATOR_PUSDALOPS(
            title = "Operator Pusdalops-PB",
            tierLabel = "Pemantauan, Cross-Check, Peta/DB, TIK & Penyiap Laporan + TTE (Bab II.C.4)",
            chapterRef = "Bab I.D.26, Bab II.C.4, Bab V.A",
            dutiesSummary = "Memantau EWS/BMKG/PVMBG/media ke Log Book, komunikasi verifikasi/cross-check data, diseminasi peringatan dini terverifikasi, produksi peta tematik & database, perbaikan minor/rawat TIK, menyiapkan Laporan Harian/Khusus, serta mengajukan QR TTE."
        )
    }

    data class ReportFormSpec(
        val code: String,
        val title: String,
        val appendixRef: String,
        val preparerRole: String,
        val reviewerOrSigner: String,
        val purpose: String
    )

    val FOUR_STANDARD_REPORT_FORMS: List<ReportFormSpec> = listOf(
        ReportFormSpec(
            code = "LOG_BOOK",
            title = "Log Book Bencana & Komunikasi",
            appendixRef = "Bab VI & Lampiran I (hal. 37)",
            preparerRole = "Operator Pusdalops-PB",
            reviewerOrSigner = "Supervisor (pengecekan pergantian piket)",
            purpose = "Mencatat seluruh pantauan sumber resmi (BMKG, PVMBG, InaTEWS, LAPAN, media), dampak korban & 15 objek kerusakan, sumber informasi, serta petugas piket."
        ),
        ReportFormSpec(
            code = "SMS_BERITA",
            title = "SMS Berita / Rilis Informasi Cepat",
            appendixRef = "Bab VI & Lampiran II (hal. 38)",
            preparerRole = "Operator Pusdalops-PB",
            reviewerOrSigner = "Pengawas, Supervisor, Manajer & Kalaksa BPBD",
            purpose = "Laporan singkat segera berisi ringkasan kejadian terverifikasi untuk peringatan awal pimpinan dan koordinasi cepat."
        ),
        ReportFormSpec(
            code = "LAPORAN_HARIAN",
            title = "Laporan Harian Pusdalops-PB",
            appendixRef = "Bab VI & Lampiran III (hal. 39–41)",
            preparerRole = "Operator Pusdalops-PB (Blok TTE Operator — Hal. 1)",
            reviewerOrSigner = "Supervisor Pusdalops-PB (Blok TTE Supervisor — Hal. 2)",
            purpose = "Rekap harian 24 jam mencakup Kejadian Bencana, Aktivitas Gunungapi, Cuaca/Hujan, Gelombang Tinggi, Log Komunikasi Radio, dan tindak lanjut."
        ),
        ReportFormSpec(
            code = "LAPORAN_KHUSUS",
            title = "Laporan Khusus / Laporan Situasi",
            appendixRef = "Bab VI & Lampiran IV (hal. 42)",
            preparerRole = "Operator Pusdalops-PB",
            reviewerOrSigner = "Diperiksa Supervisor -> Manajer & Kepala BPBD/BNPB",
            purpose = "Laporan rinci penanganan kejadian bencana besar yang berdampak luas dan memerlukan perhatian khusus pimpinan."
        )
    )

    val COMMUNICATION_FAILURE_PROTOCOL: List<String> = listOf(
        "Gangguan Teknis Perangkat/Jaringan: Ditangani langsung oleh Operator TI/TIK atau teknisi ahli dengan dukungan sarana komunikasi cadangan (Radio VHF/HF SSB, Telepon Satelit, Mesh Offline).",
        "Gangguan Non-Teknis / Terisolasi: Operator melaporkan kepada Supervisor untuk diteruskan ke Manajer guna penelusuran melalui pihak berakses di lokasi (Koramil, Polsek, Camat, Kades).",
        "Jika hasil penelusuran membuktikan terjadi bencana besar, Manajer segera mengaktifkan mekanisme Posko Tanggap Darurat (Perka BNPB No. 15/2012 Bab V.C)."
    )
}
