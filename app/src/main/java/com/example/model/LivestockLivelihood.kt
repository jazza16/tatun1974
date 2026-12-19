package com.example.model

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class LivestockSpecies(val code: String, val label: String, val estFeedKgPerHeadDay: Double) {
    SAPI_KERBAU("SAPI_KERBAU", "Sapi / Kerbau", 15.0),
    KAMBING_DOMBA("KAMBING_DOMBA", "Kambing / Domba", 3.0),
    UNGGAS("UNGGAS", "Unggas (Ayam/Itik)", 0.12),
    BABI("BABI", "Babi", 3.0),
    CAMPURAN("CAMPURAN", "Ternak Campuran", 5.0);

    companion object {
        fun fromCode(code: String?): LivestockSpecies =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: SAPI_KERBAU
    }
}

enum class ShelterVetReadiness(val code: String, val label: String) {
    LAYAK_PERMENTAN_14("LAYAK_PERMENTAN_14", "Layak (Permentan 14/2024)"),
    PERLU_SEGREGASI_ZOONOSIS("PERLU_SEGREGASI_ZOONOSIS", "Perlu Segregasi/Vet"),
    KRITIS_PAKAN_AIR("KRITIS_PAKAN_AIR", "Kritis Air/Pakan")
}

enum class LivelihoodSector(val code: String, val shortLabel: String) {
    PERIKANAN_NELAYAN("PERIKANAN_NELAYAN", "Nelayan / Perahu"),
    PERTANIAN_TANAMAN("PERTANIAN_TANAMAN", "Pertanian / Sawah"),
    PETERNAKAN("PETERNAKAN", "Peternakan"),
    BUDIDAYA_IKAN("BUDIDAYA_IKAN", "Budidaya / Kolam"),
    UMKM_JASA("UMKM_JASA", "Alat Kerja / UMKM");

    companion object {
        fun fromCode(code: String?): LivelihoodSector =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: PERIKANAN_NELAYAN
    }
}

enum class LivelihoodAssetCondition(val code: String, val shortLabel: String) {
    SELAMAT_EVAKUASI("SELAMAT_EVAKUASI", "Selamat/Dievakuasi"),
    RUSAK_RINGAN("RUSAK_RINGAN", "Rusak Ringan"),
    RUSAK_BERAT("RUSAK_BERAT", "Rusak Berat"),
    HILANG_HANCUR("HILANG_HANCUR", "Hilang/Puso");

    companion object {
        fun fromCode(code: String?): LivelihoodAssetCondition =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: SELAMAT_EVAKUASI
    }
}

enum class InsuranceProgramType(val code: String, val shortLabel: String) {
    AUTP_PADI("AUTP_PADI", "AUTP (Padi)"),
    AUTS_TERNAK("AUTS_TERNAK", "AUTS/K (Ternak)"),
    ASURANSI_NELAYAN_KKP("ASURANSI_NELAYAN_KKP", "Asuransi Nelayan/KKP"),
    MANDIRI_LAIN("MANDIRI_LAIN", "Asuransi Lain"),
    BELUM_TERDAFTAR("BELUM_TERDAFTAR", "Belum Terdaftar");

    companion object {
        fun fromCode(code: String?): InsuranceProgramType =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: BELUM_TERDAFTAR
    }
}

enum class FeedSupportType(val code: String, val shortLabel: String) {
    PAKAN_HIJAUAN("PAKAN_HIJAUAN", "Pakan Hijauan/Kering"),
    KONSENTRAT("KONSENTRAT", "Konsentrat / Dedak"),
    AIR_BERSIH_TERNAK("AIR_BERSIH_TERNAK", "Air Bersih Ternak"),
    OBAT_VITAMIN_VET("OBAT_VITAMIN_VET", "Obat/Vitamin Veteriner"),
    PENGELOLAAN_BANGKAI("PENGELOLAAN_BANGKAI", "Sanitasi Bangkai");

    companion object {
        fun fromCode(code: String?): FeedSupportType =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: PAKAN_HIJAUAN
    }
}

data class LivestockLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String,
    val operationalImpact: String
)

/**
 * 8 Dasar Hukum RI Nyata & Terverifikasi untuk Modul Penanganan Aset Mata Pencaharian, Perahu Kerja & Evakuasi Ternak.
 */
object LivestockLivelihoodLegalBasisCatalog {
    val ALL_REGULATIONS: List<LivestockLegalBasisEntry> = listOf(
        LivestockLegalBasisEntry(
            id = "permentan_14_2024",
            regulationNumber = "Permentan No. 14 Tahun 2024",
            title = "Penanganan Hewan pada Bencana Alam",
            keyProvision = "Regulasi teknis terbaru turunan Pasal 107 PP 95/2012: mengatur pendataan ternak, evakuasi hewan sehat ke kandang sementara, kecukupan air bersih, pakan, obat, segregasi hewan sehat vs sakit, pencegahan zoonosis, dan penguburan/pembakaran bangkai secara saniter.",
            operationalImpact = "Indikator kelayakan kandang sementara, pemisahan sehat/sakit, serta log sanitasi bangkai & distribusi pakan."
        ),
        LivestockLegalBasisEntry(
            id = "uu_18_2009_uu_41_2014",
            regulationNumber = "UU No. 18/2009 jo. UU No. 41 Tahun 2014",
            title = "Peternakan dan Kesehatan Hewan",
            keyProvision = "Fondasi hukum pelindungan aset ternak milik masyarakat, penerapan kesejahteraan hewan (animal welfare), serta pencegahan dan penanggulangan wabah penyakit hewan menular saat maupun pascabencana.",
            operationalImpact = "Pendataan populasi ternak hidup/sakit/mati per titik pengungsian di bawah koordinasi Dinas Pertanian/Peternakan."
        ),
        LivestockLegalBasisEntry(
            id = "pp_95_2012",
            regulationNumber = "PP No. 95 Tahun 2012 (Pasal 107)",
            title = "Kesehatan Masyarakat Veteriner dan Kesejahteraan Hewan",
            keyProvision = "Pasal 107 mengamanatkan tata cara penanganan hewan akibat bencana alam untuk menjaga kesehatan masyarakat veteriner, mencegah penularan zoonosis, dan memastikan kesejahteraan hewan.",
            operationalImpact = "Pencatatan ketersediaan tenaga dokter hewan/paramedik veteriner & pemisahan ternak sakit di shelter."
        ),
        LivestockLegalBasisEntry(
            id = "uu_19_2013",
            regulationNumber = "UU No. 19 Tahun 2013 (Pasal 37–39)",
            title = "Perlindungan dan Pemberdayaan Petani",
            keyProvision = "Negara wajib melindungi petani dari risiko gagal panen/puso akibat bencana alam, perubahan iklim, dan wabah melalui fasilitasi Asuransi Pertanian serta pemulihan sarana produksi.",
            operationalImpact = "Inventaris aset sawah/alsintan mencatat status kepesertaan asuransi sebagai dasar rekomendasi pemulihan."
        ),
        LivestockLegalBasisEntry(
            id = "permentan_40_2015",
            regulationNumber = "Permentan No. 40/Permentan/SR.230/7/2015",
            title = "Fasilitasi Asuransi Pertanian (AUTP & AUTS/K)",
            keyProvision = "Mengatur fasilitasi pendaftaran, subsidi premi, dan klaim ganti rugi Asuransi Usaha Tani Padi (AUTP) dan Asuransi Usaha Ternak Sapi/Kambing (AUTS/K) atas kerusakan/kematian akibat bencana alam.",
            operationalImpact = "Penanda status AUTP/AUTS/K pada setiap aset pertanian/peternakan agar klaim cepat terverifikasi lintas OPD."
        ),
        LivestockLegalBasisEntry(
            id = "uu_7_2016",
            regulationNumber = "UU No. 7 Tahun 2016",
            title = "Perlindungan dan Pemberdayaan Nelayan, Pembudi Daya Ikan & Petambak Garam",
            keyProvision = "Melindungi nelayan dan pembudi daya ikan dari risiko bencana alam, cuaca ekstrem, dan kerusakan perahu/alat tangkap melalui skema jaminan asuransi serta bantuan sarana produksi.",
            operationalImpact = "Pendataan terpisah perahu kerja, alat tangkap, dan kolam budidaya terdampak di wilayah pesisir Mukomuko."
        ),
        LivestockLegalBasisEntry(
            id = "permen_kp_12_2014_18_2016",
            regulationNumber = "Permen KP No. 12/2014 jo. 22/2014 & No. 18/2016",
            title = "Perlindungan Nelayan Terkena Bencana & Jaminan Perlindungan Risiko",
            keyProvision = "Menjamin keberlangsungan usaha nelayan, pembudi daya ikan, dan petambak garam yang terkena bencana alam melalui bantuan sarana tangkap serta jaminan premi asuransi perikanan.",
            operationalImpact = "Status kondisi perahu/alat tangkap & klaim asuransi KKP disiapkan untuk koordinasi Dinas Perikanan."
        ),
        LivestockLegalBasisEntry(
            id = "uu_24_2007_pdp",
            regulationNumber = "UU No. 24 Tahun 2007 (Ps. 48–50) & UU No. 27/2022 (UU PDP)",
            title = "Evakuasi Harta Benda Darurat & Pelindungan Data Pribadi",
            keyProvision = "Tahap tanggap darurat mencakup penyelamatan/evakuasi harta benda vital masyarakat serta koordinasi lintas OPD; data pemilik aset dilindungi dengan kode identifikasi non-PII dalam ringkasan publik.",
            operationalImpact = "Rekam aset memakai kode pemilik non-PII dan tombol bagikan hanya mengirim angka agregat lintas dinas."
        )
    )
}

/**
 * Evaluator murni (bebas dependensi Android) untuk kelayakan kandang sementara (Permentan 14/2024),
 * estimasi kebutuhan pakan harian, validasi RBAC, dan ringkasan agregat non-PII.
 */
object LivestockLivelihoodEvaluator {

    fun canManageLivestockAndLivelihood(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) return false
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "kabid", "sekretaris", "koord", "administrasi", "operator", "trc", "logistik",
            "posko", "pertanian", "peternakan", "perikanan", "keswan", "veteriner", "relawan"
        ).any { lower.contains(it) }
    }

    fun evaluateShelterReadiness(
        hasCleanWater: Boolean,
        hasFeedSupply: Boolean,
        hasVetAccess: Boolean,
        hasHealthySickSegregation: Boolean
    ): ShelterVetReadiness = when {
        !hasCleanWater || !hasFeedSupply -> ShelterVetReadiness.KRITIS_PAKAN_AIR
        !hasHealthySickSegregation || !hasVetAccess -> ShelterVetReadiness.PERLU_SEGREGASI_ZOONOSIS
        else -> ShelterVetReadiness.LAYAK_PERMENTAN_14
    }

    fun estimateDailyFeedKg(species: LivestockSpecies, aliveCount: Int): Double =
        (aliveCount.coerceAtLeast(0)) * species.estFeedKgPerHeadDay

    fun validateShelterInput(
        officerRole: String,
        shelterName: String,
        headCount: Int,
        sickCount: Int,
        deceasedCount: Int
    ): Result<Unit> {
        if (!canManageLivestockAndLivelihood(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi yang dapat mengelola titik kandang evakuasi ternak."))
        }
        if (shelterName.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Nama lokasi kandang evakuasi minimal 3 karakter."))
        }
        if (headCount !in 0..50000) return Result.failure(IllegalArgumentException("Jumlah ternak harus 0–50.000 ekor."))
        if (sickCount < 0 || deceasedCount < 0) return Result.failure(IllegalArgumentException("Jumlah sakit/mati tidak boleh negatif."))
        if (sickCount + deceasedCount > headCount) {
            return Result.failure(IllegalArgumentException("Jumlah sakit + mati tidak boleh melebihi total ternak."))
        }
        return Result.success(Unit)
    }

    fun validateAssetInput(
        officerRole: String,
        ownerCode: String,
        assetName: String,
        quantity: Int,
        estimatedLossRupiah: Long
    ): Result<Unit> {
        if (!canManageLivestockAndLivelihood(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi yang dapat mencatat aset mata pencaharian."))
        }
        if (ownerCode.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Kode pemilik wajib diisi (gunakan kode kelompok/inisial agar ramah UU PDP)."))
        }
        if (assetName.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Nama/jenis aset kerja minimal 3 karakter."))
        }
        if (quantity !in 1..10000) return Result.failure(IllegalArgumentException("Jumlah unit aset harus 1–10.000."))
        if (estimatedLossRupiah < 0L) return Result.failure(IllegalArgumentException("Estimasi kerugian tidak boleh negatif."))
        return Result.success(Unit)
    }

    fun validateFeedDistributionInput(
        officerRole: String,
        shelterName: String,
        quantity: Double,
        sourceAgency: String
    ): Result<Unit> {
        if (!canManageLivestockAndLivelihood(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi yang dapat mencatat distribusi pakan/veteriner."))
        }
        if (shelterName.trim().length < 2) return Result.failure(IllegalArgumentException("Pilih/isi nama titik kandang tujuan."))
        if (quantity <= 0.0 || quantity > 100000.0) return Result.failure(IllegalArgumentException("Jumlah dukungan harus > 0."))
        if (sourceAgency.trim().length < 2) return Result.failure(IllegalArgumentException("Instansi pengirim/mitra wajib diisi."))
        return Result.success(Unit)
    }

    fun formatRupiah(amount: Long): String {
        val nf = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID"))
        nf.maximumFractionDigits = 0
        return nf.format(amount)
    }

    fun formatTimestampWib(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(millis))
    }

    fun buildNonPiiSummaryShareText(
        incidentName: String,
        shelterCount: Int,
        totalLivestockAlive: Int,
        totalLivestockDeceased: Int,
        compliantShelters: Int,
        boatOrAssetCount: Int,
        insuredAssetCount: Int,
        totalEstimatedLossRupiah: Long,
        feedDistributionCount: Int
    ): String = buildString {
        appendLine("RINGKASAN EVAKUASI TERNAK & ASET MATA PENCAHARIAN (NON-PII)")
        appendLine("BPBD Kabupaten Mukomuko • Lintas Dinas Pertanian & Perikanan")
        appendLine("Insiden: ${incidentName.ifBlank { "Operasi Darurat Aktif" }}")
        appendLine("Pemutakhiran: ${formatTimestampWib(System.currentTimeMillis())}")
        appendLine("----------------------------------------")
        appendLine("• Kandang Evakuasi Ternak  : $shelterCount titik ($compliantShelters layak Permentan 14/2024)")
        appendLine("• Ternak Hidup Terevakuasi : $totalLivestockAlive ekor")
        appendLine("• Ternak Mati / Bangkai    : $totalLivestockDeceased ekor (wajib sanitasi)")
        appendLine("• Aset Kerja / Perahu      : $boatOrAssetCount unit ($insuredAssetCount terdaftar asuransi)")
        appendLine("• Estimasi Kerusakan Aset  : ${formatRupiah(totalEstimatedLossRupiah)}")
        appendLine("• Pengiriman Pakan / Vet   : $feedDistributionCount log distribusi")
        appendLine("----------------------------------------")
        appendLine("Dasar Hukum: Permentan 14/2024 • UU 18/2009 jo. 41/2014 • PP 95/2012 • UU 19/2013 • UU 7/2016 • UU PDP 27/2022.")
    }
}
