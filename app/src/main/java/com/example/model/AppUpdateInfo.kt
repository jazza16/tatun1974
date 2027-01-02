package com.example.model

import androidx.annotation.Keep

@Keep
data class VersionChangelog(
    val version: String,
    val releaseDate: String,
    val isCurrent: Boolean = false,
    val isLatest: Boolean = false,
    val highlights: List<String>,
    val releaseName: String = ""
)

val INITIAL_RELEASE_CHANGELOG = VersionChangelog(
    version = "1.0.0",
    releaseDate = "15 November 2026",
    isCurrent = false,
    isLatest = false,
    highlights = listOf(
        "Rilis Perdana SIPAGAR KITA v1.0.0: Aplikasi resmi pemantauan cuaca, maritim, dan kesiapsiagaan bencana Kabupaten Mukomuko.",
        "Prakiraan Cuaca & Peringatan Dini BMKG: Pemantauan cuaca 15 kecamatan, kualitas udara (ISPU), indeks UV, gelombang laut, dan gempa bumi InaTEWS real-time.",
        "Integrasi Peta Interaktif & SOP Evakuasi: Peta geospasial GIS titik rawan bencana, jalur evakuasi mandiri, serta panggilan cepat darurat Call Center 117 BPBD.",
        "Sinkronisasi Data Laporan Warga Real-time: Pelaporan kejadian bencana warga terverifikasi GPS beserta foto langsung yang terhubung ke Ruang Kerja Pusdalops BPBD.",
        "Login Biometrik & Keamanan Tingkat Tinggi: Perlindungan sesi petugas dengan autentikasi biometrik, enkripsi lokal AES-256-GCM, serta isolasi data cloud terproteksi."
    )
)

val LATEST_RELEASE_CHANGELOG = VersionChangelog(
    version = "2.3.0",
    releaseDate = "31 Desember 2026",
    isCurrent = true,
    isLatest = true,
    releaseName = "Rilis v2.3.0 (Build 37): Pengosongan Data Dummy & Jarvis Standby Auto-Capture WA Resmi",
    highlights = listOf(
        "Jarvis Standby Auto-Capture Grup Resmi WhatsApp (Room v49): Menangkap notifikasi laporan bencana dari grup WhatsApp resmi whitelist (WhatsappReportNotificationListener + WaCapturePolicyRepository default aman enabled=false + opt-in PDP eksplisit, nonaktif saat Mode Demo/Sandbox) serta jalur Share Intent fallback untuk diproses ke Supabase ai-proxy (ekstrak_laporan_bencana_wa) setelah redaksi PII lokal (AiRedactor).",
        "Pratinjau & Pemisahan Draf Laporan Harian Perka BNPB (JarvisDraftPreviewScreen): Menyimpan hasil ekstraksi sebagai draf lokal DRAFT_AI (ai_report_drafts) tanpa auto-sync Firestore, mendukung pemisahan beberapa kejadian menjadi draf terpisah, toggle koreksi singkatan, sorotan warnings/uncertainFields, serta pengisian langsung ke Form Laporan Harian ber-CleanSlateVersionStamp (appVersionCode = 37).",
        "Pengosongan Data & Angka Dummy Bawaan: Menghapus seluruh data contoh dan angka baseline bawaan pada AppDatabase, Posko & Logistik, Mandat IC, Ringkasan SSOT, Rehabilitasi Rumah, dan Fasilitas Shelter agar aplikasi mulai dalam kondisi bersih (0) tanpa menghapus sesi login petugas.",
        "Stamping Metadata Versi & Kepatuhan QR TTE v2.3.0: Jalur tulis Firestore operasional menyertakan appVersionCode/appVersionName, aturan live firestore.rules telah disesuaikan untuk pengajuan & persetujuan QR TTE (Petugas & Admin), serta pilihan dropdown penandatangan kini stabil saat daftar pejabat diperbarui.",
        "Data Master & Konfigurasi Tetap Aman: Direktori 34 ASN resmi BPBD Kabupaten Mukomuko, konfigurasi master QR TTE, dan 6 koleksi whitelist tetap dipertahankan utuh."
    )
)

val RELEASE_HISTORY_ACCORDION_CHANGELOGS: List<VersionChangelog> = listOf(
    LATEST_RELEASE_CHANGELOG,
    VersionChangelog(
        version = "2.2.1",
        releaseDate = "30 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis v2.2.1: Uji Push FCM Supabase Edge, Distribusi Darurat Multi-Komoditas (+6 Satuan), & Akses Foto Lapangan Operator Piket",
        highlights = listOf(
            "Integrasi Diagnostik & Uji Push FCM via Supabase Edge Function (fcm-push): Menambahkan SupabaseFcmPushClient (HttpURLConnection + org.json tanpa dependensi baru) untuk menggantikan endpoint Cloud Function 404 pada paket Spark. Mendukung pemetaan 8 channel notifikasi (sos_critical, citizen_report, sla_overdue, early_warning, delegation, shift_reminder, checklist_failed, gbv_silent), perlindungan privasi GBV (Senyap), pembacaan aman BuildConfig.SUPABASE_URL & BuildConfig.EDGE_FCM_SECRET tanpa log rahasia, serta pelaporan kode HTTP/timeout yang jelas.",
            "Form Distribusi Darurat (Non-Scan e-KTP) Multi-Komoditas: Menambahkan fitur \"+ Tambah Item\" dan tombol hapus baris item pada tab 3. Distribusi Warga (NIK / Darurat) baik untuk mode Item Non-Register maupun Dari Stok Gudang. Dilengkapi penyimpanan draft tahan rotasi layar, validasi atomik menyeluruh (distributeEmergencyRapidAidBatch) agar tidak terjadi pencatatan parsial, serta deteksi anti-duplikat komoditas dalam satu transaksi.",
            "Perluasan 6 Pilihan Cepat Satuan Item Non-Register: Menambahkan chip satuan baru \"Buah, Karpet, Kg, Gulung, Batang, Lusin\" melengkapi \"Paket, Bungkus, Dus, Lembar, Unit\" pada setiap baris item bantuan non-register.",
            "Sinkronisasi Foto Dokumentasi Lapangan untuk Operator Piket Pusdalops: Menambahkan pullRemoteFieldDocs() pada FieldDocSyncManager untuk menarik hingga 200 dokumentasi lapangan terbaru dari Firestore (field_documentations) ke Room lokal saat modul dibuka maupun lewat tombol sinkronisasi manual agar operator standby dapat langsung menyiapkan laporan untuk Pimpinan.",
            "Ketersediaan Panel Cetak SPT & Surat Jalan + Pembaruan In-Place Build 36: Memastikan bagian Cetak SPT Petugas & Surat Jalan Distribusi selalu tampil pada tab 4. Mutasi & Rantai Pasok di Manajemen Posko & Logistik, serta menyinkronkan versionCode 36 / versionName 2.2.1, DEFAULT_LATEST_VERSION, CHANGELOG.md, RELEASE_NOTES.md, MASTER_PRD.md, dan ROADMAP.md tanpa mengubah skema Room v48."
        )
    ),
    VersionChangelog(
        version = "2.2.0",
        releaseDate = "28 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis v2.2.0: Penjadwalan Shift Langsung Sesi Admin, Dokumentasi Lapangan SHA-256 (Room v48), Pemulihan Aturan QR TTE & Hardening Firestore",
        highlights = listOf(
            "Manajemen Shift Langsung 3 Slot (PAGI/SIANG/MALAM) Khusus Sesi Admin & Sinkronisasi Real-Time: Admin dapat mengatur dan memilih petugas jaga pada ketiga shift harian (status TERJADWAL/AKTIF) tanpa menunggu serah terima shift, lengkap dengan pull listener Firestore pusdalops_shifts dan pembersihan catatanShift kosong.",
            "Dokumentasi Lapangan Real-Time SHA-256, FCM Token & Migrasi Room v48: Penambahan tabel lokal field_documentations & field_doc_report_links (Room v45), pusdalops_shifts & shift_checklists (Room v46), fcm_tokens (Room v47), serta penyelarasan skema citizen_disaster_reports (Room v48) beserta watermark 2 baris anti-tabrakan.",
            "Pemulihan Aturan Pengajuan QR TTE Lintas Dokumen: Khusus Laporan Harian Pusdalops tetap diajukan Operator Pusdalops dan dibuka bagi Sesi Admin untuk Audit, sedangkan seluruh dokumen resmi lainnya (Surat Jalan & Stock Opname Logistik, E-Office/Surat Keluar, SPT TRC, Tren Bencana, Prakiraan Cuaca, DaLA, Relawan, serta PDF SOP/Teknis/Presentasi/Proposal) kembali terbuka bagi seluruh akun Petugas Resmi BPBD dan tetap tertutup bagi Warga/Relawan maupun Demo/Sandbox.",
            "Hardening Aturan Cloud Firestore (firestore.rules) & Area Aman Gestur: Helper aman berbasis exists() untuk dokumen officers/{uid}, pencocokan peran BPBD case-insensitive pada modul JITUPASNA, Dokumentasi Lapangan, Shift, dan FCM, validasi status shift, serta penambahan navigationBarsPadding() dan jarak aman bawah pada modul Shift & Dokumentasi Lapangan.",
            "Pembaruan In-Place Build 35: Sinkronisasi versionCode 35 / versionName 2.2.0, DEFAULT_LATEST_VERSION, MASTER_PRD.md, dan ROADMAP.md."
        )
    ),
    VersionChangelog(
        version = "2.1.5",
        releaseDate = "24 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis Stabil v2.1.5: Modul JITUPASNA 5 Sektor (Perka BNPB 15/2011 • Room v44), Standarisasi Footer Logo BPBD PDF & Perbaikan Sync Karhutla",
        highlights = listOf(
            "Modul JITUPASNA 5 Sektor — Damage vs Loss (Perka BNPB No. 15/2011 • Room v44 • Tab 29): Fondasi data lokal offline-first, sinkronisasi relay Firestore (jitupasna_damage & jitupasna_loss) beserta aturan keamanan Firestore, antarmuka Tactical Dark HUD (JitupasnaPanel) dengan ringkasan grand total & per sektor, penarikan data read-only dari DALA, serta ekspor laporan PDF standar BNPB dan CSV (JitupasnaExporter) lengkap dengan pencatatan audit log.",
            "Standarisasi Footer Logo BPBD Mukomuko di Seluruh Generator PDF: Audit 24 file generator PDF dan penambahan helper terpusat (ReportExporter.drawFooterBpbdLogoOnly & pre-warm cache bitmap) sehingga seluruh dokumen laporan standar, DALA, JITUPASNA, SOP, TRC, Relawan, E-Office, dan Arsip menampilkan Logo BPBD (±10 mm, proporsional, rata kiri) tanpa mengubah kop, header, isi, tabel, maupun grafik.",
            "Perbaikan Stabilitas Sync Hotspot Karhutla: Penanganan eksplisit CancellationException sebelum blok catch umum pada FirmsHotspotSyncWorker, BmkgHotspotSyncWorker, dan KarhutlaCrossMatchWorker agar pembatalan job WorkManager tidak tercatat sebagai error palsu.",
            "Pembaruan In-Place Build 34: Sinkronisasi versionCode 34 / versionName 2.1.5 serta DEFAULT_LATEST_VERSION untuk kompatibilitas pembaruan OTA via GitHub Releases."
        )
    ),
    VersionChangelog(
        version = "2.1.4",
        releaseDate = "22 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis Stabil v2.1.4: SOP In-App Terpusat (18 SOP, SopGate & Audit Log), Glosarium SIPAGAR KITA Offline (69 Istilah) & Perbaikan Build KSP 2.3.14",
        highlights = listOf(
            "Sistem SOP In-App Terpusat Offline-First: Penambahan registri lokal SopRegistry (18 SOP terstruktur dan berversi), SopBottomSheet, SopInfoIcon, SopAuditLogger (flag ACK di sipagar_sop_prefs, pencatatan ke audit_logs Room/Firestore serta antrean pending offline), dan SopGate wajib ACK non-dismissible bergaya Tactical Dark HUD.",
            "Kontak Rujukan SOP Siap Telepon & SOP Kanal Aman TPKS/GBV: Tampilan kartu Tactical Dark HUD dengan normalisasi nomor telepon, ketuk untuk menelepon (ACTION_DIAL), tahan atau tombol salin ke clipboard dengan Snackbar, serta data SOP TPKS/GBV offline.",
            "Glosarium SIPAGAR KITA Offline-First (69 Istilah): Registri 69 istilah lengkap lintas 6 kategori (Teknis Aplikasi, Kebencanaan, Instansi, Kemanusiaan, Data, Hukum) tanpa ketergantungan internet, GlossaryScreen berfitur pencarian real-time, filter kategori & audiens, sticky header per kategori, GlossaryBottomSheet lengkap dengan quote contoh, acuan regulasi & tautan \"Lihat Juga\" tervalidasi tanpa dead link, serta helper GlossaryIcon.",
            "Integrasi Titik Akses Glosarium Lintas Aplikasi: Penambahan tombol \"Glosarium SIPAGAR KITA\" pada layar Info Aplikasi, tombol footer \"Istilah bingung? Buka Glosarium\" pada SopBottomSheet, serta tautan ketuk inline otomatis untuk 5 istilah populer (ACK, SLA, Delegasi Mandat, Triase 4 Warna, GBV) di dalam langkah/aturan SOP.",
            "Stabilitas Kompilasi & Pembaruan Build 33: Pembaruan KSP dari 2.3.5 ke 2.3.14 untuk menghilangkan NullPointerException AWT-EventQueue-0 (BinaryFileTypeDecompilers) saat build, serta Pembaruan In-Place Build 33 (versionCode 33 / versionName 2.1.4)."
        )
    ),
    VersionChangelog(
        version = "2.1.3",
        releaseDate = "20 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis Stabil v2.1.3: SLA & Akuntabilitas Kalaksa 25 Menit, Mandat Delegasi SLA (Room v40), Kontras Tinggi HUD & Sinkronisasi Admin PRD",
        highlights = listOf(
            "Modul SLA & Akuntabilitas Kalaksa 25 Menit (Room v39): Pengawasan otomatis batas waktu 25 menit (1.500.000 ms) sejak laporan warga diterima hingga SPT terbit via WorkManager (periodik 15 menit + one-time presisi 25 menit), AlertDialog wajib non-dismissible khusus Kalaksa/Manajer (min. 10 karakter, offline-first PENDING_RELAY → Firestore SetOptions.merge()), serta Kartu Umpan Balik Kalaksa pada Riwayat Laporan Warga dengan Toast satu kali (SharedPreferences).",
            "Modul Mandat Delegasi SLA (Room v40): Penetapan pejabat standby, aktivasi mandat (6/12/24/kustom jam, alasan ≥10 karakter, teks konfirmasi wajib), pencabutan mandat, riwayat 20 terakhir, kedaluwarsa otomatis di SlaMonitorWorker, notifikasi lokal ke perangkat delegate, jejak audit lengkap (SET_STANDBY_DELEGATE, ACTIVATE_DELEGATION, REVOKE_DELEGATION), layar Tactical Dark HUD khusus Kalaksa/delegate baca-saja, serta banner oranye mode DELEGATED lengkap dengan pencatatan slaActedByNip & slaDelegationId.",
            "Peningkatan Keterbacaan & Aksesibilitas Mode HUD Lintas Modul: Penyelarasan seluruh chip filter kontras tinggi menggunakan standar HudFilterChipDefaults pada layar komando utama, panel routing/alat berat, E-Office, DIBI, donasi, portal eksternal, dapur/WASH, dan mesh relay agar teks tetap tajam bagi pengguna dengan gangguan penglihatan.",
            "Sinkronisasi Dokumen Admin, Aturan Cloud Firestore & Pembaruan Build 32: Sinkronisasi penuh modul baru ke Dokumen Sesi Login Admin (AdminMasterPrdSection), MASTER_PRD.md & ROADMAP.md, penambahan aturan keamanan Firestore untuk koleksi sla_delegation_mandates, sla_delegation_standby serta update SLA terdelegasi, pengaktifan build cache Gradle aman, dan Pembaruan In-Place Build 32 (versionCode 32 / versionName 2.1.3)."
        )
    ),
    VersionChangelog(
        version = "2.1.2",
        releaseDate = "19 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis Stabil v2.1.2: Penguatan Modul Dapur Umum & WASH Posko, 6 Klaster Komando TRC (Tab 0–22 • Room v31), Destana/KSB/SPAB & Prioritas Evakuasi Warga Rentan",
        highlights = listOf(
            "Pembaruan & Audit Menyeluruh Dapur Umum & WASH Posko (Tab 16 • Room v24): Penyelarasan koneksi Firestore ke database resmi aplikasi (menghapus fallback database default), guard Mode Demo/Sandbox agar data latihan tidak mencemari cloud, pengisian cepat porsi makan (-10 / input angka / +10), input total pengungsi WASH adaptif + validasi jamban berfungsi, perluasan RBAC petugas BPBD, aturan Firestore tervalidasi skema, serta pemetaan navigasi tab langsung.",
            "Manajemen Operasional Destana (20 Indikator), KSB & SPAB (Tab 21 • Room v30) serta Prioritas Evakuasi Warga Rentan Pra-Bencana (Tab 22 • Room v31): Penilaian 20 indikator Perka BNPB 1/2012 & SNI 8357:2017, KSB/lumbung sosial (Permensos 128/2011), 3 Pilar SPAB (Permendikbud 33/2019), jadwal/BA gladi, serta basis data BNBA warga rentan pra-bencana ber-skoring otomatis P1/P2/P3, masking bawaan & persetujuan wajib UU PDP No. 27/2022, dan 8 dasar hukum resmi.",
            "Modul Operasional Darurat Lengkap Terpasang: Cetak PDF & TTE QR Form Rapid Ketua TRC BPBD Kabupaten Mukomuko, Siklus Waktu Resmi Status Keadaan Darurat (Room v25), RFL/PHK & Antemortem DVI (Tab 17 • Room v26), BTT & DSP (Tab 18 • Room v27), Huntara & Perlindungan Rentan GEDSI/Disabilitas/GBV/TPKS/CFS (Tab 19 • Room v28), serta Penanganan Aset Mata Pencaharian & Evakuasi Ternak (Tab 20 • Room v29).",
            "Koneksi Otomatis Lintas Modul ke Laporan Harian Pusdalops & Bilah Koordinasi HUD: Seluruh modul operasional (termasuk Destana/KSB/SPAB & ringkasan agregat non-PII Prioritas Evakuasi Warga Rentan Tab 22) otomatis terhubung menjadi sajian ringkasan pimpinan di Laporan Harian Pusdalops & PDF saat terjadi kejadian bencana/data aktif (RFL/GBV/Rentan hanya agregat anonim), sedangkan BTT & DSP dikecualikan sebagai tanggung jawab keuangan spesifik.",
            "Cetak & Bagikan Kwitansi Tanda Terima Donasi & CSR Ber-TTE Petugas Sesi Login, Hardening R8/ProGuard, Aturan Cloud Firestore Produksi Terpasang (Deploy & Verifikasi Emulator 17/17), serta Pembaruan In-Place Build 31 (versionCode 31 / versionName 2.1.2)."
        )
    ),
    VersionChangelog(
        version = "2.1.1",
        releaseDate = "18 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis Lengkap Operasional Darurat & Lintas Modul v2.1.1: Dapur/WASH, Cetak Rapid TTE, Siklus Status SK, RFL/DVI, BTT/DSP, Huntara/GEDSI, Ternak & Aset, Koneksi Laporan Harian Pusdalops & Kwitansi TTE Donasi",
        highlights = listOf(
            "Dapur Umum & WASH Posko Standar Sphere / Perka BNPB (Tab 16 • Room v24), Cetak PDF & TTE QR Ketua TRC Form Rapid, Siklus Waktu Resmi Status Keadaan Darurat (Room v25), RFL/PHK & Antemortem DVI (Tab 17 • Room v26), Operasional BTT & DSP (Tab 18 • Room v27), Huntara & GEDSI/GBV/CFS (Tab 19 • Room v28), Evakuasi Ternak & Aset Mata Pencaharian (Tab 20 • Room v29), serta Destana 20 Indikator, KSB & SPAB (Tab 21 • Room v30).",
            "Koneksi otomatis lintas modul ke Laporan Harian Pusdalops (kecuali BTT & DSP), perbaikan fungsi scroll penuh, Kwitansi TTE Donasi terkunci petugas login, serta Build 30."
        )
    ),
    VersionChangelog(
        version = "2.1.0",
        releaseDate = "16 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis Pemasangan Lintas Modul & Sinkronisasi Admin v2.1.0: 15 Tab Komando TRC Terpadu, Optimasi Layar Tab 9–13, Sensor EWS IoT & GeoJSON KRB, Alat Berat & Routing Evakuasi Dinamis, Fix Nearby 8032 & Sinkronisasi 5 Dokumen Admin",
        highlights = listOf(
            "Pemasangan Penuh Lintas Modul Komando TRC (15 Tab Operasional Terpadu, Tab 6–15 + Tab 5 Posko): Menyatukan seluruh modul lanjutan pada layar Komando TRC yang dilindungi sesi RBAC petugas.",
            "Perapian Menyeluruh UI/UX Tab 9–15 (Anti-Tergencet & Anti-Bertumpuk) & Sinkronisasi Penuh Dokumen Sesi Login Admin & Checklist Master PRD v2.1.0."
        )
    ),
    VersionChangelog(
        version = "2.0.1",
        releaseDate = "15 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis Stabil v2.0.1: Tactical Offline Mesh TRC, Logo Utuh 24dp Notifikasi & Safe Zone Ikon BPBD, Foto Bukti TRC 1080p, Optimasi Anti-Lemot & Audio Sirine Darurat",
        highlights = listOf(
            "Tactical Offline Mesh TRC (Store-and-Forward P2P + Auto-Relay Cloud): Penambahan tab '6. Mesh Offline TRC' bergaya Tactical Dark HUD pada modul Komando TRC menggunakan Google Nearby Connections (Strategy.P2P_CLUSTER) dengan penyimpanan lokal PENDING_RELAY dan auto-relay Firestore.",
            "Logo Utuh 24dp di Header Notifikasi & Safe Zone Adaptive Icon BPBD: Penyesuaian Safe Zone ikon adaptif aplikasi (64dp pada kanvas 108dp) serta mipmap peluncur sehingga logo bulat BPBD tampil utuh.",
            "Peningkatan Kamera Foto Bukti Penanganan TRC (Proof of Work) Full HD 1080p dengan koreksi EXIF otomatis dan penyesuaian ukuran teks watermark.",
            "Optimasi Performa (Anti-Lemot / High Traffic) pada Modul Laporan Warga & Karhutla dengan paginasi .limit(20), cache offline persisten Firestore, dan debounce pencarian 500ms."
        )
    ),
    VersionChangelog(
        version = "2.0.0",
        releaseDate = "11 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis Besar v2.0.0 (Generasi Baru): Scan Cepat e-KTP/NIK Terkunci Anti-Kecurangan & Wilayah Mukomuko (170601–170615), Skema Khusus SKPDB (Perka BNPB 3/2016), Validasi Anti-HOAX, Simulasi 15 Kecamatan & Arsitektur Ringan",
        highlights = listOf(
            "Pembaruan Generasi Baru SIPAGAR KITA v2.0.0 (Build 27): Mengonsolidasikan seluruh modul strategis lintas lini dengan kompatibilitas Pembaruan Langsung In-Place penuh.",
            "Scan Cepat e-KTP / NIK Terkunci Anti-Kecurangan (Wajib Scan — Non-Manual) & Validasi Kode Wilayah Mukomuko.",
            "Pengembangan Skema Khusus SKPDB (Perka BNPB No. 3/2016) & Penegakan Aturan Mutlak Lintas Modul.",
            "Audio Sirine Darurat Autentik & Sinkronisasi 5 Dokumen Resmi Sesi Admin."
        )
    ),
    VersionChangelog(
        version = "1.4.6",
        releaseDate = "10 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis v1.4.6: Pra-Konsolidasi Scan Cepat e-KTP/NIK Terkunci, SKPDB (Perka BNPB 3/2016), Anti-HOAX & Simulasi 15 Kecamatan",
        highlights = listOf(
            "Penerapan awal Validasi Kode Wilayah NIK Mukomuko (170601–170615), Pengaman KTP Luar Daerah, Scan Cepat e-KTP/NIK offline (ML Kit Play Services OCR), serta penguncian anti-kecurangan kolom NIK & Nama.",
            "Pengembangan Skema Khusus SKPDB (Perka BNPB No. 3 Tahun 2016), Panel 2B Posko Utama & Staf Komando, SK Aktivasi SKPDB (300.2.6), serta Aturan Mutlak lintas modul & RBAC Firestore.",
            "Fitur Tandai Sebagai HOAX (Cross-Check Wilayah), Modul Simulasi & Kuis 15 Kecamatan Offline, Opsi Slide ON/OFF Kolom TTE Kiri, serta perapian Ruang Kerja (Build 26)."
        )
    ),
    VersionChangelog(
        version = "1.4.5",
        releaseDate = "8 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis v1.4.5: In-App SOP & Panduan Kontekstual, Telemetri Resmi & Kalibrasi Laporan Harian, Slide Kejadian/Kondusif & Grid Presisi 15 Kecamatan",
        highlights = listOf(
            "Fitur In-App SOP & Panduan Kontekstual berbasis Bottom Sheet di 9 modul utama tanpa mengubah tata letak elemen lama.",
            "Sinkronisasi Otomatis Relawan Pendaftar (Device Binding) serta Integrasi Simulasi Prediksi AI GEOMIMO BRIN di Monitoring Karhutla.",
            "Integrasi Sumber Data Resmi (CAP BMKG, Anomali 30 Hari, TMA Sungai, WRS Gempa) & Kalibrasi Lapangan di Form & PDF Laporan Harian Pusdalops.",
            "Slide Pengalih Keadaan (Kejadian/Kondusif) & Grid Presisi 15 Kecamatan (3×5)."
        )
    ),
    VersionChangelog(
        version = "1.4.4",
        releaseDate = "7 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis v1.4.4: Bagikan Laporan ke WA (JPG Resolusi Tinggi), Tata Letak Utuh 15 Kecamatan & Blok TTE, Folder Arsip Bulanan + Cover Audit & Standar TTE Berjenjang J1–J4",
        highlights = listOf(
            "Bagikan Laporan Resmi sebagai Gambar (JPG Resolusi Tinggi) ke WhatsApp langsung dari dokumen PDF Pusdalops.",
            "Tata Letak Utuh 15 Kecamatan & Blok TTE pada Buletin Peta Cuaca A4.",
            "Standar Baku Penempatan TTE Lintas 14 Dokumen Resmi, Formasi Berjenjang J1–J4 & Folder Arsip Bulanan + Cover Audit."
        )
    ),
    VersionChangelog(
        version = "1.4.3",
        releaseDate = "6 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis v1.4.3: Standar 1-Klik Arsip/Cetak + Otomatis Ajukan TTE, Antisipasi Anomali Hidrometeorologi, CAP BMKG & TMA Nyata, Form Kop Resmi BPBD Berjenjang & 7 Langkah Penguatan Lokal Mukomuko",
        highlights = listOf(
            "Standar 1-Klik Arsip/Cetak + Otomatis Ajukan TTE di seluruh modul dokumen resmi BPBD Mukomuko.",
            "Antisipasi Anomali Perubahan Cuaca, Nowcasting CAP XML BMKG & Monitor TMA 100% Data Nyata (Zero Dummy).",
            "Integrasi 7 Langkah Penguatan Lokal Kabupaten Mukomuko & Pedoman Nasional 8 Langkah dalam 2 Mode Bahasa Resmi."
        )
    ),
    VersionChangelog(
        version = "1.4.2",
        releaseDate = "4 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis v1.4.2: Privasi Data ASN, Arah Tepat Notifikasi Triase & Notifikasi Primer Komando Puncak IC",
        highlights = listOf(
            "Masking 8 Digit Terakhir NIP ASN di Ruang Publik: Penyamaran otomatis 8 digit terakhir NIP ASN pada layar Verifikasi TTE Internal BPBD (baik dokumen valid maupun yang dibatalkan) serta kartu pelacakan laporan warga di Ruang Publik demi perlindungan data pribadi ASN.",
            "Privasi Kontak Resmi Pengembang Berbasis Logo (Logo-Only): Kartu Informasi Pengembang kini menyembunyikan teks alamat email dan nickname Telegram di balik tombol logo interaktif Email & Telegram tanpa menampilkan kredensial teks di layar, namun tetap mengarahkan ke alamat tujuan resmi saat diketuk.",
            "Kejelasan Tujuan Aksi Notifikasi Triase & Tautan Langsung Dokumen TTE: Mengganti tombol generik 'Respon & Tindak Lanjut' menjadi label aksi tujuan yang spesifik ('Buka Komando TRC', 'Cek Posko & Logistik', 'Buka Ruang Kerja', 'Peta & SOP Evakuasi') sesuai peran Warga vs Petugas serta mengarahkan ketukan notifikasi permohonan TTE langsung ke dokumen terkait.",
            "Notifikasi Primer Komando Puncak IC (Priority Peak Alert): Menjadikan siaran instruksi Incident Commander ('SIARKAN INSTRUKSI IC KE TIMELINE KOMANDO') sebagai notifikasi puncak tertinggi lintas perangkat secara real-time melalui kanal darurat khusus, bunyi alarm/getar darurat, banner merah mencolok di Ruang Kerja, serta tautan langsung menuju modul Insiden Komando (IC).",
            "Acuan Hukum Resmi Tata Naskah Dinas: Penyelarasan mengacu pada Permendagri No. 1 Tahun 2023, Permendagri No. 83 Tahun 2022, Peraturan BNPB No. 7 Tahun 2020 dan Pembaruan Kode Klasifikasi & Keseragaman Dokumen, serta Sinkronisasi Otomatis di E-Office Surat Keluar.",
            "Pembaruan Langsung In-Place (Build 22): Meningkatkan versionCode menjadi 22 agar perangkat v1.4.0, v1.4.1, maupun versi sebelumnya dapat langsung memperbarui aplikasi tanpa konflik dan tanpa menghapus data maupun sesi login lokal."
        )
    ),
    VersionChangelog(
        version = "1.4.1",
        releaseDate = "3 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis v1.4.1: Kearsipan Digital & SPBE, Bilah Minimalis E-Office/TTE & Kredensial Firebase",
        highlights = listOf(
            "Literasi & Dasar Hukum Kearsipan Digital, SPBE, Tata Naskah Dinas & TTE: Penambahan tab filter baru 'Kearsipan Digital & SPBE (6)' pada menu Dasar Hukum, pemetaan lengkap MODUL E-OFFICE dan MODUL TTE beserta kajian ketahanan arsip vital & keabsahan elektronik (UU No. 43/2009, PP No. 28/2012, UU ITE & PP No. 71/2019, Perpres No. 95/2018 SPBE, Kepmenpan RB No. 679/2020 SRIKANDI, Peraturan ANRI No. 4 & 5/2021, Permendagri No. 1/2023, Permendagri No. 83/2022, Peraturan BNPB No. 7/2020), serta Bagian IV pada ekspor PDF Literasi Dasar Hukum.",
            "Bilah Keselarasan Minimalis Satu Baris (Aturan ↗) pada E-Office & Kotak Masuk TTE: Menyeragamkan penunjuk dasar hukum satu baris di bagian atas layar Kesekretariatan (E-Office) dan Kotak Masuk TTE seperti Manajemen Posko & Logistik agar daftar surat dan persetujuan TTE tetap lapang, lengkap dengan jendela rincian aturan.",
            "Pembaruan Kredensial Firebase & Kelancaran Google Sign-In Petugas ASN: Sinkronisasi konfigurasi google-services.json serta verifikasi sidik jari SHA-1/SHA-256 untuk kelancaran autentikasi Google ASN BPBD pada arsip rahasia E-Office, Kotak Masuk TTE, dan Sunting Panduan Live Cloud."
        )
    ),
    VersionChangelog(
        version = "1.4.0",
        releaseDate = "2 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Rilis Stabil v1.4.0: Landing Page 3-Zona, TTE Internal BPBD Berjenjang, Verifikasi Publik & Google Sign-In Petugas",
        highlights = listOf(
            "Pembaruan Landing Page 3-Zona Ramah End User: Tata letak lebih lega dengan identitas BPBD & badge status siaga di atas, ruang pandang foto pesisir & armada TRC di tengah, serta dock tombol ergonomis di bawah (akses utama Warga & baris terpadu Login Petugas + Biometrik).",
            "Penerapan TTE Internal BPBD pada Semua Dokumen Pengesahan Secara Berjenjang: Pengajuan Tanda Tangan Elektronik (TTE) QR Code terintegrasi pada seluruh dokumen pengesahan BPBD dengan konfigurasi otomatis multi-penandatangan berjenjang (Operator Pusdalops, Koord. Administrasi, Manajer Pusdalops-PB, hingga Pengawas/Kalaksa) yang mengirim permohonan sekaligus ke akun ASN terkait sesuai NIP, ukuran kolom tanda tangan seragam standar SPT, serta halaman verifikasi QR Code terbuka untuk publik tanpa login.",
            "Perbaikan Tuntas Login Akun Google Petugas (Arsip Rahasia E-Office & TTE): Registrasi sertifikat SHA-1 pada Firebase, dukungan silent auto sign-in bagi petugas terotorisasi, penguatan ProGuard rilis, serta perbaikan teks tombol & dropdown bebas terpotong.",
            "Penguatan Keamanan Firestore Rules & Stabilitas Menyeluruh: Seluruh pengujian keamanan Firestore (10/10 lulus) dan unit test operasional telah terverifikasi sehingga pembaruan ke depan cukup bersifat minor."
        )
    ),
    VersionChangelog(
        version = "1.3.6",
        releaseDate = "2 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "E-Office Kesekretariatan, TTE QR Universal Terverifikasi Firebase & Penyempurnaan Tata Letak Tanda Tangan",
        highlights = listOf(
            "Modul Kesekretariatan (E-Office) & Alur Persetujuan TTE QR Universal: Pengarsipan digital Surat Masuk, Disposisi Pimpinan, dan Surat Keluar yang terintegrasi Firestore & Firebase Storage dengan kompresi otomatis <= 2 MB serta alur persetujuan TTE 2FA (Biometrik/PIN Pejabat) pada seluruh 10 dokumen resmi BPBD.",
            "Penempatan QR TTE Presisi di Tengah Kolom Tanda Tangan: Menghapus kotak 'TTE TERVERIFIKASI' serta menerapkan deteksi ruang kosong otomatis pada kolom tanda tangan agar QR TTE selalu terpasang tepat di tengah kolom tanda tangan tanpa menimpa atau ditimpa teks lain.",
            "Verifikasi Otomatis QR TTE Langsung oleh Server Firebase Cloud Firestore: Pemindaian QR TTE (baik melalui pemindai kamera in-app maupun deep link sistem) kini otomatis memverifikasi keaslian dokumen langsung ke server live Firebase Cloud Firestore (koleksi digital_signatures) beserta pengakuan resmi sistem.",
            "Penguatan Keamanan Surat Rahasia & Sesi Login Petugas: Isolasi ketat Firestore Security Rules untuk surat masuk/keluar & pengajuan TTE (hanya petugas terautentikasi), pembersihan otomatis cache rahasia saat logout, serta penyempurnaan tata letak bebas tabrakan teks."
        )
    ),
    VersionChangelog(
        version = "1.3.5",
        releaseDate = "2 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Dokumentasi Proof of Work Laporan Harian, SPT Respon Cepat Warga & Surat Jalan Distribusi Logistik",
        highlights = listOf(
            "Pemisahan & Tampilan Ganda Foto GPS Warga vs Foto Bukti Penanganan TRC (Proof of Work): Perbaikan tampilan foto bukti kejadian GPS asli dari warga yang kini tetap utuh dan berdampingan dengan Foto ke-2 (Bukti Tindak Lanjut Petugas TRC ber-watermark) di kartu laporan, dialog pratinjau penuh, maupun pemilih DARI WARGA.",
            "Integrasi Bukti Tindak Lanjut TRC & Catatan Lapangan ke Form & PDF Laporan Harian Pusdalops: Penambahan kolom Foto Bukti Tindak Lanjut Petugas TRC (Proof of Work) dan Catatan Tindak Lanjut Petugas di Lapangan pada Tab 3 Form Laporan Harian (otomatis terisi saat memilih laporan DARI WARGA) serta tercetak pada Bagian V Halaman 2 PDF Laporan Harian tanpa mengecilkan Peta Satelit & Foto GPS Pelapor di Halaman 1.",
            "SPT Tindak Lanjut Laporan Warga & Surat Jalan Distribusi Logistik (PDF): Penggabungan opsi ke-4 'SPT Tindak Lanjut & Verifikasi Penanganan Laporan Warga (Respon Cepat TRC)' pada tombol cetak SPT terpadu dan kartu laporan warga, serta fitur Cetak SPT Petugas & Surat Jalan Distribusi Logistik langsung pada kartu Tindak Lanjut Rekomendasi TRC (Otoritas Gudang).",
            "Auto-Sinkron Nama & NIP Petugas ASN, ID Relawan Berbasis Keahlian & Pemisahan Tugas: Seluruh SPT TRC/DaLA, SPT Respon Warga, Surat Jalan Distribusi Logistik, dan Surat Tugas Relawan kini otomatis mensinkronkan Nama & NIP ASN resmi sesuai kewenangan dan pemisahan tugas (Kalaksa, Gudang, Pengantar TRC, Koordinator Posko), serta menunjuk Relawan aktif/terverifikasi beserta ID Relawan berdasarkan kecocokan keahlian komoditas/bencana dan kesiapan Posko (mengecualikan relawan berstatus butuh bantuan) dengan opsi penyesuaian manual sebelum cetak."
        )
    ),
    VersionChangelog(
        version = "1.3.4",
        releaseDate = "1 Desember 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "SOP Resmi 5 Bab, Bukti Penanganan TRC, Pemulihan Permanen Direktori ASN & Standarisasi Tampilan",
        highlights = listOf(
            "Pemulihan & Penyimpanan Permanen Direktori Akun ASN (Lokal & Cloud Firestore): Perbaikan tuntas pemulihan daftar 34 ASN resmi BPBD Kabupaten Mukomuko dengan penghapusan otomatis tombstone (isDeleted: false) di Cloud Firestore, panel Arsip ASN Terhapus (Pulihkan Semua / Pulihkan & Edit per personil), serta tombol Simpan Permanen & Sinkronkan Daftar.",
            "Bukti Penanganan Lapangan TRC (Proof of Work) Ber-Watermark & Validasi Keras 'Selesai': Kamera in-app dengan watermark otomatis (BPBD MUKOMUKO • BUKTI PENANGANAN TRC, Koordinat GPS, Waktu, dan Nama/NIP Petugas), sinkronisasi URL foto ke koleksi citizen_disaster_reports, serta penguncian status 'Selesai' hingga foto bukti penanganan terverifikasi.",
            "Dokumen Resmi SOP Operasional & Troubleshooting 5 Bab (PDF) Tersinkron Teknis & Keynote: Dokumen Nomor 300.2.1/SOP-001/BPBD-MMK/XII/2026 di Sesi Admin, serta penguncian ukuran huruf/display standar (fontScale = 1.0f) agar tata letak kartu info dan antarmuka konsisten di seluruh ukuran layar perangkat."
        )
    ),
    VersionChangelog(
        version = "1.3.3",
        releaseDate = "30 November 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Literasi Hukum UU 24/2007 & Perka BNPB, Keselarasan Lintas Modul",
        highlights = listOf(
            "Perbendaharaan Aturan & Literasi Penanggulangan Bencana (UU No. 24 Tahun 2007, PP No. 21 Tahun 2008 & 13 Peraturan Kepala BNPB): Pemetaan lengkap 12 gugus pasal UU 24/2007 dan 13 Perka BNPB ke seluruh 13 Tab Utama dan 8 Modul Operasional aplikasi, dilengkapi pencarian cepat, tombol lompat tab terkait, serta ekspor PDF resmi.",
            "Integrasi Landasan Hukum pada Kartu Keselarasan Setiap Tab & Modul Ruang Kerja: Kartu keselarasan KRB, RPB & RTRW di seluruh 13 Tab serta header modul Ruang Kerja (Konsol, ICS, TRC, Logistik, DaLA, Relawan, Sirene) dan Panduan Evakuasi kini menyematkan rujukan UU 24/2007 & Perka BNPB secara ringkas dan interaktif.",
            "Penyempurnaan Tata Letak Surat Perintah Tugas (SPT) Kalaksa & Bingkai Gemini Spin Ruang Perang: Penjagaan posisi blok tugas dan tanda tangan pimpinan agar tetap menyatu rapi dalam satu halaman cetak A4, serta bingkai gradasi Gemini Spin pada Command Center Ruang Perang."
        )
    ),
    VersionChangelog(
        version = "1.3.2",
        releaseDate = "29 November 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Insiden Komando (ICS) Dinamis, Otoritas TRC-DALA & Tactical HUD Ruang Perang",
        highlights = listOf(
            "Modul Insiden Komando (Incident Command System / ICS) Dinamis: Penunjukan Incident Commander (IC) fleksibel lintas instansi berdasarkan kebijakan Kepala Daerah (Bupati Mukomuko CHOIRUL HUDA, Dandim, Kapolres, atau Kalaksa BPBD) lengkap dengan pencatatan Nomor & Tanggal SK, struktur Seksi Operasi (TRC), Seksi Perencanaan (DALA), Seksi Logistik, Seksi Administrasi, serta Timeline Instruksi Komando real-time di koleksi Cloud Firestore incident_commands.",
            "Tactical / Military Command Center HUD pada Ruang Kerja (Ruang Perang): Perombakan tata letak Ruang Kerja dengan hierarki prioritas komando (Info Petugas Jaga, Banner Status Insiden Komando Kondusif/Tanggap Darurat, Metrik Triage Monospace Neon #1E1E1E, Tombol Aksi Operasional Outlined Taktis, Bar Logistik Kritis Full-Width, serta Konfirmasi Berlapis Sirene Peringatan Dini) dan pemindahan menu administratif ke menu opsi titik tiga.",
            "Pedoman Resmi BNPB Perbedaan Kaji Cepat (TRC) vs Kaji Mendalam (DaLA / Jitupasna): Edukasi dan matriks pembanding 4 aspek (Waktu Pelaksanaan, Tujuan Utama, Sifat & Akurasi Data, Metode & Pelaksana) terintegrasi langsung di modul TRC dan DALA agar pengambil kebijakan tidak salah mengartikan penugasan.",
            "Penerbitan Surat Perintah Tugas (SPT) Terpadu TRC & DALA Berbasis RBAC Tier 1 & 2: Opsi pilihan penerbitan dan cetak PDF Surat Perintah Tugas Kaji Cepat (TRC) maupun Pelaksanaan DALA (Jitupasna) dari satu tombol terpadu yang dikunci khusus untuk pejabat berwenang Tier 1 & Tier 2.",
            "Pemisahan Mutlak Otoritas Gudang Logistik & Perapian Tata Letak Kaji Cepat: Pelepasan dan droping stok gudang logistik dikunci mutlak untuk Petugas Logistik/Gudang serta Manajer, sedangkan personel TRC difokuskan pada pengajuan rekomendasi kebutuhan mendesak dan pemantauan status pengiriman secara real-time."
        )
    ),
    VersionChangelog(
        version = "1.3.1",
        releaseDate = "28 November 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Akurasi Rute Evakuasi, Pemisahan PDF & Geofence Anti-Spam",
        highlights = listOf(
            "Optimalisasi Rute Google Maps & Seluruh Lokasi Rekomendasi Peta Evakuasi: Perbaikan presisi koordinat jalan resmi pada seluruh titik rawan, shelter evakuasi, dan 15 kecamatan Kabupaten Mukomuko, format tautan navigasi anti-gagal lintas perangkat, serta tombol cepat \"Rute Evakuasi Aman\" ke titik kumpul (TES/TEA) terdekat.",
            "Proteksi Geofence Anti-Spam Wilayah Administrasi Kabupaten Mukomuko: Pengiriman Laporan Warga ke Pusdalops BPBD kini memverifikasi posisi GPS perangkat dan lokasi kejadian berada di dalam cakupan wilayah administratif Kabupaten Mukomuko, dilengkapi pesan penolakan (Toast) otomatis untuk mencegah spam dari luar wilayah.",
            "Pemisahan Kolom Cakupan Dampak (Form Laporan Harian & Output PDF): Isian Cakupan Dampak pada Tab 2 Form Laporan Harian kini dipisah menjadi dua kolom terpisah (1. Lokasi Kejadian & 2. Deskripsi Kejadian/Bencana) dan tercetak terpisah secara rapi pada dokumen Print Out PDF Laporan Harian.",
            "Penyempurnaan Laporan PDF DALA Standar BNPB (Tanpa Teks Terpotong): Kolom Keterangan Kebutuhan Mendesak diperlebar (51%) dengan pembungkusan baris dinamis, seluruh kalimat catatan kerusakan, titik pengungsian, kelompok rentan, dan kebutuhan mendesak tercetak utuh tanpa elipsis (...), serta otomatis melanjutkan ke halaman berikutnya untuk acuan kebijakan Pemerintah Daerah.",
            "Sinkronisasi Otomatis Posko Baru Form DALA ke Peta Sebaran Posko & Relawan: Setiap input Titik Lokasi Pengungsian/Posko baru pada Form DALA kini otomatis memperbarui jumlah Posko, memunculkan titik & lencana Posko DALA di Peta Sebaran Relawan, serta tersedia langsung pada dropdown Penugasan Relawan & Manajemen Posko.",
            "Optimalisasi Sistem Manajemen Gudang (WMS) & Monitoring Seluruh 15+ Posko: Menu Manajemen Posko & Logistik kini menampilkan seluruh 15 Posko Kecamatan beserta Posko DALA lengkap dengan pencarian, filter status, dan bar okupansi lapangan; serta dilengkapi tata kelola gudang rantai pasok (Zona A–D, Rak/Bin, No. Batch, Reorder Point/ROP, Antrean Picking FEFO, Penerimaan Inbound, Pengiriman/Droping Posko ber-Surat Jalan, Stock Opname Fisik, dan Buku Besar Mutasi).",
            "Modul Komando Insiden, Kaji Cepat TRC (Perka BNPB No. 9/2008) & Surat Tugas Kalaksa: Formulir Kaji Cepat (Rapid Assessment) siaga darurat hidrometeorologi yang tersinkron 2-arah dengan Form DALA & Manajemen Posko/Logistik (termasuk droping langsung stok gudang), daftar koordinasi lintas sektor (TNI, Polri, Basarnas, OPD, Relawan), log laporan berkala ke Pimpinan, serta generator PDF Surat Perintah Tugas (SPT) ber-Kop Resmi & otorisasi Kalaksa BPBD dengan pembacaan otomatis seluruh daftar kontak ASN beserta kewenangannya.",
            "Panduan Penggunaan Aplikasi Live Cloud (Warga & Petugas): Penyediaan panduan langkah demi langkah yang mudah dipahami untuk Warga dan Petugas dengan pembaruan konten langsung dari Pusdalops BPBD."
        )
    ),
    VersionChangelog(
        version = "1.3.0",
        releaseDate = "27 November 2026",
        isCurrent = false,
        isLatest = false,
        releaseName = "Trilogi Kebijakan Kebencanaan Daerah",
        highlights = listOf(
            "Trilogi Kebijakan Kebencanaan Daerah (Tab Khusus KRB, RPB & RTRW): Integrasi penuh Dokumen KRB 2026–2030 (12 matriks bahaya, 205.602 jiwa terpapar), Dokumen RPB 2025–2029 (3 isu strategis, 5 target dampak 2029: IRB 228,28→136,87 & IKD 0,29→0,57, 31 strategi, nomenklatur Kepmendagri 900.1-861/2026, 11 lokasi resmi shelter pengungsi, kinerja SPM & analisis fiskal BPKAD 0,59% APBD, sejarah 184 bencana, kelembagaan & Monev), serta Perda RTRW No. 12 Tahun 2025 (Pasal 42, 83, 92–94 & KKPR Pasal 95–108).",
            "Banner Kebijakan Buka-Tutup (Collapsible) Lintas Seluruh Tab Operasional: Seluruh modul (Beranda, Laporan Warga, Statistik, Prakiraan, Peringatan WRS, Karhutla, Peta & SOP, inaRISK, Historis, Maritim, Kualitas Udara, dan 15 Kecamatan) kini menampilkan ringkasan sinkronisasi KRB, RPB & RTRW yang ringkas dan dapat dibuka/ditutup sesuai selera pengguna.",
            "Notifikasi Latar Belakang 24 Jam Tanpa Login (Porsi Warga vs Petugas): Peringatan otomatis laporan warga baru, potensi ancaman, dan kejadian bencana langsung muncul di perangkat tanpa perlu login dengan porsi informasi terpisah untuk Mode Warga dan Mode Petugas/TRC.",
            "Pembaruan UI/UX Beranda, SOP Evakuasi Offline & Perapian Visual Lintas Modul: Efek warna Gemini Spin pada kartu Aksi Cepat Tanggap, penataan kartu Info Cuaca, perapian penuh kartu SOP Evakuasi Offline & tombol Audio TTS, badge tampil utuh tanpa terpotong, serta penghilangan bingkai bayangan ganda pada kartu berbingkai oranye."
        )
    ),
    VersionChangelog(
        version = "1.2.0",
        releaseDate = "26 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Perlindungan Anti-Reset PIN Petugas & Aturan Anti-Downgrade Cloud Firestore: Menutup seluruh jalur reset PIN sepihak serta pembaruan pasca-login parsial agar PIN pribadi petugas tetap aman dan tidak pernah kembali ke nilai bawaan.",
            "Penguncian Ketat Modul Internal & Isolasi Mode Warga: Memastikan Ruang Kerja Petugas, DALA, Manajemen Posko/Logistik, dan sinkronisasi data sensitif hanya aktif saat sesi petugas terverifikasi.",
            "Notifikasi Triase Pewarnaan Siaga Bencana (Hijau/Kuning/Oranye/Merah): Peringatan otomatis terstruktur dengan pemisahan kanal warga dan petugas serta pelindungan privasi log keamanan.",
            "Aksesibilitas Darurat & Kebijakan Minimalis: Penonjolan aksi darurat cepat untuk warga, pelepasan kunci orientasi pada peta interaktif, dan pemisahan jujur Data Baseline Historis dari data langsung."
        )
    ),
    VersionChangelog(
        version = "1.1.0",
        releaseDate = "24 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Disklaimer Resmi & Kebijakan Privasi (UU PDP No. 27 Tahun 2022): Pop-up persetujuan rilis pertama serta dokumen lengkap Disklaimer & Kebijakan Privasi di menu Info Aplikasi untuk pelindungan data pribadi warga.",
            "Prosedur Verifikasi Lapangan (Cross-Check / Pembuktian Terbalik): Penjelasan resmi mekanisme konfirmasi laporan warga oleh Petugas Piket Resmi BPBD kepada Kades, Lurah, dan Camat di wilayah administratif Kabupaten Mukomuko.",
            "Unifikasi Layanan Darurat 117 & Nomor Tunggal Panggilan Darurat 112: Penambahan Nomor Tunggal Panggilan Darurat 112 (dikelola Dinas Kominfo Kabupaten Mukomuko) ke Kontak Darurat Publik 24 Jam serta penghapusan nomor telepon lokal lama yang sudah terintegrasi.",
            "Sinkronisasi CRUD Kelola Personil & Aturan Cloud Firestore: Pembaruan aturan keamanan Cloud Firestore dan sinkronisasi tambah, edit, serta hapus personil agar perubahan tersimpan permanen lintas perangkat."
        )
    ),
    VersionChangelog(
        version = "1.0.10",
        releaseDate = "23 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Perbaikan Reset PIN & Login Cloud: Reset PIN kembali ke 6 digit terakhir NIP kini bebas notifikasi pencabutan sesi palsu dan langsung mengizinkan login ulang ke server tanpa logo loading menggantung.",
            "Optimalisasi Performa & Hemat Baterai Mode Administrator: Memutus siklus sinkronisasi berulang daftar personil, memindahkan pemrosesan keamanan ke latar belakang, dan meniadakan lag/freeze saat menggulir Ruang Kerja.",
            "Pemulihan Skema Login, Logout, Biometrik, & Isolasi Mode Warga: Relogin PIN pribadi Cloud dan Biometrik native Android kembali berfungsi optimal, serta Mode Warga selalu mengisolasi sesi agar Ruang Kerja tetap terkunci.",
            "Kompatibilitas Upgrade Langsung & Catatan Rilis Bahasa Indonesia: Pembaruan langsung (in-place update) dari seluruh versi v1.0.0–v1.0.9 tanpa menghapus data atau PIN Cloud, lengkap dengan otomatisasi catatan rilis GitHub berbahasa Indonesia."
        )
    ),
    VersionChangelog(
        version = "1.0.9",
        releaseDate = "23 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Presisi Tombol Alarm Sirene Darurat: Menyelaraskan ukuran huruf dan tata letak tombol \"SEGERA CEK & MATIKAN ALARM\" dan \"MATIKAN SIRENE\" agar proporsional dan tidak terpotong.",
            "Pemindahan Info Lanskap & Wallpaper HD ke Info Aplikasi: Menyederhanakan tampilan utama dengan tetap mempertahankan akses penuh fitur wallpaper kebencanaan Mukomuko di menu Info Aplikasi.",
            "Perbaikan Stabilitas Audio Sirene (ToneGenerator): Menangani batas waktu penghentian nada alarm agar sirene darurat bekerja stabil tanpa error sistem."
        )
    ),
    VersionChangelog(
        version = "1.0.8",
        releaseDate = "21 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Autentikasi PIN Cloud Ketat (Server-First): Verifikasi PIN petugas langsung ke Cloud Firestore tanpa menyimpan PIN mentah maupun hash PIN di perangkat.",
            "Pendaftaran Personil Manual & Login Lintas Perangkat: Petugas baru yang ditambahkan Administrator melalui Kelola Personil dapat langsung login menggunakan Nama atau NIP dari perangkat lain.",
            "Kontrol Akses Berbasis Peran (RBAC Dinamis) & Penghapusan PIN Default: Pemisahan hak akses Manajer, Pengawas, dan Operator secara dinamis, serta pemblokiran permanen PIN default umum (117)."
        )
    ),
    VersionChangelog(
        version = "1.0.7",
        releaseDate = "20 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Panel Keamanan Perangkat & Sesi (Play Integrity Classic): Pemantauan perangkat aktif petugas, riwayat aktivitas login, verifikasi admin, dan pencabutan akses sesi real-time.",
            "Detak Jantung Perangkat & Alarm Darurat Real-Time: Pemantauan status koneksi perangkat aktif beserta peringatan merah dan sirene otomatis saat laporan bencana baru masuk.",
            "Otorisasi Sandi Master Admin Sisi Server: Perlindungan menu sensitif menggunakan verifikasi server, token sementara 5–15 menit, dan pencatatan Audit Log otomatis."
        )
    ),
    VersionChangelog(
        version = "1.0.6",
        releaseDate = "19 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Kop Laporan PDF Dua Logo Resmi: Penempatan logo BPBD dan lambang resmi Kabupaten Mukomuko (Kapuang Sakti Ratau Batuah) pada laporan PDF cuaca dan bencana.",
            "Catatan Operasional Adaptif & Pemisahan Otoritas Aksi: Tampilan list-detail responsif dengan bantuan ringkasan AI, serta pemisahan tombol Validasi (Operator) dan Selesai (Pimpinan).",
            "Tata Letak 8dp, Peta Responsif, & Badge Bulat Kontak Darurat: Penyeragaman jarak kartu Ruang Kerja, peta adaptif layar lebar, dan tombol panggilan darurat melingkar."
        )
    ),
    VersionChangelog(
        version = "1.0.5",
        releaseDate = "18 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Peningkatan Keamanan Sesi: Kolom Nama Operator dan ID Stasiun kini terkunci otomatis (Read-Only) berdasarkan akun yang login, mencegah manipulasi data petugas.",
            "Optimalisasi Form Laporan: Waktu Komunikasi pada Log BPBD kini terisi otomatis sesuai waktu perangkat saat input laporan.",
            "Perbaikan Fitur GPS: Tombol GPS pada form pelaporan telah diaktifkan. Koordinat (Lintang & Bujur) kini dapat diambil secara otomatis dan akurat."
        )
    ),
    VersionChangelog(
        version = "1.0.4",
        releaseDate = "17 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Pembaruan Kontak Darurat: Mengubah kontak bantuan dari \"Jajaran Polsek\" menjadi \"Polres Mukomuko\" pada menu Pusat Bantuan.",
            "Sinkronisasi Data: Perbaikan delay pada saat pengiriman laporan dari lapangan ke Pusdalops."
        )
    ),
    VersionChangelog(
        version = "1.0.3",
        releaseDate = "17 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Penyempurnaan UI/UX: Perbaikan tata letak formulir pelaporan agar lebih ramah pengguna di layar HP.",
            "Peta Geospasial: Pembaruan data titik rawan bencana."
        )
    ),
    VersionChangelog(
        version = "1.0.2",
        releaseDate = "16 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Perbaikan bug pada saat unggah foto laporan warga.",
            "Peningkatan performa aplikasi (aplikasi tidak mudah force close)."
        )
    ),
    VersionChangelog(
        version = "1.0.1",
        releaseDate = "16 November 2026",
        isCurrent = false,
        isLatest = false,
        highlights = listOf(
            "Perbaikan sistem login biometrik.",
            "Penyesuaian teks pada modul informasi cuaca BMKG."
        )
    ),
    INITIAL_RELEASE_CHANGELOG.copy(isCurrent = false, isLatest = false)
)

val DEFAULT_RELEASE_CHANGELOGS: List<VersionChangelog> = RELEASE_HISTORY_ACCORDION_CHANGELOGS

@Keep
data class AppUpdateState(
    val currentVersion: String = "2.2.1",
    val latestVersion: String = "2.2.1",
    val developerName: String = "tathoenz_arazak",
    val developerRole: String = "Lead Software Engineer & System Architect",
    val organization: String = "Aplikasi ini tidak untuk Kompetisi atau Portofolio Pribadi.",
    val developerEmail: String = "jazzakallah@gmail.com",
    val developerTelegram: String = "@takajuikgue",
    val isCheckingOnline: Boolean = false,
    val isUpdateAvailable: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val isUpdated: Boolean = true,
    val isPermanentlyInstalled: Boolean = true,
    val lastCheckedVersion: String = "2.2.1",
    val lastCheckedTime: String = "Baru saja dicek daring",
    val updateStatusMessage: String = "Aplikasi SIPAGAR KITA menggunakan Rilis v2.2.1 \"Uji Push FCM Supabase Edge, Distribusi Darurat Multi-Komoditas (+6 Satuan), & Akses Foto Lapangan Operator Piket\" terbaru secara permanen.",
    val packageSizeMb: Float = 21.2f,
    val downloadUrl: String = "https://github.com/jazza16/tatun1974/releases/latest",
    val isBannerDismissed: Boolean = false,
    val isSimulationActive: Boolean = false,
    val changelogs: List<VersionChangelog> = DEFAULT_RELEASE_CHANGELOGS
)
