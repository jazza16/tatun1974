package com.example.model

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 5 Sektor Resmi JITUPASNA / PDNA sesuai Peraturan Kepala BNPB Nomor 15 Tahun 2011.
 */
enum class JitupasnaSector(
    val code: String,
    val shortLabel: String,
    val displayLabel: String,
    val defaultSubSectors: List<String>
) {
    PERMUKIMAN(
        code = "PERMUKIMAN",
        shortLabel = "Permukiman",
        displayLabel = "Sektor Permukiman & Perumahan",
        defaultSubSectors = listOf("Rumah Rusak Berat", "Rumah Rusak Sedang", "Rumah Rusak Ringan", "Prasarana Lingkungan")
    ),
    INFRASTRUKTUR(
        code = "INFRASTRUKTUR",
        shortLabel = "Infrastruktur",
        displayLabel = "Sektor Infrastruktur (Jalan, Jembatan, SDA, Listrik, Air)",
        defaultSubSectors = listOf("Jalan & Jembatan", "Irigasi & Tanggul", "Sistem Air Bersih", "Jaringan Listrik & Telekomunikasi")
    ),
    EKONOMI_PRODUKTIF(
        code = "EKONOMI_PRODUKTIF",
        shortLabel = "Ekonomi",
        displayLabel = "Sektor Ekonomi Produktif (Pertanian, Nelayan, Ternak, UMKM)",
        defaultSubSectors = listOf("Lahan Pertanian/Sawah", "Perahu & Alat Tangkap Nelayan", "Kandang & Ternak", "Kios/Pasar & UMKM")
    ),
    SOSIAL(
        code = "SOSIAL",
        shortLabel = "Sosial",
        displayLabel = "Sektor Sosial (Pendidikan, Kesehatan, Ibadah, Sosial)",
        defaultSubSectors = listOf("Sekolah / Madrasah", "Puskesmas / Pustu / RSUD", "Rumah Ibadah", "Panti / Balai Budaya")
    ),
    LINTAS_SEKTOR(
        code = "LINTAS_SEKTOR",
        shortLabel = "Lintas Sektor",
        displayLabel = "Sektor Lintas Sektor (Pemerintahan, Keamanan, Lingkungan, Keuangan)",
        defaultSubSectors = listOf("Kantor Desa / Kecamatan", "Pos Kamling / Keamanan", "Pemulihan Lingkungan", "Fasilitas Pemerintahan")
    );

    companion object {
        fun fromCode(code: String?): JitupasnaSector =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: PERMUKIMAN
    }
}

enum class JitupasnaDamageLevel(
    val code: String,
    val shortLabel: String
) {
    RUSAK_BERAT("RUSAK_BERAT", "Rusak Berat (RB)"),
    RUSAK_SEDANG("RUSAK_SEDANG", "Rusak Sedang (RS)"),
    RUSAK_RINGAN("RUSAK_RINGAN", "Rusak Ringan (RR)"),
    HILANG_HANCUR("HILANG_HANCUR", "Hilang / Hancur Total");

    companion object {
        fun fromCode(code: String?): JitupasnaDamageLevel =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: RUSAK_BERAT
    }
}

enum class JitupasnaVerificationStatus(
    val code: String,
    val shortLabel: String
) {
    TERDATA("TERDATA", "Terdata"),
    TERVERIFIKASI_DALA("TERVERIFIKASI_DALA", "Terverif DALA"),
    MASUK_R3P("MASUK_R3P", "Masuk R3P");

    companion object {
        fun fromCode(code: String?): JitupasnaVerificationStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: TERDATA
    }
}

data class JitupasnaLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String,
    val operationalImpact: String
)

data class JitupasnaSectorSummary(
    val sector: JitupasnaSector,
    val damageCount: Int,
    val damageTotalRupiah: Long,
    val recoveryNeedRupiah: Long,
    val lossCount: Int,
    val lossTotalRupiah: Long,
    val combinedTotalRupiah: Long,
    val verifiedCount: Int
)

data class JitupasnaGlobalSummary(
    val totalDamageItems: Int,
    val totalLossItems: Int,
    val totalDamageRupiah: Long,
    val totalLossRupiah: Long,
    val grandTotalRupiah: Long,
    val totalRecoveryNeedRupiah: Long,
    val verifiedItemsCount: Int,
    val verifiedPercent: Int,
    val sectorSummaries: List<JitupasnaSectorSummary>
)

object JitupasnaLegalBasisCatalog {
    val ALL_REGULATIONS: List<JitupasnaLegalBasisEntry> = listOf(
        JitupasnaLegalBasisEntry(
            id = "perka_bnpb_15_2011",
            regulationNumber = "Perka BNPB No. 15 Tahun 2011",
            title = "Pedoman Pengkajian Kebutuhan Pascabencana (JITUPASNA)",
            keyProvision = "Menetapkan pengkajian dampak pada 5 sektor (Permukiman, Infrastruktur, Ekonomi Produktif, Sosial, Lintas Sektor) dengan pemisahan ketat antara Kerusakan Fisik (Damage) dan Kerugian Ekonomi (Loss).",
            operationalImpact = "Menjadi struktur inti tab Kerusakan (Damage), tab Kerugian (Loss), agregasi 5 sektor, serta ekspor tabel standar BNPB."
        ),
        JitupasnaLegalBasisEntry(
            id = "uu_24_2007_rehab",
            regulationNumber = "UU No. 24 Tahun 2007 (Pasal 57–59)",
            title = "Penanggulangan Bencana Tahap Pascabencana",
            keyProvision = "Pasal 57–59 mengamanatkan penyelenggaraan rehabilitasi dan rekonstruksi yang terukur pada sarana prasarana publik, rumah masyarakat, kegiatan sosial, ekonomi produktif, dan pemerintahan.",
            operationalImpact = "Menjembatani kaji cepat darurat menuju perencanaan pemulihan lintas OPD Kabupaten Mukomuko."
        ),
        JitupasnaLegalBasisEntry(
            id = "pp_21_2008_rehab",
            regulationNumber = "PP No. 21 Tahun 2008 (Pasal 56–74)",
            title = "Penyelenggaraan Penanggulangan Bencana",
            keyProvision = "Mengatur prinsip pengkajian kerugian dan kerusakan sebagai prasyarat penyusunan program rehabilitasi dan rekonstruksi pascabencana daerah maupun nasional.",
            operationalImpact = "Menjadi acuan verifikasi DALA berjenjang sebelum item masuk ke daftar R3P."
        ),
        JitupasnaLegalBasisEntry(
            id = "perban_bnpb_5_2017",
            regulationNumber = "Peraturan BNPB No. 5 Tahun 2017",
            title = "Penyusunan Rencana Rehabilitasi dan Rekonstruksi Pascabencana (R3P)",
            keyProvision = "Hasil penilaian JITUPASNA (akibat, dampak, dan perkiraan kebutuhan pemulihan) menjadi input wajib penyusunan matriks rencana aksi R3P lintas tahun & pendanaan.",
            operationalImpact = "Setiap item Damage dan Loss dilengkapi estimasi kebutuhan pemulihan dan status progres menuju R3P."
        ),
        JitupasnaLegalBasisEntry(
            id = "perban_bnpb_6_2017",
            regulationNumber = "Peraturan BNPB No. 6 Tahun 2017",
            title = "Penyelenggaraan Rehabilitasi dan Rekonstruksi Pascabencana",
            keyProvision = "Menetapkan asas build back better, safer, and sustainable dalam pemulihan sektor permukiman, infrastruktur, sosial, dan ekonomi.",
            operationalImpact = "Mencatat kebutuhan pemulihan lebih aman di samping nilai penggantian kerusakan aset lama."
        ),
        JitupasnaLegalBasisEntry(
            id = "perban_bnpb_9_2023",
            regulationNumber = "Peraturan BNPB No. 9 Tahun 2023 & No. 1 Tahun 2023",
            title = "Satu Data Bencana Indonesia",
            keyProvision = "Data dampak dan kerusakan wajib terstruktur menurut sektor, kecamatan, satuan baku, dan kode status guna mendukung interoperabilitas nasional.",
            operationalImpact = "Menyediakan ekspor ringkasan CSV/laporan terstandar 5 sektor dan agregasi otomatis ke Laporan Harian Pusdalops."
        ),
        JitupasnaLegalBasisEntry(
            id = "permendagri_83_2022_jitupasna",
            regulationNumber = "Permendagri No. 83 Tahun 2022",
            title = "Kode Klasifikasi Arsip Kebencanaan (300.2.8)",
            keyProvision = "Dokumen rehabilitasi dan rekonstruksi pascabencana diarsipkan pada kode klasifikasi 300.2.8 secara tertib dan tidak dapat dihapus sembarangan.",
            operationalImpact = "Seluruh rekaman JITUPASNA bersifat append-only dengan NIP pencatat dan NIP verifikator."
        ),
        JitupasnaLegalBasisEntry(
            id = "uu_27_2022_jitupasna",
            regulationNumber = "UU No. 27 Tahun 2022 (UU PDP)",
            title = "Pelindungan Data Pribadi pada Publikasi Dampak",
            keyProvision = "Publikasi data kerusakan/kerugian kepada publik hanya menyajikan agregat sektor & wilayah tanpa mengekspor identitas/NIK warga terdampak secara mentah.",
            operationalImpact = "Sinkronisasi ke Laporan Harian Pusdalops dan ekspor ringkasan hanya memuat rekap agregat nilai Damage & Loss per sektor."
        )
    )
}

/**
 * Evaluator murni (bebas ketergantungan Android Context) untuk validasi RBAC,
 * pemisahan ketat Damage vs Loss 5 Sektor Perka BNPB 15/2011, dan mesin status verifikasi DALA -> R3P.
 */
object JitupasnaEvaluator {
    const val MAX_SINGLE_VALUE_RUPIAH = 1_000_000_000_000L

    fun canManageJitupasna(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) {
            return false
        }
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "kabid", "sekretaris", "koord", "administrasi", "operator", "trc",
            "dala", "rehab", "rekon", "pupr", "bappeda", "logistik", "posko"
        ).any { lower.contains(it) }
    }

    fun canVerifyDalaOrApproveR3p(role: String?): Boolean {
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
            "sekretaris", "kabid", "kepala pusdalops", "koord. administrasi"
        ).any { lower.contains(it) }
    }

    fun canTransitionStatus(
        from: JitupasnaVerificationStatus,
        to: JitupasnaVerificationStatus
    ): Boolean {
        if (from == to) return true
        return when (from) {
            JitupasnaVerificationStatus.TERDATA -> to == JitupasnaVerificationStatus.TERVERIFIKASI_DALA
            JitupasnaVerificationStatus.TERVERIFIKASI_DALA -> to == JitupasnaVerificationStatus.MASUK_R3P
            JitupasnaVerificationStatus.MASUK_R3P -> false
        }
    }

    fun validateDamageInput(
        officerRole: String,
        subSector: String,
        district: String,
        locationDetail: String,
        volume: Double,
        unitLabel: String,
        unitCostRupiah: Long,
        recoveryNeedRupiah: Long
    ): Result<Unit> {
        if (!canManageJitupasna(officerRole)) {
            return Result.failure(
                SecurityException("RBAC: Pencatatan kerusakan JITUPASNA hanya untuk petugas resmi DALA/BPBD/TRC.")
            )
        }
        if (subSector.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Sub-sektor/objek kerusakan minimal 2 karakter."))
        }
        if (district.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("Kecamatan terdampak wajib dipilih."))
        }
        if (locationDetail.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Lokasi spesifik/desa minimal 3 karakter."))
        }
        if (volume <= 0.0 || volume > 1_000_000.0) {
            return Result.failure(IllegalArgumentException("Volume kerusakan harus > 0 dan ≤ 1.000.000."))
        }
        if (unitLabel.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("Satuan (Unit/m/Ha/Paket) wajib diisi."))
        }
        if (unitCostRupiah <= 0L || unitCostRupiah > MAX_SINGLE_VALUE_RUPIAH) {
            return Result.failure(IllegalArgumentException("Harga satuan kerusakan harus > Rp 0."))
        }
        val totalDamage = kotlin.math.round(volume * unitCostRupiah).toLong()
        if (totalDamage <= 0L || totalDamage > MAX_SINGLE_VALUE_RUPIAH) {
            return Result.failure(IllegalArgumentException("Total nilai kerusakan (Damage) di luar batas kewajaran."))
        }
        if (recoveryNeedRupiah < 0L || recoveryNeedRupiah > MAX_SINGLE_VALUE_RUPIAH) {
            return Result.failure(IllegalArgumentException("Estimasi kebutuhan pemulihan tidak boleh negatif."))
        }
        return Result.success(Unit)
    }

    fun validateLossInput(
        officerRole: String,
        lossType: String,
        district: String,
        affectedUnitsOrHouseholds: Int,
        durationDays: Int,
        lossValueRupiah: Long
    ): Result<Unit> {
        if (!canManageJitupasna(officerRole)) {
            return Result.failure(
                SecurityException("RBAC: Pencatatan kerugian ekonomi JITUPASNA hanya untuk petugas resmi DALA/BPBD/TRC.")
            )
        }
        if (lossType.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Jenis kerugian ekonomi (Loss) minimal 3 karakter."))
        }
        if (district.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("Kecamatan terdampak wajib dipilih."))
        }
        if (affectedUnitsOrHouseholds !in 1..500_000) {
            return Result.failure(IllegalArgumentException("Jumlah unit/KK/pelaku terdampak harus 1–500.000."))
        }
        if (durationDays !in 1..3650) {
            return Result.failure(IllegalArgumentException("Durasi gangguan ekonomi harus 1–3.650 hari."))
        }
        if (lossValueRupiah <= 0L || lossValueRupiah > MAX_SINGLE_VALUE_RUPIAH) {
            return Result.failure(IllegalArgumentException("Total nilai kerugian (Loss) harus > Rp 0 dan ≤ Rp 1 Triliun."))
        }
        return Result.success(Unit)
    }

    fun computeGlobalSummary(
        damageItems: List<Triple<String, Long, Pair<Long, String>>>,
        lossItems: List<Triple<String, Long, String>>
    ): JitupasnaGlobalSummary {
        val sectorSummaries = JitupasnaSector.entries.map { sector ->
            val secDamages = damageItems.filter { JitupasnaSector.fromCode(it.first) == sector }
            val secLosses = lossItems.filter { JitupasnaSector.fromCode(it.first) == sector }
            val dmgSum = secDamages.sumOf { it.second.coerceAtLeast(0L) }
            val recSum = secDamages.sumOf { it.third.first.coerceAtLeast(0L) }
            val lossSum = secLosses.sumOf { it.second.coerceAtLeast(0L) }
            val dmgVerified = secDamages.count {
                val st = JitupasnaVerificationStatus.fromCode(it.third.second)
                st == JitupasnaVerificationStatus.TERVERIFIKASI_DALA || st == JitupasnaVerificationStatus.MASUK_R3P
            }
            val lossVerified = secLosses.count {
                val st = JitupasnaVerificationStatus.fromCode(it.third)
                st == JitupasnaVerificationStatus.TERVERIFIKASI_DALA || st == JitupasnaVerificationStatus.MASUK_R3P
            }
            JitupasnaSectorSummary(
                sector = sector,
                damageCount = secDamages.size,
                damageTotalRupiah = dmgSum,
                recoveryNeedRupiah = recSum,
                lossCount = secLosses.size,
                lossTotalRupiah = lossSum,
                combinedTotalRupiah = dmgSum + lossSum,
                verifiedCount = dmgVerified + lossVerified
            )
        }

        val totalDmgItems = sectorSummaries.sumOf { it.damageCount }
        val totalLossItems = sectorSummaries.sumOf { it.lossCount }
        val totalItems = totalDmgItems + totalLossItems
        val totalDmgRp = sectorSummaries.sumOf { it.damageTotalRupiah }
        val totalLossRp = sectorSummaries.sumOf { it.lossTotalRupiah }
        val totalRecRp = sectorSummaries.sumOf { it.recoveryNeedRupiah }
        val totalVerified = sectorSummaries.sumOf { it.verifiedCount }
        val verifiedPct = if (totalItems > 0) ((totalVerified * 100.0) / totalItems).toInt().coerceIn(0, 100) else 0

        return JitupasnaGlobalSummary(
            totalDamageItems = totalDmgItems,
            totalLossItems = totalLossItems,
            totalDamageRupiah = totalDmgRp,
            totalLossRupiah = totalLossRp,
            grandTotalRupiah = totalDmgRp + totalLossRp,
            totalRecoveryNeedRupiah = totalRecRp,
            verifiedItemsCount = totalVerified,
            verifiedPercent = verifiedPct,
            sectorSummaries = sectorSummaries
        )
    }

    fun formatRupiah(amount: Long): String {
        val nf = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
        val prefix = if (amount < 0) "-Rp " else "Rp "
        return prefix + nf.format(kotlin.math.abs(amount))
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

    fun buildBnpbExportReportText(
        incidentName: String,
        summary: JitupasnaGlobalSummary
    ): String = buildString {
        appendLine("LAPORAN JITUPASNA 5 SEKTOR (PERKA BNPB NO. 15 TAHUN 2011)")
        appendLine("BPBD Kabupaten Mukomuko • Kode Arsip: 300.2.8 • Non-PII")
        appendLine("Insiden: ${incidentName.ifBlank { "Operasi Pascabencana Kabupaten Mukomuko" }}")
        appendLine("Pemutakhiran: ${formatTimestampWib(System.currentTimeMillis())}")
        appendLine("========================================")
        appendLine("• Total Kerusakan Fisik (Damage) : ${formatRupiah(summary.totalDamageRupiah)} (${summary.totalDamageItems} item)")
        appendLine("• Total Kerugian Ekonomi (Loss)  : ${formatRupiah(summary.totalLossRupiah)} (${summary.totalLossItems} item)")
        appendLine("• Total Nilai Akibat (D + L)     : ${formatRupiah(summary.grandTotalRupiah)}")
        appendLine("• Kebutuhan Pemulihan (Build Back): ${formatRupiah(summary.totalRecoveryNeedRupiah)}")
        appendLine("• Kesiapan Verifikasi DALA/R3P   : ${summary.verifiedPercent}% (${summary.verifiedItemsCount}/${summary.totalDamageItems + summary.totalLossItems})")
        appendLine("----------------------------------------")
        appendLine("RINCIAN PER 5 SEKTOR RESMI:")
        summary.sectorSummaries.forEach { sec ->
            appendLine("- ${sec.sector.shortLabel.uppercase(Locale.ROOT)}: Damage ${formatRupiah(sec.damageTotalRupiah)} (${sec.damageCount}) | Loss ${formatRupiah(sec.lossTotalRupiah)} (${sec.lossCount}) | Total ${formatRupiah(sec.combinedTotalRupiah)}")
        }
        appendLine("----------------------------------------")
        appendLine("Dasar Hukum: Perka BNPB 15/2011 • UU 24/2007 • PP 21/2008 • Perban 5/2017 (R3P) • Perban 9/2023 • Permendagri 83/2022 • UU PDP 27/2022.")
    }.trim()

    fun buildBnpbCsvExport(summary: JitupasnaGlobalSummary): String = buildString {
        appendLine("sektor_kode,sektor_nama,item_damage,nilai_damage_idr,item_loss,nilai_loss_idr,total_dampak_idr,kebutuhan_pemulihan_idr,terverifikasi")
        summary.sectorSummaries.forEach { s ->
            appendLine(
                listOf(
                    s.sector.code,
                    "\"${s.sector.shortLabel}\"",
                    s.damageCount,
                    s.damageTotalRupiah,
                    s.lossCount,
                    s.lossTotalRupiah,
                    s.combinedTotalRupiah,
                    s.recoveryNeedRupiah,
                    s.verifiedCount
                ).joinToString(",")
            )
        }
    }.trim()
}
