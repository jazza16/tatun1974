package com.example.data.sop

/**
 * Model langkah tunggal SOP operasional SIPAGAR KITA (offline-first, versioned).
 */
data class SopStep(
    val nomor: Int,
    val judul: String,
    val poin: List<String>
)

/**
 * Model konten lengkap SOP modul SIPAGAR KITA.
 * Nilai default id/modul dipertahankan agar tetap kompatibel dengan referensi lokal yang sudah ada.
 */
data class SopContent(
    val id: String = "",
    val modul: String = "",
    val judul: String,
    val subtitle: String,
    val acuan: List<String>,
    val langkah: List<SopStep>,
    val larangan: List<String> = emptyList(),
    val kewajiban: List<String> = emptyList(),
    val kontakRujukan: List<Pair<String, String>> = emptyList(),
    val versi: String = "v1.0-2026",
    val wajibAck: Boolean = false
)

// =============================================================================
// BATCH 1: SopLaporanWarga .. SopGbv (6 SOP Pertama — seluruhnya wajibAck = true)
// =============================================================================

object SopLaporanWarga {
    val data: SopContent = SopContent(
        id = "SOP_LAPORAN_WARGA",
        modul = "LAPORAN_WARGA",
        judul = "SOP Penerimaan & Verifikasi Laporan Warga",
        subtitle = "Penanganan aduan kejadian bencana masyarakat & instansi secara offline-first",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 15 Tahun 2012 tentang Pedoman Pusdalops-PB (Tugas Operator: Cross-Check, Log Book & Pemutakhiran Data)",
            "Perka BNPB No. 3 Tahun 2016 tentang Sistem Komando Penanganan Darurat Bencana (SKPDB)",
            "UU No. 27 Tahun 2022 tentang Pelindungan Data Pribadi (UU PDP)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Terima & Catat ke Log Book Bencana (Lampiran I)",
                poin = listOf(
                    "Operator Pusdalops memantau laporan warga, BMKG, PVMBG, InaTEWS, media elektronik/cetak, lalu mencatat identitas pelapor, jenis bencana, lokasi, dan waktu kejadian ke Log Book.",
                    "Periksa apakah laporan berasal dari warga atau instansi resmi beserta lampiran foto/GPS atau surat/proposal."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Validasi Awal & Deteksi Duplikasi",
                poin = listOf(
                    "Bandingkan koordinat, lokasi, dan jenis kejadian dengan laporan aktif dalam 6 jam terakhir.",
                    "Tandai duplikat atau gabungkan sebagai pembaruan kejadian agar tidak memicu pengerahan ganda."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Komunikasi Verifikasi & Cross-Check Wilayah (Anti-Hoax)",
                poin = listOf(
                    "Sesuai Perka BNPB No. 15/2012 Bab II.C.4.b, Operator melakukan komunikasi verifikasi & cross-check ke Kades, Lurah, Camat, TRC, Babinsa, atau Bhabinkamtibmas.",
                    "Jangan membagikan identitas pelapor kepada pihak luar selama proses pembuktian terbalik."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Klasifikasi Prioritas & Risiko Nyawa",
                poin = listOf(
                    "Tentukan tingkat urgensi (Rendah/Sedang/Tinggi/Kritis) berdasarkan ancaman jiwa, korban luka, dan kelompok rentan.",
                    "Prioritaskan laporan yang melibatkan anak, lansia, ibu hamil, atau penyandang disabilitas."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Siapkan Berita/Laporan, Eskalasi Supervisor & SPT",
                poin = listOf(
                    "Setelah terverifikasi, Operator menyiapkan berita cepat (SMS Berita) / draf Laporan Harian atau Laporan Khusus untuk diperiksa Supervisor dan diteruskan ke Manajer/Kalaksa untuk pengerahan TRC & penerbitan SPT.",
                    "Sertakan ringkasan hasil cross-check dan kontak koordinasi lapangan yang valid."
                )
            ),
            SopStep(
                nomor = 6,
                judul = "Simpan Offline & Pantau Status",
                poin = listOf(
                    "Bila sinyal terbatas, pastikan laporan tetap tersimpan lokal (PENDING_RELAY) dan tersinkron saat online.",
                    "Perbarui status tindak lanjut secara transparan agar pelapor dapat memantau perkembangan laporan."
                )
            )
        ),
        larangan = listOf(
            "DILARANG menandai laporan sebagai HOAX tanpa cross-check resmi kepada unsur perangkat wilayah.",
            "DILARANG membocorkan nomor telepon, alamat pribadi, atau identitas pelapor ke publik/grup umum.",
            "DILARANG mengabaikan laporan darurat yang menyebut adanya korban jiwa atau ancaman keselamatan segera."
        ),
        kewajiban = listOf(
            "WAJIB melakukan verifikasi awal cepat dan mencatat unsur wilayah yang dikonfirmasi.",
            "WAJIB melindungi data pribadi pelapor sesuai UU No. 27 Tahun 2022 (UU PDP).",
            "WAJIB memastikan setiap keputusan verifikasi/penolakan tercatat pada audit trail."
        ),
        kontakRujukan = listOf(
            "Pusdalops PB BPBD Kab. Mukomuko" to "Siaga 24 Jam",
            "Call Center Darurat Nasional" to "112",
            "Koordinator Operator & Verifikasi" to "Internal BPBD Mukomuko"
        ),
        versi = "v1.0-2026",
        wajibAck = true
    )
}

object SopKajiCepat {
    val data: SopContent = SopContent(
        id = "SOP_KAJI_CEPAT",
        modul = "KAJI_CEPAT",
        judul = "SOP Kaji Cepat (Rapid Assessment)",
        subtitle = "Pendataan lapangan dampak kerusakan, korban, & kebutuhan mendesak tanggap darurat",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 15 Tahun 2012 tentang Pedoman Pusdalops-PB (Dukungan Posko TD & Pengolahan Data)",
            "Perka BNPB No. 3 Tahun 2016 tentang Sistem Komando Penanganan Darurat Bencana (SKPDB)",
            "Perka BNPB No. 15 Tahun 2011 (JITUPASNA)",
            "Sphere Handbook 2018 (Assessment & Minimum Standards)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Persiapan Keselamatan & Tim TRC",
                poin = listOf(
                    "Pastikan surat tugas/SPT aktif, APD lengkap, alat komunikasi cadangan, dan kesiapan mode offline.",
                    "Lakukan briefing risiko bencana susulan sebelum memasuki area terdampak."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Koordinasi Awal di Lokasi",
                poin = listOf(
                    "Lapor tiba kepada Kades/Lurah/Camat atau koordinator posko setempat dan tentukan titik aman.",
                    "Pastikan GPS aktif untuk merekam koordinat kejadian dan sebaran titik dampak."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Pendataan Korban & Kelompok Rentan",
                poin = listOf(
                    "Catat jumlah jiwa terdampak, luka, meninggal, hilang, mengungsi secara terpilah (usia/gender).",
                    "Identifikasi khusus kebutuhan bayi/balita, ibu hamil/menyusui, lansia, dan penyandang disabilitas."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Penilaian Kerusakan Fisik & Akses",
                poin = listOf(
                    "Klasifikasikan kerusakan rumah (ringan/sedang/berat), fasilitas umum, jembatan, listrik, dan jaringan seluler.",
                    "Dokumentasikan kondisi akses jalan untuk menentukan kebutuhan alat berat atau armada evakuasi."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Identifikasi Kebutuhan Mendesak",
                poin = listOf(
                    "Hitung estimasi kebutuhan awal pangan, air bersih, sanitasi, hunian sementara, kesehatan, dan selimut.",
                    "Gunakan acuan minimum Sphere 2018 agar estimasi logistik tepat sasaran."
                )
            ),
            SopStep(
                nomor = 6,
                judul = "Kirim Laporan Kaji Cepat & Sinkronisasi",
                poin = listOf(
                    "Simpan laporan lokal (PENDING_RELAY) bila tanpa sinyal dan kirim segera melalui Mesh TRC atau saat online.",
                    "Laporkan temuan kritis secara lisan melalui HT/telepon ke Pusdalops untuk keputusan cepat Kalaksa."
                )
            )
        ),
        larangan = listOf(
            "DILARANG memasuki zona berbahaya tanpa pengamanan keselamatan dan komunikasi dua arah.",
            "DILARANG mengarang angka korban/kerusakan atau membesar-besarkan dampak tanpa bukti lapangan.",
            "DILARANG mempublikasikan foto korban meninggal atau identitas rentan ke media sosial."
        ),
        kewajiban = listOf(
            "WAJIB mengutamakan keselamatan personel dan penyintas selama kaji cepat.",
            "WAJIB menyajikan data terpilah kelompok rentan sesuai prinsip inklusi kemanusiaan.",
            "WAJIB menyampaikan laporan awal tepat waktu sebagai dasar penetapan status dan logistik."
        ),
        kontakRujukan = listOf(
            "Pusdalops PB BPBD Kab. Mukomuko" to "Siaga 24 Jam",
            "Komandan TRC / Kepala Bidang KL" to "Internal BPBD Mukomuko",
            "Basarnas / Pos SAR Terdekat" to "115"
        ),
        versi = "v1.0-2026",
        wajibAck = true
    )
}

object SopDapurWash {
    val data: SopContent = SopContent(
        id = "SOP_DAPUR_WASH",
        modul = "DAPUR_WASH",
        judul = "SOP Dapur Umum & WASH Posko Pengungsian",
        subtitle = "Standar minimum pangan bergizi, air bersih, sanitasi, & inklusi kelompok rentan",
        acuan = listOf(
            "Sphere Handbook 2018 (Water Supply, Sanitation & Hygiene Promotion, Food Security)",
            "UU No. 24 Tahun 2007 Pasal 48–55 (Hak Kelompok Rentan)",
            "IASC Guidelines 2019 (Inclusion of Persons with Disabilities in Humanitarian Action)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Validasi Jumlah Pengungsi & Data Rentan",
                poin = listOf(
                    "Cocokkan jumlah jiwa aktif di posko termasuk bayi/MPASI, ibu menyusui, ibu hamil, lansia, dan disabilitas.",
                    "Perbarui angka harian sebelum menentukan kuota produksi porsi dapur umum."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Perencanaan Menu & Gizi Khusus",
                poin = listOf(
                    "Susun menu seimbang sesuai standar energi minimum Sphere 2018 (2.100 kkal/orang/hari).",
                    "Sediakan makanan lunak/MPASI terpisah untuk bayi, balita, lansia, dan kebutuhan diet medis."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Kontrol Higienitas & Distribusi Porsi",
                poin = listOf(
                    "Pastikan area memasak bersih, air olahan layak konsumsi, dan peralatan makan disterilkan.",
                    "Distribusikan porsi tepat waktu dengan antrean ramah lansia, ibu hamil, dan disabilitas."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Pemantauan Air Bersih & Sanitasi (WASH)",
                poin = listOf(
                    "Pastikan ketersediaan air bersih minimal 15 liter/orang/hari dan air minum aman.",
                    "Periksa kebersihan MCK terpisah laki-laki/perempuan, penerangan malam, dan aksesibilitas."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Pencatatan Log Harian & Stok Bahan",
                poin = listOf(
                    "Catat produksi porsi, sisa bahan baku, kondisi tandon/MCK, dan keluhan sanitasi ke log harian.",
                    "Simpan offline (PENDING_RELAY) jika jaringan di posko sedang terputus."
                )
            ),
            SopStep(
                nomor = 6,
                judul = "Eskalasi Defisit Pangan atau Air",
                poin = listOf(
                    "Segera laporkan status WASPADA/KRITIS ke Logistik BPBD bila stok bahan atau air < 48 jam.",
                    "Koordinasikan dukungan Tagana/Dinsos, PDAM, atau Puskesmas bila terdeteksi risiko diare."
                )
            )
        ),
        larangan = listOf(
            "DILARANG menyajikan bahan pangan kedaluwarsa, rusak, atau air yang belum diolah/tidak layak.",
            "DILARANG menggabungkan fasilitas MCK tanpa sekat privasi atau tanpa penerangan malam.",
            "DILARANG mengabaikan kebutuhan MPASI, ibu menyusui, lansia, dan penyandang disabilitas."
        ),
        kewajiban = listOf(
            "WAJIB menerapkan standar higienitas pangan dan rasio air/MCK mengacu Sphere 2018.",
            "WAJIB mengutamakan distribusi makanan dan akses air bersih yang aman serta bermartabat.",
            "WAJIB memperbarui log harian Dapur Umum & WASH untuk pemantauan Pusdalops."
        ),
        kontakRujukan = listOf(
            "Koordinator Logistik & Peralatan BPBD" to "Internal BPBD Mukomuko",
            "Dinas Sosial / Tagana Kab. Mukomuko" to "Dukungan Dapur Umum",
            "Dinas Kesehatan / Puskesmas Wilayah" to "Inspeksi Air & Sanitasi"
        ),
        versi = "v1.0-2026",
        wajibAck = true
    )
}

object SopKesehatanKlb {
    val data: SopContent = SopContent(
        id = "SOP_KESEHATAN_KLB",
        modul = "KESEHATAN_KLB",
        judul = "SOP Surveilans Kesehatan & Deteksi Dini KLB Posko",
        subtitle = "Pemantauan penyakit menular, stok obat P3K, rujukan cepat, & psikososial",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "UU No. 27 Tahun 2022 tentang Pelindungan Data Pribadi (data kesehatan sensitif)",
            "Sphere Handbook 2018 (Essential Health Services & Communicable Diseases)",
            "IASC Guidelines 2019 (Mental Health & Psychosocial Support / Inclusion)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Pencatatan Surveilans Harian Posko",
                poin = listOf(
                    "Rekap jumlah agregat kasus diare, demam, ISPA, cedera, dan gejala lain setiap 24 jam.",
                    "Jangan mencatat nama lengkap atau detail diagnosis pribadi pada kanal agregat terbuka."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Evaluasi Indikator WASPADA / MERAH KLB",
                poin = listOf(
                    "Periksa peringatan otomatis lonjakan kasus 24 jam atau persentase terhadap jumlah pengungsi.",
                    "Lakukan verifikasi silang dengan petugas medis/Puskesmas segera saat muncul status WASPADA."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Tindakan Pengendalian Infeksi Awal",
                poin = listOf(
                    "Pisahkan sementara pengungsi bergejala menular berat sesuai arahan tenaga kesehatan.",
                    "Perkuat edukasi cuci tangan, air minum aman, oralit, serta penyehatan lingkungan posko."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Rujukan Medis Darurat",
                poin = listOf(
                    "Segera rujuk pasien gawat darurat, dehidrasi berat, atau risiko ibu/anak ke Puskesmas/RSUD.",
                    "Catat waktu rujukan, tujuan fasilitas kesehatan, dan status penerimaan pasien secara aman."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Pemantauan Stok Obat Esensial & P3K",
                poin = listOf(
                    "Cek stok oralit, cairan infus, obat demam/ISPA, antiseptik, dan alat P3K harian.",
                    "Ajukan permintaan penambahan logistik medis sebelum stok mencapai batas kritis."
                )
            ),
            SopStep(
                nomor = 6,
                judul = "Dukungan Psikososial & Sinkronisasi",
                poin = listOf(
                    "Catat kebutuhan dukungan psikososial bagi anak, lansia, dan penyintas trauma berat.",
                    "Simpan catatan secara offline bila tanpa sinyal dan sinkronkan ke Pusdalops saat online."
                )
            )
        ),
        larangan = listOf(
            "DILARANG menyebarluaskan identitas pasien, foto medis, atau riwayat kesehatan ke grup publik.",
            "DILARANG menunda pelaporan indikasi KLB (diare massal/demam tinggi) ke Dinas Kesehatan.",
            "DILARANG memberikan tindakan medis invasif di luar kewenangan tenaga kesehatan resmi."
        ),
        kewajiban = listOf(
            "WAJIB melindungi kerahasiaan data kesehatan pengungsi sesuai UU No. 27 Tahun 2022.",
            "WAJIB melaporkan lonjakan penyakit menular 24 jam kepada Puskesmas/Dinas Kesehatan.",
            "WAJIB menjaga ketersediaan minimal obat darurat dan layanan P3K di posko."
        ),
        kontakRujukan = listOf(
            "PSC 119 / Dinas Kesehatan Mukomuko" to "119",
            "IGD RSUD Mukomuko" to "Rujukan Darurat",
            "Puskesmas Wilayah Posko" to "Koordinasi KLB"
        ),
        versi = "v1.0-2026",
        wajibAck = true
    )
}

object SopRfl {
    val data: SopContent = SopContent(
        id = "SOP_RFL",
        modul = "RFL",
        judul = "SOP Pelacakan Korban Hilang, RFL & Antemortem DVI",
        subtitle = "Pemulihan hubungan keluarga, perlindungan anak terpisah, & kerahasiaan data spesifik",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "UU No. 35 Tahun 2014 tentang Perlindungan Anak (Pasal 59–60)",
            "UU No. 27 Tahun 2022 tentang Pelindungan Data Pribadi (data anak & biometrik)",
            "Perkap No. 12 Tahun 2011 (DVI) & UU No. 1 Tahun 2018 (RFL PMI)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Registrasi Kasus Secara Rahasia",
                poin = listOf(
                    "Terima laporan orang hilang dari keluarga atau saksi sah dengan data minimal terverifikasi.",
                    "Tandai prioritas tinggi bila subjek adalah anak (< 18 tahun), lansia demensia, atau disabilitas."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Pengamanan Anak Terpisah dari Orang Tua",
                poin = listOf(
                    "Tempatkan anak terpisah di area aman yang diawasi petugas terotorisasi dan pendamping tepercaya.",
                    "Catat ciri identifikasi secara tertutup tanpa memotret untuk publikasi media sosial."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Koordinasi Pencarian & Layanan RFL PMI",
                poin = listOf(
                    "Teruskan informasi pencarian aktif kepada Basarnas/SAR dan posko RFL/PHK PMI setempat.",
                    "Cocokkan laporan lintas posko untuk mempercepat reuni keluarga secara aman."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Pencatatan Terbatas Antemortem DVI",
                poin = listOf(
                    "Data ciri khusus/Antemortem hanya dicatat petugas berwenang dan dirujuk ke Unit DVI Polri.",
                    "Hindari menyebarkan spekulasi kondisi korban sebelum identifikasi resmi DVI selesai."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Verifikasi Reuni & Serah Terima Resmi",
                poin = listOf(
                    "Verifikasi hubungan keluarga menggunakan dokumen/saksi sah sebelum penyerahan anak/penyintas.",
                    "Catat berita acara serah terima dan perbarui status menjadi REUNI_SELESAI."
                )
            ),
            SopStep(
                nomor = 6,
                judul = "Audit Akses & Penyimpanan Aman",
                poin = listOf(
                    "Simpan catatan secara offline (PENDING_RELAY) saat sinyal putus dan batasi akses sesuai RBAC.",
                    "Pastikan seluruh akses detail kasus dan pembaruan status terekam pada audit trail."
                )
            )
        ),
        larangan = listOf(
            "DILARANG menyerahkan anak terpisah tanpa verifikasi resmi wali dan pendamping Dinsos/PPA.",
            "DILARANG mempublikasikan foto jenazah, ciri DVI, atau data anak di grup WA/media sosial.",
            "DILARANG mengakses atau menyalin data RFL/DVI di luar kewenangan peran resmi."
        ),
        kewajiban = listOf(
            "WAJIB melindungi data spesifik anak, biometrik, dan identitas keluarga (UU PDP No. 27/2022).",
            "WAJIB mengutamakan kepentingan terbaik anak sesuai UU No. 35 Tahun 2014.",
            "WAJIB merujuk pencarian lapangan ke Basarnas, reuni ke PMI, dan identifikasi ke DVI Polri."
        ),
        kontakRujukan = listOf(
            "Basarnas / Pos SAR" to "115",
            "PMI Kab. Mukomuko (RFL/PHK)" to "Koordinasi Reuni",
            "Unit DVI Polres Mukomuko" to "Rujukan Antemortem",
            "Dinsos / UPTD PPA Mukomuko" to "Anak Terpisah"
        ),
        versi = "v1.0-2026",
        wajibAck = true
    )
}

object SopGbv {
    val data: SopContent = SopContent(
        id = "SOP_GBV",
        modul = "GBV",
        judul = "SOP Pelaporan & Penanganan Awal TPKS / GBV",
        subtitle = "Prosedur Kanal Aman berbasis penyintas, anonimitas penuh, & rujukan resmi",
        acuan = listOf(
            "UU No. 12 Tahun 2022 tentang Tindak Pidana Kekerasan Seksual (Pasal 68 kerahasiaan korban)",
            "UU No. 35 Tahun 2014 tentang Perlindungan Anak",
            "UU No. 27 Tahun 2022 tentang Pelindungan Data Pribadi (UU PDP)",
            "IASC Guidelines 2019 (Gender-Based Violence Risk Mitigation in Emergencies)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Amankan Lokasi & Lindungi Penyintas",
                poin = listOf(
                    "Pastikan penyintas/pelapor berada di ruang aman terpisah dari terduga pelaku.",
                    "Utamakan keselamatan jiwa serta penanganan medis darurat segera bila terjadi cedera."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Terapkan Anonimitas & Tanpa PII",
                poin = listOf(
                    "Gunakan kode alias/inisial saja — JANGAN isi nama lengkap, NIK, atau nomor HP korban di aplikasi.",
                    "Jelaskan secara tenang bahwa data dijaga ketat dan hanya diakses petugas terotorisasi."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Dengarkan Tanpa Menghakimi (PFA)",
                poin = listOf(
                    "Dengarkan secara empatik tanpa menyalahkan, memotong, atau menekan penyintas.",
                    "Hindari pertanyaan berulang yang bersifat investigasi hukum (wewenang PPA/Kepolisian)."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Catat Fakta Minimal & Tandai Risiko",
                poin = listOf(
                    "Catat lokasi Huntara/posko, kecamatan, kategori risiko/insiden, serta uraian singkat bebas PII.",
                    "Tandai khusus bila melibatkan anak (< 18 tahun) atau situasi darurat/KRITIS."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Persetujuan & Pengamanan Fisik Segera",
                poin = listOf(
                    "Pastikan komitmen kerahasiaan dicentang sebelum laporan rahasia disimpan/dikirim.",
                    "Segera perbaiki risiko lokasi (penerangan, sekat MCK, patroli area rawan di pengungsian)."
                )
            ),
            SopStep(
                nomor = 6,
                judul = "Rujuk Tertutup ke Instansi Resmi",
                poin = listOf(
                    "Rujuk secara rahasia ke UPTD PPA, Unit PPA Polres Mukomuko, RSUD/Puskesmas, Dinsos P3A, atau LPSK.",
                    "Eskalasikan langsung kasus KRITIS atau anak (< 18 tahun) kepada pimpinan berwenang."
                )
            ),
            SopStep(
                nomor = 7,
                judul = "Tindak Lanjut & Audit Tertutup",
                poin = listOf(
                    "Perbarui status kasus secara aman (Diterima Rahasia → Pendampingan → Dirujuk → Selesai Aman).",
                    "Publikasi keluar hanya boleh berupa angka agregat anonim tanpa detail kronologi kasus."
                )
            )
        ),
        larangan = listOf(
            "DILARANG menuliskan nama asli, alamat rumah, foto wajah, atau nomor HP korban di aplikasi.",
            "DILARANG menyalahkan penyintas, meragukan laporan, atau memaksa mediasi/damai.",
            "DILARANG melakukan interogasi mendalam atau mempertemukan penyintas dengan terduga pelaku."
        ),
        kewajiban = listOf(
            "WAJIB menjaga kerahasiaan identitas penyintas sesuai UU TPKS Pasal 68 & UU PDP.",
            "WAJIB mengutamakan keselamatan fisik, medis darurat, dan dukungan psikososial awal.",
            "WAJIB merujuk segera ke UPTD PPA, Unit PPA Polres, RSUD, atau LPSK sesuai kebutuhan."
        ),
        kontakRujukan = listOf(
            "UPTD PPA Kab. Mukomuko" to "Layanan Perlindungan",
            "Unit PPA Polres Mukomuko" to "110 / Rujukan Hukum",
            "RSUD Mukomuko / Puskesmas" to "Medis & Visum",
            "SAPA Kementerian PPPA" to "129"
        ),
        versi = "v1.0-2026",
        wajibAck = true
    )
}

// =============================================================================
// BATCH 2: SopHuntaraGedsi .. SopStatusDarurat (6 SOP Berikutnya)
// =============================================================================

object SopHuntaraGedsi {
    val data: SopContent = SopContent(
        id = "SOP_HUNTARA_GEDSI",
        modul = "HUNTARA_GEDSI",
        judul = "SOP Manajemen Huntara & Perlindungan GEDSI",
        subtitle = "Standar kelayakan hunian sementara, akses disabilitas (ULD-PB), & Ruang Ramah Anak",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 3 Tahun 2023 tentang Standar Hunian Sementara",
            "UU No. 8 Tahun 2016 tentang Penyandang Disabilitas",
            "IASC Guidelines 2019 (Inclusion & Gender Equality)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Evaluasi Kelayakan Fisik Unit Huntara",
                poin = listOf(
                    "Periksa luas lantai per penghuni, ventilasi udara, pencahayaan alami/malam, dan ketahanan atap.",
                    "Tandai unit yang memerlukan perbaikan sekat privasi keluarga."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Pemeriksaan Aksesibilitas Disabilitas",
                poin = listOf(
                    "Pastikan ketersediaan ramp/jalur landai kursi roda, pegangan tangan, dan akses MCK adaptif.",
                    "Koordinasikan dukungan Unit Layanan Disabilitas Penanggulangan Bencana (ULD-PB)."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Penyediaan Ruang Ramah Anak (CFS)",
                poin = listOf(
                    "Pastikan akses area bermain aman, bebas benda berbahaya, dan terlindung dari panas/hujan.",
                    "Jadwalkan pengawasan teratur oleh relawan/petugas terlatih."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Pendataan Kebutuhan Alat Bantu",
                poin = listOf(
                    "Catat kebutuhan kursi roda, kruk, tongkat netra, alat bantu dengar, atau kebutuhan lansia.",
                    "Pantau status pemenuhan dari pengajuan hingga diterima penerima manfaat."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Mitigasi Risiko Privasi & Keamanan",
                poin = listOf(
                    "Pastikan lampu koridor/MCK berfungsi malam hari dan akses terkunci aman bagi keluarga rentan.",
                    "Arahkan dugaan insiden kekerasan segera ke Kanal Aman SOP_GBV."
                )
            ),
            SopStep(
                nomor = 6,
                judul = "Pelaporan Agregat Non-PII",
                poin = listOf(
                    "Susun ringkasan kepatuhan Huntara & GEDSI hanya dalam bentuk agregat anonim.",
                    "Simpan pembaruan offline dan sinkronkan ke Pusdalops secara berkala."
                )
            )
        ),
        larangan = listOf(
            "DILARANG menempatkan penyandang disabilitas atau lansia di unit tanpa akses aman.",
            "DILARANG membagikan daftar identitas rinci kelompok rentan kepada pihak tidak berwenang."
        ),
        kewajiban = listOf(
            "WAJIB menjamin standar privasi, penerangan, dan aksesibilitas dasar di seluruh unit Huntara.",
            "WAJIB memprioritaskan penyaluran alat bantu disabilitas yang berstatus mendesak."
        ),
        kontakRujukan = listOf(
            "Bidang KL / Logistik BPBD Mukomuko" to "Internal BPBD",
            "Dinas Sosial / ULD-PB" to "Layanan Disabilitas",
            "DP3AP2KB Kab. Mukomuko" to "Perlindungan Anak & Perempuan"
        ),
        versi = "v1.0-2026",
        wajibAck = false
    )
}

object SopMeshTrc {
    val data: SopContent = SopContent(
        id = "SOP_MESH_TRC",
        modul = "MESH_TRC",
        judul = "SOP Komunikasi P2P Offline Mesh TRC",
        subtitle = "Komunikasi darurat Nearby Connections & store-and-forward saat jaringan padam",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 15 Tahun 2012 tentang Pedoman Pusdalops-PB (Komunikasi Kedaruratan & Kegagalan Komunikasi Bab V.C)",
            "UU No. 27 Tahun 2022 tentang Pelindungan Data Pribadi"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Verifikasi Otorisasi & Daya Perangkat",
                poin = listOf(
                    "Pastikan hanya personel TRC/petugas terotorisasi yang mengaktifkan mode Mesh Darurat.",
                    "Periksa sisa baterai perangkat dan aktifkan mode hemat daya bila operasi berlangsung lama."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Aktifkan Izin Bluetooth, Wi-Fi & Lokasi",
                poin = listOf(
                    "Izinkan seluruh permission Bluetooth, Wi-Fi Terdekat, dan Lokasi yang diperlukan perangkat.",
                    "Verifikasi Node ID unik TRC agar asal paket mudah dilacak di Pusdalops."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Kirim Paket Taktis Ringkas & Terstruktur",
                poin = listOf(
                    "Pilih kode status baku (AMAN, BUTUH_BANTUAN, SOS) dengan koordinat GPS terbaru.",
                    "Tulis pesan operasional padat bebas PII korban agar transmisi antar-node stabil."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Relay Antar-Node (Store-and-Forward)",
                poin = listOf(
                    "Biarkan aplikasi berjalan untuk menampung dan meneruskan paket darurat dari node lain.",
                    "Pastikan paket SOS diprioritaskan untuk diteruskan menuju node terdekat yang memiliki sinyal."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Verifikasi Sinkronisasi & Protokol Kegagalan Komunikasi",
                poin = listOf(
                    "Ketika kembali ke area bersinyal, pantau indikator antrean pending hingga status terkirim dan cocokkan dengan Operator Komunikasi Radio/TI Pusdalops.",
                    "Jika terjadi kegagalan komunikasi total (Perka 15/2012 Bab V.C): Operator TI menangani gangguan teknis, sedangkan gangguan non-teknis dilaporkan Supervisor -> Manajer untuk ditelusuri via Koramil/Polsek."
                )
            )
        ),
        larangan = listOf(
            "DILARANG mengirim spam, uji coba SOS tanpa koordinasi, atau candaan di jaringan Mesh.",
            "DILARANG mengirimkan nama/NIK/detail sensitif penyintas melalui siaran Mesh terbuka.",
            "DILARANG mematikan Mesh sebelum seluruh antrean SOS terkonfirmasi ter-relay."
        ),
        kewajiban = listOf(
            "WAJIB meneruskan setiap paket darurat SOS yang diterima dari node TRC lain.",
            "WAJIB mencantumkan lokasi dan kebutuhan lapangan secara ringkas dan akurat."
        ),
        kontakRujukan = listOf(
            "Pusdalops PB BPBD Kab. Mukomuko" to "Radio / HT Siaga",
            "Koordinator TRC BPBD" to "Internal BPBD Mukomuko"
        ),
        versi = "v1.0-2026",
        wajibAck = true
    )
}

object SopAsetTrc {
    val data: SopContent = SopContent(
        id = "SOP_ASET_TRC",
        modul = "ASET_TRC",
        judul = "SOP Inventaris & Peminjaman Aset Peralatan TRC",
        subtitle = "Tata kelola serah terima, inspeksi kelayakan, dan pelacakan aset darurat",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 15 Tahun 2012 tentang Pedoman Pusdalops-PB (Pemeliharaan Harian Sarpras & TIK Bab II.C.4)",
            "Perka BNPB No. 3 Tahun 2016 tentang SKPDB",
            "Ketentuan Pengelolaan Barang Milik Daerah (BMD)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Cek Ketersediaan & Kelayakan Awal",
                poin = listOf(
                    "Periksa kode aset, jumlah stok siap pakai, serta status kalibrasi/perawatan terakhir.",
                    "Jangan mengeluarkan peralatan berstatus RUSAK_BERAT untuk operasi lapangan."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Pencatatan Peminjaman & SPT",
                poin = listOf(
                    "Catat nama/NIP penanggung jawab, nomor SPT/kegiatan, lokasi tugas, dan estimasi kembali.",
                    "Lampirkan foto kondisi awal aset sebelum dibawa ke lapangan."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Penggunaan & Pemeliharaan Lapangan",
                poin = listOf(
                    "Gunakan peralatan sesuai fungsi teknis serta catat konsumsi BBM atau suku cadang.",
                    "Segera laporkan kerusakan/kehilangan kepada koordinator logistik."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Pengembalian & Inspeksi Kondisi",
                poin = listOf(
                    "Bersihkan aset setelah operasi dan periksa kelengkapan komponen saat serah terima balik.",
                    "Perbarui status kondisi (BAIK/RUSAK_RINGAN/RUSAK_BERAT) di inventaris."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Rekonsiliasi & Audit Periodik",
                poin = listOf(
                    "Sinkronkan log lokal ke basis data pusat agar stok siap siaga selalu mutakhir.",
                    "Susun berita acara pemeliharaan atau usulan penggantian bila diperlukan."
                )
            )
        ),
        larangan = listOf(
            "DILARANG meminjamkan peralatan TRC untuk kepentingan pribadi di luar tugas kedinasan.",
            "DILARANG mengembalikan aset rusak tanpa mencatat kronologi dan kondisi kerusakan."
        ),
        kewajiban = listOf(
            "WAJIB melakukan serah terima tercatat beserta penanggung jawab resmi.",
            "WAJIB melaporkan segera setiap kerusakan atau kehilangan aset operasional."
        ),
        kontakRujukan = listOf(
            "Bidang Logistik & Peralatan BPBD" to "Internal BPBD Mukomuko",
            "Pengurus Barang / Sekretariat" to "Administrasi BMD"
        ),
        versi = "v1.0-2026",
        wajibAck = false
    )
}

object SopAlatBerat {
    val data: SopContent = SopContent(
        id = "SOP_ALAT_BERAT",
        modul = "ALAT_BERAT",
        judul = "SOP Mobilisasi & Operasional Alat Berat",
        subtitle = "Penugasan excavator/loader/dump truck darurat, keselamatan kerja, & log BBM",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 3 Tahun 2016 tentang Mobilisasi Sumber Daya",
            "Standar Keselamatan dan Kesehatan Kerja (K3) Operasi Alat Berat"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Verifikasi Permintaan & Survei Akses",
                poin = listOf(
                    "Pastikan permintaan mobilisasi berasal dari hasil kaji cepat atau laporan resmi wilayah.",
                    "Cek kapasitas jembatan, lebar jalan, dan stabilitas tanah menuju titik kerja."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Otorisasi Penugasan & Operator",
                poin = listOf(
                    "Terbitkan instruksi penugasan dari Kalaksa/pejabat berwenang lengkap dengan titik koordinat.",
                    "Pastikan operator memiliki kompetensi resmi dan kondisi kesehatan prima."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Pengamanan Zona Kerja (K3)",
                poin = listOf(
                    "Sterilkan radius ayun alat berat dari warga, anak-anak, dan kendaraan yang tidak berkepentingan.",
                    "Pasang rambu darurat dan petugas pemandu (spotter) di titik rawan longsor/jembatan."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Pencatatan Jam Operasi & BBM",
                poin = listOf(
                    "Catat hour-meter awal/akhir, volume BBM masuk/terpakai, serta capaian pembersihan jalan/material.",
                    "Simpan catatan secara offline di lapangan dan unggah saat sinyal tersedia."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Demobilisasi & Laporan Akhir",
                poin = listOf(
                    "Periksa kondisi teknis alat sebelum ditarik kembali ke pangkalan/gudang.",
                    "Laporkan status keterbukaan akses jalan dan sisa kendala kepada Pusdalops."
                )
            )
        ),
        larangan = listOf(
            "DILARANG mengoperasikan alat berat di area rawan longsor tanpa pengawasan keselamatan.",
            "DILARANG memobilisasi alat di luar titik penugasan resmi tanpa persetujuan pimpinan."
        ),
        kewajiban = listOf(
            "WAJIB mendokumentasikan jam operasi, BBM, dan progres penanganan secara transparan.",
            "WAJIB mengutamakan keselamatan warga dan operator selama bekerja."
        ),
        kontakRujukan = listOf(
            "Pusdalops PB BPBD Kab. Mukomuko" to "Siaga 24 Jam",
            "Dinas PUPR Kab. Mukomuko" to "Koordinasi Alat Berat"
        ),
        versi = "v1.0-2026",
        wajibAck = false
    )
}

object SopSlaKalaksa {
    val data: SopContent = SopContent(
        id = "SOP_SLA_KALAKSA",
        modul = "SLA_KALAKSA",
        judul = "SOP SLA & Mandat Delegasi Otoritas Kalaksa",
        subtitle = "Tata kelola delegasi sementara, batas waktu respons SLA, & akuntabilitas keputusan",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 3 Tahun 2016 tentang SKPDB & Komando Pusdalops",
            "UU No. 27 Tahun 2022 tentang Pelindungan Data Pribadi & Prinsip Akuntabilitas"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Penetapan Pejabat Standby",
                poin = listOf(
                    "Kalaksa menetapkan pejabat standby terotorisasi yang memenuhi syarat jabatan sebelum situasi darurat.",
                    "Verifikasi NIP, jabatan, dan kontak siaga pejabat standby pada daftar personel resmi."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Aktivasi Mandat Sementara",
                poin = listOf(
                    "Saat Kalaksa berhalangan atau berada di luar jangkauan, aktifkan mandat dengan batas waktu jelas.",
                    "Cantumkan ruang lingkup kewenangan eksplisit (mis. SLA_REASON) dan alasan aktivasi."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Pelaksanaan & Pencatatan SLA",
                poin = listOf(
                    "Delegasi aktif wajib menindaklanjuti antrean laporan sesuai batas waktu SLA respons.",
                    "Setiap keterlambatan SLA wajib disertai alasan objektif yang tersimpan permanen."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Penyimpanan Offline & Sinkronisasi",
                poin = listOf(
                    "Catat aktivasi, pembaruan, dan alasan SLA lokal (PENDING_RELAY) jika koneksi terputus.",
                    "Sistem akan otomatis mengakhiri mandat saat melewati batas waktu berakhir."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Pencabutan Mandat & Evaluasi",
                poin = listOf(
                    "Segera cabut mandat begitu Kalaksa aktif kembali mengambil alih komando penuh.",
                    "Tinjau riwayat mandat dan kepatuhan SLA secara berkala bersama Sekretaris/Pengawas."
                )
            )
        ),
        larangan = listOf(
            "DILARANG melampaui ruang lingkup kewenangan yang ditetapkan dalam mandat aktif.",
            "DILARANG menghapus, memalsukan, atau memanipulasi alasan keterlambatan SLA.",
            "DILARANG menggunakan mandat kedaluwarsa untuk menerbitkan keputusan resmi."
        ),
        kewajiban = listOf(
            "WAJIB mencantumkan alasan objektif dan terukur pada setiap pencatatan SLA_REASON.",
            "WAJIB memastikan seluruh siklus mandat tercatat pada Immutable Audit Trail."
        ),
        kontakRujukan = listOf(
            "Kepala Pelaksana (Kalaksa) BPBD" to "Otoritas Utama",
            "Sekretaris / Pengawas Internal BPBD" to "Pengawasan SLA"
        ),
        versi = "v1.0-2026",
        wajibAck = true
    )
}

object SopStatusDarurat {
    val data: SopContent = SopContent(
        id = "SOP_STATUS_DARURAT",
        modul = "STATUS_DARURAT",
        judul = "SOP Penetapan Status Darurat Bencana",
        subtitle = "Transisi status Siaga Darurat, Tanggap Darurat, & Transisi Darurat ke Pemulihan",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 15 Tahun 2012 tentang Pedoman Pusdalops-PB (Peningkatan Fungsi menjadi Posko TD & Pengembalian Normal)",
            "Perka BNPB No. 3 Tahun 2016 tentang Sistem Komando Penanganan Darurat Bencana (SKPDB)",
            "Pedoman BNPB tentang Penetapan Status Keadaan Darurat Bencana"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Himpun Data Kaji Cepat & Peringatan Dini",
                poin = listOf(
                    "Kompilasi laporan kaji cepat terbaru, prakiraan BMKG/EWS, dan kapasitas sumber daya daerah.",
                    "Pastikan data korban, pengungsi, dan kerusakan infrastruktur telah terverifikasi."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Rapat Koordinasi Penilaian Tingkat Status",
                poin = listOf(
                    "Libatkan Kalaksa, Pusdalops, OPD terkait, TNI/Polri, dan unsur kewilayahan untuk menilai eskalasi.",
                    "Tentukan apakah memenuhi kriteria Normal, Siaga Darurat, Tanggap Darurat, atau Transisi Pemulihan."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Penyiapan Naskah Keputusan Resmi",
                poin = listOf(
                    "Susun draf SK/surat rekomendasi penetapan status beserta masa berlaku dan cakupan wilayah.",
                    "Selaraskan tata naskah dinas dan legalitas pengesahan Kepala Daerah/Kalaksa."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Pembaruan Status di Aplikasi & Komando",
                poin = listOf(
                    "Perbarui status darurat resmi di sistem setelah otorisasi sah dan cantumkan dasar surat.",
                    "Aktifkan mekanisme Pos Komando (SKPDB) dan prioritas pengerahan sumber daya sesuai status."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Diseminasi Terkendali & Evaluasi Berkala",
                poin = listOf(
                    "Sampaikan perubahan status kepada OPD, camat/kades, relawan, dan publik secara jelas.",
                    "Evaluasi masa berlaku sebelum berakhir untuk perpanjangan, penurunan status, atau transisi pemulihan."
                )
            )
        ),
        larangan = listOf(
            "DILARANG mengubah status darurat resmi tanpa dasar rekomendasi dan persetujuan pejabat berwenang.",
            "DILARANG menyiarkan rancangan status belum disahkan sebagai keputusan final kepada publik."
        ),
        kewajiban = listOf(
            "WAJIB mencantumkan nomor surat/dasar hukum dan rentang waktu berlaku setiap penetapan status.",
            "WAJIB merekam setiap perubahan status darurat dalam audit trail permanen."
        ),
        kontakRujukan = listOf(
            "Kepala Pelaksana (Kalaksa) BPBD" to "Pimpinan Komando",
            "Sekretariat Daerah Kab. Mukomuko" to "Pengesahan SK",
            "Pusdalops BNPB" to "Koordinasi Nasional"
        ),
        versi = "v1.0-2026",
        wajibAck = true
    )
}

// =============================================================================
// BATCH 3: SopOpd .. SopEws + SopRegistry + SopProvider (6 SOP Terakhir)
// =============================================================================

object SopOpd {
    val data: SopContent = SopContent(
        id = "SOP_OPD",
        modul = "OPD",
        judul = "SOP Koordinasi Lintas OPD & Klaster",
        subtitle = "Pembagian tugas instansi teknis, pemantauan aksi, & sinkronisasi pelaporan",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 3 Tahun 2016 tentang Sistem Komando Penanganan Darurat Bencana",
            "Sphere Handbook 2018 (Coordination & Accountability)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Aktivasi Klaster & Daftar Kontak OPD",
                poin = listOf(
                    "Identifikasi OPD relevan sesuai jenis bencana (Dinsos, Dinkes, PUPR, Dishub, Diskominfo, dll.).",
                    "Pastikan narahubung resmi setiap OPD aktif dalam koordinasi Posko."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Pengiriman Permintaan Dukungan Terukur",
                poin = listOf(
                    "Sampaikan kebutuhan spesifik (personel, logistik, layanan medis, alat berat) beserta lokasi dan tenggat.",
                    "Lampirkan ringkasan kaji cepat agar OPD dapat merespons tepat sasaran."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Pemantauan Komitmen & Progres",
                poin = listOf(
                    "Catat status respon tiap OPD (Menunggu/Dalam Proses/Selesai) serta kendala lapangan.",
                    "Perbarui papan koordinasi secara berkala agar tidak terjadi tumpang tindih bantuan."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Rapat Sinkronisasi Harian",
                poin = listOf(
                    "Laksanakan koordinasi singkat harian bersama perwakilan OPD untuk menyamakan angka dampak.",
                    "Sepakati prioritas wilayah yang belum terjangkau layanan darurat."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Rekapitulasi Dukungan Lintas Sektor",
                poin = listOf(
                    "Susun rekap kontribusi dan capaian OPD sebagai lampiran laporan resmi Kalaksa/Kepala Daerah.",
                    "Arsipkan dokumen koordinasi untuk evaluasi pascabencana."
                )
            )
        ),
        larangan = listOf(
            "DILARANG merilis data dampak sektoral yang belum disinkronkan di Posko Komando.",
            "DILARANG meminta dukungan tanpa merinci lokasi aman, prioritas, dan narahubung penerima."
        ),
        kewajiban = listOf(
            "WAJIB menjaga kesatuan komando informasi satu pintu melalui Pusdalops/Posko.",
            "WAJIB memperbarui status tindak lanjut setiap permintaan lintas OPD."
        ),
        kontakRujukan = listOf(
            "Pusdalops PB BPBD Kab. Mukomuko" to "Koordinator Klaster",
            "Sekretariat Daerah Kab. Mukomuko" to "Koordinasi Lintas OPD"
        ),
        versi = "v1.0-2026",
        wajibAck = false
    )
}

object SopPersonilSpt {
    val data: SopContent = SopContent(
        id = "SOP_PERSONIL_SPT",
        modul = "PERSONIL_SPT",
        judul = "SOP Penugasan Personel & Penerbitan SPT",
        subtitle = "Tata naskah penugasan lapangan, manajemen shift siaga, & verifikasi tugas",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 15 Tahun 2012 tentang Pedoman Pusdalops-PB (Regu Piket 24/7, Tugas Operator, Supervisor & Koord. Administrasi)",
            "Perbup Mukomuko No. 16 Tahun 2024 tentang Tata Naskah Dinas"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Identifikasi Regu Piket 24/7 & Keahlian Operator (Perka 15/2012)",
                poin = listOf(
                    "Koordinator Administrasi mengatur rotasi 4 regu piket 24/7: Kondisi Normal 3 shift (08.00–16.00, 16.00–24.00, 24.00–08.00; 3 kerja 1 libur cadangan), Kondisi Tanggap Darurat 2 shift (08.00–20.00, 20.00–08.00; Monitoring & Posko TD).",
                    "Setiap regu berisikan 1 Supervisor dan 4 Operator terampil (1 Komunikasi Radio, 1 Operasi & Perawatan TI/TIK, 2 Database & Pelaporan); serah terima piket dikoordinir Supervisor."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Penyusunan Draf SPT Sesuai Naskah Dinas",
                poin = listOf(
                    "Isi dasar tugas, daftar nama/NIP, jabatan, lokasi penugasan, dan rentang tanggal SPT.",
                    "Gunakan format tata naskah dinas sesuai Perbup Mukomuko No. 16 Tahun 2024."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Otorisasi & Penomoran Resmi",
                poin = listOf(
                    "Ajukan persetujuan kepada Kalaksa atau pejabat pendelegasi sah sebelum diterbitkan.",
                    "Pastikan nomor surat unik dan tersimpan pada arsip E-Office."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Distribusi SPT & Briefing Lapangan",
                poin = listOf(
                    "Distribusikan SPT kepada personel terkait beserta informasi keselamatan dan kontak posko.",
                    "Pastikan personel memahami SOP modul yang akan dioperasikan di lapangan."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Presensi, Laporan Tugas & Arsip",
                poin = listOf(
                    "Catat kehadiran/status penugasan dan himpun laporan singkat pascatugas.",
                    "Tutup penugasan serta simpan arsip digital sebagai dasar pertanggungjawaban."
                )
            )
        ),
        larangan = listOf(
            "DILARANG menerbitkan SPT dengan nomor ganda atau tanpa otorisasi pejabat berwenang.",
            "DILARANG menugaskan personel melebihi batas keselamatan kerja tanpa rotasi istirahat."
        ),
        kewajiban = listOf(
            "WAJIB mencantumkan lokasi, durasi, dan ruang lingkup tugas yang jelas pada SPT.",
            "WAJIB menyimpan arsip SPT dan perubahan shift secara rapi dan dapat diaudit."
        ),
        kontakRujukan = listOf(
            "Sekretariat / Kepegawaian BPBD" to "Tata Naskah & SPT",
            "Kalaksa BPBD Kab. Mukomuko" to "Pejabat Penandatangan"
        ),
        versi = "v1.0-2026",
        wajibAck = false
    )
}

object SopRehab {
    val data: SopContent = SopContent(
        id = "SOP_REHAB",
        modul = "REHAB",
        judul = "SOP Rehabilitasi & Rekonstruksi (R3P)",
        subtitle = "Verifikasi kerusakan pascabencana, pengusulan pemulihan, & prinsip build back better",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Peraturan BNPB No. 5 Tahun 2017 tentang Rencana Rehabilitasi & Rekonstruksi Pascabencana (R3P)",
            "Perka BNPB No. 15 Tahun 2011 (JITUPASNA)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Transisi Data Tanggap Darurat ke Pascabencana",
                poin = listOf(
                    "Tarik data kerusakan awal dari kaji cepat sebagai bahan dasar penilaian kebutuhan pascabencana.",
                    "Pisahkan sektor permukiman, infrastruktur, sosial, ekonomi, dan lintas sektor."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Verifikasi Faktual Kerusakan & Kerugian",
                poin = listOf(
                    "Lakukan survei lapangan bersama OPD teknis dan pemerintah desa/kelurahan.",
                    "Lengkapi bukti foto berkoordinat, tingkat kerusakan, dan estimasi nilai kerugian."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Validasi Penerima Manfaat & Inklusi",
                poin = listOf(
                    "Pastikan pendataan penerima bantuan adil tanpa diskriminasi serta memprioritaskan keluarga rentan.",
                    "Lindungi data identitas penerima manfaat sesuai UU No. 27 Tahun 2022 (UU PDP)."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Penyusunan Prioritas & Dokumen R3P",
                poin = listOf(
                    "Urutkan proyek pemulihan berdasarkan urgensi layanan dasar dan ketangguhan jangka panjang.",
                    "Terapkan prinsip build back better serta ramah disabilitas dan anak."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Pemantauan Pelaksanaan & Evaluasi",
                poin = listOf(
                    "Catat progres fisik dan serapan bantuan secara berkala hingga fasilitas kembali berfungsi.",
                    "Simpan dokumentasi sebelum-sesudah sebagai bukti akuntabilitas publik."
                )
            )
        ),
        larangan = listOf(
            "DILARANG memasukkan usulan kerusakan fiktif atau penerima ganda dalam daftar R3P.",
            "DILARANG membangun ulang di zona rawan ekstrem tanpa kajian pengurangan risiko."
        ),
        kewajiban = listOf(
            "WAJIB mendasarkan usulan R3P pada verifikasi faktual lintas sektor.",
            "WAJIB menjaga transparansi progres pemulihan dan perlindungan data penerima."
        ),
        kontakRujukan = listOf(
            "Bidang Rehabilitasi & Rekonstruksi BPBD" to "Internal BPBD Mukomuko",
            "Bappeda / Dinas Teknis Terkait" to "Sinkronisasi R3P"
        ),
        versi = "v1.0-2026",
        wajibAck = false
    )
}

object SopDonasi {
    val data: SopContent = SopContent(
        id = "SOP_DONASI",
        modul = "DONASI",
        judul = "SOP Penerimaan & Penyaluran Donasi / Bantuan",
        subtitle = "Pencatatan transparan bantuan masyarakat, lembaga, & dunia usaha",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 3 Tahun 2016 tentang Tata Kelola Posko & Logistik",
            "Sphere Handbook 2018 (Humanitarian Charter & Accountability)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Penerimaan & Pemeriksaan Kelayakan",
                poin = listOf(
                    "Periksa jenis, jumlah, kondisi fisik, dan tanggal kedaluwarsa setiap bantuan barang yang masuk.",
                    "Catat identitas donatur (atau anonim sesuai permintaan) beserta tanda terima resmi."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Pencatatan Buku Stok & Klasifikasi",
                poin = listOf(
                    "Kelompokkan bantuan (pangan, air, sandang, obat, perlengkapan bayi/lansia, non-pangan).",
                    "Simpan data penerimaan di sistem secara lokal bila offline dan sinkronkan saat online."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Penyimpanan Aman & Higienis",
                poin = listOf(
                    "Simpan bahan pangan di tempat kering, berpalet, terpisah dari bahan kimia atau BBM.",
                    "Terapkan prinsip FEFO (First Expired First Out) untuk mencegah pemborosan logistik."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Penyaluran Sesuai Prioritas Kebutuhan",
                poin = listOf(
                    "Distribusikan bantuan berdasarkan data kebutuhan kaji cepat dan posko yang paling membutuhkan.",
                    "Prioritaskan kelompok rentan sesuai prinsip kemanusiaan Sphere 2018."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Bukti Serah Terima & Publikasi Agregat",
                poin = listOf(
                    "Lampirkan berita acara/dokumentasi penyaluran tanpa mengekspose wajah rentan secara tidak pantas.",
                    "Perbarui laporan rekapitulasi masuk-keluar untuk transparansi publik."
                )
            )
        ),
        larangan = listOf(
            "DILARANG menerima/menyalurkan barang kedaluwarsa, rusak, atau berisiko kesehatan.",
            "DILARANG menyalahgunakan, menimbun, atau mengalihkan donasi di luar kepentingan penyintas."
        ),
        kewajiban = listOf(
            "WAJIB menerbitkan bukti terima tercatat untuk setiap bantuan yang diterima Posko.",
            "WAJIB menjaga keterbukaan dan akuntabilitas arus masuk-keluar donasi."
        ),
        kontakRujukan = listOf(
            "Posko Logistik & Donasi BPBD" to "Gudang BPBD Mukomuko",
            "Bidang Logistik & Peralatan" to "Verifikasi Distribusi"
        ),
        versi = "v1.0-2026",
        wajibAck = false
    )
}

object SopTransparansi {
    val data: SopContent = SopContent(
        id = "SOP_TRANSPARANSI",
        modul = "TRANSPARANSI",
        judul = "SOP Publikasi Data & Transparansi Publik",
        subtitle = "Keterbukaan informasi kebencanaan agregat bebas PII korban sesuai UU PDP",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "UU No. 27 Tahun 2022 tentang Pelindungan Data Pribadi (UU PDP)",
            "UU No. 12 Tahun 2022 tentang TPKS (Pasal 68 perlindungan identitas korban)",
            "UU No. 14 Tahun 2008 tentang Keterbukaan Informasi Publik"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Kompilasi Data Terverifikasi",
                poin = listOf(
                    "Pastikan seluruh angka kejadian, pengungsi, dan logistik berasal dari data Posko terverifikasi.",
                    "Sertakan stempel waktu pembaruan terakhir (WIB) agar publik tahu kemutakhiran informasi."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Penyaringan Data Pribadi (Anonimisasi)",
                poin = listOf(
                    "Hapus seluruh nama lengkap, NIK, nomor HP, alamat detail rumah, dan data medis/GBV/anak.",
                    "Ubah data kelompok sensitif (GBV, RFL, kesehatan) menjadi angka agregat saja."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Validasi Kualitas & Kejelasan Pesan",
                poin = listOf(
                    "Periksa konsistensi jumlah antar-kecamatan agar tidak menimbulkan kebingungan publik.",
                    "Tambahkan imbauan resmi dan kanal pelaporan darurat yang benar."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Persetujuan Pejabat Berwenang",
                poin = listOf(
                    "Ajukan tinjauan singkat pimpinan/pejabat informasi sebelum rilis laporan publik besar.",
                    "Catat versi dan waktu publikasi pada log administrasi."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Koreksi Cepat Bila Ditemukan Kekeliruan",
                poin = listOf(
                    "Tarik atau perbarui segera informasi publik bila terdeteksi kekeliruan angka atau kebocoran PII.",
                    "Catat alasan revisi secara transparan pada catatan pembaruan."
                )
            )
        ),
        larangan = listOf(
            "DILARANG mempublikasikan identitas korban, penyintas GBV/TPKS, anak, atau pasien medis.",
            "DILARANG merilis data mentah yang belum diverifikasi atau berpotensi memicu kepanikan."
        ),
        kewajiban = listOf(
            "WAJIB mematuhi batas anonimisasi UU No. 27/2022 & UU No. 12/2022 sebelum publikasi.",
            "WAJIB mencantumkan waktu pembaruan dan sumber resmi BPBD Kab. Mukomuko."
        ),
        kontakRujukan = listOf(
            "PPID / Humas BPBD Kab. Mukomuko" to "Informasi Publik",
            "Diskominfo Kab. Mukomuko" to "Kanal Resmi Pemda"
        ),
        versi = "v1.0-2026",
        wajibAck = false
    )
}

object SopEws {
    val data: SopContent = SopContent(
        id = "SOP_EWS",
        modul = "EWS",
        judul = "SOP Peringatan Dini (EWS) & Diseminasi Informasi",
        subtitle = "Pemantauan ancaman multi-bencana, aktivasi sirene, & peringatan inklusif",
        acuan = listOf(
            "UU No. 24 Tahun 2007 tentang Penanggulangan Bencana",
            "Perka BNPB No. 15 Tahun 2012 tentang Pedoman Pusdalops-PB (Fungsi Peringatan Dini, Operator & Protokol Siaga)",
            "Perka BNPB No. 1 Tahun 2018 tentang Tata Kelola Informasi Publik & Peringatan Dini",
            "Sphere Handbook 2018 & IASC Guidelines 2019 (Accessible Early Warning)"
        ),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Pemantauan Sumber Resmi 24/7",
                poin = listOf(
                    "Pantau pembaruan BMKG (cuaca, gempa, tsunami), sensor tinggi muka air, dan laporan wilayah.",
                    "Catat waktu deteksi awal ancaman beserta kecamatan yang berpotensi terdampak."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Verifikasi Ambang Bahaya & Validitas",
                poin = listOf(
                    "Cocokkan tingkat peringatan (Waspada/Siaga/Awas) dengan parameter teknis resmi.",
                    "Hindari membunyikan peringatan massa tanpa konfirmasi sumber resmi kecuali kondisi darurat nyata."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Penyusunan Pesan Peringatan Inklusif",
                poin = listOf(
                    "Gunakan bahasa sederhana, singkat, dan instruktif (apa ancamannya, di mana, harus ke mana).",
                    "Pastikan informasi mudah diakses lansia, penyandang disabilitas, dan warga daerah minim sinyal."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Diseminasi Multi-Kanal & Aktivasi Sirene",
                poin = listOf(
                    "Sebarkan melalui notifikasi aplikasi, sirine EWS, radio/HT, dan jaringan Kades/Lurah/Relawan.",
                    "Pastikan kelompok rentan di zona bahaya mendapat pendampingan evakuasi lebih awal."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Pemantauan Respons & Pencabutan Status",
                poin = listOf(
                    "Pantau laporan kesiapan warga dan konfirmasi pengungsian sementara dari lapangan.",
                    "Cabut peringatan secara resmi hanya setelah otoritas (BMKG/Kalaksa) menyatakan aman."
                )
            )
        ),
        larangan = listOf(
            "DILARANG menyebarkan peringatan tsunami/bencana palsu yang belum terverifikasi sumber resmi.",
            "DILARANG mengabaikan warga disabilitas atau minim akses digital saat diseminasi evakuasi."
        ),
        kewajiban = listOf(
            "WAJIB merujuk sumber resmi (BMKG/PVMBG/sensor BPBD) dalam setiap peringatan dini.",
            "WAJIB mendokumentasikan waktu aktivasi, wilayah sasaran, dan waktu pencabutan peringatan."
        ),
        kontakRujukan = listOf(
            "Pusdalops PB BPBD Kab. Mukomuko" to "Siaga 24 Jam",
            "BMKG Stasiun Bengkulu / InfoBMKG" to "Sumber Cuaca & Gempa",
            "Call Center Darurat" to "112"
        ),
        versi = "v1.0-2026",
        wajibAck = false
    )
}

object SopSerahTerimaShift {
    val data = SopContent(
        id = "SOP_SERAH_TERIMA_SHIFT",
        modul = "Manajemen Shift",
        judul = "SOP Serah Terima Shift",
        subtitle = "Tidak Ada Tugas yang Hilang Antar Shift",
        acuan = listOf("Perka BNPB 3/2016", "Perbup Mukomuko 16/2024"),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Cek Status Shift Aktif",
                poin = listOf(
                    "Pastikan status shift yang sedang berjalan masih AKTIF sebelum memulai proses serah terima.",
                    "Verifikasi seluruh laporan darurat dan sinyal SOS yang masuk selama jam jaga."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Isi Checklist AKHIR_SHIFT",
                poin = listOf(
                    "Lengkapi checklist AKHIR_SHIFT untuk memverifikasi kondisi aset, HT, kendaraan, sirine, dan peralatan posko.",
                    "Catat seluruh kerusakan atau kekurangan stok yang ditemukan saat akhir tugas."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Pilih Petugas Shift Berikutnya",
                poin = listOf(
                    "Pilih nama dan NIP petugas penerima shift dari daftar personel resmi Pusdalops.",
                    "Pastikan petugas pengganti hadir dan siap menerima tanggung jawab komando."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Tulis Catatan Serah Terima",
                poin = listOf(
                    "Cantumkan daftar laporan warga atau insiden yang belum selesai ditangani.",
                    "Rinci aset operasional yang sedang dipegang atau dipinjam tim lapangan.",
                    "Dokumentasikan kejadian penting, peringatan cuaca, atau instruksi khusus pimpinan."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Konfirmasi Serah Terima",
                poin = listOf(
                    "Tekan tombol konfirmasi serah terima setelah catatan (minimal 10 karakter) diverifikasi kedua pihak.",
                    "Status shift otomatis berubah menjadi SELESAI sehingga shift baru dapat dimulai."
                )
            ),
            SopStep(
                nomor = 6,
                judul = "Tercatat pada Audit Trail",
                poin = listOf(
                    "Seluruh waktu, pengirim, penerima, dan catatan serah terima tercatat permanen di audit log lokal dan cloud.",
                    "Data riwayat tidak dapat dihapus untuk menjaga akuntabilitas operasional Pusdalops."
                )
            )
        ),
        larangan = listOf(
            "DILARANG meninggalkan posko sebelum serah terima dikonfirmasi oleh petugas pengganti.",
            "DILARANG mengosongkan atau menulis catatan serah terima asal-asalan tanpa status tugas aktif.",
            "DILARANG menghapus atau memanipulasi riwayat shift yang sudah selesai."
        ),
        kewajiban = listOf(
            "WAJIB mengisi checklist AKHIR_SHIFT sebelum mengakhiri masa jaga.",
            "WAJIB menyebutkan secara eksplisit setiap laporan darurat atau SOS yang masih tertunda.",
            "WAJIB melapor kepada Manajer/Kalaksa bila petugas pengganti berhalangan hadir."
        ),
        kontakRujukan = listOf(
            "Pusdalops PB BPBD Kab. Mukomuko" to "Siaga 24 Jam",
            "Kalaksa / Manajer Pusdalops" to "Eskalasi Operasional"
        ),
        versi = "v1.0-2026",
        wajibAck = true
    )
}

object SopChecklistKesiapan {
    val data = SopContent(
        id = "SOP_CHECKLIST_KESIAPAN",
        modul = "Manajemen Shift",
        judul = "SOP Checklist Kesiapan Harian",
        subtitle = "Siap Sebelum Bertugas — Cek Semua Sebelum Bencana Datang",
        acuan = listOf("Perka BNPB 3/2016"),
        langkah = listOf(
            SopStep(
                nomor = 1,
                judul = "Buka Checklist AWAL_SHIFT",
                poin = listOf(
                    "Segera buka form checklist AWAL_SHIFT maksimal 5 menit setelah shift dimulai.",
                    "Pastikan nama petugas, NIP, dan jenis shift (PAGI/SIANG/MALAM) sudah sesuai."
                )
            ),
            SopStep(
                nomor = 2,
                judul = "Cek Perangkat Komunikasi (HT)",
                poin = listOf(
                    "Uji fungsi transmit/receive HT pada kanal operasional BPBD Mukomuko.",
                    "Pastikan kapasitas baterai HT minimal 20% dan sediakan baterai cadangan."
                )
            ),
            SopStep(
                nomor = 3,
                judul = "Cek Kendaraan Operasional",
                poin = listOf(
                    "Periksa kesiapan mesin, rem, lampu rotator, dan kebersihan kendaraan operasional.",
                    "Pastikan indikator bahan bakar (BBM) minimal 25% sebelum siaga."
                )
            ),
            SopStep(
                nomor = 4,
                judul = "Cek Peralatan Darurat & Evakuasi",
                poin = listOf(
                    "Uji kesiapan sirine peringatan dini, kelengkapan kotak P3K, dan laptop operasional.",
                    "Periksa kesiapan genset, pompa air, serta kondisi perahu karet beserta dayung/pelampung."
                )
            ),
            SopStep(
                nomor = 5,
                judul = "Catat Stok Logistik Kritis",
                poin = listOf(
                    "Hitung dan catat jumlah item logistik darurat yang berada pada level stok kritis.",
                    "Masukkan nilai 0 hanya jika seluruh stok logistik utama dalam kondisi aman."
                )
            ),
            SopStep(
                nomor = 6,
                judul = "Simpan & Flag Temuan Otomatis",
                poin = listOf(
                    "Simpan checklist; sistem secara otomatis menandai seluruh item gagal ke dalam daftar peringatan.",
                    "Pastikan status kelulusan kesiapan (allChecksPassed) tercatat pada basis data shift."
                )
            ),
            SopStep(
                nomor = 7,
                judul = "Laporkan Temuan ke Manajer",
                poin = listOf(
                    "Jika terdapat minimal 1 item gagal, segera laporkan ke Manajer/Kalaksa sebelum beroperasi penuh.",
                    "Koordinasikan tindak lanjut perbaikan atau pengisian ulang aset sebelum bencana terjadi."
                )
            )
        ),
        larangan = listOf(
            "DILARANG mencentang kondisi 'Siap/Berfungsi' tanpa melakukan pemeriksaan fisik secara langsung.",
            "DILARANG menunda pengisian checklist AWAL_SHIFT melewati batas waktu awal bertugas.",
            "DILARANG menyembunyikan temuan kerusakan peralatan kritis atau BBM/baterai rendah."
        ),
        kewajiban = listOf(
            "WAJIB menyelesaikan checklist AWAL_SHIFT di awal setiap pergantian jaga.",
            "WAJIB mencatat jumlah item logistik stok kritis secara akurat dan jujur.",
            "WAJIB segera mengeskalasi setiap temuan gagal kepada Manajer/Kalaksa."
        ),
        kontakRujukan = listOf(
            "Pusdalops PB BPBD Kab. Mukomuko" to "Siaga 24 Jam",
            "Bidang Kedaruratan & Logistik" to "Tindak Lanjut Aset & Stok"
        ),
        versi = "v1.0-2026",
        wajibAck = true
    )
}

// =============================================================================
// REGISTRY & PROVIDER TERPUSAT
// =============================================================================

object SopRegistry {
    val all: Map<String, SopContent> = mapOf(
        "SOP_LAPORAN_WARGA" to SopLaporanWarga.data,
        "SOP_KAJI_CEPAT" to SopKajiCepat.data,
        "SOP_DAPUR_WASH" to SopDapurWash.data,
        "SOP_KESEHATAN_KLB" to SopKesehatanKlb.data,
        "SOP_RFL" to SopRfl.data,
        "SOP_GBV" to SopGbv.data,
        "SOP_HUNTARA_GEDSI" to SopHuntaraGedsi.data,
        "SOP_MESH_TRC" to SopMeshTrc.data,
        "SOP_ASET_TRC" to SopAsetTrc.data,
        "SOP_ALAT_BERAT" to SopAlatBerat.data,
        "SOP_SLA_KALAKSA" to SopSlaKalaksa.data,
        "SOP_STATUS_DARURAT" to SopStatusDarurat.data,
        "SOP_OPD" to SopOpd.data,
        "SOP_PERSONIL_SPT" to SopPersonilSpt.data,
        "SOP_REHAB" to SopRehab.data,
        "SOP_DONASI" to SopDonasi.data,
        "SOP_TRANSPARANSI" to SopTransparansi.data,
        "SOP_EWS" to SopEws.data,
        "SOP_SERAH_TERIMA_SHIFT" to SopSerahTerimaShift.data,
        "SOP_CHECKLIST_KESIAPAN" to SopChecklistKesiapan.data
    )
}

object SopProvider {
    fun get(id: String): SopContent? = SopRegistry.all[id]
    fun getByModul(modul: String): SopContent? =
        SopRegistry.all.values.firstOrNull { it.modul.equals(modul, true) }
    fun all(): Collection<SopContent> = SopRegistry.all.values
    fun wajibAckIds(): List<String> =
        SopRegistry.all.values.filter { it.wajibAck }.map { it.id }
}
