package com.example.model

import androidx.annotation.Keep

/**
 * Pilar tema Edukasi Kesiapsiagaan Kebencanaan BPBD Kabupaten Mukomuko.
 */
enum class PreparednessCategory(
    val label: String,
    val emoji: String,
    val badgeColorHex: Long
) {
    EARLY_ACTION("Early Warning → Early Action", "🚨", 0xFFDC2626),
    TAS_SIAGA("Tas Siaga Bencana", "🎒", 0xFFD97706),
    GEMPA_TSUNAMI("Gempa & Tsunami 20-20-20", "🌊", 0xFF0284C7),
    BANJIR_LONGSOR("Banjir & Longsor", "🌧️", 0xFF0D9488),
    KARHUTLA("Karhutla & Gambut", "🔥", 0xFFEA580C),
    KELUARGA_RENTAN("Rencana Keluarga & Rentan", "👨‍👩‍👧‍👦", 0xFF7C3AED),
    ANTI_HOAX("Bijak Informasi & Anti-HOAX", "🛡️", 0xFF16A34A);

    companion object {
        val VALID_NAMES: Set<String> = entries.map { it.name }.toSet()

        fun fromCode(raw: String?): PreparednessCategory {
            val clean = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.name == clean } ?: EARLY_ACTION
        }
    }
}

/**
 * Satu pesan edukasi kesiapsiagaan bencana yang dapat dikirim sebagai notifikasi berkala
 * kepada seluruh masyarakat (baik dari bank bawaan offline maupun tambahan Pusdalops via Cloud).
 */
@Keep
data class PreparednessEducationMessage(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = PreparednessCategory.EARLY_ACTION.name,
    val actionTip: String = "",
    val isCloudCurated: Boolean = false,
    val isActive: Boolean = true,
    val createdByName: String = "Pusdalops-PB BPBD Mukomuko",
    val createdByNip: String = "",
    val createdByRole: String = "Pusdalops-PB",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val categoryEnum: PreparednessCategory
        get() = PreparednessCategory.fromCode(category)

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "id" to id.trim().take(128),
        "title" to title.trim().take(120),
        "body" to body.trim().take(600),
        "category" to categoryEnum.name,
        "actionTip" to actionTip.trim().take(220),
        "isActive" to isActive,
        "createdByName" to createdByName.trim().ifBlank { "Pusdalops-PB BPBD Mukomuko" }.take(150),
        "createdByNip" to createdByNip.trim().take(64),
        "createdByRole" to createdByRole.trim().ifBlank { "Pusdalops-PB" }.take(80),
        "createdAt" to createdAt,
        "updatedAt" to updatedAt
    )

    companion object {
        const val COLLECTION_PREPAREDNESS_EDUCATION = "preparedness_education_messages"
    }
}

/**
 * Preferensi notifikasi edukasi kesiapsiagaan milik pengguna di perangkat.
 */
data class PreparednessNotificationPrefs(
    val enabled: Boolean = true,
    val intervalDays: Int = 1,
    val quietStartHourWib: Int = 20,
    val quietEndHourWib: Int = 8
)

/**
 * Bank pesan edukasi kesiapsiagaan bawaan (100% offline-first) yang terkurasi
 * untuk seluruh masyarakat Kabupaten Mukomuko di 15 Kecamatan.
 */
object PreparednessBuiltInBank {

    val MESSAGES: List<PreparednessEducationMessage> = listOf(
        // --- 1. EARLY WARNING -> EARLY ACTION ---
        PreparednessEducationMessage(
            id = "edu_ea_01",
            title = "Early Warning harus menghasilkan Early Action",
            body = "Peringatan yang berhasil bukan sekadar peringatan yang dikirim, melainkan yang diterima, dipahami, dipercaya dan ditindaklanjuti. Tujuan akhirnya adalah menyelamatkan jiwa.",
            category = PreparednessCategory.EARLY_ACTION.name,
            actionTip = "Bahas bersama keluarga hari ini: ke mana harus menuju jika peringatan dini berbunyi."
        ),
        PreparednessEducationMessage(
            id = "edu_ea_02",
            title = "Kesiapsiagaan Dimulai Sebelum Sirene Berbunyi",
            body = "Saat bencana terjadi, tidak ada waktu untuk mencari tahu apa yang harus dilakukan. Pengetahuan yang dilatih di hari tenang adalah penolong paling cepat di detik-detik genting.",
            category = PreparednessCategory.EARLY_ACTION.name,
            actionTip = "Luangkan 5 menit hari ini membuka menu Panduan & Simulasi Kesiapsiagaan di SIPAGAR KITA."
        ),
        PreparednessEducationMessage(
            id = "edu_ea_03",
            title = "Satu Menit Persiapan Menyelamatkan Satu Keluarga",
            body = "Bencana alam tidak dapat dijadwalkan, tetapi risiko korban jiwa dapat ditekan drastis bila setiap rumah tangga sudah sepakat tentang jalur keluar dan titik kumpul aman.",
            category = PreparednessCategory.EARLY_ACTION.name,
            actionTip = "Tentukan 1 titik kumpul aman di sekitar lingkungan rumah Anda hari ini."
        ),
        PreparednessEducationMessage(
            id = "edu_ea_04",
            title = "Kenali Ancaman di Sekitar Tempat Tinggal Kita",
            body = "Setiap kecamatan di Kabupaten Mukomuko memiliki karakter risiko berbeda: gempa & tsunami di pesisir, banjir di daerah aliran sungai, hingga karhutla di lahan gambut. Mengenali ancaman adalah langkah pertama bertahan.",
            category = PreparednessCategory.EARLY_ACTION.name,
            actionTip = "Cek peta rawan & jalur evakuasi desa Anda di menu Peta Sebaran / KRB Mukomuko."
        ),
        PreparednessEducationMessage(
            id = "edu_ea_05",
            title = "Tangguh Dimulai dari Diri Sendiri & Tetangga",
            body = "Pada 15 menit pertama setelah bencana besar, penolong terdekat bukanlah regu dari jauh, melainkan diri sendiri, keluarga, dan tetangga sebelah rumah.",
            category = PreparednessCategory.EARLY_ACTION.name,
            actionTip = "Kenali tetangga lansia atau ibu hamil di sekitar rumah agar mudah dibantu saat evakuasi."
        ),
        PreparednessEducationMessage(
            id = "edu_ea_06",
            title = "Simpan Nomor Darurat Sebelum Dibutuhkan",
            body = "Kepanikan sering membuat kita lupa nomor penting. Pastikan Call Center 117 BPBD Kabupaten Mukomuko dan kontak perangkat desa tersimpan rapi di ponsel seluruh anggota keluarga.",
            category = PreparednessCategory.EARLY_ACTION.name,
            actionTip = "Gunakan tombol cepat Call Center 117 di layar utama SIPAGAR KITA bila terjadi keadaan darurat."
        ),

        // --- 2. TAS SIAGA BENCANA ---
        PreparednessEducationMessage(
            id = "edu_ts_01",
            title = "Siapkan Tas Siaga Bencana di Tempat Mudah Dijangkau",
            body = "Tas Siaga Bencana bukan tanda ketakutan, melainkan bentuk tanggung jawab melindungi keluarga selama 72 jam pertama sebelum bantuan logistik tiba.",
            category = PreparednessCategory.TAS_SIAGA.name,
            actionTip = "Letakkan Tas Siaga di dekat pintu keluar atau kamar utama agar mudah diraih dalam 10 detik."
        ),
        PreparednessEducationMessage(
            id = "edu_ts_02",
            title = "Amankan Dokumen Penting dalam Map Kedap Air",
            body = "e-KTP, Kartu Keluarga, akta lahir, ijazah, sertifikat, dan buku tabungan sangat krusial saat pemulihan pascabencana. Simpan salinan fisiknya dalam plastik ziplock anti-air dan cadangan digitalnya.",
            category = PreparednessCategory.TAS_SIAGA.name,
            actionTip = "Periksa kembali kelengkapan map dokumen keluarga Anda akhir pekan ini."
        ),
        PreparednessEducationMessage(
            id = "edu_ts_03",
            title = "Cek Berkala Isi Obat & Baterai Tas Siaga",
            body = "Obat rutin keluarga, kotak P3K, senter, baterai cadangan, peluit, dan powerbank perlu diperiksa setiap 6 bulan agar tidak kedaluwarsa atau kehabisan daya saat darurat.",
            category = PreparednessCategory.TAS_SIAGA.name,
            actionTip = "Sertakan peluit darurat di Tas Siaga: suara peluit jauh lebih hemat tenaga dibanding berteriak."
        ),
        PreparednessEducationMessage(
            id = "edu_ts_04",
            title = "Air Minum & Makanan Tahan Lama untuk 3 Hari",
            body = "Saat jaringan listrik dan air bersih terputus akibat bencana, ketersediaan air minum kemasan dan makanan siap santap (biskuit, kurma, makanan kaleng) menjaga stamina keluarga tetap kuat.",
            category = PreparednessCategory.TAS_SIAGA.name,
            actionTip = "Siapkan minimal 2–3 liter air minum per orang untuk kebutuhan darurat awal."
        ),
        PreparednessEducationMessage(
            id = "edu_ts_05",
            title = "Sediakan Uang Tunai Secukupnya & Masker",
            body = "Ketika listrik padam dan jaringan perbankan terganggu, uang tunai pecahan kecil sangat membantu memenuhi kebutuhan mendesak. Jangan lupa masker, jas hujan, dan pakaian ganti kering.",
            category = PreparednessCategory.TAS_SIAGA.name,
            actionTip = "Tambahkan jas hujan lipat dan kain sarung/selimut tipis ke dalam Tas Siaga keluarga."
        ),

        // --- 3. GEMPA & TSUNAMI 20-20-20 ---
        PreparednessEducationMessage(
            id = "edu_gt_01",
            title = "Ingat Prinsip 20-20-20 untuk Wilayah Pesisir",
            body = "Jika gempa kuat terasa lebih dari 20 detik di pesisir Samudra Hindia, Anda memiliki waktu sekitar 20 menit untuk segera mengevakuasi diri ke tempat setinggi minimal 20 meter tanpa menunggu sirene.",
            category = PreparednessCategory.GEMPA_TSUNAMI.name,
            actionTip = "Jadikan guncangan gempa kuat yang lama sebagai peringatan dini alami pertama Anda."
        ),
        PreparednessEducationMessage(
            id = "edu_gt_02",
            title = "Saat Gempa: Berlutut, Berlindung, dan Bertahan",
            body = "Sebagian besar korban gempa terjadi karena tertimpa benda jatuh atau kaca pecah saat berlari panik. Segera berlutut, lindungi kepala di bawah meja kokoh, dan pegang kakinya hingga guncangan berhenti.",
            category = PreparednessCategory.GEMPA_TSUNAMI.name,
            actionTip = "Jauhi lemari tinggi, jendela kaca, dan lampu gantung selama bumi masih berguncang."
        ),
        PreparednessEducationMessage(
            id = "edu_gt_03",
            title = "Evakuasi Tsunami: Utamakan Berjalan Kaki, Bukan Mobil",
            body = "Menggunakan kendaraan bermotor secara bersamaan saat evakuasi tsunami justru memicu kemacetan total di jalur keluar. Berjalan atau berlari cepat menuju dataran tinggi jauh lebih aman.",
            category = PreparednessCategory.GEMPA_TSUNAMI.name,
            actionTip = "Kenali jalur tercepat menuju dataran tinggi terdekat dari rumah, sekolah, dan tempat kerja."
        ),
        PreparednessEducationMessage(
            id = "edu_gt_04",
            title = "Jangan Kembali Sebelum Peringatan Resmi Dicabut",
            body = "Gelombang tsunami bukan hanya satu kali datang—gelombang kedua atau ketiga sering kali lebih tinggi dan mematikan. Tetap bertahan di zona aman hingga BMKG dan BPBD menyatakan situasi aman.",
            category = PreparednessCategory.GEMPA_TSUNAMI.name,
            actionTip = "Pantau terus informasi gempa & tsunami resmi BMKG melalui menu Peringatan Dini SIPAGAR KITA."
        ),
        PreparednessEducationMessage(
            id = "edu_gt_05",
            title = "Tatanan Perabot Rumah yang Aman Gempa",
            body = "Posisikan lemari berat merapat kuat ke dinding, hindari meletakkan barang pecah belah di rak atas tempat tidur, dan pastikan lorong menuju pintu keluar selalu bebas dari barang penghalang.",
            category = PreparednessCategory.GEMPA_TSUNAMI.name,
            actionTip = "Periksa area sekitar tempat tidur keluarga malam ini agar bebas dari benda berat tergantung."
        ),
        PreparednessEducationMessage(
            id = "edu_gt_06",
            title = "Waspada Gempa Susulan Setelah Guncangan Utama",
            body = "Setelah gempa utama reda, keluarlah ke ruang terbuka yang jauh dari bangunan retak, tiang listrik, dan pohon besar. Jangan terburu-buru masuk kembali ke bangunan yang tampak mengalami retakan struktur.",
            category = PreparednessCategory.GEMPA_TSUNAMI.name,
            actionTip = "Gunakan alas kaki saat keluar ruangan untuk melindungi kaki dari pecahan kaca atau puing."
        ),

        // --- 4. BANJIR & TANAH LONGSOR ---
        PreparednessEducationMessage(
            id = "edu_bl_01",
            title = "Matikan Listrik & Cabut Regulator Gas Saat Air Naik",
            body = "Air adalah penghantar listrik yang mematikan. Sebelum genangan masuk ke dalam rumah, segera turunkan MCB meteran listrik dan lepas regulator tabung gas guna mencegah sengatan listrik dan kebakaran.",
            category = PreparednessCategory.BANJIR_LONGSOR.name,
            actionTip = "Pastikan seluruh anggota keluarga dewasa tahu letak sakelar utama (MCB) listrik rumah."
        ),
        PreparednessEducationMessage(
            id = "edu_bl_02",
            title = "Jangan Pernah Menerobos Arus Banjir Deras",
            body = "Air banjir setinggi 15 cm yang mengalir deras dapat menjatuhkan orang dewasa, dan ketinggian 60 cm mampu menghanyutkan kendaraan. Lubang jalan, kabel putus, dan arus bawah tidak terlihat di balik air keruh.",
            category = PreparednessCategory.BANJIR_LONGSOR.name,
            actionTip = "Putar balik atau cari lokasi tinggi yang aman bila jalan tergenang arus deras."
        ),
        PreparednessEducationMessage(
            id = "edu_bl_03",
            title = "Kenali Tanda Awal Tanah Longsor di Musim Hujan",
            body = "Waspadai munculnya retakan tanah baru di lereng, pohon atau tiang yang mulai miring, pintu/jendela rumah tiba-tiba sulit ditutup, serta air sungai atau mata air mendadak keruh kecokelatan.",
            category = PreparednessCategory.BANJIR_LONGSOR.name,
            actionTip = "Segera mengungsi menjauhi tebing bila hujan lebat turun lebih dari 2 jam terus-menerus."
        ),
        PreparednessEducationMessage(
            id = "edu_bl_04",
            title = "Jaga Drainase & Sungai Tetap Bersih Sebelum Hujan Lebat",
            body = "Sebagian besar genangan lokal bermula dari saluran air yang tersumbat sampah dan sedimentasi. Gotong royong membersihkan parit lingkungan adalah investasi kesiapsiagaan paling murah dan efektif.",
            category = PreparednessCategory.BANJIR_LONGSOR.name,
            actionTip = "Periksa selokan di depan rumah dan bersihkan tumpukan daun atau plastik secara berkala."
        ),
        PreparednessEducationMessage(
            id = "edu_bl_05",
            title = "Pantau Tinggi Muka Air Sungai Saat Hujan di Hulu",
            body = "Banjir kiriman dapat datang meskipun di lokasi kita hujan sudah reda. Warga di sekitar DAS Manjunto, Selagan, Air Dikit, dan Sungai Ipuh perlu mewaspadai kenaikan debit air dari arah hulu.",
            category = PreparednessCategory.BANJIR_LONGSOR.name,
            actionTip = "Cek pembaruan cuaca ekstrem dan TMA sungai berkala di menu Hari Ini & Peringatan Dini."
        ),

        // --- 5. KARHUTLA & LAHAN GAMBUT ---
        PreparednessEducationMessage(
            id = "edu_kh_01",
            title = "Jangan Membuka Lahan dengan Cara Membakar",
            body = "Api di lahan gambut dapat menjalar di bawah permukaan tanah selama berminggu-minggu dan sangat sulit dipadamkan. Membuka lahan tanpa bakar melindungi kesehatan anak-anak, ekonomi kebun, serta terhindar dari sanksi hukum.",
            category = PreparednessCategory.KARHUTLA.name,
            actionTip = "Laporkan segera titik api atau kepulan asap mencurigakan lewat menu Laporan Warga SIPAGAR KITA."
        ),
        PreparednessEducationMessage(
            id = "edu_kh_02",
            title = "Waspada Puntung Rokok & Pembakaran Sampah di Musim Kemarau",
            body = "Di musim kering dan angin kencang, satu percikan kecil dari sampah yang dibakar atau puntung rokok yang dibuang sembarangan dapat memicu kebakaran lahan luas dalam hitungan menit.",
            category = PreparednessCategory.KARHUTLA.name,
            actionTip = "Pastikan bara api benar-benar padam sempurna sebelum meninggalkan kebun atau pekarangan."
        ),
        PreparednessEducationMessage(
            id = "edu_kh_03",
            title = "Lindungi Pernapasan Keluarga Saat Kualitas Udara Menurun",
            body = "Asap kebakaran lahan mengandung partikel halus berbahaya bagi paru-paru, terutama balita, lansia, dan penderita asma. Kurangi aktivitas luar ruangan, tutup ventilasi rumah, dan gunakan masker saat udara berkabut asap.",
            category = PreparednessCategory.KARHUTLA.name,
            actionTip = "Pantau indeks kualitas udara (ISPU) harian kecamatan Anda langsung di layar utama aplikasi."
        ),
        PreparednessEducationMessage(
            id = "edu_kh_04",
            title = "Laporkan Titik Api Sedini Mungkin Selagi Masih Kecil",
            body = "Memadamkan api dalam 30 menit pertama jauh lebih mudah dibanding menunggu api membesar hingga berhektare-hektare. Laporan cepat warga berkoordinat GPS sangat membantu tim TRC dan Manggala Agni bergerak tepat sasaran.",
            category = PreparednessCategory.KARHUTLA.name,
            actionTip = "Sertakan foto dan lokasi GPS akurat saat mengirim laporan kejadian melalui SIPAGAR KITA."
        ),

        // --- 6. RENCANA KELUARGA & KELOMPOK RENTAN ---
        PreparednessEducationMessage(
            id = "edu_kr_01",
            title = "Prioritaskan Lansia, Ibu Hamil, Anak & Disabilitas",
            body = "Kelompok rentan membutuhkan waktu lebih lama dan pendampingan khusus saat evakuasi. Tentukan sejak hari ini siapa anggota keluarga yang bertanggung jawab mendampingi lansia atau balita saat situasi darurat.",
            category = PreparednessCategory.KELUARGA_RENTAN.name,
            actionTip = "Siapkan obat rutin dan alat bantu (kacamata/tongkat) di dekat tempat tidur lansia."
        ),
        PreparednessEducationMessage(
            id = "edu_kr_02",
            title = "Sepakati Titik Kumpul Keluarga Jika Terpisah",
            body = "Saat bencana terjadi di siang hari, orang tua di tempat kerja dan anak di sekolah sering terpisah sementara jaringan telepon padat. Sepakati 1 titik kumpul dekat rumah dan 1 kontak keluarga di luar wilayah terdampak.",
            category = PreparednessCategory.KELUARGA_RENTAN.name,
            actionTip = "Ajarkan anak menghafal nama lengkap orang tua, alamat rumah, dan nomor darurat keluarga."
        ),
        PreparednessEducationMessage(
            id = "edu_kr_03",
            title = "Hemat Baterai Ponsel & Gunakan SMS Saat Jaringan Padat",
            body = "Pasca gempa atau banjir besar, saluran telepon suara sering penuh. Aktifkan mode hemat daya dan gunakan pesan teks singkat untuk memberi kabar posisi aman kepada keluarga.",
            category = PreparednessCategory.KELUARGA_RENTAN.name,
            actionTip = "Biasakan menjaga daya baterai ponsel dan powerbank tidak di bawah 30% saat cuaca ekstrem."
        ),
        PreparednessEducationMessage(
            id = "edu_kr_04",
            title = "Latih Simulasi Evakuasi Ringan Bersama Anak di Rumah",
            body = "Anak yang pernah diajak berlatih cara berlindung saat gempa dan berjalan tenang menuju titik kumpul tidak akan mudah syok ketika keadaan darurat benar-benar datang.",
            category = PreparednessCategory.KELUARGA_RENTAN.name,
            actionTip = "Ajak anak mencoba kuis kesiapsiagaan interaktif di menu Simulasi Kesiapsiagaan SIPAGAR KITA."
        ),
        PreparednessEducationMessage(
            id = "edu_kr_05",
            title = "Kenali Lokasi Posko & Pengungsian Desa (Destana)",
            body = "Desa Tangguh Bencana mengandalkan solidaritas warga. Ketahui lokasi balai desa, masjid, lapangan, atau gedung tinggi yang ditetapkan sebagai tempat pengungsian sementara di desa Anda.",
            category = PreparednessCategory.KELUARGA_RENTAN.name,
            actionTip = "Koordinasikan rute evakuasi teraman bersama RT/RW dan perangkat desa setempat."
        ),

        // --- 7. BIJAK INFORMASI & ANTI-HOAX ---
        PreparednessEducationMessage(
            id = "edu_ah_01",
            title = "Saring Sebelum Sharing Saat Situasi Darurat",
            body = "Kabar palsu (HOAX) tentang tsunami atau bendungan jebol dapat memicu kepanikan massal dan kecelakaan di jalan raya. Pastikan setiap informasi kebencanaan berasal dari BMKG, BNPB, atau BPBD Kabupaten Mukomuko.",
            category = PreparednessCategory.ANTI_HOAX.name,
            actionTip = "Selalu cek kebenaran kabar di aplikasi resmi SIPAGAR KITA sebelum meneruskannya ke grup WhatsApp."
        ),
        PreparednessEducationMessage(
            id = "edu_ah_02",
            title = "Gempa Bumi Belum Bisa Diprediksi Tanggal & Jamnya",
            body = "Hingga hari ini belum ada teknologi di dunia yang mampu meramalkan kapan gempa bumi akan terjadi secara pasti. Abaikan pesan berantai yang menyebut jadwal gempa dan fokuslah pada kesiapsiagaan nyata.",
            category = PreparednessCategory.ANTI_HOAX.name,
            actionTip = "Edukasi keluarga agar tidak terpancing ramalan bencana tanpa sumber resmi BMKG."
        ),
        PreparednessEducationMessage(
            id = "edu_ah_03",
            title = "Laporkan Kejadian Nyata dengan Data Akurat",
            body = "Satu laporan warga yang jujur, lengkap dengan foto lapangan dan koordinat GPS akurat, sangat membantu Pusdalops-PB mengirim tim TRC dan bantuan logistik tepat sasaran tanpa tertunda.",
            category = PreparednessCategory.ANTI_HOAX.name,
            actionTip = "Gunakan fitur Laporan Warga hanya untuk kejadian nyata di lapangan agar respons darurat tetap cepat."
        ),
        PreparednessEducationMessage(
            id = "edu_ah_04",
            title = "Pahami Perbedaan Peringatan Waspada, Siaga & Awas",
            body = "Memahami arti warna peringatan dini membantu kita bertindak proporsional: Kuning berarti waspada & pantau, Oranye berarti siaga & bersiap evakuasi, dan Merah berarti segera evakuasi ke zona aman.",
            category = PreparednessCategory.ANTI_HOAX.name,
            actionTip = "Cek status warna peringatan terkini kecamatan Anda di panel Peringatan Dini SIPAGAR KITA."
        ),
        PreparednessEducationMessage(
            id = "edu_ah_05",
            title = "Kesiapsiagaan Adalah Budaya, Bukan Sekadar Reaksi",
            body = "Masyarakat yang selamat dari bencana bukan yang paling beruntung, melainkan yang paling siap. Mari jadikan budaya sadar bencana sebagai kebiasaan harian keluarga Kabupaten Mukomuko.",
            category = PreparednessCategory.ANTI_HOAX.name,
            actionTip = "Bagikan pesan kesiapsiagaan hari ini kepada minimal 1 anggota keluarga atau grup lingkungan Anda."
        )
    )
}
