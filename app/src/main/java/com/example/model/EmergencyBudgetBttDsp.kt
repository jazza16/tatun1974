package com.example.model

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Sumber pendanaan penanganan darurat bencana sesuai UU 24/2007, PP 12/2019, PP 22/2008, & Perban BNPB 4/2020.
 */
enum class EmergencyFundingSource(
    val code: String,
    val shortLabel: String,
    val displayLabel: String,
    val refundTargetLabel: String
) {
    BTT_APBD(
        code = "BTT_APBD",
        shortLabel = "BTT APBD",
        displayLabel = "Belanja Tidak Terduga (BTT) APBD",
        refundTargetLabel = "Sisa dana wajib dikembalikan ke Kas Daerah (BPKAD)"
    ),
    DSP_BNPB(
        code = "DSP_BNPB",
        shortLabel = "DSP BNPB",
        displayLabel = "Dana Siap Pakai (DSP) BNPB",
        refundTargetLabel = "Sisa dana wajib dikembalikan ke Kas Negara"
    ),
    REFOCUSING_DPA(
        code = "REFOCUSING_DPA",
        shortLabel = "Refocusing DPA",
        displayLabel = "Penjadwalan Ulang / Refocusing DPA (PP 12/2019 Ps. 68)",
        refundTargetLabel = "Sisa dana kembali ke DPA perubahan / Kas Daerah"
    );

    companion object {
        fun fromCode(code: String?): EmergencyFundingSource =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: BTT_APBD
    }
}

enum class EmergencyBudgetCategory(val code: String, val shortLabel: String, val displayLabel: String) {
    SAR_EVAKUASI("SAR_EVAKUASI", "SAR & Evakuasi", "Operasi SAR & Evakuasi (PP 12/2019 Ps. 69)"),
    LOGISTIK_DAPUR_UMUM("LOGISTIK_DAPUR_UMUM", "Logistik/Dapur", "Logistik, Permakanan & Dapur Umum"),
    BBM_ALAT_BERAT("BBM_ALAT_BERAT", "BBM/Alat Berat", "BBM & Sewa Alat Berat Darurat"),
    WASH_KESEHATAN_POSKO("WASH_KESEHATAN_POSKO", "WASH/Posko", "WASH, Air Bersih, P3K & Operasional Posko"),
    SARPRAS_DARURAT("SARPRAS_DARURAT", "Sarpras Vital", "Pemulihan Segera Sarpras Vital");

    companion object {
        fun fromCode(code: String?): EmergencyBudgetCategory =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: LOGISTIK_DAPUR_UMUM
    }
}

/**
 * Mekanisme pengadaan darurat sesuai Peraturan LKPP No. 6 Tahun 2024 (mencabut PerLKPP 13/2018).
 */
enum class ProcurementMethod(val code: String, val shortLabel: String, val displayLabel: String) {
    SWAKELOLA("SWAKELOLA", "Swakelola", "Swakelola Darurat (PerLKPP 6/2024)"),
    PENUNJUKAN_LANGSUNG("PENUNJUKAN_LANGSUNG", "Penunjukan Lsg", "Penyedia / Penunjukan Langsung Darurat");

    companion object {
        fun fromCode(code: String?): ProcurementMethod =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: SWAKELOLA
    }
}

enum class DisbursementChannel(val code: String, val shortLabel: String, val displayLabel: String) {
    TU("TU", "TU", "Tambah Uang (TU) Bendahara SKPD"),
    LS("LS", "LS", "Pembayaran Langsung (LS)"),
    HIBAH_DSP("HIBAH_DSP", "Transfer DSP", "Transfer Langsung DSP BNPB");

    companion object {
        fun fromCode(code: String?): DisbursementChannel =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: TU
    }
}

enum class BudgetPlanStatus(val code: String, val shortLabel: String) {
    DRAFT_RKB("DRAFT_RKB", "Draf RKB"),
    DIAJUKAN("DIAJUKAN", "Diajukan"),
    DISETUJUI("DISETUJUI", "Disetujui"),
    DITOLAK("DITOLAK", "Ditolak"),
    SELESAI_LPJ("SELESAI_LPJ", "Selesai LPJ");

    companion object {
        fun fromCode(code: String?): BudgetPlanStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: DRAFT_RKB
    }
}

enum class SpjVerificationStatus(val code: String, val shortLabel: String) {
    BELUM_SPJ("BELUM_SPJ", "Belum SPJ"),
    MENUNGGU_VERIFIKASI("MENUNGGU_VERIFIKASI", "Menunggu Verif"),
    TERVERIFIKASI_SAH("TERVERIFIKASI_SAH", "SPJ Sah"),
    PERLU_REVISI("PERLU_REVISI", "Perlu Revisi");

    companion object {
        fun fromCode(code: String?): SpjVerificationStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: BELUM_SPJ
    }
}

data class BttDspLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String,
    val operationalImpact: String
)

data class BudgetSummarySnapshot(
    val totalPaguRupiah: Long,
    val totalRealisasiRupiah: Long,
    val remainingRupiah: Long,
    val absorptionPercent: Int,
    val totalSpjVerifiedRupiah: Long,
    val spjVerifiedPercent: Int,
    val overBudgetPlanCount: Int,
    val totalExpenseCount: Int,
    val pendingSpjCount: Int
)

/**
 * Katalog 8 Dasar Hukum RI Nyata & Terverifikasi untuk Modul Operasional Anggaran BTT & DSP.
 */
object BttDspLegalBasisCatalog {
    val ALL_REGULATIONS: List<BttDspLegalBasisEntry> = listOf(
        BttDspLegalBasisEntry(
            id = "pp_12_2019",
            regulationNumber = "PP No. 12 Tahun 2019",
            title = "Pengelolaan Keuangan Daerah (Pasal 68 & 69)",
            keyProvision = "Pasal 68–69: BTT membiayai keadaan darurat (bencana alam/non-alam/sosial/KLB, operasi SAR, kerusakan sarpras pelayanan publik) & keperluan mendesak; bila kurang dapat menjadwalkan ulang program/kegiatan atau memanfaatkan kas tersedia.",
            operationalImpact = "Menjadi dasar pengelompokan pos belanja darurat serta opsi sumber pendanaan Refocusing DPA."
        ),
        BttDspLegalBasisEntry(
            id = "permendagri_77_2020",
            regulationNumber = "Permendagri No. 77 Tahun 2020",
            title = "Pedoman Teknis Pengelolaan Keuangan Daerah (BTT)",
            keyProvision = "Pengajuan BTT melalui RKB ke PPKD/BPKAD dilampiri SK Status Darurat & SK Penggunaan BTT. Pencairan melalui mekanisme TU/LS, dicatat pada BKU tersendiri Bendahara Pengeluaran, disertai bukti sah & LPJ.",
            operationalImpact = "Mengatur checklist kelengkapan dokumen BTT, kanal pencairan TU/LS, pencatatan harian, dan verifikasi SPJ/LPJ."
        ),
        BttDspLegalBasisEntry(
            id = "pp_22_2008",
            regulationNumber = "PP No. 22 Tahun 2008",
            title = "Pendanaan & Pengelolaan Bantuan Bencana (Pasal 6)",
            keyProvision = "Pasal 6 ayat (2)–(4): Dana Siap Pakai (DSP) disediakan APBN di BNPB atau APBD di BPBD untuk kegiatan saat tanggap darurat dan harus selalu tersedia hingga batas waktu tanggap darurat berakhir.",
            operationalImpact = "Mengaitkan validitas pencairan anggaran dengan masa aktif SK Status Keadaan Darurat pada Tahap 1."
        ),
        BttDspLegalBasisEntry(
            id = "perban_bnpb_4_2020",
            regulationNumber = "Peraturan BNPB No. 4 Tahun 2020",
            title = "Penggunaan Dana Siap Pakai (DSP)",
            keyProvision = "Mengatur 7 syarat dokumen permohonan DSP (surat resmi Kepala Daerah, SK Status Darurat, RKB/rencana operasi, RAB, hasil kaji cepat/rekomendasi teknis, laporan kejadian, SK Posko) serta kewajiban pengembalian sisa DSP ke Kas Negara.",
            operationalImpact = "Menjadi dasar checklist kelengkapan RKB DSP 7 butir serta peringatan pengembalian sisa dana."
        ),
        BttDspLegalBasisEntry(
            id = "perpres_16_2018_12_2021",
            regulationNumber = "Perpres No. 16/2018 jo. Perpres No. 12/2021",
            title = "Pengadaan Barang/Jasa Pemerintah (Pengadaan Khusus)",
            keyProvision = "Menetapkan pengadaan dalam penanganan keadaan darurat sebagai Pengadaan Khusus untuk keselamatan/perlindungan masyarakat yang tidak dapat ditunda dan harus segera dilaksanakan.",
            operationalImpact = "Memberi payung hukum pengadaan mendesak BBM, alat berat, tenda, dan permakanan di masa darurat."
        ),
        BttDspLegalBasisEntry(
            id = "peraturan_lkpp_6_2024",
            regulationNumber = "Peraturan LKPP No. 6 Tahun 2024",
            title = "Pengadaan Barang/Jasa dalam Penanganan Keadaan Darurat",
            keyProvision = "Mencabut & menggantikan Peraturan LKPP No. 13 Tahun 2018. Mengatur mekanisme cepat dan akuntabel melalui Swakelola atau Penyedia (Penunjukan Langsung).",
            operationalImpact = "Setiap transaksi serapan wajib menandai metode pengadaan: Swakelola atau Penunjukan Langsung."
        ),
        BttDspLegalBasisEntry(
            id = "uu_24_2007_60_61",
            regulationNumber = "UU No. 24 Tahun 2007 (Pasal 60 & 61)",
            title = "Tanggung Jawab Pendanaan Penanggulangan Bencana",
            keyProvision = "Pasal 60–61: Pendanaan penanggulangan bencana menjadi tanggung jawab bersama Pemerintah dan Pemerintah Daerah, dialokasikan secara memadai dan dikelola oleh BNPB/BPBD sesuai tupoksi.",
            operationalImpact = "Menegaskan akuntabilitas bersama BPBD Kabupaten Mukomuko & BNPB atas seluruh realisasi dana."
        ),
        BttDspLegalBasisEntry(
            id = "permendagri_83_2022_900",
            regulationNumber = "Permendagri No. 83 Tahun 2022",
            title = "Kode Klasifikasi Arsip Kebencanaan & Keuangan",
            keyProvision = "Substansi/SK/operasional manajemen bencana menggunakan rumpun kode 300.2, sedangkan pencairan, perbendaharaan, bukti nota, dan SPJ/LPJ keuangan BTT menggunakan rumpun kode 900 (Keuangan).",
            operationalImpact = "Seluruh arsip rencana & bukti SPJ bersifat append-only (tidak boleh dihapus) untuk audit Inspektorat & BPK."
        )
    )
}

/**
 * Evaluator murni (bebas dependensi Android) untuk validasi RBAC, kalkulasi serapan/SPJ,
 * batas nominal wajar, dan kesiapan dokumen BTT/DSP.
 */
object EmergencyBudgetEvaluator {
    const val MAX_BUDGET_AMOUNT_RUPIAH = 500_000_000_000L // Rp 500 Miliar sanity bound

    fun canRecordBudgetAndExpense(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat") || lower.contains("relawan")) {
            return false
        }
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "kabid", "sekretaris", "koord", "administrasi", "bendahara", "keuangan",
            "logistik", "posko", "operator", "ppk"
        ).any { lower.contains(it) }
    }

    /**
     * Otoritas persetujuan RKB & verifikasi sah SPJ/LPJ (dipisah dari pelaksana lapangan / pemisahan fungsi).
     */
    fun canApprovePlanOrVerifySpj(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat") ||
            lower.contains("relawan") || lower.contains("operator") || lower.contains("trc") ||
            lower.contains("logistik")
        ) {
            return false
        }
        return listOf(
            "manajer", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "sekretaris", "kabid", "kepala pusdalops", "koord. administrasi", "bendahara", "keuangan"
        ).any { lower.contains(it) }
    }

    /**
     * Mesin status berurutan RKB BTT/DSP: DRAFT_RKB -> DIAJUKAN -> DISETUJUI/DITOLAK -> SELESAI_LPJ.
     */
    fun canTransitionPlanStatus(from: BudgetPlanStatus, to: BudgetPlanStatus): Boolean {
        if (from == to) return true
        return when (from) {
            BudgetPlanStatus.DRAFT_RKB -> to == BudgetPlanStatus.DIAJUKAN
            BudgetPlanStatus.DIAJUKAN ->
                to == BudgetPlanStatus.DISETUJUI || to == BudgetPlanStatus.DITOLAK
            BudgetPlanStatus.DISETUJUI -> to == BudgetPlanStatus.SELESAI_LPJ
            BudgetPlanStatus.DITOLAK, BudgetPlanStatus.SELESAI_LPJ -> false
        }
    }

    fun validatePlanInput(
        officerRole: String,
        title: String,
        totalPaguRupiah: Long,
        skStatusRef: String
    ): Result<Unit> {
        if (!canRecordBudgetAndExpense(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi BPBD/Keuangan/Administrasi yang dapat menyusun RKB BTT/DSP."))
        }
        if (title.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Judul RKB minimal 4 karakter."))
        }
        if (totalPaguRupiah <= 0L || totalPaguRupiah > MAX_BUDGET_AMOUNT_RUPIAH) {
            return Result.failure(IllegalArgumentException("Nilai pagu harus lebih dari Rp 0 dan ≤ Rp 500 Miliar."))
        }
        if (skStatusRef.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Referensi SK Status Keadaan Darurat wajib dicantumkan (Permendagri 77/2020 & Perban BNPB 4/2020)."))
        }
        return Result.success(Unit)
    }

    fun validateExpenseInput(
        officerRole: String,
        planId: String,
        description: String,
        vendorOrReceiver: String,
        amountRupiah: Long
    ): Result<Unit> {
        if (!canRecordBudgetAndExpense(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi BPBD/Keuangan/Logistik yang dapat mencatat realisasi belanja."))
        }
        if (planId.isBlank()) {
            return Result.failure(IllegalArgumentException("Pilih RKB/Pagu BTT atau DSP terlebih dahulu."))
        }
        if (description.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Uraian belanja minimal 4 karakter."))
        }
        if (vendorOrReceiver.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Nama penyedia/penerima wajib diisi."))
        }
        if (amountRupiah <= 0L || amountRupiah > MAX_BUDGET_AMOUNT_RUPIAH) {
            return Result.failure(IllegalArgumentException("Nominal belanja harus > Rp 0 dan ≤ Rp 500 Miliar."))
        }
        return Result.success(Unit)
    }

    fun validateSpjVerification(
        officerRole: String,
        newStatus: SpjVerificationStatus,
        evidenceNumber: String
    ): Result<Unit> {
        if (!canApprovePlanOrVerifySpj(officerRole)) {
            return Result.failure(
                SecurityException("RBAC (Pemisahan Fungsi): Verifikasi SPJ Sah hanya oleh Manajer, Kalaksa, Sekretaris, Pengawas, Koord. Administrasi, atau Bendahara.")
            )
        }
        if (newStatus == SpjVerificationStatus.TERVERIFIKASI_SAH && evidenceNumber.trim().length < 3) {
            return Result.failure(
                IllegalArgumentException("Nomor bukti pengeluaran sah (nota/kuitansi/BA) wajib diisi sebelum menetapkan status SPJ Sah (Permendagri 77/2020).")
            )
        }
        return Result.success(Unit)
    }

    fun computeDspChecklistScore(
        reqSuratPermohonan: Boolean,
        reqSkStatusDarurat: Boolean,
        reqRkbOperasi: Boolean,
        reqRabDetail: Boolean,
        reqKajiCepatTeknis: Boolean,
        reqSkPosko: Boolean,
        reqLaporanKejadian: Boolean
    ): Pair<Int, Int> {
        val done = listOf(
            reqSuratPermohonan,
            reqSkStatusDarurat,
            reqRkbOperasi,
            reqRabDetail,
            reqKajiCepatTeknis,
            reqSkPosko,
            reqLaporanKejadian
        ).count { it }
        return done to 7
    }

    fun computeSummary(
        planPagus: List<Pair<String, Long>>,
        expenses: List<Triple<String, Long, String>> // (planId, amountRupiah, spjStatusCode)
    ): BudgetSummarySnapshot {
        val totalPagu = planPagus.sumOf { it.second.coerceAtLeast(0L) }
        val totalRealisasi = expenses.sumOf { it.second.coerceAtLeast(0L) }
        val remaining = totalPagu - totalRealisasi
        val absorptionPct = if (totalPagu > 0L) {
            ((totalRealisasi.toDouble() / totalPagu.toDouble()) * 100.0).toInt().coerceIn(0, 999)
        } else 0
        val totalSpjSah = expenses
            .filter { it.third == SpjVerificationStatus.TERVERIFIKASI_SAH.code }
            .sumOf { it.second.coerceAtLeast(0L) }
        val spjPct = if (totalRealisasi > 0L) {
            ((totalSpjSah.toDouble() / totalRealisasi.toDouble()) * 100.0).toInt().coerceIn(0, 100)
        } else 0
        val spentByPlan = expenses.groupBy { it.first }.mapValues { (_, items) -> items.sumOf { it.second } }
        val overBudget = planPagus.count { (id, pagu) -> (spentByPlan[id] ?: 0L) > pagu }
        val pendingSpj = expenses.count { it.third != SpjVerificationStatus.TERVERIFIKASI_SAH.code }
        return BudgetSummarySnapshot(
            totalPaguRupiah = totalPagu,
            totalRealisasiRupiah = totalRealisasi,
            remainingRupiah = remaining,
            absorptionPercent = absorptionPct,
            totalSpjVerifiedRupiah = totalSpjSah,
            spjVerifiedPercent = spjPct,
            overBudgetPlanCount = overBudget,
            totalExpenseCount = expenses.size,
            pendingSpjCount = pendingSpj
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

    fun buildExecutiveShareText(
        incidentName: String,
        skStatusRef: String,
        summary: BudgetSummarySnapshot,
        planCount: Int
    ): String = buildString {
        appendLine("RINGKASAN REALISASI ANGGARAN BTT & DSP")
        appendLine("BPBD Kabupaten Mukomuko • Arsip Substansi 300.2 / Keuangan 900")
        appendLine("Insiden: ${incidentName.ifBlank { "Operasi Darurat Aktif" }}")
        appendLine("SK Status Darurat: ${skStatusRef.ifBlank { "-" }}")
        appendLine("Pemutakhiran: ${formatTimestampWib(System.currentTimeMillis())}")
        appendLine("----------------------------------------")
        appendLine("• Jumlah Dokumen RKB/Pagu  : $planCount dokumen")
        appendLine("• Total Pagu (BTT/DSP)     : ${formatRupiah(summary.totalPaguRupiah)}")
        appendLine("• Total Realisasi Harian   : ${formatRupiah(summary.totalRealisasiRupiah)} (${summary.absorptionPercent}%)")
        appendLine("• Sisa Dana Tersedia       : ${formatRupiah(summary.remainingRupiah)}")
        appendLine("• SPJ Terverifikasi Sah    : ${formatRupiah(summary.totalSpjVerifiedRupiah)} (${summary.spjVerifiedPercent}%)")
        appendLine("• Transaksi Belum SPJ Sah  : ${summary.pendingSpjCount} transaksi")
        if (summary.overBudgetPlanCount > 0) {
            appendLine("⚠ PERINGATAN: ${summary.overBudgetPlanCount} RKB melebihi pagu!")
        }
        appendLine("----------------------------------------")
        appendLine("Catatan: Sisa BTT kembali ke Kas Daerah; sisa DSP kembali ke Kas Negara.")
        appendLine("Dasar Hukum: PP 12/2019 Ps. 68–69 • Permendagri 77/2020 • PP 22/2008 • Perban BNPB 4/2020 • PerLKPP 6/2024.")
    }
}
