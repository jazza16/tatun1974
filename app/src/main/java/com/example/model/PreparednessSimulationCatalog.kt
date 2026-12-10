package com.example.model

import android.content.Context

/**
 * Jalur peran edukasi kesiapsiagaan masyarakat sesuai Backlog Master PRD SIPAGAR KITA:
 * Masyarakat Umum, Pelajar (SPAB), dan Perangkat Desa/Kelurahan (Destana) di 15 Kecamatan Mukomuko.
 */
enum class PreparednessAudienceRole(
    val id: String,
    val title: String,
    val shortLabel: String,
    val subtitle: String,
    val badgeTag: String
) {
    MASYARAKAT(
        id = "masyarakat",
        title = "Masyarakat Umum",
        shortLabel = "Masyarakat",
        subtitle = "Kesiapsiagaan keluarga, aturan 20-20-20, tas siaga & lapor cepat 117",
        badgeTag = "Keluarga Tangguh"
    ),
    PELAJAR(
        id = "pelajar",
        title = "Pelajar & Sekolah (SPAB)",
        shortLabel = "Pelajar / SPAB",
        subtitle = "Satuan Pendidikan Aman Bencana, Drop-Cover-Hold On & anti-hoax",
        badgeTag = "SPAB Mukomuko"
    ),
    PERANGKAT_DESA(
        id = "perangkat_desa",
        title = "Perangkat Desa & Kelurahan",
        shortLabel = "Perangkat Desa",
        subtitle = "Destana, Pembuktian Terbalik (Cross-Check) BPBD & aktivasi TES/TEA",
        badgeTag = "Destana / Kades"
    )
}

data class DistrictPreparednessProfile(
    val districtName: String,
    val zoneLabel: String,
    val primaryHazards: List<String>,
    val keyShelterHint: String
)

data class SimulationOption(
    val id: String,
    val label: String,
    val isBestAction: Boolean,
    val points: Int,
    val feedbackTitle: String,
    val feedbackExplanation: String
)

data class SimulationStage(
    val stageNumber: Int,
    val timeMarker: String,
    val situation: String,
    val options: List<SimulationOption>
)

data class InteractiveDisasterScenario(
    val id: String,
    val title: String,
    val hazardType: String,
    val targetRoles: Set<PreparednessAudienceRole>,
    val applicableZones: List<String>,
    val durationLabel: String,
    val legalSopRef: String,
    val briefing: String,
    val stages: List<SimulationStage>
)

data class PreparednessQuizQuestion(
    val id: String,
    val hazardTag: String,
    val targetRoles: Set<PreparednessAudienceRole>,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val sopReference: String
)

data class PreparednessProgressSnapshot(
    val completedScenarioIds: Set<String>,
    val bestQuizScoreByRole: Map<String, Int>,
    val totalDrillsCompleted: Int
) {
    val bestOverallQuizScore: Int
        get() = bestQuizScoreByRole.values.maxOrNull() ?: 0

    val readinessTitle: String
        get() = when {
            completedScenarioIds.size >= 3 && bestOverallQuizScore >= 80 -> "Pelopor Tangguh Bencana"
            completedScenarioIds.size >= 1 || bestOverallQuizScore >= 60 -> "Warga Siaga Madya"
            else -> "Peserta Siaga Pratama"
        }
}

/**
 * Penyimpanan progres latihan & skor terbaik secara lokal (100% Offline, tanpa perlu login).
 */
object PreparednessQuizProgressStore {
    private const val PREFS_NAME = "sipagar_preparedness_sim_quiz_v1"
    private const val KEY_COMPLETED_SCENARIOS = "completed_scenario_ids"
    private const val KEY_TOTAL_DRILLS = "total_drills_completed"
    private const val KEY_BEST_QUIZ_PREFIX = "best_quiz_score_"

    fun loadSnapshot(context: Context): PreparednessProgressSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val completed = prefs.getStringSet(KEY_COMPLETED_SCENARIOS, emptySet()).orEmpty().toSet()
        val totalDrills = prefs.getInt(KEY_TOTAL_DRILLS, 0)
        val scores = PreparednessAudienceRole.entries.associate { role ->
            role.id to prefs.getInt("$KEY_BEST_QUIZ_PREFIX${role.id}", 0)
        }
        return PreparednessProgressSnapshot(
            completedScenarioIds = completed,
            bestQuizScoreByRole = scores,
            totalDrillsCompleted = totalDrills
        )
    }

    fun recordScenarioCompleted(context: Context, scenarioId: String): PreparednessProgressSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val updated = prefs.getStringSet(KEY_COMPLETED_SCENARIOS, emptySet()).orEmpty().toMutableSet()
        updated.add(scenarioId)
        val nextDrills = prefs.getInt(KEY_TOTAL_DRILLS, 0) + 1
        prefs.edit()
            .putStringSet(KEY_COMPLETED_SCENARIOS, updated)
            .putInt(KEY_TOTAL_DRILLS, nextDrills)
            .apply()
        return loadSnapshot(context)
    }

    fun recordQuizScore(context: Context, roleId: String, scorePercent: Int): PreparednessProgressSnapshot {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevBest = prefs.getInt("$KEY_BEST_QUIZ_PREFIX$roleId", 0)
        val nextDrills = prefs.getInt(KEY_TOTAL_DRILLS, 0) + 1
        prefs.edit()
            .putInt("$KEY_BEST_QUIZ_PREFIX$roleId", maxOf(prevBest, scorePercent.coerceIn(0, 100)))
            .putInt(KEY_TOTAL_DRILLS, nextDrills)
            .apply()
        return loadSnapshot(context)
    }
}

/**
 * Katalog Resmi Skenario Simulasi Interaktif & Bank Soal Kuis Kesiapsiagaan
 * berbasis 15 Kecamatan Kabupaten Mukomuko (KRB 2026–2030, RPB 2025–2029, & SOP BPBD).
 */
object PreparednessSimulationCatalog {

    val all15DistrictProfiles: List<DistrictPreparednessProfile> = listOf(
        DistrictPreparednessProfile("Kota Mukomuko", "Pesisir & Hilir DAS", listOf("Gempa & Tsunami", "Banjir Hilir", "Abrasi Pantai"), "Dataran Tinggi / Kantor Bupati & Lapangan Merdeka"),
        DistrictPreparednessProfile("XIV Koto", "Hilir DAS Manjunto", listOf("Banjir Luapan DAS", "Gempa Bumi", "Angin Kencang"), "Halaman Kantor Camat XIV Koto & Lapangan Lubuk Sanai"),
        DistrictPreparednessProfile("Lubuk Pinang", "Hulu–Tengah DAS Manjunto", listOf("Banjir Kiriman", "Gempa Bumi", "Karhutla"), "Lapangan Bola Lubuk Pinang & Halaman Kantor Camat"),
        DistrictPreparednessProfile("Air Manjunto", "Tengah DAS Manjunto", listOf("Banjir Genangan", "Gempa Bumi", "Angin Kencang"), "Lapangan Desa Manjunto Jaya & Kantor Camat Air Manjunto"),
        DistrictPreparednessProfile("V Koto", "Hulu Perbukitan & TNKS", listOf("Tanah Longsor", "Banjir Bandang", "Gempa Bumi"), "Lapangan Terbuka Desa Lalang Luas & Kantor Camat V Koto"),
        DistrictPreparednessProfile("Air Dikit", "Pesisir & DAS Air Dikit", listOf("Gempa & Tsunami", "Banjir DAS Air Dikit", "Gelombang Pasang"), "Halaman Kantor Camat Air Dikit & Jalur Evakuasi Bukit"),
        DistrictPreparednessProfile("Penarik", "Tengah & Lahan Gambut", listOf("Karhutla Gambut", "Banjir", "Gempa Bumi"), "Gedung Kantor Camat Penarik & Lapangan Desa"),
        DistrictPreparednessProfile("Teras Terunjam", "Pesisir & Lahan Gambut", listOf("Gempa & Tsunami", "Karhutla", "Abrasi"), "Lapangan Sepak Bola Teras Terunjam & Kantor Camat"),
        DistrictPreparednessProfile("Selagan Raya", "Hulu Perbukitan & DAS Selagan", listOf("Tanah Longsor", "Banjir Kiriman", "Gempa Bumi"), "Lapangan Terbuka Desa Surian Rekang & Kantor Camat"),
        DistrictPreparednessProfile("Teramang Jaya", "Pesisir & Lahan Gambut", listOf("Gempa & Tsunami", "Karhutla Gambut", "Banjir"), "Lapangan Sepak Bola Pasar Teramang & Kantor Camat"),
        DistrictPreparednessProfile("Pondok Suguh", "Pesisir & Gambut Selatan", listOf("Karhutla Gambut", "Gempa & Tsunami", "Banjir"), "Lapangan Terbuka Desa Talang Baru & Kantor Camat"),
        DistrictPreparednessProfile("Sungai Rumbai", "Tengah & DAS Selatan", listOf("Banjir Luapan", "Karhutla", "Gempa Bumi"), "Lapangan Desa Retak Mudik & Kantor Camat Sungai Rumbai"),
        DistrictPreparednessProfile("Ipuh", "Pesisir Selatan", listOf("Gempa & Tsunami", "Gelombang Pasang", "Banjir"), "Lapangan Sepak Bola Medan Jaya & Halaman Kantor Camat Ipuh"),
        DistrictPreparednessProfile("Malin Deman", "Hulu Perbukitan & TNKS", listOf("Tanah Longsor", "Banjir Bandang", "Karhutla"), "Titik Kumpul Dataran Tinggi Desa & Kantor Camat Malin Deman"),
        DistrictPreparednessProfile("Air Rami", "Perbatasan Selatan & Gambut", listOf("Karhutla", "Banjir", "Gempa Bumi"), "Lapangan Desa & Kompleks Kantor Camat Air Rami")
    )

    fun resolveDistrictProfile(districtName: String): DistrictPreparednessProfile {
        val clean = districtName.trim()
        return all15DistrictProfiles.firstOrNull {
            it.districtName.equals(clean, ignoreCase = true) ||
                clean.contains(it.districtName, ignoreCase = true) ||
                it.districtName.contains(clean, ignoreCase = true)
        } ?: all15DistrictProfiles.first()
    }

    val interactiveScenarios: List<InteractiveDisasterScenario> = listOf(
        InteractiveDisasterScenario(
            id = "sim_gempa_tsunami_20_20_20",
            title = "Simulasi Gempa Kuat & Tsunami Pesisir (Aturan 20-20-20)",
            hazardType = "Gempa Bumi & Tsunami",
            targetRoles = setOf(
                PreparednessAudienceRole.MASYARAKAT,
                PreparednessAudienceRole.PELAJAR,
                PreparednessAudienceRole.PERANGKAT_DESA
            ),
            applicableZones = listOf("Pesisir", "Kota Mukomuko", "Ipuh", "Air Dikit", "Teras Terunjam", "Teramang Jaya"),
            durationLabel = "3 Tahap • ±2 Menit",
            legalSopRef = "SOP Evakuasi 20-20-20 BNPB & KRB Mukomuko 2026–2030",
            briefing = "Guncangan gempa kuat dari zona Megathrust Mentawai–Enggano terasa sangat kencang selama lebih dari 20 detik di wilayah Anda. Ambil keputusan cepat di setiap tahap untuk menyelamatkan diri dan warga sekitar.",
            stages = listOf(
                SimulationStage(
                    stageNumber = 1,
                    timeMarker = "T+00:05 Detik • Guncangan Sedang Berlangsung",
                    situation = "Dinding bergetar hebat, lampu gantung bergoyang, dan beberapa benda mulai jatuh di dalam ruangan/kelas. Apa tindakan PERTAMA yang paling tepat?",
                    options = listOf(
                        SimulationOption(
                            id = "s1_a",
                            label = "Lakukan Drop, Cover, Hold On (merunduk, lindungi kepala di bawah meja kokoh, berpegangan) menjauhi kaca & lemari.",
                            isBestAction = true,
                            points = 35,
                            feedbackTitle = "Tepat! Prosedur Penyelamatan Diri Baku",
                            feedbackExplanation = "Saat guncangan masih berlangsung, risiko cedera terbesar berasal dari reruntuhan plafon, pecahan kaca, dan lemari roboh. Berlindung di bawah meja kokoh melindungi kepala dan leher hingga guncangan mereda."
                        ),
                        SimulationOption(
                            id = "s1_b",
                            label = "Langsung berlari keluar pintu sambil membawa barang berharga dan merekam video.",
                            isBestAction = false,
                            points = 10,
                            feedbackTitle = "Berisiko Tinggi!",
                            feedbackExplanation = "Berlari saat guncangan puncak berisiko terpeleset, tertimpa genteng/kaca yang jatuh di ambang pintu, serta memicu kepanikan massal di koridor."
                        ),
                        SimulationOption(
                            id = "s1_c",
                            label = "Tetap berdiri di dekat jendela kaca untuk melihat kondisi jalan di luar.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Sangat Berbahaya!",
                            feedbackExplanation = "Jendela kaca dapat pecah berhamburan akibat tekanan struktur bangunan saat gempa berlangsung."
                        )
                    )
                ),
                SimulationStage(
                    stageNumber = 2,
                    timeMarker = "T+00:45 Detik • Guncangan Mereda (Durasi >20 Detik)",
                    situation = "Guncangan baru saja berhenti setelah berlangsung sekitar 35 detik, Anda berada kurang dari 1 km dari garis pantai Mukomuko, dan sinyal seluler mulai padat. Apa langkah Anda selanjutnya?",
                    options = listOf(
                        SimulationOption(
                            id = "s2_a",
                            label = "Segera evakuasi mandiri menuju dataran tinggi (>20 meter) atau jalur TES/TEA tanpa menunggu sirine, gunakan prinsip 20-20-20.",
                            isBestAction = true,
                            points = 35,
                            feedbackTitle = "Tepat! Aturan Emas 20-20-20 Diterapkan",
                            feedbackExplanation = "Gempa >20 detik adalah peringatan alami tercepat. Anda memiliki waktu ±20 menit untuk mencapai ketinggian minimal 20 meter atau menjauh ke zona aman darat tanpa menunggu konfirmasi sirene."
                        ),
                        SimulationOption(
                            id = "s2_b",
                            label = "Pergi ke bibir pantai terlebih dahulu untuk memastikan apakah air laut benar-benar surut.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Fatal! Jangan Pernah Menonton ke Pantai",
                            feedbackExplanation = "Tidak semua tsunami diawali surutnya air laut, dan kecepatan gelombang tsunami jauh lebih cepat daripada kecepatan lari manusia."
                        ),
                        SimulationOption(
                            id = "s2_c",
                            label = "Menunggu di dalam rumah sampai ada pesan WhatsApp atau sirene resmi berbunyi.",
                            isBestAction = false,
                            points = 10,
                            feedbackTitle = "Terlambat Merespons Peringatan Alami",
                            feedbackExplanation = "Saat gempa megathrust dekat pesisir, jaringan telekomunikasi dapat terganggu. Guncangan kuat >20 detik sudah menjadi sinyal wajib evakuasi mandiri."
                        )
                    )
                ),
                SimulationStage(
                    stageNumber = 3,
                    timeMarker = "T+12:00 Menit • Tiba di Titik Kumpul Aman (TES/TEA)",
                    situation = "Anda dan keluarga/siswa telah tiba di titik kumpul aman. Beredar pesan berantai tanpa sumber jelas yang menyebut 'air sudah surut total, boleh pulang sekarang'. Apa yang harus dilakukan?",
                    options = listOf(
                        SimulationOption(
                            id = "s3_a",
                            label = "Tetap bertahan di lokasi aman, pantau info resmi BMKG/BPBD melalui SIPAGAR KITA, dan laporkan kondisi darurat lewat Call Center 117 bila ada korban.",
                            isBestAction = true,
                            points = 30,
                            feedbackTitle = "Sempurna! Tangguh & Anti-Hoax",
                            feedbackExplanation = "Gelombang tsunami datang bertahap dan gelombang kedua/ketiga sering lebih tinggi. Kembali ke wilayah pesisir hanya boleh dilakukan setelah pencabutan resmi peringatan dini oleh BMKG & BPBD."
                        ),
                        SimulationOption(
                            id = "s3_b",
                            label = "Langsung pulang ke rumah mengecek harta benda sebelum warga lain kembali.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Sangat Berisiko!",
                            feedbackExplanation = "Gelombang susulan dan gempa susulan (aftershock) masih sangat mungkin terjadi."
                        ),
                        SimulationOption(
                            id = "s3_c",
                            label = "Meneruskan pesan berantai tersebut ke semua grup WhatsApp desa agar warga cepat tahu.",
                            isBestAction = false,
                            points = 5,
                            feedbackTitle = "Memicu Hoax & Kepanikan!",
                            feedbackExplanation = "Menyebarkan informasi belum terverifikasi membahayakan keselamatan publik. Selalu rujuk kanal resmi BMKG dan Pusdalops-PB BPBD Mukomuko."
                        )
                    )
                )
            )
        ),
        InteractiveDisasterScenario(
            id = "sim_banjir_das_manjunto_selagan",
            title = "Simulasi Banjir Kiriman Cepat DAS Manjunto / Selagan / Air Dikit",
            hazardType = "Banjir Luapan DAS",
            targetRoles = setOf(
                PreparednessAudienceRole.MASYARAKAT,
                PreparednessAudienceRole.PERANGKAT_DESA
            ),
            applicableZones = listOf("DAS", "XIV Koto", "Lubuk Pinang", "Air Manjunto", "Air Dikit", "Selagan Raya", "Sungai Rumbai"),
            durationLabel = "3 Tahap • ±2 Menit",
            legalSopRef = "Protokol Hulu–Hilir BWS Sumatera VII & RPB Mukomuko 2025–2029",
            briefing = "Hujan lebat berlangsung >3 jam di wilayah hulu (V Koto / Selagan Raya / TNKS). Tinggi Muka Air (TMA) sungai naik cepat ke status SIAGA dan air mulai menggenangi halaman permukiman bantaran sungai.",
            stages = listOf(
                SimulationStage(
                    stageNumber = 1,
                    timeMarker = "Tahap 1 • Air Mulai Memasuki Teras Rumah (20 cm)",
                    situation = "Air keruh mulai masuk ke lantai rumah sementara listrik PLN masih menyala dan dokumen penting berada di lemari bawah. Langkah prioritas pertama?",
                    options = listOf(
                        SimulationOption(
                            id = "b1_a",
                            label = "Matikan sakelar MCB listrik utama, amankan dokumen penting dalam Tas Siaga kedap air, lalu dampingi lansia/anak ke tempat tinggi.",
                            isBestAction = true,
                            points = 35,
                            feedbackTitle = "Tepat! Keselamatan Listrik & Kelompok Rentan Prioritas",
                            feedbackExplanation = "Sengatan listrik di genangan banjir adalah penyebab korban jiwa paling sering saat banjir permukiman. Kelompok rentan (lansia, balita, ibu hamil, disabilitas) harus dievakuasi lebih awal."
                        ),
                        SimulationOption(
                            id = "b1_b",
                            label = "Biarkan listrik menyala agar tetap bisa mengisi daya HP sambil mengevakuasi perabot berat terlebih dahulu.",
                            isBestAction = false,
                            points = 5,
                            feedbackTitle = "Berbahaya! Risiko Korsleting & Tersengat",
                            feedbackExplanation = "Air banjir bersifat konduktif. Menunda pemutusan MCB saat air sudah memasuki lantai sangat berisiko fatal."
                        ),
                        SimulationOption(
                            id = "b1_c",
                            label = "Menunggu sampai air setinggi pinggang baru bersiap mengungsi.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Terlambat! Arus Dapat Mengisolasi Jalur",
                            feedbackExplanation = "Banjir kiriman dari hulu dapat naik drastis dalam hitungan menit sehingga jalur evakuasi tidak lagi aman dilewati."
                        )
                    )
                ),
                SimulationStage(
                    stageNumber = 2,
                    timeMarker = "Tahap 2 • Menuju Posko Pengungsian",
                    situation = "Jalan penghubung desa tergenang air mengalir deras setinggi lutut (±50 cm) dengan dasar jalan tidak terlihat. Bagaimana sikap Anda?",
                    options = listOf(
                        SimulationOption(
                            id = "b2_a",
                            label = "Jangan menerobos arus deras dengan motor/jalan kaki; pilih jalur alternatif aman yang lebih tinggi atau hubungi BPBD 117 / Kades untuk evakuasi perahu.",
                            isBestAction = true,
                            points = 35,
                            feedbackTitle = "Tepat! Hindari Arus Banjir Tidak Terukur",
                            feedbackExplanation = "Air mengalir setinggi 30 cm sudah mampu menjatuhkan orang dewasa dan menyeret sepeda motor. Lubang drainase terbuka juga tidak terlihat di bawah air keruh."
                        ),
                        SimulationOption(
                            id = "b2_b",
                            label = "Gas motor sekencang-kencangnya menerobos arus agar cepat sampai di kantor camat.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Sangat Berbahaya!",
                            feedbackExplanation = "Kendaraan dapat mogok dan terseret arus banjir dalam hitungan detik."
                        ),
                        SimulationOption(
                            id = "b2_c",
                            label = "Berjalan bergandengan menerobos arus deras tanpa alat bantu pelampung.",
                            isBestAction = false,
                            points = 10,
                            feedbackTitle = "Risiko Hanyut Tinggi",
                            feedbackExplanation = "Tanpa tali pengaman/pelampung dan tim SAR terlatih, arus banjir kiriman sangat berbahaya."
                        )
                    )
                ),
                SimulationStage(
                    stageNumber = 3,
                    timeMarker = "Tahap 3 • Pelaporan Akurat ke Pusdalops BPBD",
                    situation = "Anda ingin melaporkan kondisi banjir desa melalui SIPAGAR KITA agar Tim TRC BPBD segera bergerak efektif. Informasi apa yang wajib disertakan?",
                    options = listOf(
                        SimulationOption(
                            id = "b3_a",
                            label = "Foto kamera langsung ber-GPS kondisi lokasi, ketinggian air perkiraan, jumlah jiwa/kelompok rentan terdampak, dan titik akses aman.",
                            isBestAction = true,
                            points = 30,
                            feedbackTitle = "Laporan Berkualitas & Mempercepat Respon TRC!",
                            feedbackExplanation = "Foto geotag langsung dan data kelompok rentan memungkinkan Pusdalops menentukan kebutuhan perahu karet, logistik, dan prioritas evakuasi secara cepat."
                        ),
                        SimulationOption(
                            id = "b3_b",
                            label = "Kirim foto banjir tahun lalu dari galeri agar laporan terlihat lebih dramatis dan cepat direspons.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Melanggar SOP & Berpotensi Ditandai HOAX!",
                            feedbackExplanation = "Mengirim foto lama/palsu mengganggu alokasi armada darurat dan dapat berujung status HOAX serta pemblokiran perangkat."
                        ),
                        SimulationOption(
                            id = "b3_c",
                            label = "Cukup menulis 'banjir parah' tanpa menyebutkan desa atau kebutuhan mendesak.",
                            isBestAction = false,
                            points = 10,
                            feedbackTitle = "Informasi Kurang Lengkap",
                            feedbackExplanation = "Data lokasi spesifik dan dampak riil sangat penting agar TRC tidak salah sasaran."
                        )
                    )
                )
            )
        ),
        InteractiveDisasterScenario(
            id = "sim_perangkat_desa_destana",
            title = "Simulasi Perangkat Desa: Pembuktian Terbalik & Aktivasi Posko",
            hazardType = "Koordinasi Destana & Cross-Check",
            targetRoles = setOf(PreparednessAudienceRole.PERANGKAT_DESA),
            applicableZones = listOf("Semua 15 Kecamatan"),
            durationLabel = "3 Tahap • ±2 Menit",
            legalSopRef = "SOP Pembuktian Terbalik SIPAGAR KITA & Perka BNPB No. 1/2012 (Destana)",
            briefing = "Sebagai Kepala Desa / Lurah / Perangkat Wilayah, Anda menerima panggilan cross-check (Pembuktian Terbalik) dari Petugas Piket Pusdalops BPBD Mukomuko terkait laporan warga adanya longsor/angin puting beliung di dusun Anda.",
            stages = listOf(
                SimulationStage(
                    stageNumber = 1,
                    timeMarker = "Tahap 1 • Panggilan Pembuktian Terbalik dari Pusdalops BPBD",
                    situation = "Petugas Pusdalops menyampaikan koordinat GPS dan jenis kejadian (tanpa menyebut nama pelapor) untuk verifikasi ada/tidaknya kejadian. Apa langkah tepat Anda?",
                    options = listOf(
                        SimulationOption(
                            id = "d1_a",
                            label = "Segera konfirmasi ke Kadus/RT setempat atau cek langsung lokasi dalam waktu singkat, lalu berikan jawaban faktual ke Pusdalops BPBD.",
                            isBestAction = true,
                            points = 35,
                            feedbackTitle = "Tepat! Pembuktian Terbalik Cepat & Objektif",
                            feedbackExplanation = "Konfirmasi cepat dari Kades/Lurah/Camat memastikan pengerahan TRC & anggaran tepat sasaran untuk kejadian nyata, sekaligus mencegah pengerahan sia-sia akibat laporan palsu."
                        ),
                        SimulationOption(
                            id = "d1_b",
                            label = "Menuntut Pusdalops membocorkan nama & nomor HP pelapor terlebih dahulu sebelum mau mengecek lokasi.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Bertentangan dengan Kebijakan Privasi Pelapor",
                            feedbackExplanation = "Sesuai SOP SIPAGAR KITA, identitas pelapor dirahasiakan saat cross-check untuk melindungi warga yang beritikad baik melapor."
                        ),
                        SimulationOption(
                            id = "d1_c",
                            label = "Langsung menjawab 'tidak ada' tanpa mengecek kondisi dusun karena sedang sibuk rapat.",
                            isBestAction = false,
                            points = 5,
                            feedbackTitle = "Berisiko Mengabaikan Kejadian Nyata!",
                            feedbackExplanation = "Kejadian di dusun terpencil mungkin belum sampai ke balai desa. Verifikasi cepat ke Kadus/RT wajib dilakukan sebelum menyatakan nihil."
                        )
                    )
                ),
                SimulationStage(
                    stageNumber = 2,
                    timeMarker = "Tahap 2 • Kejadian Terkonfirmasi Nyata di Lapangan",
                    situation = "Kadus mengonfirmasi 4 rumah rusak berat dan 1 keluarga memiliki lansia & balita terdampak. Sambil menunggu TRC BPBD tiba, apa prioritas Pemerintah Desa?",
                    options = listOf(
                        SimulationOption(
                            id = "d2_a",
                            label = "Amankan warga ke titik kumpul/balai desa bebas bahaya, data identitas kelompok rentan & kebutuhan mendesak, serta siapkan akses jalan untuk TRC.",
                            isBestAction = true,
                            points = 35,
                            feedbackTitle = "Kepemimpinan Destana yang Tangguh!",
                            feedbackExplanation = "Pendataan awal (jiwa terdampak, lansia/balita/ibu hamil, akses jalan) sangat membantu TRC BPBD dan Dinas Sosial saat tiba menyalurkan bantuan."
                        ),
                        SimulationOption(
                            id = "d2_b",
                            label = "Membiarkan warga bertahan di rumah yang retak/miring agar foto kerusakan tetap utuh saat petugas datang.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Sangat Membahayakan Keselamatan Jiwa!",
                            feedbackExplanation = "Keselamatan jiwa selalu menjadi prioritas tertinggi (UU No. 24/2007). Dokumentasi cukup difoto dari jarak aman."
                        ),
                        SimulationOption(
                            id = "d2_c",
                            label = "Menunggu instruksi tertulis dari kabupaten baru membuka tempat penampungan sementara.",
                            isBestAction = false,
                            points = 10,
                            feedbackTitle = "Terlalu Lambat di Masa Kritis",
                            feedbackExplanation = "Pemerintah desa berwenang mengambil langkah penyelamatan awal di lokasi kejadian sambil berkoordinasi intensif dengan Camat & BPBD."
                        )
                    )
                ),
                SimulationStage(
                    stageNumber = 3,
                    timeMarker = "Tahap 3 • Koordinasi Lanjutan & Pemulihan Awal",
                    situation = "Tim TRC BPBD tiba di desa membawa logistik darurat. Bagaimana tata kelola distribusi yang akuntabel?",
                    options = listOf(
                        SimulationOption(
                            id = "d3_a",
                            label = "Verifikasi bersama berita acara/surat jalan logistik, utamakan keluarga terdampak langsung & kelompok rentan, serta dokumentasikan bukti serah terima.",
                            isBestAction = true,
                            points = 30,
                            feedbackTitle = "Akuntabel, Transparan & Tepat Sasaran!",
                            feedbackExplanation = "Sinergi pencatatan Desa + Surat Jalan Logistik SIPAGAR KITA menjamin bantuan tepat sasaran dan siap diaudit kapan saja."
                        ),
                        SimulationOption(
                            id = "d3_b",
                            label = "Membagikan logistik tanpa pencatatan penerima agar cepat selesai.",
                            isBestAction = false,
                            points = 5,
                            feedbackTitle = "Rawan Salah Sasaran & Kendala Audit",
                            feedbackExplanation = "Tanpa pencatatan penerima, keluarga rentan berisiko terlewat dan pertanggungjawaban bantuan menjadi lemah."
                        ),
                        SimulationOption(
                            id = "d3_c",
                            label = "Menyimpan seluruh logistik di gudang desa hingga sepekan kemudian.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Menghambat Penanganan Darurat!",
                            feedbackExplanation = "Logistik tanggap darurat ditujukan untuk kebutuhan segera penyintas di lokasi bencana."
                        )
                    )
                )
            )
        ),
        InteractiveDisasterScenario(
            id = "sim_karhutla_gambut_pelajar",
            title = "Simulasi Karhutla Lahan Gambut & Kabut Asap (SPAB & Warga)",
            hazardType = "Karhutla & Kualitas Udara",
            targetRoles = setOf(
                PreparednessAudienceRole.MASYARAKAT,
                PreparednessAudienceRole.PELAJAR,
                PreparednessAudienceRole.PERANGKAT_DESA
            ),
            applicableZones = listOf("Gambut", "Penarik", "Teramang Jaya", "Pondok Suguh", "Teras Terunjam", "Air Rami"),
            durationLabel = "3 Tahap • ±2 Menit",
            legalSopRef = "SOP Pengendalian Karhutla BPBD & Monitoring Hotspot FIRMS/GEOMIMO",
            briefing = "Musim kemarau panjang melanda wilayah lahan gambut Mukomuko. Terlihat kepulan asap pekat di tepi kebun/semak dekat permukiman dan sekolah, serta indeks kualitas udara (ISPU) memburuk.",
            stages = listOf(
                SimulationStage(
                    stageNumber = 1,
                    timeMarker = "Tahap 1 • Melihat Titik Api Awal di Lahan Gambut",
                    situation = "Anda melihat api mulai membakar semak gambut selebar 5 meter dan angin bertiup cukup kencang. Apa tindakan yang paling aman?",
                    options = listOf(
                        SimulationOption(
                            id = "k1_a",
                            label = "Jaga jarak aman melawan arah asap, segera laporkan lokasi via SIPAGAR KITA (foto GPS) atau Call Center 117 / Damkar & kabari perangkat desa.",
                            isBestAction = true,
                            points = 35,
                            feedbackTitle = "Tepat! Deteksi Dini Cepat & Aman",
                            feedbackExplanation = "Api di lahan gambut menjalar di bawah permukaan tanah. Pelaporan cepat beserta koordinat GPS memungkinkan tim BPBD, Manggala Agni, dan Damkar memadamkan sebelum meluas."
                        ),
                        SimulationOption(
                            id = "k1_b",
                            label = "Masuk mendekat ke tengah asap tebal seorang diri untuk memadamkan dengan ranting tanpa APD.",
                            isBestAction = false,
                            points = 5,
                            feedbackTitle = "Berbahaya! Risiko Terjebak Asap & Bara Bawah Tanah",
                            feedbackExplanation = "Tanah gambut yang terbakar dapat amblas dan asap pekat menyebabkan sesak napas akut."
                        ),
                        SimulationOption(
                            id = "k1_c",
                            label = "Membiarkannya karena mengira itu pembakaran sampah biasa yang akan padam sendiri.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Berisiko Menjadi Karhutla Besar!",
                            feedbackExplanation = "Di lahan gambut saat kemarau, api kecil cepat meluas menjadi kebakaran puluhan hektare."
                        )
                    )
                ),
                SimulationStage(
                    stageNumber = 2,
                    timeMarker = "Tahap 2 • Kabut Asap Mulai Masuk Lingkungan Sekolah/Rumah",
                    situation = "Kualitas udara masuk kategori Tidak Sehat (PM2.5 tinggi) dan bau asap menyengat. Apa langkah perlindungan kesehatan untuk siswa dan keluarga?",
                    options = listOf(
                        SimulationOption(
                            id = "k2_a",
                            label = "Kurangi aktivitas luar ruangan/olahraga, tutup jendela, pakai masker N95/medis saat harus keluar, dan perbanyak minum air putih.",
                            isBestAction = true,
                            points = 35,
                            feedbackTitle = "Tepat! Perlindungan Saluran Pernapasan Optimal",
                            feedbackExplanation = "Partikel halus PM2.5 dari asap gambut sangat berbahaya bagi paru-paru anak, lansia, dan penderita asma."
                        ),
                        SimulationOption(
                            id = "k2_b",
                            label = "Tetap mengadakan lomba lari di lapangan terbuka agar tubuh lebih kuat melawan asap.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Sangat Membahayakan Kesehatan!",
                            feedbackExplanation = "Aktivitas fisik berat saat kabut asap meningkatkan volume partikel beracun yang terhirup ke paru-paru."
                        ),
                        SimulationOption(
                            id = "k2_c",
                            label = "Membuka semua pintu dan jendela lebar-lebar agar asap cepat lewat.",
                            isBestAction = false,
                            points = 5,
                            feedbackTitle = "Kurang Tepat",
                            feedbackExplanation = "Membuka jendela saat indeks udara di luar buruk justru memasukkan konsentrasi PM2.5 lebih tinggi ke dalam ruangan."
                        )
                    )
                ),
                SimulationStage(
                    stageNumber = 3,
                    timeMarker = "Tahap 3 • Pencegahan Berkelanjutan di 15 Kecamatan",
                    situation = "Apa kebiasaan pencegahan Karhutla yang paling efektif dilakukan oleh warga, pelajar, dan perangkat desa?",
                    options = listOf(
                        SimulationOption(
                            id = "k3_a",
                            label = "Tidak membuka lahan dengan membakar, tidak membuang puntung rokok sembarangan, serta aktif memantau peta titik panas di SIPAGAR KITA.",
                            isBestAction = true,
                            points = 30,
                            feedbackTitle = "Benar! Zero Burning & Kewaspadaan Dini",
                            feedbackExplanation = "Pencegahan sejak dini jauh lebih efektif dan hemat biaya daripada pemadaman kebakaran gambut."
                        ),
                        SimulationOption(
                            id = "k3_b",
                            label = "Membakar semak kering di siang terik asal dijaga satu ember air.",
                            isBestAction = false,
                            points = 0,
                            feedbackTitle = "Sangat Berisiko & Melanggar Aturan!",
                            feedbackExplanation = "Angin siang hari cepat menerbangkan bara api ke lahan kering di sekitarnya."
                        ),
                        SimulationOption(
                            id = "k3_c",
                            label = "Menunggu kabut asap tebal dulu baru mulai mencari masker.",
                            isBestAction = false,
                            points = 10,
                            feedbackTitle = "Kurang Siaga",
                            feedbackExplanation = "Masker dan obat dasar pernapasan sebaiknya sudah tersedia di Tas Siaga Bencana."
                        )
                    )
                )
            )
        )
    )

    val quizBank: List<PreparednessQuizQuestion> = listOf(
        PreparednessQuizQuestion(
            id = "q_20_20_20",
            hazardTag = "Tsunami",
            targetRoles = setOf(PreparednessAudienceRole.MASYARAKAT, PreparednessAudienceRole.PELAJAR, PreparednessAudienceRole.PERANGKAT_DESA),
            question = "Apa makna aturan evakuasi mandiri '20-20-20' saat gempa kuat dirasakan di wilayah pesisir Kabupaten Mukomuko?",
            options = listOf(
                "Gempa >20 detik, punya waktu ±20 menit evakuasi, menuju ketinggian minimal 20 meter",
                "Menunggu 20 menit di rumah, bawa 20 kg barang, berlari sejauh 20 km",
                "Hubungi 20 tetangga, tunggu 20 sirine, kumpul dalam 20 jam",
                "Foto lokasi 20 kali lalu kirim ke 20 grup WhatsApp"
            ),
            correctIndex = 0,
            explanation = "Prinsip 20-20-20 BNPB: bila gempa kuat terasa >20 detik di pesisir, segera evakuasi mandiri dalam 20 menit ke tempat aman berketinggian ≥20 meter tanpa menunggu sirine.",
            sopReference = "SOP Evakuasi Tsunami BNPB & KRB Mukomuko"
        ),
        PreparednessQuizQuestion(
            id = "q_call_center",
            hazardTag = "Layanan Darurat",
            targetRoles = setOf(PreparednessAudienceRole.MASYARAKAT, PreparednessAudienceRole.PELAJAR, PreparednessAudienceRole.PERANGKAT_DESA),
            question = "Nomor panggilan darurat bebas pulsa resmi BPBD / BNPB dan Layanan Darurat Daerah Kabupaten Mukomuko adalah...",
            options = listOf(
                "117 (BPBD/BNPB) dan 112 (Nomor Tunggal Panggilan Darurat)",
                "14045 dan 1500",
                "900 dan 999",
                "108 dan 147"
            ),
            correctIndex = 0,
            explanation = "Call Center 117 terhubung langsung ke layanan kebencanaan BPBD/BNPB, sedangkan 112 merupakan Nomor Tunggal Panggilan Darurat Kabupaten Mukomuko.",
            sopReference = "SOP Pusdalops-PB BPBD Mukomuko"
        ),
        PreparednessQuizQuestion(
            id = "q_drop_cover",
            hazardTag = "Gempa Bumi",
            targetRoles = setOf(PreparednessAudienceRole.MASYARAKAT, PreparednessAudienceRole.PELAJAR),
            question = "Saat gempa bumi terjadi ketika pelajar berada di dalam ruang kelas lantai 1, tindakan pertama yang benar adalah...",
            options = listOf(
                "Berdesakan berlari keluar pintu secepat mungkin",
                "Drop, Cover, Hold On di bawah meja belajar yang kokoh sambil melindungi kepala",
                "Berdiri menempel di dinding kaca jendela",
                "Duduk diam tanpa melindungi kepala"
            ),
            correctIndex = 1,
            explanation = "Pada standar SPAB (Satuan Pendidikan Aman Bencana), siswa wajib melakukan Drop, Cover, Hold On selama guncangan, lalu keluar tertib ke titik kumpul setelah guncangan mereda.",
            sopReference = "Permendikbud SPAB & SOP Gempa BNPB"
        ),
        PreparednessQuizQuestion(
            id = "q_tas_siaga",
            hazardTag = "Tas Siaga",
            targetRoles = setOf(PreparednessAudienceRole.MASYARAKAT, PreparednessAudienceRole.PELAJAR),
            question = "Barang manakah yang WAJIB disiapkan di dalam Tas Siaga Bencana (Emergency Go-Bag) keluarga untuk bertahan 72 jam pertama?",
            options = listOf(
                "Dokumen penting kedap air, air minum, makanan tahan lama, P3K, senter, peluit, dan masker",
                "Televisi, kipas angin, dan koleksi buku pelajaran berat",
                "Peralatan masak besar dan perabot kaca",
                "Hanya uang tunai tanpa air minum dan obat-obatan"
            ),
            correctIndex = 0,
            explanation = "Tas Siaga dirancang ringkas namun lengkap untuk menopang keselamatan keluarga selama 3 hari (72 jam) pertama pasca bencana sebelum bantuan logistik tiba penuh.",
            sopReference = "Master PRD BAB 2 & Panduan Tas Siaga BNPB"
        ),
        PreparednessQuizQuestion(
            id = "q_banjir_listrik",
            hazardTag = "Banjir",
            targetRoles = setOf(PreparednessAudienceRole.MASYARAKAT, PreparednessAudienceRole.PERANGKAT_DESA),
            question = "Ketika air banjir mulai menggenangi lantai dalam rumah, tindakan pengamanan instalasi yang paling prioritas adalah...",
            options = listOf(
                "Menyalakan semua lampu rumah agar terang",
                "Mematikan sakelar utama listrik (MCB) dan mencabut peralatan elektronik",
                "Memindahkan kulkas saat masih tersambung ke stopkontak",
                "Membiarkan listrik menyala selama belum padam dari PLN"
            ),
            correctIndex = 1,
            explanation = "Mematikan MCB utama mencegah bahaya tersetrum dan korsleting listrik yang sering menimbulkan korban jiwa saat banjir permukiman.",
            sopReference = "SOP Siaga Banjir BPBD Mukomuko"
        ),
        PreparednessQuizQuestion(
            id = "q_pembuktian_terbalik",
            hazardTag = "Anti-HOAX & Cross-Check",
            targetRoles = setOf(PreparednessAudienceRole.PERANGKAT_DESA, PreparednessAudienceRole.MASYARAKAT),
            question = "Bagaimana mekanisme 'Pembuktian Terbalik (Cross-Check)' Pusdalops BPBD Mukomuko dalam memvalidasi laporan warga di SIPAGAR KITA?",
            options = listOf(
                "Memeriksa foto GPS langsung dan mengonfirmasi kebenaran kejadian kepada Kades, Lurah, atau Camat setempat tanpa membuka identitas pelapor",
                "Langsung menyebarkan nomor HP pelapor ke media sosial",
                "Mengabaikan laporan warga jika belum viral di media sosial",
                "Menunggu 7 hari sebelum memeriksa lokasi"
            ),
            correctIndex = 0,
            explanation = "Metode Pembuktian Terbalik memastikan setiap laporan warga ditindaklanjuti secara objektif, cepat, dan akuntabel bersama pemangku wilayah setempat sambil menjaga kerahasiaan identitas pelapor.",
            sopReference = "SOP Validasi & Kebijakan Privasi SIPAGAR KITA"
        ),
        PreparednessQuizQuestion(
            id = "q_longsor_tanda",
            hazardTag = "Tanah Longsor",
            targetRoles = setOf(PreparednessAudienceRole.MASYARAKAT, PreparednessAudienceRole.PELAJAR, PreparednessAudienceRole.PERANGKAT_DESA),
            question = "Tanda alam awal potensi tanah longsor di wilayah perbukitan (seperti V Koto, Selagan Raya, Malin Deman) yang mengharuskan warga segera menjauh adalah...",
            options = listOf(
                "Muncul retakan baru di lereng, pohon/tiang mulai miring, dan air mata air tiba-tiba keruh saat hujan deras",
                "Cuaca cerah berangin sepoi-sepoi di pagi hari",
                "Suara burung berkicau normal di pepohonan",
                "Jalan beraspal kering tanpa genangan"
            ),
            correctIndex = 0,
            explanation = "Retakan tanah memanjang, rembesan air keruh mendadak, serta miringnya pohon/tiang listrik di lereng curam saat hujan deras merupakan tanda kritis pergerakan tanah.",
            sopReference = "KRB Mukomuko 2026–2030 (Zona Longsor Hulu)"
        ),
        PreparednessQuizQuestion(
            id = "q_kelompok_rentan",
            hazardTag = "Perlindungan Rentan",
            targetRoles = setOf(PreparednessAudienceRole.PERANGKAT_DESA, PreparednessAudienceRole.MASYARAKAT),
            question = "Siapa yang mendapat prioritas utama evakuasi dan perlindungan di lokasi pengungsian (TES/TEA) sesuai UU No. 24 Tahun 2007?",
            options = listOf(
                "Kelompok rentan: bayi/balita, anak-anak, ibu hamil/menyusui, lansia, dan penyandang disabilitas",
                "Warga yang memiliki kendaraan pribadi paling cepat",
                "Hanya pemilik bangunan bertingkat",
                "Warga yang terakhir mendaftar di posko"
            ),
            correctIndex = 0,
            explanation = "Pasal 55 UU No. 24 Tahun 2007 mengamanatkan perlindungan prioritas penyelamatan, evakuasi, dan layanan dasar bagi kelompok rentan.",
            sopReference = "UU No. 24 Tahun 2007 Pasal 55 & RPB 2025–2029"
        ),
        PreparednessQuizQuestion(
            id = "q_anti_hoax_pelajar",
            hazardTag = "Literasi Digital & Anti-HOAX",
            targetRoles = setOf(PreparednessAudienceRole.PELAJAR, PreparednessAudienceRole.MASYARAKAT),
            question = "Jika menerima pesan viral tentang 'akan terjadi tsunami besar malam ini jam 22.00 tepat', sikap pelajar dan warga yang cerdas adalah...",
            options = listOf(
                "Langsung menyebarkannya ke semua grup agar cepat viral",
                "Tidak menyebarkan pesan tersebut karena gempa/tsunami belum dapat diprediksi waktu pastinya, lalu cek info resmi BMKG & SIPAGAR KITA",
                "Mengirim laporan palsu di aplikasi agar petugas datang",
                "Mematikan seluruh alat komunikasi dan panik di jalan raya"
            ),
            correctIndex = 1,
            explanation = "Hingga saat ini ilmu pengetahuan belum dapat memprediksi jam pasti terjadinya gempa bumi. Pesan berantai semacam itu adalah HOAX dan merugikan keselamatan publik.",
            sopReference = "Edukasi Anti-HOAX BMKG & BPBD Mukomuko"
        ),
        PreparednessQuizQuestion(
            id = "q_foto_laporan_warga",
            hazardTag = "Pelaporan Warga",
            targetRoles = setOf(PreparednessAudienceRole.MASYARAKAT, PreparednessAudienceRole.PELAJAR, PreparednessAudienceRole.PERANGKAT_DESA),
            question = "Mengapa SIPAGAR KITA menggunakan kamera langsung ber-stempel GPS (anti-galeri) saat warga mengirim laporan bencana?",
            options = listOf(
                "Agar lokasi, waktu, dan kondisi kejadian terverifikasi akurat sehingga Tim TRC cepat tiba di titik tepat serta mencegah laporan palsu (HOAX)",
                "Agar ukuran foto menjadi sebesar mungkin",
                "Hanya untuk hiasan tampilan aplikasi",
                "Supaya warga tidak bisa melapor pada malam hari"
            ),
            correctIndex = 0,
            explanation = "Foto kamera langsung berstempel koordinat GPS dan waktu WIB membantu Pusdalops BPBD memvalidasi keaslian laporan dan mengarahkan navigasi TRC tepat ke lokasi kejadian.",
            sopReference = "SOP Pelaporan Warga SIPAGAR KITA"
        )
    )

    fun questionsForRole(role: PreparednessAudienceRole): List<PreparednessQuizQuestion> {
        val roleSpecific = quizBank.filter { role in it.targetRoles }
        val remaining = quizBank.filterNot { role in it.targetRoles }
        return (roleSpecific + remaining).take(8)
    }

    fun scenariosForRole(role: PreparednessAudienceRole): List<InteractiveDisasterScenario> {
        val primary = interactiveScenarios.filter { role in it.targetRoles }
        val others = interactiveScenarios.filterNot { role in it.targetRoles }
        return primary + others
    }
}
