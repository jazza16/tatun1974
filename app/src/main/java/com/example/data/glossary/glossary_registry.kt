package com.example.data.glossary

/**
 * Registri terpusat Glosarium SIPAGAR KITA (74 istilah lokal, offline-first).
 * Tidak bergantung pada koneksi internet maupun Firestore.
 */
object GlossaryRegistry {

    private val entries: List<GlossaryEntry> = listOf(
        // =====================================================================
        // TEKNIS APLIKASI (14)
        // =====================================================================
        GlossaryEntry(
            id = "ACK",
            istilah = "ACK (Acknowledgment)",
            definisiSingkat = "Konfirmasi resmi bahwa petugas sudah membaca dan memahami SOP.",
            definisiPanjang = "ACK adalah tanda persetujuan elektronik yang wajib ditekan petugas sebelum menjalankan modul berisiko tinggi. Sistem mencatat NIP petugas, versi SOP, dan waktu konfirmasi sebagai bukti kepatuhan. Jika versi SOP diperbarui, petugas wajib melakukan ACK ulang.",
            contoh = "Sebelum membuka formulir TPKS/GBV, petugas menekan tombol \"Saya Sudah Membaca & Memahami\" untuk mencatat ACK.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Audit Trail Internal SIPAGAR KITA",
            terkait = listOf("AUDIT_TRAIL", "SLA", "DELEGASI_MANDAT")
        ),
        GlossaryEntry(
            id = "SLA",
            istilah = "SLA (Service Level Agreement)",
            definisiSingkat = "Batas waktu maksimal petugas merespons atau menindaklanjuti laporan bencana.",
            definisiPanjang = "SLA menetapkan tenggat layanan agar setiap laporan warga segera ditangani tanpa tertunda. Pada SIPAGAR KITA, hitung mundur SLA memantau kecepatan verifikasi Operator hingga penugasan TRC oleh Kalaksa. Jika tenggat hampir habis, sistem memicu peringatan eskalasi otomatis.",
            contoh = "Laporan banjir prioritas tinggi harus diverifikasi Operator dalam batas SLA 15 menit sejak diterima.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Standar Pelayanan Minimal Kebencanaan BPBD",
            terkait = listOf("ACK", "MANDAT_DELEGASI", "DELEGASI_MANDAT", "PUSDALOPS")
        ),
        GlossaryEntry(
            id = "DELEGASI_MANDAT",
            istilah = "Delegasi Mandat",
            definisiSingkat = "Pelimpahan wewenang resmi sementara kepada pejabat penerima mandat saat Kalaksa berhalangan.",
            definisiPanjang = "Delegasi Mandat adalah mekanisme keberlanjutan komando agar layanan darurat tidak terhenti saat pimpinan utama berhalangan hadir atau menjalankan tugas lain. Melalui pelimpahan wewenang tertulis, tugas strategis seperti penerbitan SPT atau persetujuan kritis dijalankan sementara oleh pejabat penerima mandat yang ditunjuk. Setiap tindakan Delegasi Mandat tetap tercatat transparan bersama identitas asli dalam Audit Trail.",
            contoh = "Saat Kalaksa bertugas di luar daerah, Sekretaris BPBD menjalankan peran penerima Delegasi Mandat untuk menyetujui SPT darurat.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Mekanisme Delegasi Wewenang SIPAGAR KITA",
            terkait = listOf("MANDAT_DELEGASI", "SLA", "SPT", "AUDIT_TRAIL")
        ),
        GlossaryEntry(
            id = "MANDAT_DELEGASI",
            istilah = "Mandat Delegasi",
            definisiSingkat = "Pelimpahan wewenang resmi secara terbatas waktu dari pimpinan ke petugas.",
            definisiPanjang = "Mandat Delegasi memberikan izin sistem sementara kepada pejabat pengganti untuk menjalankan tugas pimpinan selama kondisi tertentu. Setiap mandat mencantumkan pemberi mandat, penerima, ruang lingkup tugas, serta masa berlaku. Setelah masa berlaku berakhir, hak akses kembali otomatis ke kondisi semula.",
            contoh = "Kalaksa menerbitkan Mandat Delegasi selama 48 jam kepada Kabid Kedaruratan saat tanggap darurat banjir.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Tata Naskah Dinas & SOP Eskalasi BPBD",
            terkait = listOf("DELEGASI_MANDAT", "SLA", "RBAC", "SPT")
        ),
        GlossaryEntry(
            id = "MESH_OFFLINE",
            istilah = "Mesh Offline",
            definisiSingkat = "Jaringan antar-ponsel tanpa internet menggunakan Bluetooth atau Wi-Fi Direct.",
            definisiPanjang = "Mesh Offline adalah fitur komunikasi taktis pada SIPAGAR KITA yang menghubungkan perangkat petugas secara langsung saat sinyal seluler lumpuh total. Melalui mekanisme Store-and-Forward, setiap ponsel dapat menyimpan lalu meneruskan pesan darurat dan laporan singkat ke perangkat TRC lain di sekitarnya. Begitu salah satu perangkat kembali memperoleh sinyal internet, seluruh antrean berstatus Pending Relay otomatis disinkronkan ke Pusdalops.",
            contoh = "Pada modul Tactical Mesh, tim TRC di desa terisolasi longsor mengirim titik koordinat korban ke posko kecamatan tanpa paket data seluler.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Arsitektur Komunikasi Taktis Offline-First SIPAGAR KITA",
            terkait = listOf("STORE_AND_FORWARD", "PENDING_RELAY", "OFFLINE_FIRST", "SYNC", "TRC", "MESH_CHAT_TRC")
        ),
        GlossaryEntry(
            id = "MESH_CHAT_TRC",
            istilah = "Mesh Chat TRC",
            definisiSingkat = "Obrolan teks offline antar-petugas TRC di jaringan Mesh dengan sinkronisasi otomatis ke cloud.",
            definisiPanjang = "Mesh Chat TRC adalah fitur pesan teks bergaya percakapan (channel GENERAL) pada tab Chat di modul Tactical Offline Mesh TRC (Room v43). Pesan disimpan lokal terlebih dahulu, diteruskan antar-perangkat melalui mekanisme multi-hop hingga 5 hop dengan pencegahan duplikasi, serta dilengkapi fitur balas, salin teks, indikator status kirim, dan badge pesan belum dibaca. Setiap aktivitas kirim, buka, dan terima tercatat pada Audit Trail, pesan lama dibersihkan otomatis setelah 30 hari, dan antrean PENDING_RELAY disinkronkan ke Firestore mesh_chat_messages saat internet tersedia.",
            contoh = "Saat jaringan seluler terputus akibat longsor, petugas TRC membuka tab Chat pada Mesh Offline untuk membalas koordinasi tim sebelah tanpa paket data.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Komunikasi Taktis Offline-First & Room v43 SIPAGAR KITA",
            terkait = listOf("MESH_OFFLINE", "STORE_AND_FORWARD", "PENDING_RELAY", "AUDIT_TRAIL", "SYNC", "TRC")
        ),
        GlossaryEntry(
            id = "STORE_AND_FORWARD",
            istilah = "Store-and-Forward",
            definisiSingkat = "Simpan data sementara di ponsel lalu kirim otomatis saat sinyal kembali.",
            definisiPanjang = "Store-and-Forward adalah teknik penyimpanan pesan atau laporan di memori lokal sebelum jaringan tersedia. Data yang tersimpan diberi penanda antrean agar tidak hilang meski aplikasi ditutup atau ponsel di-restart. Begitu perangkat menemukan jalur internet atau node Mesh, sistem meneruskannya otomatis ke tujuan.",
            contoh = "Foto jalan putus disimpan di antrean lokal pukul 08.00 dan terkirim otomatis pukul 11.30 saat tim turun ke kota.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.MASYARAKAT),
            acuan = "Arsitektur Offline-First SIPAGAR KITA",
            terkait = listOf("PENDING_RELAY", "MESH_OFFLINE", "SYNC", "OFFLINE_FIRST")
        ),
        GlossaryEntry(
            id = "PENDING_RELAY",
            istilah = "Pending Relay",
            definisiSingkat = "Status data yang sudah tersimpan lokal tetapi menunggu terkirim ke server.",
            definisiPanjang = "Di SIPAGAR KITA, Pending Relay menandakan laporan warga, arsip surat, atau log petugas sudah aman tersimpan di basis data lokal (Room) tetapi belum terkirim ke server pusat. Saat perangkat kembali terhubung ke internet atau node Mesh Offline, sistem otomatis melanjutkan proses sinkronisasi hingga status berubah tersinkron.",
            contoh = "Laporan warga dari desa tanpa sinyal tampil berlabel Pending Relay hingga jaringan seluler pulih.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS),
            acuan = "Status Antrean Sinkronisasi Lokal",
            terkait = listOf("STORE_AND_FORWARD", "SYNC", "OFFLINE_FIRST", "MESH_OFFLINE")
        ),
        GlossaryEntry(
            id = "SYNC",
            istilah = "Sync (Sinkronisasi)",
            definisiSingkat = "Proses menyamakan data lokal di ponsel dengan data terbaru di server.",
            definisiPanjang = "Sync pada SIPAGAR KITA menyelaraskan laporan lapangan, stok logistik, dan catatan petugas di perangkat dengan basis data pusat BPBD melalui penggabungan aman agar data offline tidak menimpa catatan resmi. Proses ini berjalan otomatis saat sinyal stabil atau dapat dipicu manual oleh Operator maupun TRC.",
            contoh = "Operator menekan tombol Sync untuk mengunduh pembaruan stok gudang dan mengirim antrean arsip surat.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.MASYARAKAT),
            acuan = "Protokol Sinkronisasi Firestore & Room",
            terkait = listOf("PENDING_RELAY", "OFFLINE_FIRST", "SSOT", "STORE_AND_FORWARD")
        ),
        GlossaryEntry(
            id = "AUDIT_TRAIL",
            istilah = "Audit Trail",
            definisiSingkat = "Catatan riwayat aktivitas yang tidak bisa diubah untuk akuntabilitas dan pemeriksaan.",
            definisiPanjang = "Audit Trail di SIPAGAR KITA merekam secara permanen (immutable) siapa melakukan tindakan apa, kapan waktunya, dan pada modul mana aktivitas itu terjadi. Riwayat ini tidak dapat dihapus sembarangan sehingga menjadi bukti sah untuk pengawasan internal, verifikasi hoaks, dan pemeriksaan inspektorat.",
            contoh = "Setiap pembukaan SOP, ACK petugas, dan keputusan verifikasi hoaks tersimpan permanen di Audit Trail.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Standar Akuntabilitas SPBE & Pengawasan Internal",
            terkait = listOf("ACK", "PROOF_OF_WORK", "TTE", "HOAX")
        ),
        GlossaryEntry(
            id = "TRIASE_4_WARNA",
            istilah = "Triase 4 Warna",
            definisiSingkat = "Pemilahan prioritas korban berdasarkan kegawatan: merah, kuning, hijau, dan hitam.",
            definisiPanjang = "Triase 4 Warna membantu petugas medis dan TRC menetapkan urutan pertolongan saat jumlah korban melampaui kapasitas awal posko. Label Merah menandakan gawat darurat mengancam nyawa (tangani segera), Kuning serius tetapi stabil sementara, Hijau luka ringan, dan Hitam meninggal dunia atau peluang hidup tidak memungkinkan. Di SIPAGAR KITA, klasifikasi ini dicatat terstruktur pada modul Kesehatan/KLB dan Kaji Cepat agar ambulans dan rujukan RSUD tidak salah prioritas.",
            contoh = "Saat kecelakaan massal atau gempa, petugas mencatat 2 korban label Merah pada panel Kesehatan Posko agar dievakuasi ambulans lebih dulu dibanding korban luka lecet berlabel Hijau.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Pedoman Medis Kegawatdaruratan Kemenkes & START Triage",
            terkait = listOf("KESEHATAN_KLB", "KAJI_CEPAT", "DVI", "PFA", "TRC")
        ),
        GlossaryEntry(
            id = "KAJI_CEPAT",
            istilah = "Kaji Cepat",
            definisiSingkat = "Penilaian awal kondisi bencana, korban, kerusakan, dan kebutuhan mendesak di lapangan.",
            definisiPanjang = "Kaji Cepat adalah pengumpulan data lapangan segera setelah bencana terjadi untuk memberi gambaran faktual bagi pimpinan dalam menetapkan status darurat. Pada SIPAGAR KITA, modul Kaji Cepat menyimpan jumlah korban, pengungsi, akses jalan, foto ber-watermark GPS, serta kebutuhan logistik mendesak secara offline-first. Laporan tersebut menjadi dasar penerbitan bantuan cepat, koordinasi lintas OPD, dan penyusunan DALA lanjutan.",
            contoh = "Dalam 2 jam pertama pascabanjir, TRC mengirim formulir Kaji Cepat beserta koordinat GPS dan foto jembatan putus agar Posko segera mengirim perahu dan logistik.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Perka BNPB No. 24 Tahun 2010 tentang Pedoman Penyusunan Rencana Operasi Darurat Bencana",
            terkait = listOf("TRC", "TANGGAP_DARURAT", "DALA", "JITUPASNA", "GPS", "WATERMARK")
        ),
        GlossaryEntry(
            id = "PROOF_OF_WORK",
            istilah = "Proof of Work",
            definisiSingkat = "Bukti foto, waktu, dan koordinat GPS bahwa tugas lapangan benar terlaksana.",
            definisiPanjang = "Proof of Work pada SIPAGAR KITA mewajibkan dokumentasi foto ber-watermark tanggal dan koordinat GPS saat petugas menyelesaikan tugas distribusi atau kaji cepat. Bukti digital ini melindungi petugas dari tudingan laporan fiktif sekaligus memperkuat akuntabilitas penyaluran bantuan publik.",
            contoh = "Relawan mengunggah foto serah terima paket logistik ber-watermark lokasi sebagai Proof of Work.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "SOP Pelaporan Lapangan BPBD",
            terkait = listOf("WATERMARK", "GPS", "AUDIT_TRAIL", "SPT")
        ),
        GlossaryEntry(
            id = "EWS",
            istilah = "EWS (Early Warning System)",
            definisiSingkat = "Sistem peringatan dini untuk memberi tahu masyarakat sebelum bencana terjadi.",
            definisiPanjang = "EWS memantau indikator bahaya seperti curah hujan tinggi, debit sungai, atau aktivitas gempa untuk memprediksi potensi bencana. Ketika ambang batas terlampaui, sistem mengirim peringatan cepat melalui sirine, radio, atau notifikasi aplikasi. Peringatan dini memberi waktu berharga bagi warga untuk mengevakuasi diri lebih awal.",
            contoh = "Sensor tinggi muka air sungai memicu peringatan siaga banjir lewat EWS kepada warga bantaran.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            terkait = listOf("KESIAPSIAGAAN", "MITIGASI", "PUSDALOPS", "KRB")
        ),
        GlossaryEntry(
            id = "TTE",
            istilah = "TTE (Tanda Tangan Elektronik)",
            definisiSingkat = "Tanda tangan digital sah dengan kode QR untuk verifikasi keaslian dokumen.",
            definisiPanjang = "TTE digunakan untuk mengesahkan dokumen resmi seperti SPT, laporan situasi, Laporan Harian Pusdalops (Blok Operator Halaman 1 & Blok Supervisor Halaman 2), dan surat keputusan tanpa harus mencetak kertas. Keaslian dokumen dapat diperiksa siapa saja melalui pemindaian kode QR verifikasi publik. Setiap dokumen ber-TTE juga tercatat dalam riwayat Audit Trail sehingga sulit dipalsukan.",
            contoh = "Operator mengajukan QR TTE pada Laporan Harian Pusdalops lalu Supervisor menandatangani blok Supervisor sebelum dokumen terverifikasi publik.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU ITE & Perka BNPB No. 15 Tahun 2012 Lampiran III",
            terkait = listOf("SPT", "AUDIT_TRAIL", "WATERMARK", "OPERATOR_PUSDALOPS", "SUPERVISOR_PUSDALOPS")
        ),
        GlossaryEntry(
            id = "LOG_BOOK_BENCANA",
            istilah = "Log Book Bencana",
            definisiSingkat = "Buku catatan kronologis 24/7 seluruh pantauan bencana, cuaca, media, dan komunikasi Pusdalops.",
            definisiPanjang = "Log Book Bencana (Lampiran I Perka BNPB No. 15/2012) adalah catatan harian wajib Operator Pusdalops untuk merekam waktu kejadian, lokasi, dampak korban dan kerusakan 15 jenis objek, sumber informasi (BMKG, PVMBG, InaTEWS, LAPAN, media, laporan warga), serta nama petugas piket. Catatan Log Book menjadi bahan utama penyusunan SMS Berita, Laporan Harian, dan Laporan Khusus.",
            contoh = "Operator mencatat informasi gempa BMKG dan hasil telepon konfirmasi Kades ke Log Book sebelum menyusun Laporan Harian.",
            kategori = GlossaryKategori.TEKNIS,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Perka BNPB No. 15 Tahun 2012 Bab II.C.4 & Lampiran I",
            terkait = listOf("PUSDALOPS", "OPERATOR_PUSDALOPS", "LAPORAN_KHUSUS", "PERKA_BNPB_15_2012")
        ),

        // =====================================================================
        // KEBENCANAAN (19)
        // =====================================================================
        GlossaryEntry(
            id = "BENCANA",
            istilah = "Bencana",
            definisiSingkat = "Peristiwa yang mengganggu kehidupan, mengancam nyawa, dan merusak harta benda.",
            definisiPanjang = "Bencana adalah peristiwa alam, non-alam, atau ulah manusia yang melampaui kemampuan warga setempat untuk mengatasinya sehingga menimbulkan korban, kerusakan, dan gangguan layanan. SIPAGAR KITA memantau dan mengelola siklus penanganan bencana secara terpadu mulai dari mitigasi, tanggap darurat, hingga pemulihan.",
            contoh = "Banjir bandang, tanah longsor, gempa bumi, dan kebakaran hutan termasuk kategori bencana alam.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 Pasal 1",
            terkait = listOf("MITIGASI", "KESIAPSIAGAAN", "TANGGAP_DARURAT", "PEMULIHAN")
        ),
        GlossaryEntry(
            id = "MITIGASI",
            istilah = "Mitigasi",
            definisiSingkat = "Upaya jangka panjang untuk mengurangi risiko dan dampak buruk bencana.",
            definisiPanjang = "Mitigasi mencakup langkah fisik (seperti tanggul dan jalur evakuasi) maupun non-fisik (edukasi risiko serta tata ruang aman) jauh sebelum bencana terjadi. Di SIPAGAR KITA, pemetaan KRB dan materi panduan evakuasi offline membantu BPBD serta masyarakat merencanakan mitigasi berbasis data risiko lokal.",
            contoh = "Penanaman mangrove di pesisir Mukomuko menjadi bentuk mitigasi terhadap abrasi dan gelombang tinggi.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 Pasal 1 angka 9",
            terkait = listOf("KESIAPSIAGAAN", "KRB", "EWS", "BENCANA")
        ),
        GlossaryEntry(
            id = "KESIAPSIAGAAN",
            istilah = "Kesiapsiagaan",
            definisiSingkat = "Persiapan terencana agar petugas dan warga siap menghadapi bencana mendadak.",
            definisiPanjang = "Kesiapsiagaan meliputi simulasi evakuasi, penyiapan peralatan komunikasi, pengujian EWS, dan pemetaan titik kumpul sebelum ancaman datang. Fitur SOP offline, daftar kontak darurat, dan Glosarium SIPAGAR KITA mendukung kesiapsiagaan petugas maupun warga kapan saja.",
            contoh = "BPBD rutin mengadakan simulasi evakuasi gempa bersama sekolah dan pemerintah desa pesisir.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 Pasal 1 angka 7",
            terkait = listOf("MITIGASI", "EWS", "POSKO", "TRC")
        ),
        GlossaryEntry(
            id = "TANGGAP_DARURAT",
            istilah = "Tanggap Darurat",
            definisiSingkat = "Tindakan cepat saat bencana untuk menyelamatkan nyawa dan memenuhi kebutuhan dasar.",
            definisiPanjang = "Tanggap Darurat adalah fase penyelamatan segera setelah bencana ditetapkan kepala daerah, mencakup evakuasi korban, perlindungan kelompok rentan, pangan, dan air bersih. Di SIPAGAR KITA, fase ini mengaktifkan pemantauan SLA cepat, Kaji Cepat TRC, serta koordinasi Posko lintas OPD.",
            contoh = "Pembukaan dapur umum, pendirian tenda pengungsi, dan operasi SAR berlangsung selama masa Tanggap Darurat.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 Pasal 1 angka 10",
            terkait = listOf("KAJI_CEPAT", "POSKO", "TRANSISI_DARURAT", "SKPDB")
        ),
        GlossaryEntry(
            id = "TRANSISI_DARURAT",
            istilah = "Transisi Darurat",
            definisiSingkat = "Masa peralihan dari tanggap darurat menuju pemulihan kehidupan normal warga.",
            definisiPanjang = "Transisi Darurat ke Pemulihan berlangsung setelah fase penyelamatan akut mereda namun warga belum sepenuhnya pulih secara sosial maupun hunian. Melalui SIPAGAR KITA, petugas memantau pemindahan ke Huntara, kelanjutan layanan WASH, serta penyusunan data awal DALA dan JITUPASNA.",
            contoh = "Pemindahan pengungsi dari tenda darurat ke Huntara dilakukan pada masa Transisi Darurat.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Perka BNPB tentang Status Keadaan Darurat",
            terkait = listOf("TANGGAP_DARURAT", "PEMULIHAN", "HUNTARA", "JITUPASNA")
        ),
        GlossaryEntry(
            id = "PEMULIHAN",
            istilah = "Pemulihan",
            definisiSingkat = "Tahap memperbaiki kerusakan agar kehidupan masyarakat kembali pulih dan lebih tangguh.",
            definisiPanjang = "Pemulihan mencakup rehabilitasi dan rekonstruksi sosial, ekonomi, serta infrastruktur dengan prinsip membangun kembali lebih baik dan lebih aman (Build Back Better). Pada SIPAGAR KITA, progres pemulihan dan dokumen R3P dipantau bersama lintas OPD agar transparan dan tepat sasaran.",
            contoh = "Pembangunan kembali jembatan desa dengan pondasi tahan banjir merupakan bagian dari tahap Pemulihan.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 Pasal 57–59",
            terkait = listOf("TRANSISI_DARURAT", "HUNTAP", "R3P", "DALA")
        ),
        GlossaryEntry(
            id = "PENGUNGSI",
            istilah = "Pengungsi",
            definisiSingkat = "Warga yang terpaksa meninggalkan rumah akibat bencana menuju tempat lebih aman.",
            definisiPanjang = "Pengungsi adalah penduduk terdampak yang tinggal sementara di pos pengungsian, Huntara, atau rumah kerabat dan berhak atas pangan, air bersih, serta keamanan. Di SIPAGAR KITA, pendataan pengungsi dipilah berdasarkan usia, jenis kelamin, dan kerentanan agar distribusi bantuan adil dan terukur.",
            contoh = "Sebanyak 120 kepala keluarga tercatat sebagai pengungsi sementara di gedung balai desa.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 Pasal 55",
            terkait = listOf("KELOMPOK_RENTAN", "HUNTARA", "POSKO", "RFL")
        ),
        GlossaryEntry(
            id = "KELOMPOK_RENTAN",
            istilah = "Kelompok Rentan",
            definisiSingkat = "Warga yang butuh prioritas perlindungan: bayi, lansia, ibu hamil, dan disabilitas.",
            definisiPanjang = "Kelompok Rentan meliputi bayi, anak-anak, ibu hamil atau menyusui, lansia, serta penyandang disabilitas yang memiliki risiko lebih tinggi saat terjadi bencana. Modul prioritas evakuasi dan perlindungan GEDSI di SIPAGAR KITA memastikan kelompok ini didahulukan dan mendapat layanan ramah di posko.",
            contoh = "Tim evakuasi menyiapkan jalur landai dan kursi roda untuk memprioritaskan lansia dan penyandang disabilitas.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 Pasal 55 ayat (2)",
            terkait = listOf("GEDSI", "PENGUNGSI", "GBV", "SPHERE_STANDARDS")
        ),
        GlossaryEntry(
            id = "POSKO",
            istilah = "Posko (Pos Komando)",
            definisiSingkat = "Pusat kendali operasi, data, dan koordinasi bantuan di lokasi bencana.",
            definisiPanjang = "Posko adalah titik komando resmi tempat BPBD, TNI, Polri, OPD, dan relawan memusatkan operasi, logistik, serta informasi lapangan agar tidak tumpang tindih. SIPAGAR KITA mendukung pengelolaan data Posko mulai dari dapur umum/WASH, kesehatan/KLB, hingga penerimaan laporan warga.",
            contoh = "Posko Utama didirikan di kantor kecamatan terdekat agar koordinasi BPBD, TNI, Polri, dan OPD berjalan terpusat.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Perka BNPB No. 3 Tahun 2016",
            terkait = listOf("SKPDB", "ICS", "PUSDALOPS", "TANGGAP_DARURAT")
        ),
        GlossaryEntry(
            id = "HUNTARA",
            istilah = "Huntara (Hunian Sementara)",
            definisiSingkat = "Tempat tinggal sementara yang layak bagi warga selama rumah asli diperbaiki.",
            definisiPanjang = "Huntara menggantikan tenda darurat ketika masa pemulihan berlangsung berbulan-bulan, dilengkapi air bersih, sanitasi terpisah, dan ruang aman bagi perempuan serta anak. Di SIPAGAR KITA, modul Huntara & GEDSI membantu petugas memantau kelayakan fasilitas dan perlindungan penghuni.",
            contoh = "Keluarga korban longsor menempati Huntara selama 6 bulan sembari menunggu pembangunan Huntap.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Pedoman Penyelenggaraan Hunian Pascabencana BNPB",
            terkait = listOf("HUNTAP", "GEDSI", "WASH", "TRANSISI_DARURAT")
        ),
        GlossaryEntry(
            id = "HUNTAP",
            istilah = "Huntap (Hunian Tetap)",
            definisiSingkat = "Rumah permanen pengganti di lokasi aman bagi penyintas yang kehilangan rumah.",
            definisiPanjang = "Huntap adalah hunian permanen tahan bencana di lahan aman bagi penyintas yang rumahnya rusak berat atau berada di zona risiko tinggi berdasarkan KRB. Pada SIPAGAR KITA, pendataan relokasi dan perkembangan pembangunan Huntap dipantau sebagai bagian dari tahap rehabilitasi serta dokumen R3P.",
            contoh = "Warga di zona rawan abrasi direlokasi ke kawasan Huntap yang dibangun di dataran aman.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Pedoman Rehabilitasi & Rekonstruksi BNPB",
            terkait = listOf("HUNTARA", "PEMULIHAN", "R3P", "KRB")
        ),
        GlossaryEntry(
            id = "DALA",
            istilah = "DALA (Damage and Loss Assessment)",
            definisiSingkat = "Metode menghitung nilai kerusakan fisik dan kerugian ekonomi akibat bencana.",
            definisiPanjang = "DALA memisahkan pencatatan antara kerusakan (aset fisik yang rusak seperti rumah, sekolah, atau jalan) dan kerugian (pendapatan yang hilang serta biaya tambahan selama masa pemulihan). Di SIPAGAR KITA, perhitungan DALA terhubung dengan proses pelaporan pascabencana dan ekspor PDF resmi untuk memudahkan verifikasi lintas OPD. Angka yang terdokumentasi rapi menjadi dasar objektif penyusunan JITUPASNA, dokumen R3P, serta pengajuan anggaran rehabilitasi dan rekonstruksi.",
            contoh = "Tim Rehabilitasi mengekspor laporan PDF DALA yang memuat estimasi nilai kerusakan gedung sekolah rusak berat serta biaya tambahan belajar darurat.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Perka BNPB No. 15 Tahun 2011 & Pedoman JITUPASNA BNPB",
            terkait = listOf("JITUPASNA", "R3P", "PEMULIHAN", "KAJI_CEPAT", "OPD")
        ),
        GlossaryEntry(
            id = "JITUPASNA",
            istilah = "JITUPASNA",
            definisiSingkat = "Pengkajian kebutuhan pascabencana untuk merencanakan anggaran pemulihan secara akurat.",
            definisiPanjang = "JITUPASNA (Pengkajian Kebutuhan Pascabencana) menilai kerusakan fisik, kerugian ekonomi, gangguan layanan, serta risiko masa depan pascabencana. Di SIPAGAR KITA, data DALA dan Kaji Cepat menjadi masukan awal penyusunan JITUPASNA lintas OPD sebelum dituangkan ke dokumen R3P.",
            contoh = "BPBD bersama Dinas PUPR dan Pertanian melaksanakan JITUPASNA dua minggu setelah banjir besar surut.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Perka BNPB No. 15 Tahun 2011",
            terkait = listOf("DALA", "R3P", "PEMULIHAN", "OPD")
        ),
        GlossaryEntry(
            id = "R3P",
            istilah = "R3P",
            definisiSingkat = "Dokumen rencana aksi resmi rehabilitasi dan rekonstruksi wilayah pascabencana.",
            definisiPanjang = "R3P (Rencana Rehabilitasi dan Rekonstruksi Pascabencana) memuat program prioritas, penanggung jawab OPD, jadwal pelaksanaan, dan kebutuhan anggaran pemulihan daerah. Pada SIPAGAR KITA, realisasi kegiatan rehabilitasi serta pembangunan Huntap dipantau merujuk pada dokumen R3P hasil JITUPASNA.",
            contoh = "Perbaikan irigasi dan pembangunan Huntap masuk dalam dokumen R3P Kabupaten Mukomuko.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Perka BNPB No. 15 Tahun 2011",
            terkait = listOf("JITUPASNA", "DALA", "PEMULIHAN", "HUNTAP")
        ),
        GlossaryEntry(
            id = "RPB",
            istilah = "RPB (Rencana Penanggulangan Bencana)",
            definisiSingkat = "Dokumen perencanaan daerah 5 tahunan untuk pengurangan risiko dan kesiapsiagaan bencana.",
            definisiPanjang = "RPB merangkum arah kebijakan, program prioritas, dan pembagian peran lintas OPD dalam menurunkan risiko bencana berdasarkan hasil KRB. Di SIPAGAR KITA, referensi RPB Kabupaten Mukomuko 2025 membantu pimpinan menyelaraskan kegiatan mitigasi, kesiapsiagaan, serta anggaran daerah.",
            contoh = "Program penguatan tanggul dan edukasi desa pesisir disusun mengacu pada dokumen RPB Kabupaten Mukomuko.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 Pasal 36 & PP No. 21 Tahun 2008",
            terkait = listOf("KRB", "MITIGASI", "KESIAPSIAGAAN", "BPBD", "OPD")
        ),
        GlossaryEntry(
            id = "DESTANA",
            istilah = "Destana (Desa Tangguh Bencana)",
            definisiSingkat = "Desa atau kelurahan yang mampu mengenali ancaman dan pulih mandiri pascabencana.",
            definisiPanjang = "Destana merupakan program pemberdayaan masyarakat tingkat desa agar warga memiliki peta risiko, jalur evakuasi, relawan lokal, dan sistem peringatan dini sendiri. Melalui SIPAGAR KITA, laporan warga maupun Pemdes dari wilayah Destana mempermudah cross-check cepat dengan Pusdalops BPBD.",
            contoh = "Desa pesisir berstatus Destana menyiapkan tim siaga desa dan titik kumpul tinggi untuk evakuasi tsunami.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Perka BNPB No. 1 Tahun 2012 tentang Pedoman Umum Desa/Kelurahan Tangguh Bencana",
            terkait = listOf("KESIAPSIAGAAN", "MITIGASI", "KRB", "KSB", "BPBD")
        ),
        GlossaryEntry(
            id = "SPAB",
            istilah = "SPAB (Satuan Pendidikan Aman Bencana)",
            definisiSingkat = "Program sekolah dan madrasah yang siap melindungi siswa saat bencana terjadi.",
            definisiPanjang = "SPAB memastikan lingkungan belajar memiliki sarana aman bencana, prosedur evakuasi rutin, serta kurikulum literasi risiko bagi guru dan peserta didik. Di SIPAGAR KITA, panduan evakuasi offline dan Glosarium dapat dimanfaatkan oleh guru serta siswa saat simulasi kesiapsiagaan sekolah.",
            contoh = "SD di zona rawan gempa menjalankan latihan Drop, Cover, and Hold On sebagai bagian dari program SPAB.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Permendikbud No. 33 Tahun 2019 tentang Penyelenggaraan Program SPAB",
            terkait = listOf("KESIAPSIAGAAN", "MITIGASI", "KELOMPOK_RENTAN", "DESTANA")
        ),
        GlossaryEntry(
            id = "KSB",
            istilah = "KSB (Kampung Siaga Bencana)",
            definisiSingkat = "Wadah siaga masyarakat berbasis desa untuk evakuasi, dapur umum, dan logistik awal.",
            definisiPanjang = "KSB dibentuk bersama Dinas Sosial dan pemerintah daerah untuk melatih relawan kampung dalam mendirikan tenda, dapur umum, serta perlindungan awal bagi warga terdampak. Pada SIPAGAR KITA, jaringan KSB bersinergi dengan Posko dan TRC BPBD sebagai ujung tombak respons pertama di desa.",
            contoh = "Relawan KSB menyiapkan lumbung sosial dan dapur darurat saat akses jalan menuju desa terputus banjir.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Permensos No. 128 Tahun 2011 tentang Kampung Siaga Bencana",
            terkait = listOf("DESTANA", "KESIAPSIAGAAN", "POSKO", "TRC", "OPD")
        ),
        GlossaryEntry(
            id = "KRB",
            istilah = "KRB (Kajian Risiko Bencana)",
            definisiSingkat = "Peta dan analisis tingkat bahaya, kerentanan, serta kapasitas wilayah rawan bencana.",
            definisiPanjang = "KRB memetakan wilayah rawan banjir, tanah longsor, gempa bumi, abrasi, dan kebakaran beserta perkiraan jumlah jiwa serta aset yang terancam. Pada SIPAGAR KITA, referensi KRB Kabupaten Mukomuko 2026 membantu petugas memprioritaskan mitigasi, kesiapsiagaan, dan titik penempatan EWS di zona risiko tinggi. Informasi ini juga memudahkan masyarakat mengenali potensi bahaya di sekitar tempat tinggalnya sejak dini.",
            contoh = "Saat musim hujan ekstrem, Pusdalops memeriksa bagian KRB Kabupaten Mukomuko 2026 untuk mengidentifikasi kecamatan berisiko tinggi banjir dan abrasi pantai.",
            kategori = GlossaryKategori.KEBENCANAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Perka BNPB No. 2 Tahun 2012 tentang Pedoman Umum Pengkajian Risiko Bencana",
            terkait = listOf("MITIGASI", "KESIAPSIAGAAN", "EWS", "BPBD", "HUNTAP")
        ),

        // =====================================================================
        // INSTANSI & PERAN (11)
        // =====================================================================
        GlossaryEntry(
            id = "BNPB",
            istilah = "BNPB",
            definisiSingkat = "Badan Nasional Penanggulangan Bencana, lembaga pusat koordinator bencana Indonesia.",
            definisiPanjang = "BNPB adalah lembaga pemerintah non-kementerian yang menetapkan pedoman teknis, standar logistik, serta menyalurkan dukungan ketika kapasitas daerah terlampaui. Seluruh acuan SKPDB, KRB, Kaji Cepat, dan JITUPASNA pada SIPAGAR KITA merujuk pada regulasi resmi BNPB.",
            contoh = "Saat skala bencana melampaui kapasitas daerah, BNPB mengirimkan bantuan logistik dan tim pendamping.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 Pasal 10",
            terkait = listOf("BPBD", "PERKA_BNPB_3_2016", "PUSDALOPS")
        ),
        GlossaryEntry(
            id = "BPBD",
            istilah = "BPBD",
            definisiSingkat = "Badan Penanggulangan Bencana Daerah yang mengoordinasikan bencana di tingkat daerah.",
            definisiPanjang = "BPBD adalah perangkat daerah yang bertugas melaksanakan penanggulangan bencana di tingkat provinsi maupun kabupaten/kota, termasuk Kabupaten Mukomuko. Peran BPBD mencakup pencegahan, kesiapsiagaan, tanggap darurat, hingga koordinasi rehabilitasi pascabencana. SIPAGAR KITA adalah sistem operasional milik BPBD Kabupaten Mukomuko.",
            contoh = "BPBD mengoordinasikan TRC, OPD, dan relawan saat banjir melanda wilayah kecamatan.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 Pasal 18",
            terkait = listOf("BNPB", "PUSDALOPS", "TRC", "OPD")
        ),
        GlossaryEntry(
            id = "PUSDALOPS",
            istilah = "Pusdalops",
            definisiSingkat = "Pusat Pengendalian Operasi Penanggulangan Bencana BPBD yang beroperasi 24/7.",
            definisiPanjang = "Pusdalops-PB (Pusat Pengendalian Operasi Penanggulangan Bencana) bertanggung jawab langsung kepada Kepala Pelaksana BPBD (Perka BNPB No. 15/2012). Strukturnya terdiri atas Pengawas, Manajer Pusdalops-PB, Unit Administrasi (Koord. Administrasi, keuangan, sarpras, dokumentasi), dan Unit Teknis (Supervisor + 4 Operator per regu: 1 radio komunikasi, 1 operasi/perawatan TI, 2 database/pelaporan). Sistem piket berjalan 3 shift normal (08.00–16.00, 16.00–24.00, 24.00–08.00) atau 2 shift saat tanggap darurat (08.00–20.00, 20.00–08.00), menghasilkan Log Book, SMS Berita, Laporan Harian (Operator + Supervisor), dan Laporan Khusus sebagai SSOT daerah.",
            contoh = "Saat laporan banjir masuk, Operator Pusdalops mencatat ke Log Book, melakukan cross-check ke Kades setempat, menyiapkan Laporan Harian ber-TTE Operator, lalu diperiksa Supervisor untuk diteruskan ke Manajer dan Kalaksa BPBD.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Perka BNPB No. 15 Tahun 2012 tentang Pedoman Pusdalops-PB",
            terkait = listOf("BPBD", "OPERATOR_PUSDALOPS", "SUPERVISOR_PUSDALOPS", "LOG_BOOK_BENCANA", "PERKA_BNPB_15_2012", "SLA", "HOAX", "SSOT", "POSKO", "EWS")
        ),
        GlossaryEntry(
            id = "OPERATOR_PUSDALOPS",
            istilah = "Operator Pusdalops-PB",
            definisiSingkat = "Personil inti piket 24/7 Pusdalops yang memantau, memverifikasi, mengolah data/peta, dan menyiapkan laporan serta pengajuan TTE.",
            definisiPanjang = "Sesuai Perka BNPB No. 15/2012 Bab I.D.26 & Bab II.C.4, Operator Pusdalops adalah personil berkeahlian TI/TIK, radio komunikasi, pemetaan, dan database dalam regu piket (4 Operator/regu: 1 radio, 1 TI, 2 database & pelaporan). Kewenangannya meliputi: memantau BMKG/PVMBG/InaTEWS/LAPAN/media ke Log Book, berkomunikasi untuk verifikasi & cross-check data, menyiapkan berita peringatan dini & kondisi mutakhir terverifikasi, memproduksi peta tematik & database, mengatasi masalah minor TIK dan merawat sarpras, serta menyiapkan Laporan Harian (Lampiran III) dan Laporan Khusus (Lampiran IV). Di SIPAGAR KITA, pengajuan QR TTE khusus Laporan Harian Pusdalops diajukan oleh Operator Pusdalops (dan dibuka bagi Sesi Admin untuk Audit), sedangkan dokumen resmi lainnya dapat diajukan oleh akun Petugas Resmi BPBD yang berwenang.",
            contoh = "Operator Pusdalops melakukan cross-check laporan warga ke Kepala Desa, memperbarui Log Book, menyiapkan draf Laporan Harian, lalu menekan tombol Ajukan QR TTE agar diverifikasi Supervisor.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Perka BNPB No. 15 Tahun 2012 Bab I.D.26, Bab II.C.4 & Bab V.A",
            terkait = listOf("PUSDALOPS", "SUPERVISOR_PUSDALOPS", "LOG_BOOK_BENCANA", "LAPORAN_KHUSUS", "TTE", "HOAX", "PERKA_BNPB_15_2012")
        ),
        GlossaryEntry(
            id = "SUPERVISOR_PUSDALOPS",
            istilah = "Supervisor Pusdalops-PB",
            definisiSingkat = "Pimpinan teknis regu piket yang mengevaluasi Operator, menganalisa bencana, dan menandatangani Laporan Harian.",
            definisiPanjang = "Sesuai Perka BNPB No. 15/2012 Bab II.C.3 & Lampiran III (hal. 39–41), Supervisor bertugas melaksanakan program Manajer, memimpin serta memonitor dan mengevaluasi kinerja 4 Operator dalam regunya, melakukan analisa kejadian bencana, mengkoordinir serah terima piket, serta memeriksa, merangkum, menyusun, dan menandatangani Laporan Harian Pusdalops bersama Operator (dan memeriksa Laporan Khusus sebelum diteruskan ke Manajer & Kalaksa).",
            contoh = "Pada pergantian shift pukul 16.00 WIB, Supervisor memeriksa Log Book dan menandatangani blok TTE Supervisor pada Laporan Harian Pusdalops.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Perka BNPB No. 15 Tahun 2012 Bab II.C.3 & Lampiran III hal. 39–41",
            terkait = listOf("PUSDALOPS", "OPERATOR_PUSDALOPS", "LAPORAN_KHUSUS", "TTE", "PERKA_BNPB_15_2012")
        ),
        GlossaryEntry(
            id = "TRC",
            istilah = "TRC (Tim Reaksi Cepat)",
            definisiSingkat = "Tim lapangan BPBD yang bergerak pertama melakukan evakuasi dan kaji cepat.",
            definisiPanjang = "TRC terdiri atas personel terlatih yang siap diterjunkan segera setelah laporan bencana terverifikasi. Tugas utamanya melakukan pertolongan awal, pendataan korban dan kerusakan (Kaji Cepat), serta melapor kondisi terkini ke Posko. TRC dibekali peralatan penyelamatan, radio, dan akses aplikasi SIPAGAR KITA offline.",
            contoh = "Setelah SPT terbit, TRC segera menuju lokasi longsor membawa peralatan potong kayu dan perangkat kaji cepat.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Perka BNPB No. 24 Tahun 2010",
            terkait = listOf("KAJI_CEPAT", "SPT", "BPBD", "BASARNAS")
        ),
        GlossaryEntry(
            id = "BASARNAS",
            istilah = "Basarnas",
            definisiSingkat = "Badan Nasional Pencarian dan Pertolongan untuk operasi evakuasi dan SAR.",
            definisiPanjang = "Basarnas adalah lembaga khusus pemerintah yang memimpin operasi teknis pencarian, pertolongan, dan evakuasi korban hilang di air, hutan, maupun reruntuhan. Di SIPAGAR KITA, koordinasi informasi titik GPS dan status korban antara TRC BPBD dan Basarnas mempercepat penyelamatan nyawa.",
            contoh = "Tim Basarnas diterjunkan dengan perahu karet untuk mencari nelayan hilang saat cuaca ekstrem.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 29 Tahun 2014 tentang Pencarian dan Pertolongan",
            terkait = listOf("TRC", "RFL", "DVI", "TANGGAP_DARURAT")
        ),
        GlossaryEntry(
            id = "PMI",
            istilah = "PMI (Palang Merah Indonesia)",
            definisiSingkat = "Organisasi kemanusiaan mitra untuk pertolongan pertama, donor darah, dan pencarian keluarga.",
            definisiPanjang = "PMI membantu penanganan darurat melalui layanan ambulans, pertolongan pertama, distribusi air bersih, serta pemulihan hubungan keluarga (RFL). Pada SIPAGAR KITA, relawan PMI berkoordinasi erat dengan Posko BPBD dan modul RFL untuk mendampingi pengungsi dengan prinsip netralitas dan kemanusiaan.",
            contoh = "PMI mendirikan pos pertolongan pertama dan membantu melacak anggota keluarga terpisah melalui layanan RFL.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 1 Tahun 2018 tentang Kepalangmerahan",
            terkait = listOf("RFL", "PFA", "WASH", "KELOMPOK_RENTAN")
        ),
        GlossaryEntry(
            id = "ICS",
            istilah = "ICS (Incident Command System)",
            definisiSingkat = "Struktur komando standar agar banyak instansi bekerja tertib dalam satu pimpinan.",
            definisiPanjang = "ICS adalah sistem pengelolaan darurat terstandar yang mengatur pembagian peran komandan insiden, operasi, perencanaan, logistik, dan keuangan dalam satu jalur perintah. SIPAGAR KITA mengadopsi pola ICS ke dalam struktur SKPDB agar BPBD, TNI/Polri, OPD, dan relawan bekerja terpadu tanpa tumpang tindih.",
            contoh = "Seluruh bantuan alat berat dan logistik disalurkan melalui Seksi Logistik di bawah struktur ICS.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Perka BNPB No. 3 Tahun 2016",
            terkait = listOf("SKPDB", "POSKO", "PERKA_BNPB_3_2016", "OPD")
        ),
        GlossaryEntry(
            id = "SKPDB",
            istilah = "SKPDB",
            definisiSingkat = "Sistem Komando Penanganan Darurat Bencana resmi tingkat daerah dan nasional.",
            definisiPanjang = "SKPDB adalah adaptasi nasional dari ICS yang wajib diaktifkan pada status siaga maupun tanggap darurat untuk mengatur Posko dan Komandan Tanggap Darurat. Di SIPAGAR KITA, alur SPT, Mandat Delegasi, dan koordinasi lintas OPD dijalankan mengikuti tata kelola SKPDB.",
            contoh = "Setelah Bupati menetapkan status Tanggap Darurat, BPBD segera mengaktifkan struktur SKPDB.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Perka BNPB No. 3 Tahun 2016",
            terkait = listOf("ICS", "POSKO", "PERKA_BNPB_3_2016", "TANGGAP_DARURAT")
        ),
        GlossaryEntry(
            id = "OPD",
            istilah = "OPD (Organisasi Perangkat Daerah)",
            definisiSingkat = "Dinas dan badan teknis pemerintah daerah yang mendukung penanganan bencana.",
            definisiPanjang = "OPD meliputi Dinas PUPR, Kesehatan, Sosial, Pendidikan, hingga Diskominfo yang mendukung sumber daya seperti alat berat, tenaga medis, dan dapur umum. Pada SIPAGAR KITA, koordinasi lintas OPD tercatat terpusat agar penyaluran bantuan, DALA, dan pemulihan berjalan selaras.",
            contoh = "Dinas PUPR mengerahkan ekskavator membersihkan material longsor atas koordinasi BPBD.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "UU Pemerintahan Daerah & Perka BNPB No. 3 Tahun 2016",
            terkait = listOf("BPBD", "SKPDB", "JITUPASNA", "POSKO")
        ),
        GlossaryEntry(
            id = "SPT",
            istilah = "SPT (Surat Perintah Tugas)",
            definisiSingkat = "Dokumen resmi penugasan personel atau TRC untuk turun ke lokasi bencana.",
            definisiPanjang = "SPT adalah dasar hukum yang sah bagi petugas dan relawan terverifikasi saat menjalankan misi lapangan. Dokumen mencantumkan nama personel, lokasi penugasan, durasi, serta pengesahan pimpinan atau pejabat penerima Delegasi Mandat. SPT melindungi hak dan kewajiban petugas sekaligus mencegah penugasan ilegal.",
            contoh = "Kalaksa menerbitkan SPT ber-TTE kepada lima anggota TRC untuk berangkat menuju titik banjir.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Tata Naskah Dinas BPBD",
            terkait = listOf("TTE", "DELEGASI_MANDAT", "TRC", "PROOF_OF_WORK")
        ),
        GlossaryEntry(
            id = "UPTD_PPA",
            istilah = "UPTD PPA",
            definisiSingkat = "Unit layanan daerah resmi untuk perlindungan dan pendampingan perempuan serta anak korban kekerasan.",
            definisiPanjang = "UPTD PPA (Unit Pelaksana Teknis Daerah Perlindungan Perempuan dan Anak) menyediakan layanan pengaduan, pendampingan psikologis, medis, dan hukum bagi korban kekerasan. Di SIPAGAR KITA, kontak rujukan pada SOP Kanal Aman GBV/TPKS mengarahkan petugas merujuk kasus secara rahasia langsung ke UPTD PPA.",
            contoh = "Petugas posko merujuk laporan dugaan GBV secara tertutup ke UPTD PPA Kabupaten tanpa mengungkap nama korban ke publik.",
            kategori = GlossaryKategori.INSTANSI,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 12 Tahun 2022 (TPKS) & Permen PPPA No. 2 Tahun 2022",
            terkait = listOf("GBV", "TPKS", "UU_12_2022_TPKS", "DO_NO_HARM", "PFA")
        ),

        // =====================================================================
        // KEMANUSIAAN (11)
        // =====================================================================
        GlossaryEntry(
            id = "WASH",
            istilah = "WASH",
            definisiSingkat = "Layanan air bersih, sanitasi jamban, dan kebersihan diri di pengungsian.",
            definisiPanjang = "WASH (Water, Sanitation, and Hygiene) menjamin pengungsi memperoleh air minum aman, toilet bersih terpisah laki-laki dan perempuan, serta sarana cuci tangan yang layak. Pada SIPAGAR KITA, modul Dapur Umum & WASH memantau pasokan air bersih, rasio sanitasi, dan pengelolaan limbah di posko guna mencegah munculnya KLB diare maupun penyakit kulit. Seluruh indikator layanan WASH merujuk pada standar kemanusiaan minimum Sphere Standards dan prinsip inklusivitas GEDSI.",
            contoh = "Petugas Posko mencatat kapasitas tandon 5.000 liter air bersih dan ketersediaan jamban terpisah pada panel Dapur Umum & WASH agar memenuhi standar minimal 15 liter per jiwa per hari.",
            kategori = GlossaryKategori.KEMANUSIAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "The Sphere Handbook (2018) — Bab WASH & Permenkes Kesehatan Lingkungan Pengungsian",
            terkait = listOf("SPHERE_STANDARDS", "KESEHATAN_KLB", "KLB", "HUNTARA", "GEDSI")
        ),
        GlossaryEntry(
            id = "GEDSI",
            istilah = "GEDSI",
            definisiSingkat = "Pendekatan layanan yang adil bagi semua gender, penyandang disabilitas, dan kelompok rentan.",
            definisiPanjang = "GEDSI (Gender Equality, Disability, and Social Inclusion) memastikan tidak ada warga tertinggal dalam akses informasi, evakuasi, maupun bantuan bencana. Di SIPAGAR KITA, modul Huntara & GEDSI membantu petugas memantau fasilitas ramah disabilitas, ruang laktasi, dan penerangan aman perempuan di pengungsian.",
            contoh = "Posko menyediakan bilik laktasi tertutup dan jalur kursi roda sesuai prinsip GEDSI.",
            kategori = GlossaryKategori.KEMANUSIAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Pedoman Perlindungan Kelompok Rentan BNPB & Sphere Standards",
            terkait = listOf("KELOMPOK_RENTAN", "GBV", "HUNTARA", "DO_NO_HARM", "SPHERE_STANDARDS")
        ),
        GlossaryEntry(
            id = "GBV",
            istilah = "GBV (Gender-Based Violence)",
            definisiSingkat = "Kekerasan berbasis gender yang dapat meningkat risikonya di situasi pengungsian.",
            definisiPanjang = "GBV mencakup segala bentuk kekerasan fisik, psikis, seksual, atau penelantaran yang menyasar seseorang karena gendernya, terutama perempuan dan anak. Risiko GBV kerap naik saat bencana akibat kondisi pengungsian padat dan minim pengawasan. SIPAGAR KITA menyediakan kanal pelaporan aman dan rahasia sesuai SOP pelindungan korban.",
            contoh = "Pemasangan lampu di jalur menuju kamar mandi pengungsian membantu mencegah risiko GBV pada malam hari.",
            kategori = GlossaryKategori.KEMANUSIAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 12 Tahun 2022 (TPKS) & IASC GBV Guidelines",
            terkait = listOf("TPKS", "UU_12_2022", "GEDSI", "MASKING")
        ),
        GlossaryEntry(
            id = "TPKS",
            istilah = "TPKS",
            definisiSingkat = "Tindak Pidana Kekerasan Seksual yang ditangani secara rahasia dan berpihak korban.",
            definisiPanjang = "TPKS adalah segala perbuatan pelecehan atau kekerasan seksual yang diancam pidana menurut hukum Indonesia. Di SIPAGAR KITA, laporan TPKS wajib melewati gerbang SOP (ACK) dan prinsip Do No Harm dengan menjaga kerahasiaan identitas melalui Masking Data serta rujukan cepat ke UPTD PPA.",
            contoh = "Laporan dugaan TPKS di posko langsung dirujuk petugas terlatih ke UPTD PPA tanpa membeberkan nama korban.",
            kategori = GlossaryKategori.KEMANUSIAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 12 Tahun 2022 tentang TPKS",
            terkait = listOf("GBV", "UU_12_2022_TPKS", "UPTD_PPA", "DO_NO_HARM", "MASKING")
        ),
        GlossaryEntry(
            id = "RFL",
            istilah = "RFL (Restoring Family Links)",
            definisiSingkat = "Layanan melacak dan menyatukan kembali anggota keluarga yang terpisah bencana.",
            definisiPanjang = "RFL adalah layanan kemanusiaan untuk mendata, melacak, dan mempertemukan kembali keluarga yang terpisah selama evakuasi atau pengungsian darurat. Pada SIPAGAR KITA, modul RFL/DVI membantu petugas mencatat ciri korban hilang dan kontak keluarga secara terstruktur sekaligus melindungi data sensitif anak dengan prinsip Masking Data. Koordinasi layanan ini dilakukan bersama PMI, Dinas Sosial, dan tim Basarnas agar penyatuan keluarga berlangsung aman serta sah.",
            contoh = "Seorang lansia yang terpisah saat banjir malam dicatat di modul RFL dengan akses kontak terbatas lalu dipertemukan kembali dengan keluarganya di Posko Utama bersama relawan PMI.",
            kategori = GlossaryKategori.KEMANUSIAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Pedoman RFL PMI & ICRC serta UU No. 27 Tahun 2022 (PDP)",
            terkait = listOf("PMI", "PENGUNGSI", "DVI", "MASKING", "UU_27_2022", "KELOMPOK_RENTAN")
        ),
        GlossaryEntry(
            id = "DVI",
            istilah = "DVI (Disaster Victim Identification)",
            definisiSingkat = "Prosedur ilmiah mengidentifikasi identitas korban meninggal dunia akibat bencana.",
            definisiPanjang = "DVI adalah identifikasi jenazah secara sistematis oleh tim forensik berwenang menggunakan sidik jari, gigi, DNA, dan properti pribadi secara bermartabat. Di SIPAGAR KITA, modul RFL/DVI membatasi akses foto maupun data mentah korban demi menghormati keluarga dan mematuhi prinsip Do No Harm.",
            contoh = "Tim forensik Polri dan RSUD menjalankan prosedur DVI sebelum menyerahkan jenazah kepada keluarga.",
            kategori = GlossaryKategori.KEMANUSIAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Standar INTERPOL DVI",
            terkait = listOf("RFL", "TRIASE_4_WARNA", "BASARNAS", "DO_NO_HARM", "MASKING")
        ),
        GlossaryEntry(
            id = "PFA",
            istilah = "PFA (Psychological First Aid)",
            definisiSingkat = "Dukungan psikologis awal yang hangat dan menenangkan bagi penyintas yang terguncang.",
            definisiPanjang = "PFA adalah pertolongan emosional pertama yang praktis, penuh empati, dan tidak memaksa penyintas menceritakan ulang trauma melalui prinsip Lihat, Dengar, dan Hubungkan. Dalam panduan SOP SIPAGAR KITA, petugas dan relawan diingatkan menerapkan PFA saat mendampingi anak, lansia, maupun korban GBV di posko.",
            contoh = "Relawan mendampingi anak yang ketakutan pascagempa di sudut tenang posko dengan teknik PFA.",
            kategori = GlossaryKategori.KEMANUSIAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Panduan PFA WHO",
            terkait = listOf("KELOMPOK_RENTAN", "PMI", "TPKS", "DO_NO_HARM", "TRIASE_4_WARNA")
        ),
        GlossaryEntry(
            id = "SPHERE_STANDARDS",
            istilah = "Sphere Standards",
            definisiSingkat = "Standar minimum internasional layanan pangan, air, sanitasi, dan hunian pengungsi.",
            definisiPanjang = "Sphere Standards menetapkan tolok ukur global agar penyintas bencana menerima bantuan yang layak dan bermartabat, seperti kebutuhan minimal air bersih, jamban, dan ruang tidur. Di SIPAGAR KITA, indikator layanan pada modul Dapur Umum & WASH serta Huntara mengacu pada standar minimum ini.",
            contoh = "Perhitungan minimal 15 liter air bersih per pengungsi per hari merujuk pada Sphere Standards.",
            kategori = GlossaryKategori.KEMANUSIAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "The Sphere Handbook (2018)",
            terkait = listOf("WASH", "GEDSI", "HUNTARA", "KELOMPOK_RENTAN")
        ),
        GlossaryEntry(
            id = "DO_NO_HARM",
            istilah = "Do No Harm",
            definisiSingkat = "Prinsip utama agar tindakan bantuan tidak menimbulkan bahaya atau trauma baru bagi korban.",
            definisiPanjang = "Do No Harm mewajibkan setiap petugas memastikan proses pendataan, peliputan, dan penyaluran bantuan tidak memperburuk risiko keselamatan, stigma, atau konflik bagi penyintas. Di SIPAGAR KITA, prinsip ini diterapkan melalui Masking Data, larangan menyebar foto korban sensitif, serta kewajiban ACK sebelum mengakses modul GBV dan RFL/DVI.",
            contoh = "Petugas menahan publikasi kronologi lengkap korban TPKS demi menerapkan prinsip Do No Harm dan mencegah reviktimisasi.",
            kategori = GlossaryKategori.KEMANUSIAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "The Sphere Handbook — Prinsip Perlindungan & IASC Guidelines",
            terkait = listOf("GBV", "TPKS", "GEDSI", "MASKING", "UPTD_PPA", "PFA")
        ),
        GlossaryEntry(
            id = "KESEHATAN_KLB",
            istilah = "Kesehatan & KLB",
            definisiSingkat = "Layanan kesehatan posko dan deteksi dini lonjakan penyakit menular berisiko wabah.",
            definisiPanjang = "Kesehatan & KLB (Kejadian Luar Biasa) mencakup pemantauan gejala penyakit menular, pelayanan medis dasar, stok obat, serta peringatan dini potensi wabah di lokasi pengungsian. Pada SIPAGAR KITA, modul Kesehatan Posko membantu petugas mencatat tren kasus seperti diare akut, ISPA, atau demam berdarah serta klasifikasi Triase 4 Warna secara cepat. Setiap lonjakan kasus yang melewati ambang batas wajib segera diteruskan ke Dinas Kesehatan dan dicatat tanpa menutup-nutupi fakta lapangan.",
            contoh = "Saat kasus diare pada balita di posko banjir melonjak dalam 24 jam, petugas menandai peringatan KLB pada panel Kesehatan Posko untuk ditindaklanjuti Dinas Kesehatan dan tim WASH.",
            kategori = GlossaryKategori.KEMANUSIAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Permenkes tentang Penyelidikan Epidemiologi & Penanggulangan KLB",
            terkait = listOf("KLB", "WASH", "TRIASE_4_WARNA", "SPHERE_STANDARDS", "KELOMPOK_RENTAN")
        ),
        GlossaryEntry(
            id = "KLB",
            istilah = "KLB (Kejadian Luar Biasa)",
            definisiSingkat = "Lonjakan kasus penyakit menular mendadak yang berisiko menjadi wabah.",
            definisiPanjang = "KLB adalah meningkatnya kejadian kesakitan atau kematian akibat penyakit tertentu secara bermakna dalam waktu singkat, misalnya diare massal atau demam berdarah di pengungsian. Deteksi cepat melalui pemantauan kesehatan posko memungkinkan Dinas Kesehatan melakukan isolasi, pengobatan, dan perbaikan sanitasi. Pelaporan KLB harus segera dan tidak boleh ditutup-tutupi.",
            contoh = "Peningkatan kasus diare tajam pada balita di posko banjir segera dilaporkan ke Dinkes sebagai sinyal KLB.",
            kategori = GlossaryKategori.KEMANUSIAAN,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Permenkes tentang Penyelidikan Epidemiologi & KLB",
            terkait = listOf("KESEHATAN_KLB", "WASH", "SPHERE_STANDARDS", "TRIASE_4_WARNA")
        ),

        // =====================================================================
        // DATA & TEKNIS (8)
        // =====================================================================
        GlossaryEntry(
            id = "FEFO",
            istilah = "FEFO (First Expired, First Out)",
            definisiSingkat = "Aturan gudang: barang paling cepat kedaluwarsa harus disalurkan lebih dahulu.",
            definisiPanjang = "FEFO mencegah kerusakan stok pangan dan obat di gudang logistik BPBD akibat melewati masa pakai. Pada SIPAGAR KITA, pencatatan tanggal kedaluwarsa membantu petugas memprioritaskan paket bantuan yang paling mendesak disalurkan ke posko pengungsian.",
            contoh = "Makanan siap saji yang kedaluwarsa bulan depan dikeluarkan lebih dulu daripada stok yang berlaku tahun depan.",
            kategori = GlossaryKategori.DATA,
            audiens = listOf(GlossaryAudiens.PETUGAS),
            acuan = "SOP Manajemen Logistik & Gudang BPBD",
            terkait = listOf("SSOT", "SPHERE_STANDARDS", "POSKO")
        ),
        GlossaryEntry(
            id = "SSOT",
            istilah = "SSOT (Single Source of Truth)",
            definisiSingkat = "Satu sumber data resmi agar seluruh pihak melihat angka yang sama.",
            definisiPanjang = "SSOT mencegah kebingungan akibat angka korban atau stok logistik yang berbeda-beda antar-instansi atau grup pesan. Seluruh laporan di SIPAGAR KITA bermuara pada satu basis data terverifikasi sebelum dirilis ke publik atau pimpinan. Dengan SSOT, keputusan diambil cepat berdasarkan fakta yang konsisten.",
            contoh = "Jumlah pengungsi resmi pada dashboard pimpinan dan portal transparansi berasal dari SSOT Pusdalops.",
            kategori = GlossaryKategori.DATA,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Prinsip Satu Data Indonesia & SPBE",
            terkait = listOf("SYNC", "AUDIT_TRAIL", "PUSDALOPS")
        ),
        GlossaryEntry(
            id = "MASKING",
            istilah = "Masking Data",
            definisiSingkat = "Menyamarkan sebagian data pribadi agar identitas warga tetap aman dan terlindungi.",
            definisiPanjang = "Masking Data di SIPAGAR KITA menyembunyikan informasi sensitif seperti NIK, nomor telepon lengkap, atau nama korban dari tampilan publik maupun peran tanpa izin sesuai UU PDP. Contohnya, nomor kontak ditampilkan sebagai 0812-****-7890 untuk verifikasi tanpa membocorkan identitas asli pelapor.",
            contoh = "Identitas pelapor kasus GBV dan warga pelapor dugaan hoaks disamarkan otomatis menggunakan Masking Data.",
            kategori = GlossaryKategori.DATA,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 27 Tahun 2022 (PDP)",
            terkait = listOf("UU_27_2022", "GBV", "TPKS", "HOAX")
        ),
        GlossaryEntry(
            id = "WATERMARK",
            istilah = "Watermark",
            definisiSingkat = "Cap teks transparan berisi waktu dan lokasi pada foto atau dokumen bukti.",
            definisiPanjang = "Watermark pada SIPAGAR KITA menempelkan penanda waktu, koordinat GPS, dan identitas instansi secara langsung pada foto laporan lapangan maupun dokumen PDF resmi. Penanda ini menjaga keaslian bukti Proof of Work dan mencegah penyalahgunaan foto bencana lama untuk kabar bohong.",
            contoh = "Setiap foto laporan lapangan TRC otomatis ditempel watermark koordinat GPS dan jam pengambilan.",
            kategori = GlossaryKategori.DATA,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Standar Verifikasi Bukti Digital BPBD",
            terkait = listOf("PROOF_OF_WORK", "GPS", "TTE", "HOAX")
        ),
        GlossaryEntry(
            id = "GPS",
            istilah = "GPS (Global Positioning System)",
            definisiSingkat = "Sistem satelit yang menunjukkan titik koordinat lokasi secara akurat tanpa internet.",
            definisiPanjang = "GPS membaca sinyal satelit untuk menentukan lintang dan bujur perangkat meski jaringan seluler padam. Pada SIPAGAR KITA, koordinat GPS otomatis disematkan pada laporan warga, Kaji Cepat TRC, serta watermark foto bukti agar tim penyelamat tidak salah lokasi.",
            contoh = "Warga mengirim titik koordinat GPS lokasi tanggul jebol agar TRC tidak salah arah.",
            kategori = GlossaryKategori.DATA,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.MASYARAKAT),
            acuan = "Standar Geospasial Kebencanaan & Informasi Geospasial Nasional",
            terkait = listOf("PROOF_OF_WORK", "WATERMARK", "KAJI_CEPAT", "OFFLINE_FIRST")
        ),
        GlossaryEntry(
            id = "OFFLINE_FIRST",
            istilah = "Offline-First",
            definisiSingkat = "Aplikasi dirancang tetap berjalan penuh walau tidak ada sinyal internet.",
            definisiPanjang = "Offline-First berarti seluruh fungsi penting seperti membaca SOP, Glosarium, mengisi laporan, dan menyimpan kaji cepat tetap bisa digunakan saat jaringan padam. Data disimpan di perangkat lebih dahulu lalu disinkronkan otomatis saat sinyal kembali. Pendekatan ini sangat krusial karena bencana sering memutus listrik dan telekomunikasi.",
            contoh = "SOP dan Glosarium SIPAGAR KITA dapat dibuka kapan saja di lapangan berkat arsitektur Offline-First.",
            kategori = GlossaryKategori.DATA,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Prinsip Desain Tangguh SIPAGAR KITA",
            terkait = listOf("STORE_AND_FORWARD", "PENDING_RELAY", "MESH_OFFLINE", "SYNC")
        ),
        GlossaryEntry(
            id = "RBAC",
            istilah = "RBAC (Kontrol Akses Berbasis Peran)",
            definisiSingkat = "Pengaturan hak akses menu berdasarkan jabatan resmi petugas.",
            definisiPanjang = "RBAC (Role-Based Access Control) membatasi siapa yang boleh membaca, mengubah, atau mengesahkan data sesuai perannya seperti Warga, Operator, TRC, Manajer, atau Kalaksa. Sistem ini mencegah akses sembarangan terhadap data sensitif korban dan arsip resmi. Hak akses dapat berubah sementara hanya melalui Mandat Delegasi resmi.",
            contoh = "Hanya Operator dan pejabat berwenang yang dapat memverifikasi arsip surat dan menyetujui dokumen melalui RBAC.",
            kategori = GlossaryKategori.DATA,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Standar Keamanan Informasi SPBE",
            terkait = listOf("MANDAT_DELEGASI", "AUDIT_TRAIL", "MASKING")
        ),
        GlossaryEntry(
            id = "HOAX",
            istilah = "Verifikasi Hoaks / Cross-Check",
            definisiSingkat = "Pengecekan kebenaran laporan warga ke perangkat wilayah sebelum ditandai palsu.",
            definisiPanjang = "Sebelum menandai laporan sebagai hoaks, Operator wajib melakukan pembuktian terbalik atau cross-check kepada Kades, Lurah, Camat, atau aparat wilayah setempat sesuai Perka BNPB No. 15/2012 Bab II.C.4.b. Identitas pelapor tidak dibagikan saat konfirmasi agar privasi tetap terlindungi. Seluruh hasil verifikasi dicatat pada Audit Trail sebagai dasar keputusan yang objektif.",
            contoh = "Operator menelepon Kepala Desa setempat untuk memastikan apakah kabar jembatan putus benar terjadi.",
            kategori = GlossaryKategori.DATA,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Perka BNPB No. 15 Tahun 2012 Bab II.C.4.b & SOP Verifikasi Pusdalops",
            terkait = listOf("PUSDALOPS", "OPERATOR_PUSDALOPS", "AUDIT_TRAIL", "MASKING", "WATERMARK")
        ),
        GlossaryEntry(
            id = "LAPORAN_KHUSUS",
            istilah = "Laporan Khusus (Situasi)",
            definisiSingkat = "Laporan insidental resmi saat terjadi bencana besar berdampak luas yang butuh perhatian pimpinan.",
            definisiPanjang = "Selain Log Book, SMS Berita, dan Laporan Harian, Perka BNPB No. 15/2012 Bab VI & Lampiran IV mengatur penyusunan Laporan Khusus (Laporan Situasi) oleh Operator Pusdalops saat terjadi kejadian bencana menonjol/berdampak besar. Laporan ini diperiksa oleh Supervisor lalu disampaikan kepada Manajer Pusdalops-PB serta Kepala BPBD/BNPB sebagai bahan pengambilan keputusan komando darurat.",
            contoh = "Saat banjir bandang merendam 4 kecamatan sekaligus, Operator menyiapkan Laporan Khusus melalui menu Rilis & Saran Tindak Pimpinan untuk diperiksa Supervisor dan disampaikan ke Kalaksa.",
            kategori = GlossaryKategori.DATA,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Perka BNPB No. 15 Tahun 2012 Bab VI & Lampiran IV (hal. 42)",
            terkait = listOf("PUSDALOPS", "OPERATOR_PUSDALOPS", "SUPERVISOR_PUSDALOPS", "LOG_BOOK_BENCANA", "PERKA_BNPB_15_2012")
        ),

        // =====================================================================
        // HUKUM (6)
        // =====================================================================
        GlossaryEntry(
            id = "UU_24_2007",
            istilah = "UU No. 24 Tahun 2007",
            definisiSingkat = "Undang-undang induk penanggulangan bencana di Indonesia.",
            definisiPanjang = "UU No. 24 Tahun 2007 menjadi payung hukum utama penyelenggaraan penanggulangan bencana dari prabencana, tanggap darurat, hingga pascabencana, termasuk pembentukan BNPB dan BPBD. Seluruh SOP kebencanaan dan prioritas perlindungan kelompok rentan di SIPAGAR KITA berlandaskan undang-undang ini.",
            contoh = "Kewajiban memprioritaskan lansia, balita, dan disabilitas saat evakuasi bersumber dari UU No. 24 Tahun 2007.",
            kategori = GlossaryKategori.HUKUM,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 24 Tahun 2007 (LN RI Tahun 2007 No. 66, TLN No. 4723)",
            terkait = listOf("BENCANA", "BNPB", "BPBD", "KELOMPOK_RENTAN", "RPB")
        ),
        GlossaryEntry(
            id = "UU_27_2022",
            istilah = "UU No. 27 Tahun 2022 (PDP)",
            definisiSingkat = "Undang-undang Pelindungan Data Pribadi untuk menjaga kerahasiaan data warga.",
            definisiPanjang = "UU PDP mewajibkan setiap instansi mengelola data pribadi seperti nama lengkap, NIK, nomor telepon, alamat, dan data medis secara aman serta sesuai tujuan layanan. Pengguna berhak mendapat kejelasan mengenai penggunaan data miliknya. Di aplikasi SIPAGAR KITA, kepatuhan UU PDP diwujudkan melalui Masking Data dan pembatasan akses RBAC.",
            contoh = "Penyebaran foto KTP korban bencana di media sosial publik melanggar prinsip UU No. 27 Tahun 2022.",
            kategori = GlossaryKategori.HUKUM,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Lembaran Negara RI Tahun 2022 Nomor 196",
            terkait = listOf("MASKING", "RBAC", "RFL", "AUDIT_TRAIL")
        ),
        GlossaryEntry(
            id = "UU_27_2022_PDP",
            istilah = "UU No. 27 Tahun 2022 tentang PDP",
            definisiSingkat = "Payung hukum pelindungan data pribadi warga dari penyalahgunaan dan kebocoran.",
            definisiPanjang = "UU No. 27 Tahun 2022 (UU PDP) mengatur pemrosesan, keamanan, dan pembatasan akses atas data pribadi umum maupun spesifik seperti data kesehatan dan anak. Di SIPAGAR KITA, kewajiban UU PDP diterapkan melalui Masking Data, RBAC, serta larangan menyebarluaskan foto identitas korban di luar saluran resmi.",
            contoh = "Nomor telepon pelapor warga disamarkan secara otomatis saat verifikasi silang demi mematuhi UU No. 27 Tahun 2022 tentang PDP.",
            kategori = GlossaryKategori.HUKUM,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 27 Tahun 2022 (LN RI Tahun 2022 No. 196, TLN No. 6820)",
            terkait = listOf("UU_27_2022", "MASKING", "RBAC", "DO_NO_HARM", "RFL")
        ),
        GlossaryEntry(
            id = "UU_12_2022",
            istilah = "UU No. 12 Tahun 2022 (TPKS)",
            definisiSingkat = "Undang-undang yang melindungi korban kekerasan seksual dan menghukum pelakunya.",
            definisiPanjang = "UU TPKS menjamin hak penanganan, perlindungan, dan pemulihan menyeluruh bagi korban tindak pidana kekerasan seksual tanpa stigma atau tekanan. Undang-undang ini juga mengatur kewajiban kerahasiaan identitas korban serta mekanisme pendampingan terpadu oleh aparat dan lembaga layanan. Modul Kanal Aman GBV pada aplikasi disusun mengikuti amanat UU ini.",
            contoh = "Korban kekerasan seksual di lokasi pengungsian berhak atas pendampingan aman berdasarkan UU No. 12 Tahun 2022.",
            kategori = GlossaryKategori.HUKUM,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "Lembaran Negara RI Tahun 2022 Nomor 120",
            terkait = listOf("TPKS", "GBV", "GEDSI", "MASKING")
        ),
        GlossaryEntry(
            id = "UU_12_2022_TPKS",
            istilah = "UU No. 12 Tahun 2022 tentang TPKS",
            definisiSingkat = "Undang-undang tindak pidana kekerasan seksual yang menjamin perlindungan dan hak korban.",
            definisiPanjang = "UU No. 12 Tahun 2022 (UU TPKS) menetapkan perlindungan kerahasiaan identitas, layanan pemulihan terpadu, dan sanksi tegas atas kekerasan seksual termasuk di situasi darurat atau pengungsian. Pada SIPAGAR KITA, seluruh alur Kanal Aman GBV, SOP wajib ACK, dan rujukan UPTD PPA disusun mengacu pada amanat UU ini.",
            contoh = "Petugas merujuk korban kekerasan di posko ke UPTD PPA secara tertutup sesuai hak perlindungan dalam UU No. 12 Tahun 2022 tentang TPKS.",
            kategori = GlossaryKategori.HUKUM,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR, GlossaryAudiens.MASYARAKAT),
            acuan = "UU No. 12 Tahun 2022 (LN RI Tahun 2022 No. 120, TLN No. 6792)",
            terkait = listOf("UU_12_2022", "TPKS", "GBV", "UPTD_PPA", "DO_NO_HARM")
        ),
        GlossaryEntry(
            id = "PERKA_BNPB_15_2012",
            istilah = "Perka BNPB No. 15 Tahun 2012",
            definisiSingkat = "Pedoman resmi Pusat Pengendalian Operasi Penanggulangan Bencana (Pusdalops-PB).",
            definisiPanjang = "Perka BNPB No. 15 Tahun 2012 mengatur kedudukan Pusdalops-PB yang bertanggung jawab langsung kepada Kepala Pelaksana BPBD, 4 fungsi utama, struktur organisasi (Pengawas, Manajer, Koord. Administrasi, Supervisor, serta 4 Operator per regu), pola piket 24/7 (3 shift normal vs 2 shift tanggap darurat), protokol peringatan dini dan kegagalan komunikasi, serta 4 bentuk laporan baku (Log Book, SMS Berita, Laporan Harian Operator+Supervisor, dan Laporan Khusus).",
            contoh = "Pembagian tugas Operator, Supervisor, shift piket 24/7, dan format 2 penanda tangan Laporan Harian di SIPAGAR KITA diselaraskan langsung dengan Perka BNPB No. 15 Tahun 2012.",
            kategori = GlossaryKategori.HUKUM,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Peraturan Kepala BNPB Nomor 15 Tahun 2012 (ditetapkan 6 Desember 2012)",
            terkait = listOf("PUSDALOPS", "OPERATOR_PUSDALOPS", "SUPERVISOR_PUSDALOPS", "LOG_BOOK_BENCANA", "LAPORAN_KHUSUS", "BNPB", "BPBD")
        ),
        GlossaryEntry(
            id = "PERKA_BNPB_3_2016",
            istilah = "Perka BNPB No. 3 Tahun 2016",
            definisiSingkat = "Peraturan resmi tentang Sistem Komando Penanganan Darurat Bencana (SKPDB).",
            definisiPanjang = "Perka BNPB No. 3 Tahun 2016 menjadi pedoman wajib pembentukan Posko, struktur komando insiden, dan koordinasi terpadu antar-lembaga saat siaga maupun tanggap darurat. Di SIPAGAR KITA, struktur penugasan SPT, Delegasi Mandat, dan sinergi OPD mengacu langsung pada peraturan ini.",
            contoh = "Struktur organisasi Posko Utama tanggap darurat BPBD mengacu pada Perka BNPB No. 3 Tahun 2016.",
            kategori = GlossaryKategori.HUKUM,
            audiens = listOf(GlossaryAudiens.PETUGAS, GlossaryAudiens.LINTAS_SEKTOR),
            acuan = "Peraturan Kepala BNPB Nomor 3 Tahun 2016 (BN RI Tahun 2016 No. 1368)",
            terkait = listOf("SKPDB", "ICS", "POSKO", "BNPB", "BPBD", "PERKA_BNPB_15_2012")
        )
    )

    /** Peta seluruh istilah Glosarium SIPAGAR KITA terindeks berdasarkan [GlossaryEntry.id]. */
    val all: Map<String, GlossaryEntry> = entries.associateBy { it.id }
}
