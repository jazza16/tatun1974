package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class HuntaraUnitStatus(val code: String, val shortLabel: String) {
    SIAP_HUNI("SIAP_HUNI", "Siap Huni"),
    TERISI("TERISI", "Terisi"),
    PERLU_PERBAIKAN("PERLU_PERBAIKAN", "Perlu Perbaikan"),
    PENUH("PENUH", "Penuh");

    companion object {
        fun fromCode(code: String?): HuntaraUnitStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: TERISI
    }
}

enum class HuntaraComplianceLevel(val code: String, val label: String) {
    LAYAK_STANDAR("LAYAK_STANDAR", "Layak (≥3,5 m²/jiwa)"),
    PADAT_KRITIS("PADAT_KRITIS", "Padat (<3,5 m²/jiwa)"),
    PERLU_PRIVASI_AKSES("PERLU_PRIVASI_AKSES", "Perlu Privasi/Akses")
}

enum class DisabilityAidType(val code: String, val shortLabel: String) {
    KURSI_RODA("KURSI_RODA", "Kursi Roda"),
    TONGKAT_KRUK("TONGKAT_KRUK", "Tongkat/Kruk"),
    ALAT_BANTU_DENGAR("ALAT_BANTU_DENGAR", "Alat Dengar"),
    KACAMATA_BRAILLE("KACAMATA_BRAILLE", "Alat Netra/Braille"),
    OBAT_KRONIS("OBAT_KRONIS", "Obat Kronis"),
    POPOK_DEWASA("POPOK_DEWASA", "Popok Dewasa"),
    PENDAMPINGAN_KHUSUS("PENDAMPINGAN_KHUSUS", "Pendampingan");

    companion object {
        fun fromCode(code: String?): DisabilityAidType =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: KURSI_RODA
    }
}

enum class AidFulfillmentStatus(val code: String, val shortLabel: String) {
    DIBUTUHKAN("DIBUTUHKAN", "Dibutuhkan"),
    DALAM_PROSES("DALAM_PROSES", "Proses"),
    TERPENUHI("TERPENUHI", "Terpenuhi");

    companion object {
        fun fromCode(code: String?): AidFulfillmentStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: DIBUTUHKAN
    }
}

enum class GbvIncidentCategory(val code: String, val shortLabel: String, val displayLabel: String) {
    RISIKO_KEAMANAN_LOKASI("RISIKO_KEAMANAN_LOKASI", "Risiko Lokasi", "Risiko Keamanan / Penerangan / MCK"),
    PELECEHAN_VERBAL_FISIK("PELECEHAN_VERBAL_FISIK", "Pelecehan", "Dugaan Pelecehan Verbal / Fisik"),
    KEKERASAN_SEKSUAL_TPKS("KEKERASAN_SEKSUAL_TPKS", "TPKS (Rahasia)", "Dugaan Kekerasan Seksual (UU TPKS)"),
    KDRT_DI_PENGUNGSIAN("KDRT_DI_PENGUNGSIAN", "KDRT", "Dugaan KDRT di Hunian / Posko"),
    EKSPLOITASI_PENELANTARAN_ANAK("EKSPLOITASI_PENELANTARAN_ANAK", "Anak (UU 35/14)", "Risiko Eksploitasi / Penelantaran Anak");

    companion object {
        fun fromCode(code: String?): GbvIncidentCategory =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: RISIKO_KEAMANAN_LOKASI
    }
}

enum class GbvReferralAgency(val code: String, val label: String) {
    UPTD_PPA("UPTD_PPA", "UPTD PPA Kab. Mukomuko"),
    UNIT_PPA_POLRES("UNIT_PPA_POLRES", "Unit PPA Polres Mukomuko"),
    LPSK("LPSK", "LPSK (Perlindungan Saksi & Korban)"),
    RSUD_PUSKESMAS("RSUD_PUSKESMAS", "RSUD / Puskesmas (Medis & Psikososial)"),
    DINSOS_P3A("DINSOS_P3A", "Dinsos / P3A Kab. Mukomuko");

    companion object {
        fun fromCode(code: String?): GbvReferralAgency =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: UPTD_PPA
    }
}

enum class GbvCaseStatus(val code: String, val shortLabel: String) {
    DITERIMA_RAHASIA("DITERIMA_RAHASIA", "Diterima Rahasia"),
    PENDAMPINGAN_AWAL("PENDAMPINGAN_AWAL", "Pendampingan"),
    DIRUJUK_RESMI("DIRUJUK_RESMI", "Dirujuk Resmi"),
    SELESAI_AMAN("SELESAI_AMAN", "Selesai Aman");

    companion object {
        fun fromCode(code: String?): GbvCaseStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: DITERIMA_RAHASIA
    }
}

data class HuntaraLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String,
    val operationalImpact: String
)

data class HuntaraComplianceResult(
    val level: HuntaraComplianceLevel,
    val areaPerPersonSqm: Double,
    val note: String
)

/**
 * Katalog 8 Dasar Hukum RI Nyata & Terverifikasi untuk Modul Huntara & Perlindungan Rentan (GEDSI, Disabilitas, GBV, CFS).
 */
object HuntaraGedsiLegalBasisCatalog {
    val ALL_REGULATIONS: List<HuntaraLegalBasisEntry> = listOf(
        HuntaraLegalBasisEntry(
            id = "perka_bnpb_3_2023",
            regulationNumber = "Perka BNPB No. 3 Tahun 2023",
            title = "Petunjuk Pelaksanaan Pemberian Bantuan Hunian Sementara Bagi Pengungsi Korban Bencana",
            keyProvision = "Standar ruang hunian sementara (Huntara) minimal 3,5 m² per orang, memenuhi aspek keamanan, keselamatan, kesehatan (ventilasi & pencahayaan), serta menjamin privasi antarjenis kelamin dan kelompok usia.",
            operationalImpact = "Menjadi ambang batas otomatis kepadatan & kepatuhan teknis pada setiap unit bilik Huntara."
        ),
        HuntaraLegalBasisEntry(
            id = "uu_8_2016_pp_42_2020",
            regulationNumber = "UU No. 8 Tahun 2016 & PP No. 42 Tahun 2020",
            title = "Aksesibilitas Permukiman, Pelayanan Publik & Pelindungan Bencana bagi Penyandang Disabilitas",
            keyProvision = "Turunan Pasal 104 ayat (4), 108, & 109 ayat (4) UU 8/2016: menjamin aksesibilitas permukiman darurat, jalur kursi roda, sanitasi khusus, informasi ramah disabilitas, dan keterlibatan penyandang disabilitas.",
            operationalImpact = "Setiap bilik Huntara memiliki indikator jalur aksesibilitas (ramp) dan inventaris kebutuhan alat bantu disabilitas."
        ),
        HuntaraLegalBasisEntry(
            id = "perka_bnpb_14_2014",
            regulationNumber = "Perka BNPB No. 14 Tahun 2014",
            title = "Penanganan, Perlindungan & Partisipasi Penyandang Disabilitas (ULD-PB)",
            keyProvision = "Mendorong pembentukan Unit Layanan Disabilitas Penanggulangan Bencana (ULD-PB) untuk pendataan terpilah jenis disabilitas, kaji kebutuhan spesifik, dan fasilitas pengungsian inklusif.",
            operationalImpact = "Tab Disabilitas & CFS mencatat kebutuhan alat bantu secara terpilah (Dibutuhkan / Proses / Terpenuhi)."
        ),
        HuntaraLegalBasisEntry(
            id = "perka_bnpb_13_2014",
            regulationNumber = "Perka BNPB No. 13 Tahun 2014",
            title = "Pengarusutamaan Gender (PUG) di Bidang Penanggulangan Bencana",
            keyProvision = "Penyelenggaraan penanggulangan bencana wajib responsif gender, menjamin akses adil terhadap logistik, fasilitas sanitasi, privasi perempuan/ibu hamil, serta keterlibatan aktif perempuan.",
            operationalImpact = "Checklist sekat privasi antarjenis kelamin dan penerangan/keamanan lokasi menjadi syarat kelayakan Huntara."
        ),
        HuntaraLegalBasisEntry(
            id = "uu_12_2022_tpks",
            regulationNumber = "UU No. 12 Tahun 2022 (UU TPKS)",
            title = "Tindak Pidana Kekerasan Seksual (Pasal 68 — Hak Korban)",
            keyProvision = "Pasal 68 menjamin hak korban atas kerahasiaan identitas, keamanan pribadi bebas ancaman, perlindungan dari tuntutan/gugatan balik atas laporan, serta rujukan ke UPTD PPA / LPSK.",
            operationalImpact = "Kanal Aman GBV menggunakan kode alias anonim (tanpa nama lengkap/HP korban), akses baca terbatas, & log permanen tanpa hapus."
        ),
        HuntaraLegalBasisEntry(
            id = "pp_78_2021_cfs",
            regulationNumber = "PP No. 78 Tahun 2021 (Pasal 6)",
            title = "Perlindungan Khusus bagi Anak dalam Situasi Darurat",
            keyProvision = "Mewajibkan pendataan kebutuhan spesifik anak, pemulihan kesehatan fisik/psikis (trauma healing), pencegahan eksploitasi/penelantaran, serta penyediaan fasilitas ramah anak (Child-Friendly Space / CFS).",
            operationalImpact = "Setiap unit Huntara memantau akses Ruang Ramah Anak (CFS) & kanal aman mencakup kategori perlindungan anak."
        ),
        HuntaraLegalBasisEntry(
            id = "perban_bnpb_9_2023",
            regulationNumber = "Peraturan BNPB No. 9 Tahun 2023 & No. 1 Tahun 2023",
            title = "Pengelolaan Data Pengungsi Terpilah & Satu Data Bencana",
            keyProvision = "Data pengungsi dan kebutuhan perlindungan wajib dipilah menurut jenis kelamin, kelompok umur, dan kerentanan agar bebas kesenjangan layanan.",
            operationalImpact = "Seluruh catatan alat bantu disabilitas dipilah berdasarkan kelompok usia dan jenis kelamin."
        ),
        HuntaraLegalBasisEntry(
            id = "uu_24_2007_ps_55",
            regulationNumber = "UU No. 24 Tahun 2007 (Pasal 55) & UU No. 27/2022 (UU PDP)",
            title = "Perlindungan Kelompok Rentan & Pelindungan Data Spesifik",
            keyProvision = "Pasal 55 UU 24/2007 memprioritaskan penyelamatan, evakuasi, dan layanan bagi bayi, balita, anak, ibu hamil/menyusui, penyandang disabilitas, dan lansia; UU PDP melindungi kerahasiaan data sensitif.",
            operationalImpact = "Ringkasan eksekutif yang dibagikan hanya memuat angka agregat bebas PII dan bebas identitas pelapor GBV."
        )
    )
}

/**
 * Evaluator murni (tanpa dependensi Android) untuk standar Huntara 3,5 m²/jiwa (Perka BNPB 3/2023),
 * validasi alat bantu disabilitas, serta isolasi kerahasiaan laporan GBV/TPKS (UU 12/2022 Ps. 68).
 */
object HuntaraGedsiEvaluator {
    const val MIN_SPACE_PER_PERSON_SQM = 3.5

    fun canManageHuntaraAndAids(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) return false
        return listOf(
            "manajer", "pusdalops", "kalak", "kepala pelaksana", "pengawas", "supervisor",
            "kabid", "sekretaris", "koord", "administrasi", "operator", "trc", "logistik",
            "posko", "kesehatan", "medis", "dinsos", "p3a", "ppa", "relawan"
        ).any { lower.contains(it) }
    }

    /**
     * Pembatasan akses baca detail laporan Kanal Aman GBV/TPKS (UU TPKS Ps. 68 & UU PDP Ps. 4 ayat 2):
     * hanya pimpinan, pengelola perlindungan/administrasi, dan tenaga kesehatan/psikososial/PPA.
     */
    fun canReadFullGbvCase(role: String?): Boolean {
        val clean = role?.trim().orEmpty()
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat") ||
            lower.contains("relawan") || lower.contains("logistik") || lower.contains("trc") ||
            lower.contains("operator")
        ) {
            return false
        }
        return listOf(
            "manajer", "kalak", "kepala pelaksana", "pengawas", "supervisor", "sekretaris",
            "koord. administrasi", "kesehatan", "medis", "psikolog", "ppa", "p3a", "dinsos"
        ).any { lower.contains(it) }
    }

    fun evaluateUnitCompliance(
        floorAreaSqm: Double,
        occupantCount: Int,
        hasPrivacyPartition: Boolean,
        hasVentilationLight: Boolean
    ): HuntaraComplianceResult {
        val safeArea = floorAreaSqm.coerceAtLeast(0.0)
        val areaPerPerson = if (occupantCount > 0) safeArea / occupantCount.toDouble() else safeArea
        return when {
            occupantCount > 0 && areaPerPerson < MIN_SPACE_PER_PERSON_SQM -> HuntaraComplianceResult(
                level = HuntaraComplianceLevel.PADAT_KRITIS,
                areaPerPersonSqm = areaPerPerson,
                note = "Di bawah standar Perka BNPB 3/2023 (< 3,5 m²/jiwa). Kurangi kepadatan atau tambah bilik."
            )
            !hasPrivacyPartition || !hasVentilationLight -> HuntaraComplianceResult(
                level = HuntaraComplianceLevel.PERLU_PRIVASI_AKSES,
                areaPerPersonSqm = areaPerPerson,
                note = "Luas cukup, namun sekat privasi gender/usia atau ventilasi & cahaya belum terpenuhi."
            )
            else -> HuntaraComplianceResult(
                level = HuntaraComplianceLevel.LAYAK_STANDAR,
                areaPerPersonSqm = areaPerPerson,
                note = "Memenuhi standar kelayakan Perka BNPB No. 3 Tahun 2023."
            )
        }
    }

    fun validateUnitInput(
        officerRole: String,
        siteName: String,
        blockCode: String,
        floorAreaSqm: Double,
        occupantCount: Int
    ): Result<Unit> {
        if (!canManageHuntaraAndAids(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi yang dapat mengelola data bilik Huntara."))
        }
        if (siteName.trim().length < 3) return Result.failure(IllegalArgumentException("Nama lokasi Huntara minimal 3 karakter."))
        if (blockCode.trim().isBlank()) return Result.failure(IllegalArgumentException("Kode bilik/blok wajib diisi."))
        if (floorAreaSqm <= 0.0 || floorAreaSqm > 5000.0) return Result.failure(IllegalArgumentException("Luas bilik harus > 0 dan ≤ 5.000 m²."))
        if (occupantCount !in 0..200) return Result.failure(IllegalArgumentException("Jumlah penghuni harus 0–200 jiwa."))
        return Result.success(Unit)
    }

    fun validateAidInput(
        officerRole: String,
        beneficiaryCode: String,
        quantity: Int
    ): Result<Unit> {
        if (!canManageHuntaraAndAids(officerRole)) {
            return Result.failure(SecurityException("RBAC: Hanya petugas resmi yang dapat mencatat kebutuhan alat bantu disabilitas."))
        }
        if (beneficiaryCode.trim().length < 2) return Result.failure(IllegalArgumentException("Kode penerima/bilik wajib diisi (gunakan kode inisial agar ramah UU PDP)."))
        if (quantity !in 1..500) return Result.failure(IllegalArgumentException("Jumlah kebutuhan harus 1–500 unit."))
        return Result.success(Unit)
    }

    fun validateGbvReport(
        huntaraOrPosko: String,
        incidentSummary: String,
        confidentialityConsent: Boolean
    ): Result<Unit> {
        if (huntaraOrPosko.trim().length < 3) return Result.failure(IllegalArgumentException("Nama lokasi Huntara/Posko wajib diisi."))
        if (incidentSummary.trim().length < 8) return Result.failure(IllegalArgumentException("Uraian risiko/laporan minimal 8 karakter (tanpa mencantumkan nama lengkap korban)."))
        if (!confidentialityConsent) {
            return Result.failure(IllegalArgumentException("Centang komitmen kerahasiaan identitas sesuai UU TPKS No. 12/2022 Pasal 68."))
        }
        return Result.success(Unit)
    }

    fun safeAliasCode(raw: String, fallbackSuffix: String): String {
        val clean = raw.trim()
        return if (clean.isBlank()) "ANON-$fallbackSuffix" else clean.take(24)
    }

    fun formatTimestampWib(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(millis))
    }

    fun buildNonPiiSummaryShareText(
        incidentName: String,
        totalUnits: Int,
        compliantUnits: Int,
        rampAccessibleUnits: Int,
        cfsReadyUnits: Int,
        aidsNeeded: Int,
        aidsFulfilled: Int,
        totalGbvAggregateOnly: Int
    ): String = buildString {
        appendLine("RINGKASAN HUNTARA & PERLINDUNGAN RENTAN (AGREGAT NON-PII)")
        appendLine("BPBD Kabupaten Mukomuko • Kode Arsip: 300.2.6")
        appendLine("Insiden: ${incidentName.ifBlank { "Operasi Darurat Aktif" }}")
        appendLine("Pemutakhiran: ${formatTimestampWib(System.currentTimeMillis())}")
        appendLine("----------------------------------------")
        appendLine("• Total Bilik Huntara      : $totalUnits unit")
        appendLine("• Layak Standar ≥3,5 m²    : $compliantUnits / $totalUnits unit")
        appendLine("• Akses Ramp Disabilitas   : $rampAccessibleUnits unit")
        appendLine("• Akses Ruang Ramah Anak   : $cfsReadyUnits unit")
        appendLine("• Alat Bantu Disabilitas   : $aidsFulfilled terpenuhi / $aidsNeeded dibutuhkan")
        appendLine("• Laporan Kanal Aman GBV   : $totalGbvAggregateOnly kasus (agregat anonim)")
        appendLine("----------------------------------------")
        appendLine("Privasi: Bebas nama lengkap & identitas korban (UU TPKS 12/2022 Ps. 68 & UU PDP 27/2022).")
        appendLine("Dasar Hukum: Perka BNPB 3/2023 • UU 8/2016 & PP 42/2020 • Perka 13 & 14/2014 • PP 78/2021.")
    }
}
