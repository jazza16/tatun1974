package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Kategori kasus Pelacakan Korban Hilang, Reuni Keluarga (RFL / PHK), & Antemortem DVI.
 */
enum class MissingCaseCategory(
    val code: String,
    val shortLabel: String,
    val displayLabel: String,
    val leadAgency: String
) {
    HILANG_BELUM_DITEMUKAN(
        code = "HILANG_BELUM_DITEMUKAN",
        shortLabel = "Hilang / SAR",
        displayLabel = "Korban Hilang / Belum Ditemukan",
        leadAgency = "Basarnas / SAR Gabungan"
    ),
    TERPISAH_KELUARGA(
        code = "TERPISAH_KELUARGA",
        shortLabel = "RFL Keluarga",
        displayLabel = "Terpisah dari Keluarga (RFL / PHK)",
        leadAgency = "PMI Kabupaten Mukomuko"
    ),
    ANAK_TERPISAH_UUP(
        code = "ANAK_TERPISAH_UUP",
        shortLabel = "Anak Terpisah",
        displayLabel = "Anak Terpisah / Tanpa Pendamping (UU 35/2014)",
        leadAgency = "Dinsos / P3A / PMI Mukomuko"
    ),
    PERLU_DVI_ANTEMORTEM(
        code = "PERLU_DVI_ANTEMORTEM",
        shortLabel = "DVI Antemortem",
        displayLabel = "Dugaan Korban Jiwa / Antemortem DVI",
        leadAgency = "DVI Polri / RSUD Mukomuko"
    );

    companion object {
        fun fromCode(code: String?): MissingCaseCategory =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
                ?: HILANG_BELUM_DITEMUKAN
    }
}

/**
 * Status operasional kasus orang hilang / RFL / DVI.
 */
enum class MissingCaseStatus(
    val code: String,
    val shortLabel: String,
    val displayLabel: String
) {
    PENCARIAN_AKTIF("PENCARIAN_AKTIF", "Pencarian Aktif", "Pencarian Aktif (SAR / Tracing)"),
    TERIDENTIFIKASI_POSKO("TERIDENTIFIKASI_POSKO", "Terdeteksi", "Terdeteksi di Posko / RS"),
    RUJUK_BASARNAS_SAR("RUJUK_BASARNAS_SAR", "Rujuk Basarnas", "Dirujuk ke Basarnas / SAR"),
    RUJUK_DVI_POLRI("RUJUK_DVI_POLRI", "Rujuk DVI", "Dirujuk ke Tim DVI Polri"),
    REUNI_SELESAI("REUNI_SELESAI", "Reuni Selesai", "Reuni Keluarga Selesai"),
    MENINGGAL_TERIDENTIFIKASI("MENINGGAL_TERIDENTIFIKASI", "Teridentifikasi", "Teridentifikasi Meninggal (DVI)");

    companion object {
        fun fromCode(code: String?): MissingCaseStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
                ?: PENCARIAN_AKTIF
    }
}

/**
 * Pemilahan jenis kelamin sesuai Perban BNPB No. 9 Tahun 2023 (Data Pengungsi Terpilah).
 */
enum class GenderCategory(val code: String, val label: String) {
    LAKI_LAKI("L", "Laki-laki"),
    PEREMPUAN("P", "Perempuan"),
    TIDAK_DIKETAHUI("U", "Belum Diketahui");

    companion object {
        fun fromCode(code: String?): GenderCategory =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
                ?: TIDAK_DIKETAHUI
    }
}

/**
 * 5 Fase Resmi Operasi DVI Indonesia (Perkap No. 12 Tahun 2011 & Standar Interpol).
 */
enum class DviReconciliationStage(
    val code: String,
    val stepNumber: Int,
    val shortLabel: String,
    val displayLabel: String
) {
    FASE_1_TKP("FASE_1_TKP", 1, "1. TKP", "Fase I: TKP / The Scene"),
    FASE_2_POSTMORTEM("FASE_2_POSTMORTEM", 2, "2. PM (Kuning)", "Fase II: Post-Mortem (Form Kuning)"),
    FASE_3_ANTEMORTEM("FASE_3_ANTEMORTEM", 3, "3. AM (Merah)", "Fase III: Ante-Mortem (Form Merah/Pink)"),
    FASE_4_REKONSILIASI("FASE_4_REKONSILIASI", 4, "4. Rekonsiliasi", "Fase IV: Rekonsiliasi (1 Primer / 2 Sekunder)"),
    FASE_5_DEBRIEFING("FASE_5_DEBRIEFING", 5, "5. Debriefing", "Fase V: Debriefing & Penyerahan Keluarga");

    companion object {
        fun fromCode(code: String?): DviReconciliationStage =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
                ?: FASE_3_ANTEMORTEM
    }
}

enum class ReferralAgency(val code: String, val label: String) {
    BELUM_DIRUJUK("BELUM_DIRUJUK", "Belum Dirujuk"),
    BASARNAS_SAR("BASARNAS_SAR", "Basarnas / SAR Bengkulu"),
    PMI_RFL("PMI_RFL", "PMI Kab. Mukomuko (RFL)"),
    DVI_POLRI("DVI_POLRI", "Unit DVI Polres Mukomuko"),
    RSUD_MUKOMUKO("RSUD_MUKOMUKO", "RSUD Mukomuko");

    companion object {
        fun fromCode(code: String?): ReferralAgency =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
                ?: BELUM_DIRUJUK
    }
}

/**
 * Kesiapan data Ante-Mortem berdasarkan aturan rekonsiliasi Perkap No. 12 Tahun 2011 & Interpol:
 * identifikasi positif memerlukan min. 1 metode PRIMER atau min. 2 metode SEKUNDER.
 */
enum class AntemortemReadinessLevel(val code: String, val label: String) {
    PRIMARY_READY("PRIMARY_READY", "Siap Primer (≥1 Primer)"),
    SECONDARY_READY("SECONDARY_READY", "Siap Sekunder (≥2 Sekunder)"),
    NEEDS_MORE_DATA("NEEDS_MORE_DATA", "Perlu Data Tambahan")
}

data class RflDviLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String,
    val operationalImpact: String
)

data class AntemortemReadinessResult(
    val level: AntemortemReadinessLevel,
    val primaryCount: Int,
    val secondaryCount: Int,
    val summary: String
)

data class RflPublicSafeMatch(
    val caseId: String,
    val maskedName: String,
    val ageGroupLabel: String,
    val genderLabel: String,
    val categoryLabel: String,
    val statusLabel: String,
    val district: String,
    val lastSeenDateIso: String,
    val poskoDetectedLabel: String,
    val referralLabel: String
)

data class RflReportInput(
    val fullName: String,
    val ageYears: Int,
    val gender: GenderCategory,
    val category: MissingCaseCategory,
    val district: String,
    val villageOrPosko: String,
    val lastSeenLocation: String,
    val lastSeenDateIso: String,
    val reporterName: String,
    val reporterRelation: String,
    val reporterPhone: String,
    val pdpConsentGranted: Boolean,
    val officerRole: String,
    val hasHealthOrBiometricData: Boolean = false
)

/**
 * Katalog 8 Dasar Hukum RI Nyata & Terverifikasi untuk Modul Pelacakan Korban Hilang, RFL & DVI.
 */
object RflDviLegalBasisCatalog {
    val ALL_REGULATIONS: List<RflDviLegalBasisEntry> = listOf(
        RflDviLegalBasisEntry(
            id = "uu_29_2014",
            regulationNumber = "UU No. 29 Tahun 2014",
            title = "Pencarian dan Pertolongan (SAR)",
            keyProvision = "Pasal 34 ayat (1)–(2): Operasi Pencarian dan Pertolongan dilaksanakan paling lama 7 (tujuh) hari sejak dimulai (berdasarkan pertimbangan medis/ilmiah); dapat diperpanjang bila ditemukan petunjuk atau bukti baru.",
            operationalImpact = "Menjadi dasar hitung mundur otomatis 7 hari SAR pada setiap laporan korban hilang sebelum evaluasi perpanjangan bersama Basarnas."
        ),
        RflDviLegalBasisEntry(
            id = "uu_1_2018_pp_7_2019",
            regulationNumber = "UU No. 1 Tahun 2018 & PP No. 7 Tahun 2019",
            title = "Kepalangmerahan & Layanan Pemulihan Hubungan Keluarga (PHK / RFL)",
            keyProvision = "Menetapkan PMI sebagai perhimpunan nasional yang sah menjalankan Pemulihan Hubungan Keluarga (Restoring Family Links): pencarian (tracing), berita keluarga (Red Cross Message), dan fasilitasi pertemuan kembali.",
            operationalImpact = "Menjadi landasan alur rujukan kasus keluarga terpisah antarposko ke PMI Kabupaten Mukomuko."
        ),
        RflDviLegalBasisEntry(
            id = "perkap_12_2011",
            regulationNumber = "Perkap No. 12 Tahun 2011",
            title = "Kedokteran Kepolisian (Operasi DVI)",
            keyProvision = "Mengatur penyelenggaraan Disaster Victim Identification (DVI) 5 fase: TKP, Post-Mortem (Form Kuning), Ante-Mortem (Form Merah/Pink), Rekonsiliasi (min. 1 metode primer: sidik jari/odontologi/DNA, atau min. 2 metode sekunder), dan Debriefing.",
            operationalImpact = "Menjadi acuan penilaian otomatis kesiapan formulir Ante-Mortem awal sebelum diserahkan ke Unit DVI Polres."
        ),
        RflDviLegalBasisEntry(
            id = "perkap_5_2014",
            regulationNumber = "Perkap No. 5 Tahun 2014",
            title = "Pelayanan Kesehatan Tertentu Polri",
            keyProvision = "Mengatur ruang lingkup pelayanan kedokteran kepolisian mencakup penanganan TKP, pemeriksaan Post-Mortem, pengumpulan data Ante-Mortem, rekonsiliasi, hingga pemulasaraan jenazah.",
            operationalImpact = "Menegaskan kewenangan formal penyerahan data Ante-Mortem awal dari Posko BPBD ke tim medis forensik Polri."
        ),
        RflDviLegalBasisEntry(
            id = "uu_27_2022_pdp",
            regulationNumber = "UU No. 27 Tahun 2022 (UU PDP)",
            title = "Pelindungan Data Pribadi",
            keyProvision = "Pasal 4 ayat (2): Data kesehatan, data biometrik (sidik jari/DNA/wajah), dan data anak dikategorikan sebagai Data Pribadi yang Bersifat Spesifik; wajib dasar hukum/persetujuan wali, pembatasan tujuan kemanusiaan, dan keamanan ketat.",
            operationalImpact = "Tab Cari Keluarga (RFL) menyamarkan nama & menyembunyikan telepon/riwayat medis; persetujuan wajib dicentang untuk anak (<18 th) dan data AM/medis."
        ),
        RflDviLegalBasisEntry(
            id = "uu_35_2014_pp_78_2021",
            regulationNumber = "UU No. 35 Tahun 2014 & PP No. 78 Tahun 2021",
            title = "Perlindungan Khusus Anak dalam Situasi Darurat",
            keyProvision = "Pasal 59 ayat (2) huruf a & Pasal 60 UU 35/2014: Pemerintah dan Pemda wajib memberikan perlindungan khusus bagi anak korban bencana/pengungsi, termasuk pendataan, tracing, dan reunifikasi keluarga.",
            operationalImpact = "Kasus anak (<18 th) tanpa pendamping otomatis ditandai prioritas perlindungan khusus dan dicatat dalam metrik tersendiri."
        ),
        RflDviLegalBasisEntry(
            id = "perban_bnpb_9_2023",
            regulationNumber = "Peraturan BNPB No. 9 Tahun 2023 & No. 1 Tahun 2023",
            title = "Pengelolaan Data Pengungsi Terpilah & Satu Data Bencana",
            keyProvision = "Data akibat terhadap manusia pada keadaan darurat wajib dipilah berdasarkan jenis kelamin, kelompok umur, dan kebutuhan perlindungan.",
            operationalImpact = "Form pelaporan mencatat pemilahan jenis kelamin, usia, dan kelompok rentan/anak agar sinkron dengan format Satu Data Bencana."
        ),
        RflDviLegalBasisEntry(
            id = "uu_24_2007_permendagri_83",
            regulationNumber = "UU No. 24 Tahun 2007 & Permendagri No. 83/2022",
            title = "Penyelamatan Korban & Kode Klasifikasi Arsip Darurat",
            keyProvision = "Pasal 48 huruf b–c & Pasal 55 UU 24/2007 mengatur penyelamatan/evakuasi serta perlindungan kelompok rentan. Kode arsip resmi operasi darurat bencana: 300.2.6.",
            operationalImpact = "Seluruh laporan kasus RFL/DVI disimpan sebagai arsip operasi darurat kode 300.2.6 (append-only tanpa hapus permanen)."
        )
    )
}

/**
 * Evaluator murni (tanpa ketergantungan Android Context) untuk validasi RBAC, UU PDP masking,
 * batas 7 hari SAR (UU 29/2014), dan kesiapan Ante-Mortem (Perkap 12/2011).
 */
object RflDviEvaluator {
    const val SAR_LIMIT_DAYS_UU_29_2014 = 7
    const val MILLIS_PER_DAY = 86_400_000L

    fun canManageFullRflDvi(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) {
            return false
        }
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "kabid", "sekretaris", "operator", "trc", "logistik", "posko",
            "koord", "administrasi", "kesehatan", "medis", "pmi", "sar", "ic", "skpdb"
        ).any { lower.contains(it) }
    }

    /**
     * Penyamaran nama sesuai prinsip minimisasi data UU PDP (UU 27/2022) untuk tampilan pencarian keluarga.
     * Contoh: "Budi Santoso" -> "B*** S***", "Rina" -> "R***".
     */
    fun maskNameForPublicSearch(fullName: String): String {
        val tokens = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return "-"
        return tokens.joinToString(" ") { word ->
            if (word.length <= 1) "*" else "${word.first().uppercaseChar()}***"
        }
    }

    /**
     * Penyamaran nomor telepon pelapor sesuai UU PDP.
     */
    fun maskPhone(phone: String): String {
        val digits = phone.trim()
        if (digits.length < 6) return if (digits.isBlank()) "-" else "****"
        return "${digits.take(4)}****${digits.takeLast(3)}"
    }

    /**
     * Penyamaran NIK audit sesuai prinsip minimisasi data UU PDP (6 digit wilayah + bintang).
     */
    fun maskNikForAudit(nik: String): String {
        val digits = nik.trim().filter(Char::isDigit)
        if (digits.isBlank()) return "-"
        if (digits.length <= 6) return "${digits.take(2)}****"
        return "${digits.take(6)}${"*".repeat((digits.length - 6).coerceAtLeast(6))}"
    }

    /**
     * Penyamaran nomor telepon ringkas hanya menampilkan 4 digit terakhir.
     */
    fun maskPhoneLast4(phone: String): String {
        val digits = phone.trim().filter { it.isDigit() || it == '+' }
        if (digits.isBlank()) return "-"
        if (digits.length <= 4) return "****"
        return "****${digits.takeLast(4)}"
    }

    /**
     * Validasi mesin status RFL/DVI agar status final tidak dapat dibuka ulang mundur.
     */
    fun canTransitionStatus(from: MissingCaseStatus, to: MissingCaseStatus): Boolean {
        if (from == to) return true
        return when (from) {
            MissingCaseStatus.REUNI_SELESAI,
            MissingCaseStatus.MENINGGAL_TERIDENTIFIKASI -> false
            MissingCaseStatus.PENCARIAN_AKTIF -> true
            MissingCaseStatus.TERIDENTIFIKASI_POSKO,
            MissingCaseStatus.RUJUK_BASARNAS_SAR -> to != MissingCaseStatus.PENCARIAN_AKTIF
            MissingCaseStatus.RUJUK_DVI_POLRI ->
                to == MissingCaseStatus.MENINGGAL_TERIDENTIFIKASI ||
                    to == MissingCaseStatus.REUNI_SELESAI
        }
    }

    fun ageGroupLabel(ageYears: Int): String = when {
        ageYears < 5 -> "Balita (0–4 th)"
        ageYears < 18 -> "Anak/Remaja (5–17 th)"
        ageYears < 60 -> "Dewasa (18–59 th)"
        else -> "Lansia (≥60 th)"
    }

    fun computeSarDaysRemaining(createdAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val elapsedDays = ((nowMillis - createdAtMillis).coerceAtLeast(0L) / MILLIS_PER_DAY).toInt()
        return SAR_LIMIT_DAYS_UU_29_2014 - elapsedDays
    }

    fun sarStatusLabel(daysRemaining: Int): String = when {
        daysRemaining > 2 -> "SAR Hari ke-${(SAR_LIMIT_DAYS_UU_29_2014 - daysRemaining + 1).coerceAtLeast(1)}/7"
        daysRemaining in 0..2 -> "Evaluasi SAR (Sisa ${daysRemaining}h)"
        else -> "Lewat 7h SAR (+${abs(daysRemaining)}h)"
    }

    fun assessAntemortemReadiness(
        hasFingerprintRef: Boolean,
        hasDentalRecord: Boolean,
        hasDnaFamilySample: Boolean,
        physicalMarks: String,
        clothingAndProperty: String,
        medicalNotes: String
    ): AntemortemReadinessResult {
        val primaryCount = listOf(hasFingerprintRef, hasDentalRecord, hasDnaFamilySample).count { it }
        val secondaryCount = listOf(
            physicalMarks.trim().length >= 5,
            clothingAndProperty.trim().length >= 5,
            medicalNotes.trim().length >= 5
        ).count { it }
        return when {
            primaryCount >= 1 -> AntemortemReadinessResult(
                level = AntemortemReadinessLevel.PRIMARY_READY,
                primaryCount = primaryCount,
                secondaryCount = secondaryCount,
                summary = "Memenuhi syarat rekonsiliasi primer Perkap 12/2011 ($primaryCount primer, $secondaryCount sekunder)."
            )
            secondaryCount >= 2 -> AntemortemReadinessResult(
                level = AntemortemReadinessLevel.SECONDARY_READY,
                primaryCount = primaryCount,
                secondaryCount = secondaryCount,
                summary = "Memenuhi syarat pendukung sekunder Perkap 12/2011 ($secondaryCount/3 sekunder; lengkapi data primer bila ada)."
            )
            else -> AntemortemReadinessResult(
                level = AntemortemReadinessLevel.NEEDS_MORE_DATA,
                primaryCount = primaryCount,
                secondaryCount = secondaryCount,
                summary = "Belum memenuhi batas minimal DVI (butuh ≥1 primer atau ≥2 sekunder)."
            )
        }
    }

    fun validateMissingReport(input: RflReportInput): Result<Unit> {
        if (!canManageFullRflDvi(input.officerRole)) {
            return Result.failure(
                SecurityException("RBAC: Pencatatan data penuh korban hilang/RFL/DVI hanya untuk petugas resmi BPBD/TRC/Posko.")
            )
        }
        if (input.fullName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Nama korban/anggota keluarga minimal 2 karakter."))
        }
        if (input.ageYears !in 0..120) {
            return Result.failure(IllegalArgumentException("Usia harus berada pada rentang 0–120 tahun."))
        }
        if (input.district.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("Kecamatan lokasi terakhir wajib dipilih."))
        }
        if (input.lastSeenLocation.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Lokasi terakhir diketahui minimal 3 karakter."))
        }
        if (input.reporterName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Nama pelapor/keluarga wajib diisi."))
        }
        val needsSpecificConsent = input.ageYears < 18 ||
            input.category == MissingCaseCategory.PERLU_DVI_ANTEMORTEM ||
            input.category == MissingCaseCategory.ANAK_TERPISAH_UUP ||
            input.hasHealthOrBiometricData
        if (needsSpecificConsent && !input.pdpConsentGranted) {
            return Result.failure(
                IllegalArgumentException(
                    "Sesuai UU PDP No. 27/2022 Pasal 4(2), centang persetujuan wali/tujuan kemanusiaan untuk data anak, kesehatan, atau biometrik/antemortem."
                )
            )
        }
        return Result.success(Unit)
    }

    fun todayIsoWib(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT)
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date())
    }

    fun formatTimestampWib(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(millis))
    }

    fun buildRflSummaryShareText(
        incidentName: String,
        totalCases: Int,
        activeMissing: Int,
        separatedChildren: Int,
        antemortemReady: Int,
        reunitedCount: Int,
        dviReferredCount: Int
    ): String {
        return buildString {
            appendLine("RINGKASAN PELACAKAN KORBAN HILANG, RFL & DVI (NON-PII)")
            appendLine("BPBD Kabupaten Mukomuko • Kode Arsip: 300.2.6")
            appendLine("Insiden: ${incidentName.ifBlank { "Operasi Darurat Aktif" }}")
            appendLine("Pemutakhiran: ${formatTimestampWib(System.currentTimeMillis())}")
            appendLine("----------------------------------------")
            appendLine("• Total Laporan RFL/Hilang : $totalCases kasus")
            appendLine("• Pencarian Aktif (SAR)    : $activeMissing kasus")
            appendLine("• Anak Terpisah (UU 35/14) : $separatedChildren kasus")
            appendLine("• Siap Rekonsiliasi AM-DVI : $antemortemReady kasus")
            appendLine("• Dirujuk ke DVI Polri     : $dviReferredCount kasus")
            appendLine("• Reuni Keluarga Selesai   : $reunitedCount kasus")
            appendLine("----------------------------------------")
            appendLine("Catatan Privasi: Ringkasan ini bebas PII sesuai UU PDP No. 27/2022.")
            appendLine("Dasar Hukum: UU 29/2014 Ps. 34 • UU 1/2018 & PP 7/2019 • Perkap 12/2011 • UU 35/2014 • Perban BNPB 9/2023.")
        }
    }

    data class RflCandidateInput(
        val caseId: String,
        val fullName: String,
        val ageYears: Int,
        val gender: String,
        val district: String,
        val status: String
    )

    data class RflReunionCandidateMatch(
        val caseId: String,
        val maskedName: String,
        val ageYears: Int,
        val district: String,
        val status: String,
        val similarityScore: Int,
        val matchReason: String
    )

    /**
     * Mencocokkan query pencarian keluarga secara advisory berdasarkan kemiripan nama, usia (±3 th), & jenis kelamin.
     * Sesuai prinsip privasi: TIDAK membuka kontak dan TIDAK melakukan reuni otomatis tanpa tinjauan petugas.
     */
    fun findCandidates(
        targetName: String,
        targetAgeYears: Int?,
        targetGender: String?,
        candidates: List<RflCandidateInput>
    ): List<RflReunionCandidateMatch> {
        val cleanQuery = targetName.trim().lowercase(Locale.ROOT)
        if (cleanQuery.length < 2) return emptyList()
        val queryTokens = cleanQuery.split(Regex("\\s+")).filter { it.length >= 2 }.toSet()

        return candidates.mapNotNull { c ->
            val cleanCand = c.fullName.trim().lowercase(Locale.ROOT)
            val candTokens = cleanCand.split(Regex("\\s+")).filter { it.length >= 2 }.toSet()
            val nameScore = when {
                cleanCand == cleanQuery -> 60
                cleanCand.contains(cleanQuery) || cleanQuery.contains(cleanCand) -> 45
                queryTokens.isNotEmpty() && candTokens.isNotEmpty() -> {
                    val overlap = queryTokens.intersect(candTokens).size
                    if (overlap > 0) (overlap * 40 / maxOf(queryTokens.size, candTokens.size)).coerceAtMost(40) else 0
                }
                else -> 0
            }
            if (nameScore == 0) return@mapNotNull null

            var score = nameScore
            val reasons = mutableListOf("Nama cocok")

            if (targetAgeYears != null && abs(c.ageYears - targetAgeYears) <= 3) {
                score += 25
                reasons.add("Usia ±3 th")
            }
            if (!targetGender.isNullOrBlank() && c.gender.equals(targetGender.trim(), ignoreCase = true)) {
                score += 15
                reasons.add("Gender sama")
            }

            RflReunionCandidateMatch(
                caseId = c.caseId,
                maskedName = maskNameForPublicSearch(c.fullName),
                ageYears = c.ageYears,
                district = c.district,
                status = c.status,
                similarityScore = score.coerceIn(0, 100),
                matchReason = reasons.joinToString(" • ")
            )
        }.sortedByDescending { it.similarityScore }.take(10)
    }

    private fun abs(v: Int): Int = if (v < 0) -v else v
}
