package com.example.model

import java.util.Locale

enum class ExternalClusterRole(
    val code: String,
    val label: String,
    val defaultClusterScope: String
) {
    EKSTERNAL_OPD("EKSTERNAL_OPD", "OPD Teknis (Dinkes/PUPR/Dinsos)", "OPD_TEKNIS"),
    EKSTERNAL_TNI_POLRI("EKSTERNAL_TNI_POLRI", "TNI / Polri (BKO Keamanan & SAR)", "KEAMANAN_TNI_POLRI"),
    EKSTERNAL_BASARNAS("EKSTERNAL_BASARNAS", "Basarnas (SAR & Grid)", "SAR_BASARNAS"),
    EKSTERNAL_PMI("EKSTERNAL_PMI", "PMI (RFL, Medis & Darah)", "KEMANUSIAAN_PMI");

    companion object {
        fun fromCode(code: String?): ExternalClusterRole =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: EKSTERNAL_OPD
    }
}

enum class ExternalAccountApprovalStatus(val code: String, val label: String) {
    PENDING("PENDING", "Menunggu Approval"),
    APPROVED("APPROVED", "Aktif / Disetujui"),
    REVOKED("REVOKED", "Dicabut");

    companion object {
        fun fromCode(code: String?): ExternalAccountApprovalStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: PENDING
    }
}

enum class ExternalTaskStatus(val code: String, val label: String) {
    ASSIGNED("ASSIGNED", "Didisposisikan"),
    IN_PROGRESS("IN_PROGRESS", "Dalam Pelaksanaan"),
    BLOCKED("BLOCKED", "Terkendala"),
    COMPLETED("COMPLETED", "Selesai / Dilaporkan");

    companion object {
        fun fromCode(code: String?): ExternalTaskStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: ASSIGNED
    }
}

enum class BkoDeploymentStatus(val code: String, val label: String) {
    ACTIVE_BKO("ACTIVE_BKO", "Aktif BKO"),
    ROTATED("ROTATED", "Rotasi / Serah Terima"),
    DEMOBILIZED("DEMOBILIZED", "Selesai Tugas / Demob");

    companion object {
        fun fromCode(code: String?): BkoDeploymentStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: ACTIVE_BKO
    }
}

data class ExternalLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String
)

object ExternalClusterLegalBasisCatalog {
    val ALL_REGULATIONS: List<ExternalLegalBasisEntry> = listOf(
        ExternalLegalBasisEntry(
            id = "uu_24_2007",
            regulationNumber = "UU No. 24 Tahun 2007",
            title = "Penanggulangan Bencana",
            keyProvision = "Pasal 50 huruf i mengatur kemudahan akses komando untuk memerintahkan sektor/lembaga terkait pada keadaan darurat."
        ),
        ExternalLegalBasisEntry(
            id = "pp_21_2008",
            regulationNumber = "PP No. 21 Tahun 2008",
            title = "Penyelenggaraan Penanggulangan Bencana",
            keyProvision = "Koordinasi pengerahan sumber daya lintas instansi dan pelaporan status operasi terpadu melalui Posko PDB."
        ),
        ExternalLegalBasisEntry(
            id = "perka_bnpb_3_2016",
            regulationNumber = "Perka BNPB No. 3 Tahun 2016",
            title = "Sistem Komando Penanganan Darurat Bencana (SKPDB)",
            keyProvision = "Menetapkan struktur klaster lintas OPD, TNI/Polri, Basarnas, dan PMI dalam satu komando Insiden (IC)."
        ),
        ExternalLegalBasisEntry(
            id = "uu_29_2014",
            regulationNumber = "UU No. 29 Tahun 2014",
            title = "Pencarian dan Pertolongan (SAR)",
            keyProvision = "Landasan operasi bersama BPBD–Basarnas dan integrasi laporan BKO/SPMT personel SAR."
        ),
        ExternalLegalBasisEntry(
            id = "uu_1_2018_pp_7_2019",
            regulationNumber = "UU No. 1 Tahun 2018 & PP No. 7 Tahun 2019",
            title = "Kepalangmerahan (PMI)",
            keyProvision = "Peran PMI dalam layanan kesehatan darurat, donor darah, dan Pemulihan Hubungan Keluarga (RFL) secara terbatas."
        ),
        ExternalLegalBasisEntry(
            id = "uu_27_2022_pdp",
            regulationNumber = "UU No. 27 Tahun 2022 (UU PDP)",
            title = "Pelindungan Data Pribadi",
            keyProvision = "Akses akun eksternal dibatasi prinsip least-privilege: hanya tugas klaster sendiri tanpa akses data sensitif penuh/GBV."
        )
    )
}

object ExternalClusterEvaluator {

    fun canApproveExternalAccount(role: String?): Boolean {
        val lower = role?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (lower.isBlank() || lower.contains("eksternal") || lower.contains("warga") || lower.contains("tamu")) {
            return false
        }
        return listOf("manajer", "kalak", "kepala pelaksana", "admin", "sekretaris", "pengawas", "supervisor", "pusdalops", "kabid")
            .any { lower.contains(it) }
    }

    fun canManageExternalClusterTask(role: String?): Boolean {
        val lower = role?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (lower.isBlank() || lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) {
            return false
        }
        return listOf(
            "manajer", "kalak", "kepala pelaksana", "admin", "sekretaris", "pengawas", "supervisor",
            "pusdalops", "kabid", "koord", "operator", "trc", "logistik", "posko",
            "eksternal_opd", "eksternal_tni_polri", "eksternal_basarnas", "eksternal_pmi",
            "tni", "polri", "basarnas", "pmi", "opd", "pupr", "dinkes", "dinsos"
        ).any { lower.contains(it) }
    }

    fun isExternalOnlyRole(role: String?): Boolean {
        val lower = role?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return lower.startsWith("eksternal_") || lower.contains("eksternal")
    }

    fun canTransitionTaskStatus(from: ExternalTaskStatus, to: ExternalTaskStatus): Boolean {
        if (from == to) return true
        return when (from) {
            ExternalTaskStatus.ASSIGNED -> to == ExternalTaskStatus.IN_PROGRESS || to == ExternalTaskStatus.BLOCKED || to == ExternalTaskStatus.COMPLETED
            ExternalTaskStatus.IN_PROGRESS -> to == ExternalTaskStatus.BLOCKED || to == ExternalTaskStatus.COMPLETED
            ExternalTaskStatus.BLOCKED -> to == ExternalTaskStatus.IN_PROGRESS || to == ExternalTaskStatus.COMPLETED
            ExternalTaskStatus.COMPLETED -> false
        }
    }

    fun maskBadgeOrPhone(value: String): String {
        val clean = value.trim()
        if (clean.length <= 4) return "****"
        return "*".repeat((clean.length - 4).coerceAtMost(8)) + clean.takeLast(4)
    }

    fun validateAccountInput(
        agencyName: String,
        liaisonName: String,
        officerRole: String
    ): Result<Unit> {
        if (!canManageExternalClusterTask(officerRole)) {
            return Result.failure(SecurityException("RBAC: Registrasi akun eksternal tidak diizinkan untuk peran publik."))
        }
        if (agencyName.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Nama instansi eksternal minimal 3 karakter."))
        }
        if (liaisonName.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Nama petugas penghubung (LO) minimal 3 karakter."))
        }
        return Result.success(Unit)
    }

    fun validateTaskInput(
        title: String,
        assignedAgency: String,
        bkoPersonnelCount: Int,
        officerRole: String
    ): Result<Unit> {
        if (!canManageExternalClusterTask(officerRole)) {
            return Result.failure(SecurityException("RBAC: Disposisi tugas eksternal khusus petugas BPBD/klaster resmi."))
        }
        if (title.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Judul tugas disposisi minimal 4 karakter."))
        }
        if (assignedAgency.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Instansi tujuan wajib diisi."))
        }
        if (bkoPersonnelCount < 0 || bkoPersonnelCount > 5000) {
            return Result.failure(IllegalArgumentException("Jumlah personel BKO wajib di rentang 0–5.000 jiwa."))
        }
        return Result.success(Unit)
    }

    fun validateBkoLogInput(
        agencyName: String,
        spmtNumber: String,
        personnelCount: Int,
        officerRole: String
    ): Result<Unit> {
        if (!canManageExternalClusterTask(officerRole)) {
            return Result.failure(SecurityException("RBAC: Pelaporan BKO/SPMT khusus petugas berwenang."))
        }
        if (agencyName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("Nama instansi BKO wajib diisi."))
        }
        if (spmtNumber.trim().length < 3) {
            return Result.failure(IllegalArgumentException("Nomor surat perintah / SPMT minimal 3 karakter."))
        }
        if (personnelCount !in 1..5000) {
            return Result.failure(IllegalArgumentException("Jumlah personel BKO wajib antara 1–5.000 jiwa."))
        }
        return Result.success(Unit)
    }

    fun buildNonPiiShareSummary(
        totalApprovedAccounts: Int,
        activeTasks: Int,
        completedTasks: Int,
        totalActiveBkoPersonnel: Int
    ): String = buildString {
        appendLine("RINGKASAN KLASTER EKSTERNAL & BKO/SPMT (NON-PII)")
        appendLine("BPBD Kabupaten Mukomuko • SKPDB Perka BNPB 3/2016")
        appendLine("• Akun Eksternal Aktif : $totalApprovedAccounts instansi")
        appendLine("• Disposisi Aktif      : $activeTasks tugas")
        appendLine("• Disposisi Selesai    : $completedTasks tugas")
        appendLine("• Personel BKO Aktif   : $totalActiveBkoPersonnel jiwa")
        appendLine("Catatan: Ringkasan bebas PII & nomor kontak penuh (UU PDP 27/2022).")
    }.trim()
}
