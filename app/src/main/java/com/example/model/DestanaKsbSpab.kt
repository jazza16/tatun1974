package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class DestanaIndicatorCategory(val code: String, val label: String) {
    LEGISLASI("LEGISLASI", "I. Legislasi"),
    PERENCANAAN("PERENCANAAN", "II. Perencanaan"),
    KELEMBAGAAN("KELEMBAGAAN", "III. Kelembagaan"),
    PENDANAAN("PENDANAAN", "IV. Pendanaan"),
    KAPASITAS("KAPASITAS", "V. Pengembangan Kapasitas"),
    PENYELENGGARAAN_PB("PENYELENGGARAAN_PB", "VI. Penyelenggaraan PB")
}

data class DestanaIndicatorDef(
    val number: Int,
    val category: DestanaIndicatorCategory,
    val shortTitle: String,
    val criteriaHint: String
)

enum class DestanaTier(val code: String, val label: String, val rangeLabel: String) {
    PRATAMA("PRATAMA", "Destana Pratama", "20–35"),
    MADYA("MADYA", "Destana Madya", "36–50"),
    UTAMA("UTAMA", "Destana Utama", "51–60");

    companion object {
        fun fromScore(totalScore: Int): DestanaTier = when {
            totalScore >= 51 -> UTAMA
            totalScore >= 36 -> MADYA
            else -> PRATAMA
        }

        fun fromCode(code: String?): DestanaTier =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: PRATAMA
    }
}

enum class CommunityProgramType(val code: String, val label: String) {
    DESTANA("DESTANA", "Destana"),
    KSB("KSB", "KSB (Kemensos)"),
    SPAB("SPAB", "SPAB (Sekolah)");

    companion object {
        fun fromCode(code: String?): CommunityProgramType =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: KSB
    }
}

enum class DrillStatus(val code: String, val label: String) {
    DIJADWALKAN("DIJADWALKAN", "Dijadwalkan"),
    SELESAI_TERVERIFIKASI("SELESAI_TERVERIFIKASI", "Selesai / BA"),
    DITUNDA("DITUNDA", "Ditunda");

    companion object {
        fun fromCode(code: String?): DrillStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: DIJADWALKAN
    }
}

data class CommunityLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String,
    val operationalImpact: String
)

data class DestanaScoreEvaluation(
    val scores: List<Int>,
    val totalScore: Int,
    val tier: DestanaTier,
    val percent: Int,
    val weakIndicatorNumbers: List<Int>
)

/**
 * 20 Indikator Resmi Penilaian Desa/Kelurahan Tangguh Bencana (Destana)
 * berdasarkan Lampiran Perka BNPB Nomor 1 Tahun 2012.
 * Skoring per indikator: 1 = Belum/Rintisan, 2 = Berkembang, 3 = Melembaga/Optimal.
 * Total skor: 20–35 (Pratama), 36–50 (Madya), 51–60 (Utama).
 */
object DestanaIndicatorCatalog {
    const val INDICATOR_COUNT = 20

    val TWENTY_INDICATORS: List<DestanaIndicatorDef> = listOf(
        DestanaIndicatorDef(1, DestanaIndicatorCategory.LEGISLASI, "Perdes/Kebijakan PB & PRB", "Peraturan desa/kelurahan terkait PB/PRB"),
        DestanaIndicatorDef(2, DestanaIndicatorCategory.PERENCANAAN, "Dokumen RPB / RAK / Renkon", "Rencana PB, Aksi Komunitas & Kontingensi desa"),
        DestanaIndicatorDef(3, DestanaIndicatorCategory.KELEMBAGAAN, "Forum PRB Desa", "Keberadaan dan keaktifan Forum PRB setempat"),
        DestanaIndicatorDef(4, DestanaIndicatorCategory.KELEMBAGAAN, "Relawan PB Desa", "Tim siaga bencana desa terdata & aktif"),
        DestanaIndicatorDef(5, DestanaIndicatorCategory.KELEMBAGAAN, "Kerjasama Antar Pelaku", "Jejaring desa/kecamatan/OPD/dunia usaha/PMI"),
        DestanaIndicatorDef(6, DestanaIndicatorCategory.PENDANAAN, "Dana Tanggap Darurat", "Ketersediaan akses dana darurat desa (APBDes)"),
        DestanaIndicatorDef(7, DestanaIndicatorCategory.PENDANAAN, "Dana PRB / Mitigasi", "Alokasi rutin anggaran pengurangan risiko"),
        DestanaIndicatorDef(8, DestanaIndicatorCategory.KAPASITAS, "Pelatihan Pemdes/Kelurahan", "Peningkatan kapasitas aparatur desa"),
        DestanaIndicatorDef(9, DestanaIndicatorCategory.KAPASITAS, "Pelatihan Tim Relawan", "Pelatihan SAR dasar, P3K, dapur umum, dll."),
        DestanaIndicatorDef(10, DestanaIndicatorCategory.KAPASITAS, "Pelatihan Warga Desa", "Sosialisasi/edukasi kesiapsiagaan warga"),
        DestanaIndicatorDef(11, DestanaIndicatorCategory.KAPASITAS, "Partisipasi Aktif Warga", "Keterlibatan warga inklusif dalam PRBBK"),
        DestanaIndicatorDef(12, DestanaIndicatorCategory.KAPASITAS, "Pelibatan Perempuan", "Keterwakilan perempuan di relawan & keputusan"),
        DestanaIndicatorDef(13, DestanaIndicatorCategory.PENYELENGGARAAN_PB, "Peta & Analisis Risiko", "Peta bahaya/kerentanan/kapasitas partisipatif"),
        DestanaIndicatorDef(14, DestanaIndicatorCategory.PENYELENGGARAAN_PB, "Jalur Evakuasi & Pengungsian", "Rute aman, titik kumpul mikro & tempat mengungsi"),
        DestanaIndicatorDef(15, DestanaIndicatorCategory.PENYELENGGARAAN_PB, "Sistem Peringatan Dini Lokal", "SPDBM / kentongan / radio / EWS berbasis warga"),
        DestanaIndicatorDef(16, DestanaIndicatorCategory.PENYELENGGARAAN_PB, "Mitigasi Struktural (Fisik)", "Talud, drainase, penahan tebing, rambu evakuasi"),
        DestanaIndicatorDef(17, DestanaIndicatorCategory.PENYELENGGARAAN_PB, "Pola Ketahanan Ekonomi", "Diversifikasi usaha/lumbung pangan lokal"),
        DestanaIndicatorDef(18, DestanaIndicatorCategory.PENYELENGGARAAN_PB, "Perlindungan Kelompok Rentan", "Layanan kesehatan lansia/anak/bumil/disabilitas"),
        DestanaIndicatorDef(19, DestanaIndicatorCategory.PENYELENGGARAAN_PB, "Pengelolaan SDA untuk PRB", "Penghijauan, konservasi pesisir/mangrove/DAS"),
        DestanaIndicatorDef(20, DestanaIndicatorCategory.PENYELENGGARAAN_PB, "Perlindungan Aset Produktif", "Proteksi lahan, ternak, perahu & sarana vital")
    )
}

/**
 * 8 Dasar Hukum RI Nyata & Terverifikasi untuk Modul Destana, KSB & SPAB.
 */
object DestanaKsbSpabLegalBasisCatalog {
    val ALL_REGULATIONS: List<CommunityLegalBasisEntry> = listOf(
        CommunityLegalBasisEntry(
            id = "perka_bnpb_1_2012",
            regulationNumber = "Perka BNPB No. 1 Tahun 2012",
            title = "Pedoman Umum Desa/Kelurahan Tangguh Bencana (Destana)",
            keyProvision = "Menetapkan 20 indikator penilaian dalam 6 komponen (Legislasi, Perencanaan, Kelembagaan, Pendanaan, Pengembangan Kapasitas, Penyelenggaraan PB) dengan klasifikasi Pratama (20–35), Madya (36–50), dan Utama (51–60).",
            operationalImpact = "Menjadi instrumen skoring interaktif 20 indikator dan penetapan otomatis tingkat ketangguhan desa."
        ),
        CommunityLegalBasisEntry(
            id = "sni_8357_2017",
            regulationNumber = "SNI 8357:2017 (BSN/BNPB)",
            title = "Standar Nasional Indonesia Desa dan Kelurahan Tangguh Bencana",
            keyProvision = "Acuan standardisasi mutu pengelolaan risiko bencana berbasis masyarakat (PRBBM) dan adaptasi perubahan iklim di tingkat desa/kelurahan.",
            operationalImpact = "Menjaga konsistensi kualitas peta risiko, rambu/titik kumpul mikro RT/RW, dan dokumen RPB desa."
        ),
        CommunityLegalBasisEntry(
            id = "permensos_128_2011",
            regulationNumber = "Permensos No. 128 Tahun 2011 (Masih Berlaku)",
            title = "Kampung Siaga Bencana (KSB)",
            keyProvision = "Mengatur pembentukan KSB sebagai wadah penanggulangan bencana berbasis masyarakat dari, oleh, dan untuk masyarakat lengkap dengan lumbung sosial, gardu sosial, dan tim relawan siaga.",
            operationalImpact = "Sub-modul KSB mencatat status lumbung sosial, jumlah relawan aktif, keterlibatan perempuan & titik kumpul."
        ),
        CommunityLegalBasisEntry(
            id = "permendikbud_33_2019",
            regulationNumber = "Permendikbud No. 33 Tahun 2019 (Masih Berlaku)",
            title = "Penyelenggaraan Program Satuan Pendidikan Aman Bencana (SPAB)",
            keyProvision = "Wajib melindungi peserta didik, pendidik & tenaga kependidikan melalui 3 Pilar: (1) Fasilitas Sekolah Aman, (2) Manajemen Bencana di Satuan Pendidikan, dan (3) Pendidikan Pencegahan & PRB.",
            operationalImpact = "Sub-modul SPAB melacak pemenuhan 3 pilar sekolah aman, tas siaga & berita acara gladi evakuasi."
        ),
        CommunityLegalBasisEntry(
            id = "uu_6_2014",
            regulationNumber = "UU No. 6 Tahun 2014",
            title = "Undang-Undang tentang Desa",
            keyProvision = "Memberi kewenangan lokal berskala desa untuk merencanakan dan menganggarkan kegiatan penanggulangan bencana dan mitigasi dalam RPJMDes, RKPDes, dan APBDes.",
            operationalImpact = "Mendukung indikator legislasi, Perdes PB, serta alokasi dana tanggap darurat/PRB desa."
        ),
        CommunityLegalBasisEntry(
            id = "permendesa_7_2023",
            regulationNumber = "Permendesa PDTT No. 7 Tahun 2023",
            title = "Rincian Prioritas Penggunaan Dana Desa",
            keyProvision = "Memprioritaskan Dana Desa untuk mitigasi dan kesiapsiagaan bencana alam melalui swakelola dan Padat Karya Tunai Desa (PKTD), termasuk penguatan relawan dan sarana prasarana evakuasi.",
            operationalImpact = "Menjadi landasan perencanaan pendanaan kegiatan Destana, rambu evakuasi, dan gladi tingkat desa."
        ),
        CommunityLegalBasisEntry(
            id = "uu_24_2007_prabencana",
            regulationNumber = "UU No. 24 Tahun 2007 (Pasal 35–44)",
            title = "Penyelenggaraan Penanggulangan Bencana Tahap Prabencana",
            keyProvision = "Mengamanatkan kesiapsiagaan, peringatan dini, mitigasi, dan partisipasi aktif masyarakat melalui pelatihan dan simulasi/gladi bencana secara berkala.",
            operationalImpact = "Log jadwal & berita acara gladi terhubung otomatis ke ringkasan Laporan Harian Pusdalops."
        ),
        CommunityLegalBasisEntry(
            id = "uu_pdp_27_2022_destana",
            regulationNumber = "UU No. 27 Tahun 2022 (UU PDP)",
            title = "Pelindungan Data Pribadi",
            keyProvision = "Data pengelola/relawan dan siswa wajib dijaga; publikasi dan laporan pimpinan cukup menggunakan angka agregat non-PII.",
            operationalImpact = "Seluruh ringkasan yang dibagikan & ditarik ke Laporan Harian Pusdalops hanya memuat angka agregat."
        )
    )
}

/**
 * Evaluator murni (JVM-testable) untuk skoring 20 indikator Destana, 3 Pilar SPAB, RBAC & ringkasan non-PII.
 */
object DestanaKsbSpabEvaluator {

    fun canManageCommunityResilience(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) return false
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "kabid", "sekretaris", "koord", "administrasi", "operator", "trc", "logistik",
            "posko", "pencegahan", "kesiapsiagaan", "dinsos", "disdik", "destana", "ksb",
            "spab", "relawan"
        ).any { lower.contains(it) }
    }

    fun defaultScores(): List<Int> = List(DestanaIndicatorCatalog.INDICATOR_COUNT) { 1 }

    fun parseScoresCsv(csv: String?): List<Int> {
        if (csv.isNullOrBlank()) return defaultScores()
        val raw = csv.split(",").mapNotNull { it.trim().toIntOrNull()?.coerceIn(1, 3) }
        return if (raw.size == DestanaIndicatorCatalog.INDICATOR_COUNT) {
            raw
        } else {
            val padded = raw.take(DestanaIndicatorCatalog.INDICATOR_COUNT).toMutableList()
            while (padded.size < DestanaIndicatorCatalog.INDICATOR_COUNT) padded.add(1)
            padded
        }
    }

    fun serializeScoresCsv(scores: List<Int>): String =
        scores.take(DestanaIndicatorCatalog.INDICATOR_COUNT)
            .let { list ->
                if (list.size == DestanaIndicatorCatalog.INDICATOR_COUNT) list
                else list + List(DestanaIndicatorCatalog.INDICATOR_COUNT - list.size) { 1 }
            }
            .joinToString(",") { it.coerceIn(1, 3).toString() }

    fun evaluateDestana(scores: List<Int>): DestanaScoreEvaluation {
        val normalized = serializeScoresCsv(scores).split(",").map { it.toInt() }
        val total = normalized.sum()
        val tier = DestanaTier.fromScore(total)
        val percent = (((total - 20).coerceAtLeast(0)).toDouble() / 40.0 * 100.0).toInt().coerceIn(0, 100)
        val weak = normalized.mapIndexedNotNull { idx, value -> if (value == 1) idx + 1 else null }
        return DestanaScoreEvaluation(
            scores = normalized,
            totalScore = total,
            tier = tier,
            percent = percent,
            weakIndicatorNumbers = weak
        )
    }

    fun evaluateSpabReadiness(
        pilar1SafeFacility: Boolean,
        pilar2DisasterMgmt: Boolean,
        pilar3RiskEducation: Boolean
    ): Pair<Int, String> {
        val count = listOf(pilar1SafeFacility, pilar2DisasterMgmt, pilar3RiskEducation).count { it }
        val label = when (count) {
            3 -> "Lengkap 3 Pilar"
            2 -> "Perlu 1 Pilar"
            1 -> "Rintisan (1/3 Pilar)"
            else -> "Belum Memenuhi Pilar"
        }
        return count to label
    }

    fun validateDestanaInput(
        officerRole: String,
        villageName: String,
        volunteerCount: Int,
        femaleVolunteerCount: Int,
        assemblyPointCount: Int
    ): Result<Unit> {
        if (!canManageCommunityResilience(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi yang dapat menilai/mengelola Destana."))
        }
        if (villageName.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Nama desa/kelurahan minimal 3 karakter."))
        }
        if (volunteerCount < 0 || volunteerCount > 5000) {
            return Result.failure(IllegalArgumentException("Jumlah relawan harus 0–5.000 orang."))
        }
        if (femaleVolunteerCount < 0 || femaleVolunteerCount > volunteerCount) {
            return Result.failure(IllegalArgumentException("Jumlah relawan perempuan tidak boleh melebihi total relawan."))
        }
        if (assemblyPointCount < 0 || assemblyPointCount > 500) {
            return Result.failure(IllegalArgumentException("Jumlah titik kumpul mikro tidak valid."))
        }
        return Result.success(Unit)
    }

    fun validateKsbSpabUnitInput(
        officerRole: String,
        unitName: String,
        activeMembersCount: Int,
        femaleMembersCount: Int
    ): Result<Unit> {
        if (!canManageCommunityResilience(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi yang dapat mencatat unit KSB/SPAB."))
        }
        if (unitName.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Nama KSB atau satuan pendidikan minimal 3 karakter."))
        }
        if (activeMembersCount < 0 || activeMembersCount > 10000) {
            return Result.failure(IllegalArgumentException("Jumlah anggota/warga terlatih harus 0–10.000 orang."))
        }
        if (femaleMembersCount < 0 || femaleMembersCount > activeMembersCount) {
            return Result.failure(IllegalArgumentException("Jumlah anggota perempuan tidak boleh melebihi total anggota."))
        }
        return Result.success(Unit)
    }

    fun validateDrillInput(
        officerRole: String,
        locationName: String,
        hazardScenario: String,
        participantsCount: Int,
        evacuationMinutes: Int
    ): Result<Unit> {
        if (!canManageCommunityResilience(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi yang dapat menjadwalkan/mencatat gladi evakuasi."))
        }
        if (locationName.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Lokasi desa/sekolah minimal 3 karakter."))
        }
        if (hazardScenario.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Skenario ancaman minimal 3 karakter."))
        }
        if (participantsCount !in 0..50000) {
            return Result.failure(IllegalArgumentException("Jumlah peserta gladi harus 0–50.000 orang."))
        }
        if (evacuationMinutes !in 0..600) {
            return Result.failure(IllegalArgumentException("Durasi evakuasi harus 0–600 menit."))
        }
        return Result.success(Unit)
    }

    fun formatTimestampWib(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(millis))
    }

    fun buildNonPiiSummaryShareText(
        destanaCount: Int,
        pratamaCount: Int,
        madyaCount: Int,
        utamaCount: Int,
        totalVolunteers: Int,
        ksbCount: Int,
        ksbWithBarnCount: Int,
        spabCount: Int,
        spabFullPillarCount: Int,
        drillCompletedCount: Int,
        drillScheduledCount: Int
    ): String = buildString {
        appendLine("RINGKASAN KETANGGUHAN MASYARAKAT: DESTANA, KSB & SPAB (NON-PII)")
        appendLine("BPBD Kabupaten Mukomuko • Lintas Dinsos & Disdik")
        appendLine("Pemutakhiran: ${formatTimestampWib(System.currentTimeMillis())}")
        appendLine("----------------------------------------")
        appendLine("• Destana Terdata          : $destanaCount desa (Utama: $utamaCount, Madya: $madyaCount, Pratama: $pratamaCount)")
        appendLine("• Relawan Desa/Kelurahan   : $totalVolunteers orang")
        appendLine("• Kampung Siaga Bencana    : $ksbCount KSB ($ksbWithBarnCount memiliki lumbung sosial)")
        appendLine("• Satuan Pendidikan (SPAB) : $spabCount sekolah ($spabFullPillarCount lengkap 3 pilar)")
        appendLine("• Gladi Evakuasi           : $drillCompletedCount selesai/BA • $drillScheduledCount terjadwal")
        appendLine("----------------------------------------")
        appendLine("Dasar Hukum: Perka BNPB 1/2012 • SNI 8357:2017 • Permensos 128/2011 • Permendikbud 33/2019 • UU 6/2014 • Permendesa 7/2023 • UU PDP 27/2022.")
    }
}
