package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/**
 * Sumber Pendanaan R3P Multi-Tahun sesuai Peraturan BNPB No. 5 Tahun 2017.
 */
enum class R3pFundingSource(
    val code: String,
    val shortLabel: String,
    val displayLabel: String
) {
    APBD_KAB("APBD_KAB", "APBD Kab", "APBD Kabupaten Mukomuko / Prov. Bengkulu"),
    APBN_HIBAH_RR("APBN_HIBAH_RR", "Hibah RR BNPB", "APBN / Dana Hibah Rehabilitasi & Rekonstruksi BNPB"),
    KEMENTERIAN_LEMBAGA("KEMENTERIAN_LEMBAGA", "K/L Pusat", "Kementerian/Lembaga (PUPR, PKP, Kemensos, Kementan)"),
    CSR_MITRA("CSR_MITRA", "CSR / Mitra", "CSR / Swasta / Lembaga Kemanusiaan"),
    DANA_DESA_SWADAYA("DANA_DESA_SWADAYA", "APBDes/Swadaya", "APBDes / Swadaya Masyarakat");

    companion object {
        fun fromCode(code: String?): R3pFundingSource =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: APBD_KAB
    }
}

enum class R3pProgramStatus(
    val code: String,
    val shortLabel: String
) {
    USULAN_R3P("USULAN_R3P", "Usulan R3P"),
    TERVALIDASI_BAPPEDA("TERVALIDASI_BAPPEDA", "Tervalidasi R3P"),
    PELAKSANAAN("PELAKSANAAN", "Pelaksanaan"),
    SELESAI("SELESAI", "Selesai / BAST");

    companion object {
        fun fromCode(code: String?): R3pProgramStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: USULAN_R3P
    }
}

enum class HuntapStage(
    val code: String,
    val shortLabel: String,
    val defaultProgressPercent: Int
) {
    LAHAN_CLEAR("LAHAN_CLEAR", "1. Lahan & Amdal", 15),
    PONDASI("PONDASI", "2. Pondasi", 35),
    BANGUNAN_STRUKTUR("BANGUNAN_STRUKTUR", "3. Bangunan Utama", 65),
    UTILITAS_PSU("UTILITAS_PSU", "4. Utilitas/PSU", 85),
    SERAH_TERIMA("SERAH_TERIMA", "5. Serah Terima", 100);

    companion object {
        fun fromCode(code: String?): HuntapStage =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: LAHAN_CLEAR
    }
}

data class R3pLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String,
    val operationalImpact: String
)

data class R3pFundingSummary(
    val fundingSource: R3pFundingSource,
    val programCount: Int,
    val totalPaguRupiah: Long,
    val totalRealizationRupiah: Long
)

data class R3pHuntapGlobalSummary(
    val totalPrograms: Int,
    val completedPrograms: Int,
    val totalPaguRupiah: Long,
    val totalRealizationRupiah: Long,
    val financialAbsorptionPercent: Int,
    val avgPhysicalProgressPercent: Int,
    val totalHuntapSites: Int,
    val totalHuntapTargetUnits: Int,
    val totalHuntapCompletedUnits: Int,
    val avgHuntapProgressPercent: Int,
    val krbSafeRelocationSites: Int,
    val fundingSummaries: List<R3pFundingSummary>
)

object R3pLegalBasisCatalog {
    val ALL_REGULATIONS: List<R3pLegalBasisEntry> = listOf(
        R3pLegalBasisEntry(
            id = "perban_bnpb_5_2017_r3p",
            regulationNumber = "Peraturan BNPB No. 5 Tahun 2017",
            title = "Penyusunan Rencana Rehabilitasi dan Rekonstruksi Pascabencana (R3P)",
            keyProvision = "Mengatur matriks R3P lintas sektor 1–3 tahun dengan rincian kegiatan, penanggung jawab OPD/K-L, sumber pendanaan (APBD, Hibah RR APBN, K/L, Masyarakat/CSR), dan indikator kinerja.",
            operationalImpact = "Menjadi struktur utama matriks program R3P multi-tahun dan multi-pendanaan."
        ),
        R3pLegalBasisEntry(
            id = "perban_bnpb_6_2017_rr",
            regulationNumber = "Peraturan BNPB No. 6 Tahun 2017",
            title = "Penyelenggaraan Rehabilitasi dan Rekonstruksi Pascabencana",
            keyProvision = "Mengamanatkan prinsip build back better, safer, and sustainable termasuk penyediaan Hunian Tetap (Huntap) dan prasarana sarana umum (PSU).",
            operationalImpact = "Melacak tahapan fisik Huntap (Lahan -> Pondasi -> Bangunan -> PSU -> BAST) serta kelengkapan air bersih, listrik, dan akses disabilitas."
        ),
        R3pLegalBasisEntry(
            id = "perka_bnpb_15_2011_r3p",
            regulationNumber = "Perka BNPB No. 15 Tahun 2011",
            title = "Pedoman Pengkajian Kebutuhan Pascabencana (JITUPASNA)",
            keyProvision = "Kebutuhan pemulihan dari 5 sektor JITUPASNA (Damage & Loss) menjadi masukan langsung penyusunan rencana aksi R3P.",
            operationalImpact = "Menyediakan sinkronisasi satu-ketuk dari item JITUPASNA berstatus Terverif DALA / Masuk R3P ke matriks R3P."
        ),
        R3pLegalBasisEntry(
            id = "uu_24_2007_r3p",
            regulationNumber = "UU No. 24 Tahun 2007 (Ps. 57–59) & PP 21/2008",
            title = "Penanggulangan Bencana Tahap Rehabilitasi & Rekonstruksi",
            keyProvision = "Menetapkan tanggung jawab pemerintah daerah & pusat dalam pemulihan sarana publik, rumah layak huni, dan relokasi dari zona berbahaya.",
            operationalImpact = "Mengatur alur validasi program R3P berjenjang oleh Kalaksa/Bappeda/Kabid sebelum pelaksanaan."
        ),
        R3pLegalBasisEntry(
            id = "rtrw_mukomuko_12_2025",
            regulationNumber = "Perda Kab. Mukomuko No. 12 Tahun 2025 (RTRW)",
            title = "Penataan Ruang & Relokasi Kawasan Rawan Bencana (KRB)",
            keyProvision = "Pembangunan relokasi Huntap wajib menempati zona aman RTRW/RDTR di luar zona merah tsunami, banjir bandang, maupun longsor.",
            operationalImpact = "Mencatat verifikasi kesesuaian zona aman KRB/RTRW pada setiap tapak Huntap."
        ),
        R3pLegalBasisEntry(
            id = "pp_22_2008_hibah",
            regulationNumber = "PP No. 22 Tahun 2008 & Tata Kelola Hibah RR",
            title = "Pendanaan dan Pengelolaan Bantuan Bencana",
            keyProvision = "Membedakan pengelolaan dana rehabilitasi rekonstruksi jangka menengah (Hibah RR/APBD/K-L/CSR) dari belanja tanggap darurat BTT/DSP.",
            operationalImpact = "Mengisolasi matriks pendanaan R3P dari laporan operasional harian Pusdalops agar sesuai akuntabilitas keuangan."
        ),
        R3pLegalBasisEntry(
            id = "permendagri_83_2022_r3p",
            regulationNumber = "Permendagri No. 83 Tahun 2022",
            title = "Kode Klasifikasi Arsip Kebencanaan (300.2.8)",
            keyProvision = "Seluruh rencana aksi R3P, progres Huntap, dan pengesahan pejabat diarsipkan secara append-only dalam kode 300.2.8.",
            operationalImpact = "Menyimpan NIP pencatat dan NIP validator secara permanen tanpa izin hapus."
        ),
        R3pLegalBasisEntry(
            id = "uu_27_2022_r3p",
            regulationNumber = "UU No. 27 Tahun 2022 (UU PDP)",
            title = "Pelindungan Data Pribadi Penerima Huntap",
            keyProvision = "Pelaporan progres Huntap lintas instansi & ekspor publik hanya memuat agregat unit/tahapan tanpa mempublikasikan NIK atau daftar nama warga.",
            operationalImpact = "Menjamin seluruh ekspor ringkasan & narasi Pusdalops bersifat non-PII."
        )
    )
}

/**
 * Evaluator murni untuk validasi RBAC, matriks R3P Multi-Pendanaan, mesin status R3P,
 * serta progres pembangunan Huntap / Relokasi KRB.
 */
object R3pHuntapEvaluator {
    const val MAX_BUDGET_RUPIAH = 5_000_000_000_000L

    fun canManageR3pHuntap(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) {
            return false
        }
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "kabid", "sekretaris", "koord", "administrasi", "operator", "trc",
            "dala", "rehab", "rekon", "pupr", "perkim", "bappeda", "logistik", "posko"
        ).any { lower.contains(it) }
    }

    fun canValidateOrApproveR3p(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat") ||
            lower.contains("relawan") || lower.contains("operator") || lower.contains("trc")
        ) {
            return false
        }
        return listOf(
            "manajer", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "sekretaris", "kabid", "kepala pusdalops", "koord. administrasi", "bappeda"
        ).any { lower.contains(it) }
    }

    fun canTransitionProgramStatus(from: R3pProgramStatus, to: R3pProgramStatus): Boolean {
        if (from == to) return true
        return when (from) {
            R3pProgramStatus.USULAN_R3P -> to == R3pProgramStatus.TERVALIDASI_BAPPEDA
            R3pProgramStatus.TERVALIDASI_BAPPEDA -> to == R3pProgramStatus.PELAKSANAAN
            R3pProgramStatus.PELAKSANAAN -> to == R3pProgramStatus.SELESAI
            R3pProgramStatus.SELESAI -> false
        }
    }

    fun validateProgramInput(
        officerRole: String,
        activityTitle: String,
        fiscalYear: Int,
        targetDistrict: String,
        picAgency: String,
        budgetPaguRupiah: Long,
        realizationRupiah: Long,
        physicalProgressPercent: Int
    ): Result<Unit> {
        if (!canManageR3pHuntap(officerRole)) {
            return Result.failure(
                SecurityException("RBAC: Pengelolaan program R3P hanya untuk petugas BPBD / Bappeda / PUPR / DALA.")
            )
        }
        if (activityTitle.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Nama kegiatan R3P minimal 4 karakter."))
        }
        if (fiscalYear !in 2024..2040) {
            return Result.failure(IllegalArgumentException("Tahun anggaran R3P harus antara 2024–2040."))
        }
        if (targetDistrict.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("Kecamatan lokasi sasaran wajib dipilih."))
        }
        if (picAgency.trim().length < 2) {
            return Result.failure(IllegalArgumentException("OPD / Lembaga penanggung jawab wajib diisi."))
        }
        if (budgetPaguRupiah <= 0L || budgetPaguRupiah > MAX_BUDGET_RUPIAH) {
            return Result.failure(IllegalArgumentException("Pagu R3P harus > Rp 0."))
        }
        if (realizationRupiah < 0L || realizationRupiah > budgetPaguRupiah * 2) {
            return Result.failure(IllegalArgumentException("Realisasi tidak valid atau melebihi kewajaran pagu."))
        }
        if (physicalProgressPercent !in 0..100) {
            return Result.failure(IllegalArgumentException("Progres fisik harus 0–100%."))
        }
        return Result.success(Unit)
    }

    fun validateHuntapInput(
        officerRole: String,
        siteName: String,
        district: String,
        targetUnits: Int,
        completedUnits: Int,
        progressPercent: Int
    ): Result<Unit> {
        if (!canManageR3pHuntap(officerRole)) {
            return Result.failure(
                SecurityException("RBAC: Pembaruan progres Huntap hanya untuk petugas BPBD / Perkim / PUPR.")
            )
        }
        if (siteName.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Nama lokasi/tapak Huntap minimal 3 karakter."))
        }
        if (district.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("Kecamatan tapak Huntap wajib dipilih."))
        }
        if (targetUnits !in 1..10_000) {
            return Result.failure(IllegalArgumentException("Target unit Huntap harus 1–10.000 unit."))
        }
        if (completedUnits !in 0..targetUnits) {
            return Result.failure(IllegalArgumentException("Unit selesai tidak boleh negatif atau melebihi target ($targetUnits)."))
        }
        if (progressPercent !in 0..100) {
            return Result.failure(IllegalArgumentException("Persentase progres Huntap harus 0–100%."))
        }
        return Result.success(Unit)
    }

    data class ProgramMetrics(
        val fundingSourceCode: String,
        val paguRupiah: Long,
        val realizationRupiah: Long,
        val physicalProgressPercent: Int,
        val statusCode: String
    )

    data class HuntapMetrics(
        val targetUnits: Int,
        val completedUnits: Int,
        val progressPercent: Int,
        val isRelocationSafeKrb: Boolean
    )

    fun computeGlobalSummary(
        programs: List<ProgramMetrics>,
        huntaps: List<HuntapMetrics>
    ): R3pHuntapGlobalSummary {
        val fundingSummaries = R3pFundingSource.entries.map { src ->
            val items = programs.filter { R3pFundingSource.fromCode(it.fundingSourceCode) == src }
            R3pFundingSummary(
                fundingSource = src,
                programCount = items.size,
                totalPaguRupiah = items.sumOf { it.paguRupiah.coerceAtLeast(0L) },
                totalRealizationRupiah = items.sumOf { it.realizationRupiah.coerceAtLeast(0L) }
            )
        }

        val totalPagu = programs.sumOf { it.paguRupiah.coerceAtLeast(0L) }
        val totalReal = programs.sumOf { it.realizationRupiah.coerceAtLeast(0L) }
        val absorptionPct = if (totalPagu > 0L) {
            ((totalReal.toDouble() / totalPagu.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        } else 0
        val avgPhysical = if (programs.isNotEmpty()) {
            programs.map { it.physicalProgressPercent.coerceIn(0, 100) }.average().roundToInt()
        } else 0

        val totalHuntapTarget = huntaps.sumOf { it.targetUnits.coerceAtLeast(0) }
        val totalHuntapCompleted = huntaps.sumOf { it.completedUnits.coerceAtLeast(0) }
        val avgHuntapProgress = if (huntaps.isNotEmpty()) {
            huntaps.map { it.progressPercent.coerceIn(0, 100) }.average().roundToInt()
        } else 0

        return R3pHuntapGlobalSummary(
            totalPrograms = programs.size,
            completedPrograms = programs.count { R3pProgramStatus.fromCode(it.statusCode) == R3pProgramStatus.SELESAI },
            totalPaguRupiah = totalPagu,
            totalRealizationRupiah = totalReal,
            financialAbsorptionPercent = absorptionPct,
            avgPhysicalProgressPercent = avgPhysical,
            totalHuntapSites = huntaps.size,
            totalHuntapTargetUnits = totalHuntapTarget,
            totalHuntapCompletedUnits = totalHuntapCompleted,
            avgHuntapProgressPercent = avgHuntapProgress,
            krbSafeRelocationSites = huntaps.count { it.isRelocationSafeKrb },
            fundingSummaries = fundingSummaries
        )
    }

    fun formatTimestampWib(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(millis))
    }

    fun buildR3pShareReport(
        incidentName: String,
        summary: R3pHuntapGlobalSummary
    ): String = buildString {
        appendLine("REKAP DOKUMEN R3P & PEMANTAUAN HUNTAP (PERBAN BNPB 5/2017)")
        appendLine("BPBD Kabupaten Mukomuko • Kode Arsip: 300.2.8 • Non-PII")
        appendLine("Insiden: ${incidentName.ifBlank { "Pemulihan Pascabencana Kab. Mukomuko" }}")
        appendLine("Pemutakhiran: ${formatTimestampWib(System.currentTimeMillis())}")
        appendLine("========================================")
        appendLine("• Total Program R3P       : ${summary.totalPrograms} kegiatan (Selesai: ${summary.completedPrograms})")
        appendLine("• Pagu Multi-Pendanaan    : ${JitupasnaEvaluator.formatRupiah(summary.totalPaguRupiah)}")
        appendLine("• Realisasi & Serapan     : ${JitupasnaEvaluator.formatRupiah(summary.totalRealizationRupiah)} (${summary.financialAbsorptionPercent}%)")
        appendLine("• Rerata Progres Fisik    : ${summary.avgPhysicalProgressPercent}%")
        appendLine("• Tapak Huntap Relokasi   : ${summary.totalHuntapSites} lokasi (${summary.krbSafeRelocationSites} terverif bebas KRB)")
        appendLine("• Unit Huntap Selesai     : ${summary.totalHuntapCompletedUnits}/${summary.totalHuntapTargetUnits} unit (Rerata ${summary.avgHuntapProgressPercent}%)")
        appendLine("----------------------------------------")
        appendLine("MATRIKS MULTI-PENDANAAN:")
        summary.fundingSummaries.forEach { f ->
            appendLine("- ${f.fundingSource.shortLabel}: ${f.programCount} program | Pagu ${JitupasnaEvaluator.formatRupiah(f.totalPaguRupiah)} | Real ${JitupasnaEvaluator.formatRupiah(f.totalRealizationRupiah)}")
        }
        appendLine("----------------------------------------")
        appendLine("Dasar Hukum: Perban BNPB 5/2017 (R3P) • Perban 6/2017 • Perka 15/2011 • UU 24/2007 • RTRW 12/2025 • Permendagri 83/2022 • UU PDP 27/2022.")
    }.trim()
}
