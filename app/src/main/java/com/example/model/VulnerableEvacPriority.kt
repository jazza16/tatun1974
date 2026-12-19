package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Prioritas evakuasi pra-bencana warga rentan (By-Name By-Address).
 * Dirancang patuh UU No. 24/2007 Ps. 55, Perka BNPB 14/2014, Perban 9/2023,
 * UU 8/2016, PP 42/2020, PP 21/2008, dan UU PDP No. 27/2022.
 */
enum class EvacPriorityTier(val code: String, val label: String, val dispatchWave: String) {
    P1_MERAH("P1_MERAH", "P1 • Kritis (Merah)", "Gelombang 1 — Jemput Prioritas Pertama TRC"),
    P2_ORANYE("P2_ORANYE", "P2 • Tinggi (Oranye)", "Gelombang 2 — Pendampingan & Kursi Roda"),
    P3_KUNING("P3_KUNING", "P3 • Pantau (Kuning)", "Siaga Dini & Damping Keluarga/Kader");

    companion object {
        fun fromCode(code: String?): EvacPriorityTier =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: P3_KUNING

        fun fromScore(score: Int): EvacPriorityTier = when {
            score >= 70 -> P1_MERAH
            score >= 45 -> P2_ORANYE
            else -> P3_KUNING
        }
    }
}

enum class EvacVulnerableCategory(val code: String, val label: String, val baseWeight: Int) {
    BEDRIDDEN_LUMPUH("BEDRIDDEN_LUMPUH", "Lansia/Warga Lumpuh (Bedridden)", 45),
    ALAT_MEDIS_KRITIS("ALAT_MEDIS_KRITIS", "Ketergantungan Alat Medis / Oksigen", 50),
    DISABILITAS_BERAT("DISABILITAS_BERAT", "Disabilitas Fisik/Sensorik/Intelektual", 32),
    HAMIL_RISIKO_TINGGI("HAMIL_RISIKO_TINGGI", "Ibu Hamil Risiko Tinggi", 30),
    ANAK_TANPA_PENDAMPING("ANAK_TANPA_PENDAMPING", "Anak Tanpa Pendamping / Medis", 35),
    LANSIA_RENTAN("LANSIA_RENTAN", "Lansia ≥60 Tahun Mandiri Terbatas", 22),
    BALITA_BAYI("BALITA_BAYI", "Bayi / Balita (0–59 Bln)", 20);

    companion object {
        fun fromCode(code: String?): EvacVulnerableCategory =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: LANSIA_RENTAN
    }
}

enum class EvacHazardZone(val code: String, val label: String, val zoneWeight: Int) {
    TSUNAMI_MERAH("TSUNAMI_MERAH", "Zona Merah Tsunami", 25),
    BANJIR_BANDANG("BANJIR_BANDANG", "Banjir / Banjir Bandang", 20),
    LONGSOR_TINGGI("LONGSOR_TINGGI", "Rawan Tanah Longsor", 22),
    GEMPA_PESISIR("GEMPA_PESISIR", "Gempa / Bangunan Rentan", 15),
    KARHUTLA_ASAP("KARHUTLA_ASAP", "Karhutla / Paparan Asap", 16);

    companion object {
        fun fromCode(code: String?): EvacHazardZone =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: BANJIR_BANDANG
    }
}

enum class RoadAccessLevel(val code: String, val label: String, val accessWeight: Int) {
    RODA_4("RODA_4", "Akses Mobil / Ambulans", 0),
    JALAN_SEMPIT("JALAN_SEMPIT", "Jalan Sempit / Motor Saja", 10),
    TERISOLASI_PERAHU("TERISOLASI_PERAHU", "Terisolasi / Perahu / Tandu", 18);

    companion object {
        fun fromCode(code: String?): RoadAccessLevel =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: RODA_4
    }
}

enum class EvacReadinessStatus(val code: String, val label: String) {
    SIAGA_PRA_BENCANA("SIAGA_PRA_BENCANA", "Siaga Pra-Bencana"),
    DALAM_PENJEMPUTAN("DALAM_PENJEMPUTAN", "Dalam Penjemputan TRC"),
    TEREVAKUASI_AMAN("TEREVAKUASI_AMAN", "Terevakuasi Aman"),
    PERLU_BANTUAN_MEDIS("PERLU_BANTUAN_MEDIS", "Perlu Bantuan Medis");

    companion object {
        fun fromCode(code: String?): EvacReadinessStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: SIAGA_PRA_BENCANA
    }
}

enum class EvacDataSource(val code: String, val label: String) {
    PERANGKAT_DESA("PERANGKAT_DESA", "Perangkat Desa / RT"),
    PUSKESMAS_BIDAN("PUSKESMAS_BIDAN", "Puskesmas / Bidan Desa"),
    POSYANDU_KADER("POSYANDU_KADER", "Kader / Posyandu"),
    ULD_PB_RELAWAN("ULD_PB_RELAWAN", "ULD-PB / Relawan"),
    VERIFIKASI_TRC("VERIFIKASI_TRC", "Verifikasi Langsung TRC");

    companion object {
        fun fromCode(code: String?): EvacDataSource =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: PERANGKAT_DESA
    }
}

data class EvacLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String,
    val operationalImpact: String
)

data class EvacPriorityEvaluation(
    val score: Int,
    val tier: EvacPriorityTier,
    val reasons: List<String>
)

/**
 * 8 Dasar Hukum RI Nyata & Terverifikasi untuk Daftar Prioritas Evakuasi Warga Rentan Pra-Bencana.
 */
object VulnerableEvacLegalBasisCatalog {
    val ALL_REGULATIONS: List<EvacLegalBasisEntry> = listOf(
        EvacLegalBasisEntry(
            id = "uu_24_2007_ps55",
            regulationNumber = "UU No. 24 Tahun 2007 (Pasal 55)",
            title = "Perlindungan Kelompok Rentan dalam Penanggulangan Bencana",
            keyProvision = "Bayi, balita, anak-anak, ibu hamil/menyusui, penyandang disabilitas, dan lanjut usia berhak memperoleh prioritas penyelamatan, evakuasi, pengamanan, pelayanan kesehatan, dan psikososial.",
            operationalImpact = "Menjadi dasar penetapan gelombang jemput P1/P2/P3 sebelum bencana terjadi."
        ),
        EvacLegalBasisEntry(
            id = "perka_bnpb_14_2014",
            regulationNumber = "Perka BNPB No. 14 Tahun 2014",
            title = "Penanganan, Perlindungan & Partisipasi Penyandang Disabilitas dalam PB",
            keyProvision = "Mewajibkan pendataan terpilah ragam disabilitas, alat bantu, kebutuhan komunikasi khusus/bahasa isyarat, dan pendamping saat evakuasi maupun di pengungsian.",
            operationalImpact = "Kolom kebutuhan kursi roda, pendamping khusus, dan alat medis terhubung ke Tab 19 Huntara & GEDSI."
        ),
        EvacLegalBasisEntry(
            id = "perban_bnpb_9_2023",
            regulationNumber = "Perban BNPB No. 9 Tahun 2023",
            title = "Pengelolaan Data Terpilah Kelompok Rentan",
            keyProvision = "Standar nasional pencatatan dan pemutakhiran data terpilah berdasarkan kelompok usia, disabilitas, kondisi kehamilan, dan kebutuhan medis darurat.",
            operationalImpact = "Skema data terpilah lintas Desa/Puskesmas/BPBD tanpa mengekspos PII ke publik."
        ),
        EvacLegalBasisEntry(
            id = "uu_8_2016_ps20",
            regulationNumber = "UU No. 8 Tahun 2016 (Pasal 20)",
            title = "Hak Penyandang Disabilitas atas Perlindungan dari Bencana",
            keyProvision = "Menjamin hak akses informasi peringatan dini yang aksesibel, evakuasi tepat waktu, serta sarana penyelamatan sesuai ragam disabilitas.",
            operationalImpact = "Peringatan dini & penjemputan prioritas bagi warga disabilitas di zona merah."
        ),
        EvacLegalBasisEntry(
            id = "pp_42_2020",
            regulationNumber = "PP No. 42 Tahun 2020",
            title = "Aksesibilitas Permukiman, Pelayanan Publik & Perlindungan dari Bencana",
            keyProvision = "Mengatur kewajiban pemerintah daerah menyediakan aksesibilitas rute, transportasi evakuasi, dan hunian sementara ramah disabilitas.",
            operationalImpact = "Menautkan klasifikasi akses jalan (Roda 4/Sempit/Perahu) dengan jenis alat evakuasi TRC."
        ),
        EvacLegalBasisEntry(
            id = "pp_21_2008_evak",
            regulationNumber = "PP No. 21 Tahun 2008 (Pasal 40–42)",
            title = "Penyelenggaraan Penanggulangan Bencana — Penyelamatan & Evakuasi",
            keyProvision = "Pemerintah daerah wajib menyiapkan kesiapsiagaan evakuasi cepat dan memprioritaskan korban/warga rentan saat status siaga maupun tanggap darurat.",
            operationalImpact = "Daftar pra-bencana memangkas waktu pencarian titik jemput TRC pada jam emas (golden hour)."
        ),
        EvacLegalBasisEntry(
            id = "uu_35_2014_pp_78_2021",
            regulationNumber = "UU No. 35/2014 & PP No. 78/2021",
            title = "Perlindungan Khusus bagi Anak dalam Situasi Darurat",
            keyProvision = "Anak dalam situasi darurat—terutama anak tanpa pendamping atau berkebutuhan medis khusus—wajib mendapatkan prioritas evakuasi, pelindungan, dan reuni keluarga.",
            operationalImpact = "Kategori anak tanpa pendamping terhubung ke Tab 17 (RFL & Reuni Keluarga)."
        ),
        EvacLegalBasisEntry(
            id = "uu_pdp_27_2022_evac",
            regulationNumber = "UU No. 27 Tahun 2022 (UU PDP)",
            title = "Pelindungan Data Pribadi Spesifik (Kesehatan & Alamat)",
            keyProvision = "Data nama lengkap, alamat rinci, nomor telepon, dan kondisi kesehatan merupakan data pribadi spesifik yang wajib dilindungi persetujuan, pembatasan akses RBAC, masking tampilan, dan agregasi non-PII.",
            operationalImpact = "Wajib centang persetujuan PDP saat input; tampilan awal dimasking; Laporan Harian Pusdalops hanya memuat angka agregat non-PII."
        )
    )
}

/**
 * Evaluator murni (JVM-testable) untuk skoring prioritas evakuasi, RBAC ketat,
 * masking UU PDP, validasi input, dan ekspor ringkasan non-PII.
 */
object VulnerableEvacPriorityEvaluator {

    fun canAccessBnba(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) return false
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "kabid", "sekretaris", "koord", "administrasi", "operator", "trc", "logistik",
            "posko", "pencegahan", "kesiapsiagaan", "puskesmas", "dinkes", "dinsos",
            "kesehatan", "medis", "bidan", "perangkat desa", "destana", "uld", "relawan"
        ).any { lower.contains(it) }
    }

    fun evaluatePriority(
        category: EvacVulnerableCategory,
        hazardZone: EvacHazardZone,
        roadAccess: RoadAccessLevel,
        needsMedicalDevice: Boolean,
        needsAmbulanceOrStretcher: Boolean,
        livesAloneNoCaregiver: Boolean
    ): EvacPriorityEvaluation {
        var score = category.baseWeight + hazardZone.zoneWeight + roadAccess.accessWeight
        val reasons = mutableListOf<String>()
        reasons.add(category.label)
        reasons.add(hazardZone.label)
        if (roadAccess != RoadAccessLevel.RODA_4) {
            reasons.add(roadAccess.label)
        }
        if (needsMedicalDevice) {
            score += 18
            reasons.add("Butuh listrik/oksigen/alat medis")
        }
        if (needsAmbulanceOrStretcher) {
            score += 12
            reasons.add("Butuh ambulans/tandu")
        }
        if (livesAloneNoCaregiver) {
            score += 10
            reasons.add("Tinggal sendiri tanpa pendamping")
        }
        val clamped = score.coerceIn(0, 100)
        return EvacPriorityEvaluation(
            score = clamped,
            tier = EvacPriorityTier.fromScore(clamped),
            reasons = reasons
        )
    }

    fun maskFullName(fullName: String): String {
        val parts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) return "***"
        return parts.joinToString(" ") { part ->
            if (part.length <= 2) "${part.first()}*" else "${part.take(2)}***"
        }
    }

    fun maskAddress(addressDetail: String, villageName: String, district: String): String {
        val rtMatch = Regex("(?i)(RT\\s*\\d+[\\s/]*(?:RW\\s*\\d+)?)").find(addressDetail)?.value
        return buildString {
            if (!rtMatch.isNullOrBlank()) {
                append(rtMatch.trim())
                append(", ")
            } else {
                append("[Alamat terlindung UU PDP], ")
            }
            append(villageName.trim().ifBlank { "-" })
            append(", Kec. ")
            append(district.trim().ifBlank { "-" })
        }
    }

    fun maskPhone(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        if (digits.length < 6) return if (digits.isBlank()) "-" else "****"
        return "${digits.take(4)}****${digits.takeLast(2)}"
    }

    fun validateInput(
        officerRole: String,
        fullName: String,
        villageName: String,
        addressDetail: String,
        ageYears: Int,
        pdpConsentConfirmed: Boolean,
        latitude: Double?,
        longitude: Double?
    ): Result<Unit> {
        if (!canAccessBnba(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi BPBD/TRC/Puskesmas/Desa yang dapat mencatat data prioritas rentan."))
        }
        if (fullName.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Nama lengkap warga minimal 3 karakter."))
        }
        if (villageName.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Nama desa/kelurahan minimal 3 karakter."))
        }
        if (addressDetail.trim().length < 5) {
            return Result.failure(IllegalArgumentException("Alamat/RT/patokan jemput minimal 5 karakter."))
        }
        if (ageYears !in 0..120) {
            return Result.failure(IllegalArgumentException("Usia harus berada pada rentang 0–120 tahun."))
        }
        if (latitude != null && (latitude < -11.0 || latitude > 6.5)) {
            return Result.failure(IllegalArgumentException("Latitude berada di luar wilayah Indonesia (-11 s.d. 6.5)."))
        }
        if (longitude != null && (longitude < 94.0 || longitude > 142.0)) {
            return Result.failure(IllegalArgumentException("Longitude berada di luar wilayah Indonesia (94 s.d. 142)."))
        }
        if (!pdpConsentConfirmed) {
            return Result.failure(IllegalArgumentException("Wajib centang konfirmasi persetujuan pendataan sesuai UU PDP No. 27/2022."))
        }
        return Result.success(Unit)
    }

    fun formatTimestampWib(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(millis))
    }

    /**
     * Ringkasan aman **NON-PII** untuk koordinasi WA/grup Camat/Kades/Laporan Pimpinan.
     * Dilarang memuat nama lengkap, alamat rumah rinci, atau nomor HP warga.
     */
    fun buildNonPiiSummaryShareText(
        totalCount: Int,
        p1Count: Int,
        p2Count: Int,
        p3Count: Int,
        medicalDeviceCount: Int,
        ambulanceNeedCount: Int,
        boatNeedCount: Int,
        evacuatedSafeCount: Int
    ): String = buildString {
        appendLine("REKAP PRIORITAS EVAKUASI WARGA RENTAN PRA-BENCANA (NON-PII)")
        appendLine("BPBD Kabupaten Mukomuko • Sinergi Desa, Puskesmas & TRC")
        appendLine("Pemutakhiran: ${formatTimestampWib(System.currentTimeMillis())}")
        appendLine("----------------------------------------")
        appendLine("• Total Warga Rentan Terdata : $totalCount jiwa")
        appendLine("• P1 Kritis (Merah/Gel. 1)   : $p1Count jiwa")
        appendLine("• P2 Tinggi (Oranye/Gel. 2)  : $p2Count jiwa")
        appendLine("• P3 Pantau (Kuning)         : $p3Count jiwa")
        appendLine("• Ketergantungan Alat Medis  : $medicalDeviceCount jiwa")
        appendLine("• Butuh Ambulans / Tandu     : $ambulanceNeedCount jiwa")
        appendLine("• Butuh Akses Perahu Karet   : $boatNeedCount jiwa")
        appendLine("• Status Terevakuasi Aman    : $evacuatedSafeCount jiwa")
        appendLine("----------------------------------------")
        appendLine("Catatan UU PDP 27/2022: Nama, alamat rinci, & kontak pendamping terlindung di dalam modul RBAC petugas.")
        appendLine("Dasar Hukum: UU 24/2007 Ps. 55 • Perka BNPB 14/2014 • Perban 9/2023 • UU 8/2016 • PP 42/2020.")
    }
}
