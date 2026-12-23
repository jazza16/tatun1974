package com.example.model

import androidx.annotation.Keep

/**
 * Katalog Resmi Literasi & Perbendaharaan Aturan Penanggulangan Bencana
 * untuk Aplikasi SIPAGAR KITA (BPBD Kabupaten Mukomuko):
 * - Undang-Undang Nomor 24 Tahun 2007 tentang Penanggulangan Bencana
 * - Peraturan Kepala (Perka) / Peraturan BNPB Terkait
 * - Pemetaan Komprehensif ke 13 Tab Utama, Halaman Fitur, dan Fungsi Operasional Aplikasi
 */
@Keep
data class Uu24ArticleRule(
    val articleRef: String,
    val phaseTag: String,
    val title: String,
    val summary: String,
    val sipagarImplementation: String
)

@Keep
data class BnpbRegulationRule(
    val regulationNumber: String,
    val year: Int,
    val categoryTag: String,
    val title: String,
    val scopeSummary: String,
    val appliedModules: String
)

@Keep
data class DigitalArchivingRegulationRule(
    val regulationNumber: String,
    val year: Int,
    val categoryTag: String,
    val title: String,
    val scopeSummary: String,
    val studyAndRationale: String,
    val appliedModules: String
)

@Keep
data class FeatureLegalMapping(
    val code: String,
    val categoryGroup: String,
    val targetTabIndex: Int?,
    val featureName: String,
    val functionSummary: String,
    val uu24Articles: String,
    val perkaBnpbRefs: String,
    val literacyNote: String,
    val additionalLegalRefs: String = ""
)

object DisasterRegulationCatalog {

    const val PRIMARY_STATUTE = "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana"
    const val IMPLEMENTING_REGULATION = "PP No. 21 Tahun 2008 tentang Penyelenggaraan Penanggulangan Bencana"

    val uu24Articles: List<Uu24ArticleRule> = listOf(
        Uu24ArticleRule(
            articleRef = "Pasal 1 & Pasal 4",
            phaseTag = "Fondasi & Asas",
            title = "Pengertian, Asas, dan Tujuan Penanggulangan Bencana",
            summary = "Menetapkan penyelenggaraan penanggulangan bencana pada tiga tahap terpadu: prabencana, saat tanggap darurat, dan pascabencana, berlandaskan asas kemanusiaan, keadilan, ketepatan, prioritas, serta koordinasi dan keterpaduan.",
            sipagarImplementation = "Menjadi arsitektur utama SIPAGAR KITA yang menyatukan fitur Prabencana (Cuaca, KRB/RPB/RTRW, Peta & SOP Evakuasi), Tanggap Darurat (Laporan Warga, Ruang Perang, ICS, TRC, Logistik), dan Pascabencana (DaLA/Jitupasna)."
        ),
        Uu24ArticleRule(
            articleRef = "Pasal 5, 8 & 9",
            phaseTag = "Wewenang Pemda",
            title = "Tanggung Jawab dan Wewenang Pemerintah Daerah dalam PB",
            summary = "Pemerintah Daerah bertanggung jawab menjamin pemenuhan hak masyarakat terdampak, mengurangi risiko bencana melalui pengintegrasian PB dalam program pembangunan, serta berwenang menetapkan kebijakan, status keadaan darurat, dan pengerahan sumber daya.",
            sipagarImplementation = "Diwujudkan melalui integrasi Trilogi Kebijakan Daerah (KRB 2026–2030, RPB 2025–2029, Perda RTRW No. 12/2025) serta modul Penetapan Status Bencana & Penunjukan Incident Commander oleh Kepala Daerah."
        ),
        Uu24ArticleRule(
            articleRef = "Pasal 18 – 21",
            phaseTag = "Kelembagaan BPBD",
            title = "Pembentukan, Tugas, dan Fungsi BPBD (Komando, Koordinasi, Pelaksana)",
            summary = "BPBD melaksanakan fungsi komando, koordinasi, dan pelaksana penyelenggaraan penanggulangan bencana di daerah secara terencana, terpadu, dan menyeluruh bersama TNI, Polri, OPD, serta masyarakat.",
            sipagarImplementation = "Diterjemahkan pada Konsol Pusdalops-PB ('Ruang Kerja • Ruang Perang'), kontrol akses berjenjang (RBAC 3 Tier BPBD), direktori ASN BPBD Mukomuko, serta koordinasi lintas sektor di Modul TRC & ICS."
        ),
        Uu24ArticleRule(
            articleRef = "Pasal 26 & Pasal 27",
            phaseTag = "Hak & Kewajiban Warga",
            title = "Hak atas Informasi, Pendidikan Kesiapsiagaan, Partisipasi & Kewajiban Pelaporan Benar",
            summary = "Setiap orang berhak memperoleh informasi tertulis dan/atau lisan mengenai kebijakan PB, mendapatkan perlindungan sosial dan rasa aman, berpartisipasi dalam pengambilan keputusan, serta berkewajiban memberikan informasi yang benar tentang kejadian bencana.",
            sipagarImplementation = "Diwujudkan melalui akses publik tanpa login untuk 13 Tab literasi & peringatan dini, Panduan Evakuasi Mandiri, serta Tab Laporan Warga dengan verifikasi GPS Geofence 15 Kecamatan untuk menjamin laporan valid dan bebas hoaks."
        ),
        Uu24ArticleRule(
            articleRef = "Pasal 35 & Pasal 36",
            phaseTag = "Prabencana • Perencanaan",
            title = "Perencanaan Penanggulangan Bencana (RPB & Kajian Risiko)",
            summary = "Penyelenggaraan PB pada situasi tidak terjadi bencana wajib dituangkan ke dalam Rencana Penanggulangan Bencana (RPB) yang disusun berdasarkan analisis risiko bencana dan terintegrasi dalam rencana pembangunan serta tata ruang wilayah.",
            sipagarImplementation = "Landasan langsung Tab Khusus 'KRB, RPB & RTRW' yang memuat 12 matriks ancaman KRB 2026–2030, 31 Strategi RPB 2025–2029, Indeks Kapasitas Daerah (IKD), dan ketentuan Sempadan/KKPR Perda RTRW No. 12/2025."
        ),
        Uu24ArticleRule(
            articleRef = "Pasal 44 – Pasal 46",
            phaseTag = "Prabencana • EWS",
            title = "Kesiapsiagaan & Sistem Peringatan Dini (Early Warning System)",
            summary = "Kesiapsiagaan dilakukan melalui penyusunan rencana kontinjensi, penyediaan sarana evakuasi, dan penyampaian peringatan dini yang segera, tegas, tidak membingungkan, dan bersumber dari instansi berwenang (BMKG/BNPB/BPBD).",
            sipagarImplementation = "Diterapkan pada Tab Hari Ini, Prakiraan Cuaca 15 Kecamatan, Peringatan & Gempa WRS-BMKG real-time 24 jam, Monitoring Karhutla VIIRS/BMKG, Maritim & Pesisir, Kualitas Udara, serta Sirene Peringatan Dini Four-Eyes."
        ),
        Uu24ArticleRule(
            articleRef = "Pasal 47",
            phaseTag = "Prabencana • Mitigasi",
            title = "Mitigasi Struktural dan Non-Struktural (Peta Risiko, Tata Ruang & Edukasi)",
            summary = "Mitigasi dilaksanakan untuk mengurangi risiko bencana melalui pemetaan kawasan rawan bencana, penataan ruang berbasis risiko, penetapan kode bangunan, serta pendidikan, penyuluhan, dan pelatihan kebencanaan.",
            sipagarImplementation = "Diterapkan pada Tab inaRISK BNPB (IRBI & IKD), Tab Peta Risiko & Jalur Evakuasi (TES/TEA), Tab Cuaca Historis, Tab 15 Kecamatan, serta fitur Edukasi Akustik TTS & Kompas Digital."
        ),
        Uu24ArticleRule(
            articleRef = "Pasal 48 – Pasal 50",
            phaseTag = "Tanggap Darurat",
            title = "Kaji Cepat, Penentuan Status Darurat & Akses Komando Penyelamatan",
            summary = "Penyelenggaraan tanggap darurat meliputi pengkajian secara cepat dan tepat terhadap lokasi, kerusakan, dan sumber daya; penentuan status keadaan darurat; penyelamatan dan evakuasi masyarakat; serta kemudahan akses pengerahan sumber daya.",
            sipagarImplementation = "Diterapkan pada alur Triase Laporan Warga (Diproses → Divalidasi → Selesai), Banner & Modul Insiden Komando (ICS), Kaji Cepat TRC 1×24 jam, serta generator PDF Surat Perintah Tugas (SPT) Kalaksa BPBD."
        ),
        Uu24ArticleRule(
            articleRef = "Pasal 51 – Pasal 55",
            phaseTag = "Tanggap Darurat • Logistik & Rentan",
            title = "Pemenuhan Kebutuhan Dasar Pengungsi & Prioritas Kelompok Rentan",
            summary = "Menjamin pemenuhan kebutuhan dasar korban bencana (air bersih, pangan, sandang, hunian sementara/posko, layanan kesehatan) dan memberikan prioritas utama penyelamatan serta perlindungan kepada kelompok rentan (bayi, balita, ibu hamil/menyusui, penyandang disabilitas, dan lanjut usia).",
            sipagarImplementation = "Diwujudkan pada Modul Manajemen Posko & Logistik (kapasitas 11 Shelter Resmi, pemantauan stok kritis <10) serta rincian pendataan kelompok rentan (Lansia, Ibu Hamil, Balita, Disabilitas) di Form TRC, Posko, dan DaLA."
        ),
        Uu24ArticleRule(
            articleRef = "Pasal 57 – Pasal 59",
            phaseTag = "Pascabencana",
            title = "Rehabilitasi dan Rekonstruksi Berbasis Pengkajian Kerusakan & Kerugian",
            summary = "Pemulihan fungsi pelayanan publik, perbaikan prasarana/sarana, pemulihan psikososial, serta pembangunan kembali permukiman dan ekonomi masyarakat harus berbasis penilaian kerusakan dan kebutuhan yang akurat.",
            sipagarImplementation = "Diwujudkan melalui Modul Pasca Bencana / DaLA (Damage and Loss Assessment / Jitupasna) dengan fitur Auto-Snapshot pengungsi Posko, perhitungan kerusakan terverifikasi by name by address, dan ekspor Laporan PDF Resmi."
        ),
        Uu24ArticleRule(
            articleRef = "Pasal 60 – Pasal 65",
            phaseTag = "Logistik & Akuntabilitas",
            title = "Pengelolaan Sumber Daya, Bantuan Logistik, dan Pertanggungjawaban",
            summary = "Pengelolaan dana dan bantuan logistik kebencanaan wajib dilaksanakan secara akuntabel, transparan, tepat sasaran, dan dapat diaudit oleh publik maupun pimpinan daerah.",
            sipagarImplementation = "Diterapkan melalui Warehouse Management System (WMS) Logistik metode FEFO (First Expired First Out), Surat Jalan resmi, pemisahan wewenang mutlak petugas gudang vs TRC, serta rekam jejak audit NIP pada setiap transaksi."
        ),
        Uu24ArticleRule(
            articleRef = "Pasal 74 – Pasal 75",
            phaseTag = "Pengawasan & Pelaporan",
            title = "Pengawasan, Pelaporan Berkala, dan Pelibatan Relawan/Masyarakat",
            summary = "Menjamin hak pengawasan masyarakat serta kewajiban pelaporan pertanggungjawaban penyelenggaraan penanggulangan bencana secara berkala kepada pimpinan daerah dan publik.",
            sipagarImplementation = "Diterapkan pada Tab Statistik & Tren Bencana Bulanan, Form Laporan Harian Pusdalops 24 Jam, Manajemen Relawan Kebencanaan (NIK Primary Key), serta Ekspor Resmi PDF/CSV ber-Kop BPBD."
        )
    )

    val bnpbRegulations: List<BnpbRegulationRule> = listOf(
        BnpbRegulationRule(
            regulationNumber = "Perka BNPB No. 15 Tahun 2012",
            year = 2012,
            categoryTag = "Pusdalops-PB",
            title = "Pedoman Pusat Pengendalian Operasi Penanggulangan Bencana (Pusdalops-PB)",
            scopeSummary = "Mengatur kedudukan Pusdalops-PB yang bertanggung jawab langsung kepada Kalaksa BPBD; 4 fungsi utama; struktur Pengawas, Manajer, Koord. Administrasi, Supervisor & 4 Operator/regu (1 radio, 1 TI/TIK, 2 database/pelaporan); 7 tugas & kewenangan Operator (pantau EWS/BMKG/media ke Log Book, komunikasi cross-check & pemutakhiran data, siapkan berita peringatan dini terverifikasi, produksi peta tematik & database, atasi gangguan minor & rawat sarpras TIK, siapkan Laporan Harian & Khusus); sistem piket 24/7 (3 shift normal vs 2 shift tanggap darurat); protokol kegagalan komunikasi; serta 4 bentuk laporan (Log Book, SMS Berita, Laporan Harian Operator+Supervisor, Laporan Khusus).",
            appliedModules = "Tab 1 (Konsol Pusdalops / Ruang Kerja), Deteksi Real-Time 24 Jam, Triase & Cross-Check Laporan Warga, Form Laporan Harian (2 Penanda Tangan Operator & Supervisor + Pengajuan TTE Operator), Log Komunikasi, Rilis & Saran Tindak Pimpinan, Tab 3 (Statistik Bencana)"
        ),
        BnpbRegulationRule(
            regulationNumber = "Perka BNPB No. 3 Tahun 2016",
            year = 2016,
            categoryTag = "SKPDB / ICS",
            title = "Sistem Komando Penanganan Darurat Bencana (SKPDB)",
            scopeSummary = "Mengatur aktivasi pos komando terpadu, penunjukan Komandan Penanganan Darurat Bencana (Incident Commander) oleh Kepala Daerah sesuai skala dan karakteristik bencana, serta struktur fungsi Operasi, Perencanaan, Logistik, dan Administrasi/Keuangan.",
            appliedModules = "Banner & Modul Insiden Komando (ICS) di Ruang Kerja, Penunjukan IC Dinamis & Nomor SK, Penunjukan Kepala 4 Seksi Komando, Timeline Instruksi IC"
        ),
        BnpbRegulationRule(
            regulationNumber = "Perka BNPB No. 9 Tahun 2008",
            year = 2008,
            categoryTag = "Tim Reaksi Cepat",
            title = "Prosedur Tetap Tim Reaksi Cepat (TRC) BNPB/BPBD",
            scopeSummary = "Mengatur tata cara mobilisasi personel TRC pada jam-jam pertama hingga 1×24 jam tanggap darurat untuk melakukan Kaji Cepat (Rapid Assessment), identifikasi korban, kebutuhan mendesak, serta penetapan status darurat.",
            appliedModules = "Modul Komando TRC & Kaji Cepat, Form Penilaian Cepat 1×24 Jam, Pemetaan Kewenangan ASN BPBD, Generator PDF Surat Perintah Tugas (SPT) TRC"
        ),
        BnpbRegulationRule(
            regulationNumber = "Perka BNPB No. 15 Tahun 2011",
            year = 2011,
            categoryTag = "Pasca Bencana / DaLA",
            title = "Pedoman Pengkajian Kebutuhan Pasca Bencana (JITUPASNA / DaLA)",
            scopeSummary = "Mengatur metodologi pengkajian dampak kerusakan fisik, kerugian ekonomi, serta kebutuhan pemulihan (by name by address) lintas sektor pada fase transisi darurat menuju pemulihan.",
            appliedModules = "Modul Pasca Bencana / DaLA, Auto-Snapshot Data Pengungsi Posko, Form Valuasi Kerusakan & Kerugian, Generator PDF Laporan DaLA & SPT DALA"
        ),
        BnpbRegulationRule(
            regulationNumber = "Peraturan BNPB No. 5 Tahun 2017",
            year = 2017,
            categoryTag = "Rehabilitasi & Rekonstruksi",
            title = "Penyusunan Rencana Rehabilitasi dan Rekonstruksi Pascabencana (R3P)",
            scopeSummary = "Menjadi acuan penyusunan dokumen R3P lintas OPD berbasis hasil Jitupasna untuk pembangunan kembali yang lebih baik dan lebih aman (Build Back Better).",
            appliedModules = "Ringkasan Eksekutif & Rekomendasi Pemulihan pada PDF Pasca Bencana / DaLA untuk Kebijakan Kepala Daerah"
        ),
        BnpbRegulationRule(
            regulationNumber = "Perka BNPB No. 2 Tahun 2012",
            year = 2012,
            categoryTag = "Kajian Risiko (KRB)",
            title = "Pedoman Umum Pengkajian Risiko Bencana (KRB)",
            scopeSummary = "Menetapkan formula standar nasional Pengkajian Risiko Bencana (Risiko = Bahaya × Kerentanan / Kapasitas), matriks bahaya, peta skala 1:50.000, serta penyusunan indeks bahaya, kerentanan, dan kapasitas daerah.",
            appliedModules = "Tab 2 (KRB, RPB & RTRW — Matriks 12 Bahaya & 7 Fokus IKD), Tab 8 (Portal Risiko inaRISK BNPB), Tab 12 (Profil Risiko 15 Kecamatan)"
        ),
        BnpbRegulationRule(
            regulationNumber = "Perka BNPB No. 1 Tahun 2025 & No. 3 Tahun 2026",
            year = 2026,
            categoryTag = "Renas & RPBD",
            title = "Rencana Nasional PB 2025–2029 & Pedoman Penyusunan RPBD",
            scopeSummary = "Mengatur penyelarasan target penurunan Indeks Risiko Bencana Indonesia (IRBI), peningkatan Indeks Ketahanan Daerah (IKD), integrasi nomenklatur anggaran daerah, dan rencana aksi multipihak Hexahelix.",
            appliedModules = "Tab 2 Sub-tab RPB 2025–2029 (31 Strategi, 11 Lokasi Pengungsi Resmi, Target IRBI 228,28 → 136,87 & IKD 0,29 → 0,57), Banner Konteks Lintas Tab"
        ),
        BnpbRegulationRule(
            regulationNumber = "Peraturan BNPB No. 8 Tahun 2019",
            year = 2019,
            categoryTag = "Satu Data Bencana",
            title = "Standardisasi Data Kebencanaan (Satu Data Bencana Indonesia)",
            scopeSummary = "Menyeragamkan kodefikasi jenis bencana, satuan korban/pengungsi, kerusakan infrastruktur, serta format pertukaran data spasial dan tabular antar-OPD dan BNPB.",
            appliedModules = "Tab 3 (Statistik & Tren Bencana), Formulir Laporan Warga terstandar, Ekspor CSV & PDF Rekapitulasi Pusdalops, Sinkronisasi Firestore-Room"
        ),
        BnpbRegulationRule(
            regulationNumber = "Perka BNPB No. 1 Tahun 2018",
            year = 2018,
            categoryTag = "Peringatan Dini & SPM",
            title = "Tata Kelola Informasi Publik & Peringatan Dini Kebencanaan",
            scopeSummary = "Mengatur kecepatan penyampaian informasi bahaya dan peringatan dini yang terverifikasi kepada masyarakat rentan melalui kanal digital, sirine, dan posko daerah.",
            appliedModules = "Tab 4 (Prakiraan Cuaca), Tab 5 (Peringatan & Gempa WRS-BMKG), Tab 6 (Karhutla), Tab 10 (Maritim & Pesisir), Tab 11 (Kualitas Udara), Sirene Four-Eyes"
        ),
        BnpbRegulationRule(
            regulationNumber = "Perka BNPB No. 13 Tahun 2008 & No. 18 Tahun 2009",
            year = 2009,
            categoryTag = "Logistik & Peralatan",
            title = "Pedoman Manajemen Logistik & Peralatan serta Pelaporan Logistik PB",
            scopeSummary = "Mengatur penerimaan, penyimpanan, pengendalian kedaluwarsa (FEFO), distribusi berbasis bukti, Surat Jalan resmi, serta pelaporan stok logistik dan peralatan penanggulangan bencana.",
            appliedModules = "Modul Manajemen Posko & Logistik (WMS FEFO, Peringatan Stok Kritis <10, Surat Jalan PDF, Pemisahan Otoritas Gudang vs TRC)"
        ),
        BnpbRegulationRule(
            regulationNumber = "Perka BNPB No. 13 Tahun 2010 & No. 7 Tahun 2015",
            year = 2015,
            categoryTag = "Evakuasi & Rambu",
            title = "Pedoman Pencarian, Pertolongan, Evakuasi & Rambu Papan Informasi Bencana",
            scopeSummary = "Mengatur jalur evakuasi, Tempat Evakuasi Sementara (TES), Tempat Evakuasi Akhir (TEA), rambu bahaya standar, serta prosedur penyelamatan mandiri warga saat gempa/tsunami/banjir.",
            appliedModules = "Tab 7 (Peta Risiko & SOP Evakuasi Mandiri), Panduan Evakuasi Offline + Pembaca Suara TTS, Kompas Digital Arah Aman Tsunami"
        ),
        BnpbRegulationRule(
            regulationNumber = "Perka BNPB No. 14 Tahun 2014",
            year = 2014,
            categoryTag = "Inklusivitas GEDSI",
            title = "Penanganan, Perlindungan, dan Partisipasi Penyandang Disabilitas dalam PB",
            scopeSummary = "Mewajibkan pemilahan data kelompok rentan (disabilitas, lansia, ibu hamil, balita) serta aksesibilitas layanan informasi dan pengungsian yang setara tanpa diskriminasi.",
            appliedModules = "Pendataan Kelompok Rentan terpisah di Manajemen Posko, Form TRC, Form DaLA, serta fitur Audio Text-to-Speech pada Panduan Evakuasi"
        ),
        BnpbRegulationRule(
            regulationNumber = "Perka BNPB No. 17 Tahun 2011 & No. 1 Tahun 2012",
            year = 2012,
            categoryTag = "Relawan & Destana",
            title = "Pedoman Relawan Penanggulangan Bencana & Desa/Kelurahan Tangguh Bencana (Destana)",
            scopeSummary = "Mengatur registrasi, kode etik, kompetensi, penugasan, perlindungan relawan PB, serta penguatan kapasitas kesiapsiagaan partisipatif berbasis desa dan kelurahan.",
            appliedModules = "Modul Koordinasi Relawan (Registrasi NIK 16 Digit, Keahlian, Check-in Posko, Cetak Surat Tugas Relawan), Tab 1 (Partisipasi Pelaporan Warga)"
        ),
        BnpbRegulationRule(
            regulationNumber = "Peraturan BNPB No. 7 Tahun 2020",
            year = 2020,
            categoryTag = "Tata Naskah Dinas BNPB",
            title = "Tata Naskah Dinas di Lingkungan Badan Nasional Penanggulangan Bencana",
            scopeSummary = "Mencabut Perka BNPB No. 5 Tahun 2016 & No. 20 Tahun 2010 serta mengatur susunan, format, penomoran, penggunaan kop/cap dinas, dan tata persuratan naskah dinas kebencanaan yang diselaraskan dengan Permendagri No. 1 Tahun 2023 & Permendagri No. 83 Tahun 2022 di tingkat daerah.",
            appliedModules = "Modul Kesekretariatan (E-Office), Kotak Masuk TTE, Generator PDF Resmi (SPT TRC/DaLA, Surat Tugas Relawan, Laporan Harian, Surat Jalan Logistik & BA Stock Opname)"
        )
    )

    val digitalArchivingRegulations: List<DigitalArchivingRegulationRule> = listOf(
        DigitalArchivingRegulationRule(
            regulationNumber = "UU No. 43 Tahun 2009 & PP No. 28 Tahun 2012",
            year = 2009,
            categoryTag = "Arsip Vital & Autentik",
            title = "Undang-Undang Kearsipan & Pelaksanaan Pengelolaan Arsip Dinamis",
            scopeSummary = "Pasal 40–42 mewajibkan instansi pemerintah menjamin penciptaan, keautentikan, keutuhan, keamanan, dan ketersediaan arsip dinamis (aktif, inaktif, serta arsip vital) dalam sistem kearsipan yang andal.",
            studyAndRationale = "Kajian Ketahanan Arsip Vital Daerah: Dokumen kebencanaan (surat tugas, disposisi darurat, data korban/logistik) rentan rusak atau hilang bila hanya disimpan fisik di posko saat bencana terjadi. Pengarsipan digital berbasis Cloud menjamin keberlangsungan memori kelembagaan dan jejak audit.",
            appliedModules = "Kesekretariatan (E-Office): Arsip Surat Masuk, Surat Keluar, Disposisi Pimpinan & Kunci Anti-Hapus Operator"
        ),
        DigitalArchivingRegulationRule(
            regulationNumber = "UU ITE (UU 11/2008 jo. UU 1/2024) & PP No. 71 Tahun 2019",
            year = 2024,
            categoryTag = "Keabsahan Elektronik & TTE",
            title = "Informasi, Dokumen Elektronik, Tanda Tangan Elektronik & PSTE",
            scopeSummary = "Pasal 5–6 dan Pasal 11 UU ITE serta PP 71/2019 menetapkan bahwa dokumen elektronik dan Tanda Tangan Elektronik (TTE) sah sebagai alat bukti hukum sepanjang integritas, identitas penanda tangan, dan anti-penyangkalan (non-repudiation) terjamin.",
            studyAndRationale = "Kajian Keabsahan Digital: Menerapkan verifikasi 2FA (Biometrik/PIN Pejabat), stempel QR verifikasi publik real-time, timestamp server, dan fitur pembatalan resmi (Revoke) agar naskah dinas elektronik BPBD memiliki kekuatan pembuktian yang terverifikasi.",
            appliedModules = "Kotak Masuk TTE (Persetujuan 2FA Biometrik/PIN), Stempel QR PDF Resmi & Portal Verifikasi Dokumen"
        ),
        DigitalArchivingRegulationRule(
            regulationNumber = "Perpres No. 95 Tahun 2018 & Kepmenpan RB No. 679 Tahun 2020",
            year = 2018,
            categoryTag = "SPBE & SRIKANDI",
            title = "Sistem Pemerintahan Berbasis Elektronik (SPBE) & Arsip Dinamis Terintegrasi",
            scopeSummary = "Mengamanatkan transformasi tata kelola pemerintahan elektronik yang terpadu, efisien, transparan, dan minim kertas (paperless), termasuk penerapan sistem kearsipan dinamis terpadu antar-unit kerja.",
            studyAndRationale = "Kajian Efisiensi Respon Birokrasi: Pada fase tanggap darurat 1×24 jam, alur disposisi dan surat perintah tidak dapat menunggu tanda tangan fisik meja ke meja. Digitalisasi SPBE memangkas waktu disposisi dari hitungan hari menjadi hitungan menit serta menghemat biaya arsip fisik.",
            appliedModules = "E-Office (Alur Disposisi Real-Time & Notifikasi Push), Penomoran Surat Keluar Otomatis & Kompresi Arsip <= 5 MB"
        ),
        DigitalArchivingRegulationRule(
            regulationNumber = "Peraturan ANRI No. 4 & No. 5 Tahun 2021",
            year = 2021,
            categoryTag = "Standar Kearsipan Digital",
            title = "Pedoman Penerapan Aplikasi Kearsipan Dinamis & Perlindungan Keamanan Arsip",
            scopeSummary = "Mengatur standar metadata naskah dinas (nomor, tanggal, asal/tujuan, perihal, klasifikasi status), pembatasan hak akses berbasis peran (RBAC), enkripsi transmisi, dan pelestarian arsip elektronik jangka panjang.",
            studyAndRationale = "Kajian Tata Kelola Akses: Mencegah kebocoran arsip rahasia melalui isolasi autentikasi Google Petugas pada Cloud Firestore/Storage, pemisahan hak akses 3 Tier (Manajer disposisi vs Operator pencatat), serta standarisasi metadata pencarian cepat.",
            appliedModules = "Firestore Security Rules Surat Rahasia, RBAC 3-Tier E-Office & Pencarian Metadata Naskah Dinas"
        ),
        DigitalArchivingRegulationRule(
            regulationNumber = "Permendagri No. 1 Tahun 2023, Permendagri No. 83/2022 & Peraturan BNPB No. 7 Tahun 2020",
            year = 2023,
            categoryTag = "Tata Naskah & Klasifikasi Arsip",
            title = "Tata Naskah Dinas Pemda, Kode Klasifikasi Arsip & Tata Naskah Dinas BNPB",
            scopeSummary = "Menyeragamkan format kop surat resmi Pemda/BPBD, kode klasifikasi arsip mutakhir Permendagri No. 83/2022 (300.2 penanggulangan bencana, 800.1.11.1 SPT/Surat Tugas, 100.3.3 SK Kepala Daerah menggantikan kode lama 360/800/188.45), struktur penomoran kronologis bulan Romawi, susunan pejabat penanda tangan, dan TTE berbasis QR Code.",
            studyAndRationale = "Kajian Keseragaman Naskah Dinas & Tertib Administrasi: Memastikan seluruh keluaran PDF dan penomoran otomatis SIPAGAR KITA (Surat Keluar E-Office, SPT TRC/DaLA, Surat Jalan Logistik, BA Stock Opname, Laporan Harian, DaLA, Surat Tugas Relawan & SK IC) patuh penuh pada Permendagri No. 1/2023, Permendagri No. 83/2022, dan Peraturan BNPB No. 7/2020.",
            appliedModules = "Generator PDF Resmi & Penomoran Otomatis BPBD (E-Office, SPT TRC/DaLA, Laporan Harian, Logistik/BMN, DaLA, Relawan & SK IC)"
        ),
        DigitalArchivingRegulationRule(
            regulationNumber = "Perka BNPB No. 15 Tahun 2012 & Peraturan BNPB No. 8 Tahun 2019",
            year = 2019,
            categoryTag = "Arsip Pusdalops & Satu Data",
            title = "Integrasi Kearsipan Digital Pusdalops-PB dengan Standar Satu Data Bencana",
            scopeSummary = "Mewajibkan Operator & Supervisor Pusdalops-PB merekam, memverifikasi/cross-check, mengarsipkan, dan melaporkan 4 bentuk laporan baku (Log Book, SMS Berita, Laporan Harian Operator+Supervisor Lampiran III hal. 39–41, serta Laporan Khusus Lampiran IV) secara kontinu 24/7 (3 shift normal / 2 shift tanggap darurat).",
            studyAndRationale = "Kajian Akuntabilitas Siklus Bencana: Memastikan tertib administrasi Pusdalops di mana pengajuan QR TTE dilakukan oleh Operator, penandatanganan Laporan Harian dilakukan berjenjang oleh Operator dan Supervisor, dan seluruh catatan dikaitkan dengan KRB 2026–2030 serta RPB 2025–2029 untuk mendukung audit BPK/Inspektorat.",
            appliedModules = "Sinkronisasi E-Office, Kotak Masuk TTE (Operator Ajukan -> Supervisor/Manajer Sahkan), Form Laporan Harian Pusdalops-PB & Ekspor Arsip Terverifikasi"
        )
    )

    val featureLegalMappings: List<FeatureLegalMapping> = listOf(
        // === 13 TAB UTAMA APLIKASI ===
        FeatureLegalMapping(
            code = "TAB 0",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 0,
            featureName = "Hari Ini (Beranda & Pemantauan Cepat)",
            functionSummary = "Menampilkan ringkasan cuaca real-time per kecamatan, indeks UV, peta suhu interaktif 15 kecamatan, kondisi pesisir Samudra Hindia, serta akses cepat status kesiapsiagaan.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 26 ayat (1) & Pasal 44–46",
            perkaBnpbRefs = "Perka BNPB No. 1 Tahun 2018 (Tata Kelola Informasi Publik & EWS)",
            literacyNote = "Menjamin hak masyarakat untuk mengakses informasi cuaca ekstrem dan kondisi lingkungan secara cepat, gratis, dan terbuka tanpa kewajiban login."
        ),
        FeatureLegalMapping(
            code = "TAB 1",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 1,
            featureName = "Laporan Warga (Formulir, Peta Spasial & Kontak Darurat)",
            functionSummary = "Kanal pelaporan bencana partisipatif masyarakat dengan akuisisi koordinat GPS, Geofence 15 Kecamatan Kab. Mukomuko, arsitektur Offline-First, pelacakan status, serta direktori Kontak Penting 117/112.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 26, Pasal 27 huruf b & Pasal 48",
            perkaBnpbRefs = "Perka BNPB No. 15 Tahun 2012 (Pusdalops-PB) & Perka BNPB No. 1 Tahun 2012 (Destana)",
            literacyNote = "Mewujudkan partisipasi aktif warga dalam pelaporan dini kejadian bencana secara akuntabel dan tervalidasi koordinat lokasi."
        ),
        FeatureLegalMapping(
            code = "TAB 2",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 2,
            featureName = "KRB, RPB & RTRW (Trilogi Kebijakan & Perbendaharaan Aturan)",
            functionSummary = "Menyajikan Dokumen KRB 2026–2030 (12 bahaya), RPB 2025–2029 (31 strategi & 11 shelter), Perda RTRW No. 12/2025 (Sempadan, KKPR, Sanksi), serta Katalog Dasar Hukum UU 24/2007 & Perka BNPB.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 5, 8, 35, 36 & Pasal 47",
            perkaBnpbRefs = "Perka BNPB No. 2/2012 (KRB), Perka BNPB No. 4/2008, No. 1/2025 & No. 3/2026 (RPB/RPBD)",
            literacyNote = "Menjadi pusat literasi hukum dan perencanaan berbasis risiko agar kebijakan pembangunan daerah dan kesadaran warga selaras dengan peta bahaya resmi."
        ),
        FeatureLegalMapping(
            code = "TAB 3",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 3,
            featureName = "Statistik Bencana (Analitik & Tren Bulanan)",
            functionSummary = "Visualisasi grafik tren kejadian bencana bulanan berdasarkan laporan masuk dan validasi Pusdalops, disandingkan dengan baseline 12 ancaman KRB & rekam historis daerah.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 35, Pasal 47 & Pasal 75",
            perkaBnpbRefs = "Peraturan BNPB No. 8 Tahun 2019 (Satu Data Bencana) & Perka BNPB No. 15 Tahun 2012",
            literacyNote = "Mendukung pengambilan keputusan berbasis bukti (evidence-based policy) serta transparansi data kejadian bencana daerah."
        ),
        FeatureLegalMapping(
            code = "TAB 4",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 4,
            featureName = "Prakiraan Cuaca (15 Kecamatan & Tabel BMKG + Ekspor PDF)",
            functionSummary = "Prakiraan curah hujan 3–7 hari ke depan per kecamatan, grafik curah hujan mingguan, dan tabel proyeksi bergaya BMKG untuk kesiapsiagaan hidrometeorologi.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 44 & Pasal 45",
            perkaBnpbRefs = "Perka BNPB No. 1 Tahun 2018 & RPB Strategi Flood Forecasting & Warning System (FFWS)",
            literacyNote = "Mengimplementasikan kewajiban kesiapsiagaan dini terhadap bencana hidrometeorologi prioritas (banjir, banjir bandang, angin kencang)."
        ),
        FeatureLegalMapping(
            code = "TAB 5",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 5,
            featureName = "Peringatan & Gempa WRS-BMKG (Triase 4 Warna & Push Alert)",
            functionSummary = "Memantau gempa bumi terkini & historis Bengkulu/Mukomuko secara real-time dari WRS-BMKG lengkap dengan Peta Guncangan (Shakemap), potensi tsunami, dan notifikasi peringatan dini 24 jam.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 46 ayat (1)–(3)",
            perkaBnpbRefs = "Perka BNPB No. 1 Tahun 2018 & Perka BNPB No. 15 Tahun 2012 (Diseminasi Peringatan Dini)",
            literacyNote = "Memenuhi standar penyampaian peringatan dini yang segera, akurat, langsung menjangkau masyarakat zona Sesar Sumatera dan Megathrust Mentawai-Pagai."
        ),
        FeatureLegalMapping(
            code = "TAB 6",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 6,
            featureName = "Monitoring Karhutla (Hotspot VIIRS/FIRMS & Rilis BMKG)",
            functionSummary = "Pemantauan sebaran titik panas kebakaran hutan/lahan (gambut dan perkebunan) melalui peta OpenStreetMap dan rilis resmi BMKG.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 44, Pasal 46 & Pasal 47",
            perkaBnpbRefs = "Perka BNPB No. 2 Tahun 2012 (KRB Karhutla) & Perda RTRW No. 12/2025 Pasal 92 ayat (5)",
            literacyNote = "Mendukung deteksi dini titik api serta pencegahan pembukaan lahan dengan membakar (Zero Burning) di wilayah lahan gambut Mukomuko."
        ),
        FeatureLegalMapping(
            code = "TAB 7",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 7,
            featureName = "Peta & SOP Evakuasi (Jalur TES/TEA & Simulasi Peringatan)",
            functionSummary = "Peta interaktif titik rawan, 11 lokasi resmi penampungan pengungsi, jalur evakuasi, serta modul kesiapsiagaan Gempa Bumi, Tsunami, Banjir, dan Longsor.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 44 huruf c, Pasal 47 & Pasal 49",
            perkaBnpbRefs = "Perka BNPB No. 13 Tahun 2010 (Pencarian, Pertolongan & Evakuasi) & No. 7 Tahun 2015 (Rambu Bencana)",
            literacyNote = "Memberikan literasi penyelamatan mandiri kepada warga mengenai arah evakuasi aman, Tempat Evakuasi Sementara (TES), dan Tempat Evakuasi Akhir (TEA)."
        ),
        FeatureLegalMapping(
            code = "TAB 8",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 8,
            featureName = "inaRISK BNPB (Indeks Risiko & Ketahanan Daerah)",
            functionSummary = "Integrasi indikator nasional inaRISK BNPB (IRBI 228,28 / 164,32, IKD 0,29, IKM 0,348) dengan profil ancaman Kabupaten Mukomuko.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 35–36 & Pasal 47",
            perkaBnpbRefs = "Perka BNPB No. 2 Tahun 2012 (KRB) & Perka BNPB No. 1 Tahun 2025 (Renas PB 2025–2029)",
            literacyNote = "Menghubungkan sistem pengkajian risiko nasional BNPB dengan kondisi riil kerentanan dan kapasitas Kabupaten Mukomuko."
        ),
        FeatureLegalMapping(
            code = "TAB 9",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 9,
            featureName = "Cuaca Historis (Arsip Anomali Iklim & Kekeringan)",
            functionSummary = "Penelusuran data cuaca historis harian berdasarkan tanggal untuk kalibrasi kerentanan kekeringan dan dampak perubahan iklim sektor pertanian.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 35 & Pasal 47 (Pengumpulan Data & Analisis Risiko)",
            perkaBnpbRefs = "Peraturan BNPB No. 8 Tahun 2019 (Satu Data Bencana) & Perka BNPB No. 2 Tahun 2012",
            literacyNote = "Menjadi instrumen literasi rekam jejak iklim bagi petani, penyuluh, dan perencana mitigasi kekeringan daerah."
        ),
        FeatureLegalMapping(
            code = "TAB 10",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 10,
            featureName = "Maritim & Pesisir (Gelombang Ekstrem, Abrasi & Pasang Surut)",
            functionSummary = "Informasi tinggi gelombang Samudra Hindia, kecepatan angin laut, dinamika pasang surut, dan peringatan keselamatan nelayan di 7 kecamatan pesisir.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 44–46 & Pasal 47",
            perkaBnpbRefs = "Perka BNPB No. 1 Tahun 2018 & Perda RTRW No. 12/2025 Pasal 93 (Sempadan Pantai 100m)",
            literacyNote = "Melindungi masyarakat pesisir dan nelayan dari risiko gelombang ekstrem serta abrasi melalui informasi keselamatan laut harian."
        ),
        FeatureLegalMapping(
            code = "TAB 11",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 11,
            featureName = "Kualitas Udara (PM2.5/PM10, Indeks UV & Kesehatan ISPA)",
            functionSummary = "Pemantauan kualitas udara, polutan asap Karhutla, indeks radiasi UV harian, serta imbauan perlindungan kesehatan masyarakat.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 26 ayat (1) & Pasal 45–46",
            perkaBnpbRefs = "Perka BNPB No. 1 Tahun 2018 & Standar Mitigasi Dampak Asap Karhutla/ISPA",
            literacyNote = "Menyediakan peringatan kesehatan dini ketika kualitas udara menurun akibat polutan atau kabut asap Karhutla."
        ),
        FeatureLegalMapping(
            code = "TAB 12",
            categoryGroup = "Tab Navigasi Utama",
            targetTabIndex = 12,
            featureName = "15 Kecamatan (Direktori Cuaca, Risiko & Hierarki Wilayah)",
            functionSummary = "Profil lengkap 15 Kecamatan (148 Desa & 3 Kelurahan) mencakup cuaca lokal, kelas risiko multibahaya KRB, nilai IKD, dan hierarki pusat permukiman RTRW (PKL/PPK/PPL).",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 8, 9 & Pasal 35",
            perkaBnpbRefs = "Perka BNPB No. 2 Tahun 2012 (KRB Kecamatan) & Perka BNPB No. 1 Tahun 2012 (Destana)",
            literacyNote = "Membantu pemerintah kecamatan, desa, dan warga memahami profil ancaman spesifik wilayah tempat tinggalnya masing-masing."
        ),

        // === HALAMAN FITUR & MODUL OPERASIONAL KHUSUS ===
        FeatureLegalMapping(
            code = "MODUL KONSOL",
            categoryGroup = "Ruang Kerja & Komando (Petugas)",
            targetTabIndex = 1,
            featureName = "Ruang Kerja • Ruang Perang (Konsol Pusdalops-PB & RBAC 3 Tier)",
            functionSummary = "Pusat kendali taktis 24 jam dengan autentikasi NIP & PIN Cloud, kontrol akses 3 Tier (Manajer, Pengawas, Operator), alarm laporan baru, metrik triage, serta ekspor PDF/CSV.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 18–21, Pasal 48 & Pasal 75",
            perkaBnpbRefs = "Perka BNPB No. 15 Tahun 2012 (Pedoman Pusdalops-PB) & Peraturan BNPB No. 8 Tahun 2019",
            literacyNote = "Menjamin standar operasional Pusdalops-PB berjalan 24/7 dengan pemisahan kewenangan pejabat penanggung jawab dan validasi terstruktur."
        ),
        FeatureLegalMapping(
            code = "MODUL ICS",
            categoryGroup = "Ruang Kerja & Komando (Petugas)",
            targetTabIndex = 1,
            featureName = "Insiden Komando (Incident Command System / ICS) & Banner Status",
            functionSummary = "Penetapan status bencana berdasarkan hasil Kaji Cepat TRC (Kondusif / Siaga / Tanggap Darurat / Pemulihan), pencatatan Incident Commander yang ditunjuk Kepala Daerah atas usulan Kalaksa BPBD (Bupati/TNI/Polri/Kalaksa) beserta Nomor & Tanggal SK, 4 Seksi Komando, dan Timeline Instruksi.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 9 huruf b, Pasal 48 & Pasal 50",
            perkaBnpbRefs = "Perka BNPB No. 3 Tahun 2016 (Sistem Komando Penanganan Darurat Bencana / SKPDB) & No. 10/2008",
            literacyNote = "Memastikan kesatuan komando (unity of command) lintas instansi yang sah secara hukum: status berdasar Kaji Cepat TRC dan penunjukan IC mutlak kewenangan Kepala Daerah (Kalaksa hanya mengusulkan)."
        ),
        FeatureLegalMapping(
            code = "MODUL TRC",
            categoryGroup = "Ruang Kerja & Komando (Petugas)",
            targetTabIndex = 1,
            featureName = "Kaji Cepat TRC (1×24 Jam) & Generator SPT Kalaksa",
            functionSummary = "Formulir Kaji Cepat (Rapid Assessment) pada 1×24 jam pertama, checklist lintas sektor, sinkronisasi ke Posko/DaLA, serta penerbitan PDF Surat Perintah Tugas (SPT) berotorisasi Kalaksa BPBD.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 48 huruf a & Pasal 49",
            perkaBnpbRefs = "Perka BNPB No. 9 Tahun 2008 (Prosedur Tetap Tim Reaksi Cepat / TRC)",
            literacyNote = "Membedakan secara tegas Kaji Cepat tanggap darurat (estimasi dinamis penyelamatan nyawa) dengan pengkajian mendalam pascabencana."
        ),
        FeatureLegalMapping(
            code = "MODUL LOGISTIK",
            categoryGroup = "Ruang Kerja & Komando (Petugas)",
            targetTabIndex = 1,
            featureName = "Manajemen Posko, Pengungsi (GEDSI) & Gudang Logistik (WMS FEFO)",
            functionSummary = "Pengelolaan 11 shelter resmi, pencatatan pengungsi terpilah kelompok rentan, gudang logistik metode FEFO, alarm stok kritis (<10), Surat Jalan resmi, serta pemisahan mutlak otoritas gudang vs TRC.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 51–55 (Kebutuhan Dasar & Kelompok Rentan) & Pasal 60–65",
            perkaBnpbRefs = "Perka BNPB No. 13/2008 & No. 18/2009 (Manajemen & Pelaporan Logistik) serta No. 14/2014 (Inklusivitas Disabilitas)",
            literacyNote = "Menjaga akuntabilitas stok bantuan agar tidak kedaluwarsa, tepat sasaran ke kelompok rentan, dan bebas dari penyalahgunaan wewenang distribusi."
        ),
        FeatureLegalMapping(
            code = "MODUL DALA",
            categoryGroup = "Ruang Kerja & Komando (Petugas)",
            targetTabIndex = 1,
            featureName = "Pasca Bencana / DaLA (JITUPASNA) & Cetak Laporan Pemulihan",
            functionSummary = "Penilaian kerusakan fisik dan kerugian ekonomi pascabencana by name by address, tarik data otomatis dari Posko (Auto-Snapshot), dan ekspor PDF/SPT DALA.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 57–59 (Rehabilitasi dan Rekonstruksi)",
            perkaBnpbRefs = "Perka BNPB No. 15 Tahun 2011 (JITUPASNA / DaLA) & Peraturan BNPB No. 5 Tahun 2017 (R3P)",
            literacyNote = "Menyediakan dasar perhitungan kerusakan dan kebutuhan pemulihan yang terverifikasi sebagai bahan Rencana Rehabilitasi & Rekonstruksi Daerah."
        ),
        FeatureLegalMapping(
            code = "MODUL RELAWAN",
            categoryGroup = "Ruang Kerja & Komando (Petugas)",
            targetTabIndex = 1,
            featureName = "Koordinasi Relawan Kebencanaan & Surat Tugas NIK Primary Key",
            functionSummary = "Pendataan relawan berbasis NIK 16 digit (anti-duplikasi), pemetaan keahlian, check-in/check-out posko penugasan, dan penerbitan PDF Surat Tugas Relawan.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 26, Pasal 28 & Pasal 74",
            perkaBnpbRefs = "Perka BNPB No. 17 Tahun 2011 (Pedoman Relawan Penanggulangan Bencana)",
            literacyNote = "Mengatur tata kelola mobilisasi relawan secara tertib, terdata kompetensinya, dan terlindungi surat tugas resmi saat beroperasi di lapangan."
        ),
        FeatureLegalMapping(
            code = "MODUL SIRENE",
            categoryGroup = "Ruang Kerja & Komando (Petugas)",
            targetTabIndex = 1,
            featureName = "Sirene Peringatan Dini (Otoritas Berlapis Four-Eyes & Konfirmasi)",
            functionSummary = "Pengajuan draf peringatan sirene oleh petugas piket yang wajib disetujui pejabat berwenang Tier 1/Tier 2 sebelum aktif, dilindungi dialog konfirmasi ganda.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 46 & Pasal 50",
            perkaBnpbRefs = "Perka BNPB No. 1 Tahun 2018 & Perka BNPB No. 24 Tahun 2010 (Rencana Operasi Darurat)",
            literacyNote = "Mencegah kesalahan prosedur atau kepanikan palsu (false alarm) dengan menerapkan prinsip pemeriksaan ganda (Four-Eyes Principle)."
        ),
        FeatureLegalMapping(
            code = "MODUL EVAKUASI",
            categoryGroup = "Keselamatan Warga (Offline 100%)",
            targetTabIndex = 7,
            featureName = "SOP Evakuasi Mandiri Offline, Audio TTS, Tas Siaga & Kompas Digital",
            functionSummary = "Panduan langkah demi langkah penyelamatan diri (Rumus 20-20-20 gempa/tsunami, banjir, longsor), pembaca suara Text-to-Speech, checklist Tas Siaga (Go-Bag), dan kompas arah evakuasi.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 26 ayat (1), Pasal 44 & Pasal 49",
            perkaBnpbRefs = "Perka BNPB No. 13 Tahun 2010 (Evakuasi) & Perka BNPB No. 14 Tahun 2014 (Aksesibilitas Disabilitas)",
            literacyNote = "Memberdayakan kesiapsiagaan keluarga dan penyandang disabilitas agar tetap dapat membaca atau mendengarkan instruksi keselamatan meski jaringan internet padam."
        ),
        FeatureLegalMapping(
            code = "MODUL E-OFFICE",
            categoryGroup = "Ruang Kerja & Komando (Petugas)",
            targetTabIndex = 1,
            featureName = "Kesekretariatan (E-Office) • Kearsipan Digital, Surat & Disposisi",
            functionSummary = "Pengarsipan digital Surat Masuk, Disposisi Pimpinan (Manajer/Sekretaris/Kalaksa), serta penerbitan dan pencatatan Surat Keluar terintegrasi Cloud dengan kompresi PDF/Foto <= 5 MB, metadata standar ANRI, dan jejak audit NIP.",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 18–21, Pasal 48 & Pasal 75",
            perkaBnpbRefs = "Perka BNPB No. 15 Tahun 2012 (Pusdalops-PB), Peraturan BNPB No. 8 Tahun 2019 (Satu Data) & Peraturan BNPB No. 7 Tahun 2020 (Tata Naskah Dinas)",
            literacyNote = "Kajian Kearsipan Digital & Tertib Administrasi: Surat dan disposisi kebencanaan menggunakan kode klasifikasi resmi Permendagri No. 83/2022 (300.2 / 800.1.11.1 / 000.1) dan struktur Permendagri No. 1/2023, serta dilindungi keautentikan, RBAC, dan ketersediaannya secara berkesinambungan meski terjadi bencana fisik di posko.",
            additionalLegalRefs = "UU No. 43/2009 (Kearsipan) & PP No. 28/2012 • Perpres No. 95/2018 (SPBE) & Kepmenpan RB No. 679/2020 • Peraturan ANRI No. 4/2021 • Permendagri No. 1/2023 & Permendagri No. 83/2022"
        ),
        FeatureLegalMapping(
            code = "MODUL TTE",
            categoryGroup = "Ruang Kerja & Komando (Petugas)",
            targetTabIndex = 1,
            featureName = "Kotak Masuk TTE (Persetujuan Dokumen Elektronik & QR Verifikasi)",
            functionSummary = "Alur persetujuan dan penolakan naskah dinas & surat tugas BPBD dengan verifikasi 2FA (Biometrik/PIN Pejabat), penempelan stempel QR Code verifikasi publik ke PDF resmi, serta mekanisme pembatalan (Revoke).",
            uu24Articles = "UU No. 24 Tahun 2007 Pasal 21, Pasal 50 & Pasal 75",
            perkaBnpbRefs = "Perka BNPB No. 15 Tahun 2012, Perka BNPB No. 3 Tahun 2016 (SKPDB) & Peraturan BNPB No. 7 Tahun 2020 (Tata Naskah Dinas)",
            literacyNote = "Kajian Keabsahan TTE & Non-Repudiation: Penandatanganan elektronik ber-2FA menjamin integritas isi dokumen, identitas penanda tangan berbasis NIP, kesesuaian penomoran Permendagri No. 1/2023 & No. 83/2022, dan percepatan otorisasi komando tanggap darurat secara sah menurut hukum.",
            additionalLegalRefs = "UU ITE (UU No. 11/2008 jo. UU No. 1/2024 Pasal 5–6 & 11) • PP No. 71/2019 (PSTE) • UU No. 43/2009 (Kearsipan) • Perpres No. 95/2018 (SPBE) • Permendagri No. 1/2023 & No. 83/2022"
        )
    )

    fun findMappingByCode(code: String): FeatureLegalMapping? {
        val normalized = code.trim().uppercase()
        return featureLegalMappings.firstOrNull { it.code.uppercase() == normalized }
    }

    fun findMappingByModuleTag(moduleTag: String): FeatureLegalMapping? {
        val code = when (moduleTag.trim().lowercase()) {
            "hari_ini" -> "TAB 0"
            "laporan_warga" -> "TAB 1"
            "krb_rpb_rtrw" -> "TAB 2"
            "statistik_bencana" -> "TAB 3"
            "prakiraan_cuaca" -> "TAB 4"
            "peringatan_wrs" -> "TAB 5"
            "monitoring_karhutla" -> "TAB 6"
            "peta_sop_evakuasi" -> "TAB 7"
            "inarisk_bnpb" -> "TAB 8"
            "cuaca_historis" -> "TAB 9"
            "maritim_pesisir" -> "TAB 10"
            "kualitas_udara" -> "TAB 11"
            "lima_belas_kecamatan" -> "TAB 12"
            "konsol_pusdalops" -> "MODUL KONSOL"
            "ics" -> "MODUL ICS"
            "trc" -> "MODUL TRC"
            "logistik" -> "MODUL LOGISTIK"
            "dala" -> "MODUL DALA"
            "relawan" -> "MODUL RELAWAN"
            "sirene" -> "MODUL SIRENE"
            "evakuasi" -> "MODUL EVAKUASI"
            "eoffice" -> "MODUL E-OFFICE"
            "tte_inbox" -> "MODUL TTE"
            else -> return null
        }
        return findMappingByCode(code)
    }
}
