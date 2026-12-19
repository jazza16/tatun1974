package com.example.model

import com.example.data.repository.IncidentCommandRecord
import com.example.security.UserRole
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

/**
 * Fase resmi Siklus Status Keadaan Darurat Bencana sesuai kerangka hukum Indonesia:
 * - UU No. 24 Tahun 2007 (Pasal 48, Pasal 50 ayat 1, Pasal 51 ayat 2)
 * - PP No. 21 Tahun 2008 (Pasal 23 ayat 1–2, Penjelasan Pasal 26)
 * - PP No. 22 Tahun 2008 (Pendanaan & Pengelolaan Bantuan Bencana)
 * - Perka BNPB No. 3 Tahun 2016 (SKPDB)
 * - Peraturan BNPB No. 4 Tahun 2020 (Dana Siap Pakai — Pasal 1 angka 8 & 9)
 * - Peraturan BNPB No. 3 Tahun 2022 (Pemulihan Segera Prasarana & Sarana Vital)
 * - Permendagri No. 77 Tahun 2020 (Pedoman Teknis Pengelolaan Keuangan Daerah — BTT)
 */
enum class EmergencyLifecyclePhase(
    val code: String,
    val displayLabel: String,
    val shortLabel: String,
    val commandStatusValue: String,
    val defaultDurationDays: Int,
    val durationPresetsDays: List<Int>,
    val legalDefinition: String,
    val bttDspEligibility: String
) {
    NORMAL(
        code = "NORMAL",
        displayLabel = "Normal / Kondusif (Pra-Bencana)",
        shortLabel = "NORMAL",
        commandStatusValue = IncidentCommandRecord.STATUS_KONDUSIF,
        defaultDurationDays = 0,
        durationPresetsDays = emptyList(),
        legalDefinition = "Tidak terdapat status keadaan darurat bencana aktif. Fokus pada pencegahan, mitigasi, kesiapsiagaan, dan pemantauan EWS rutin.",
        bttDspEligibility = "Pendanaan rutin APBD (bukan BTT darurat/DSP)."
    ),
    SIAGA_DARURAT(
        code = "SIAGA_DARURAT",
        displayLabel = "Siaga Darurat",
        shortLabel = "SIAGA DARURAT",
        commandStatusValue = IncidentCommandRecord.STATUS_SIAGA,
        defaultDurationDays = 14,
        durationPresetsDays = listOf(7, 14, 30, 60),
        legalDefinition = "Keadaan ketika potensi ancaman bencana sudah mengarah pada terjadinya bencana, ditandai informasi peningkatan ancaman dari sistem peringatan dini.",
        bttDspEligibility = "Dapat menggunakan Dana Kontinjensi / DSP (Perban BNPB No. 4/2020 Pasal 1 angka 9) dan BTT sesuai regulasi daerah & RKB."
    ),
    TANGGAP_DARURAT(
        code = "TANGGAP_DARURAT",
        displayLabel = "Tanggap Darurat",
        shortLabel = "TANGGAP DARURAT",
        commandStatusValue = IncidentCommandRecord.STATUS_TANGGAP_DARURAT,
        defaultDurationDays = 14,
        durationPresetsDays = listOf(7, 14, 30),
        legalDefinition = "Keadaan ketika ancaman bencana benar-benar terjadi dan telah mengganggu kehidupan serta penghidupan masyarakat (UU No. 24/2007 Pasal 48).",
        bttDspEligibility = "Berhak menggunakan BTT Pemda (Permendagri No. 77/2020) dan DSP BNPB (PP No. 22/2008 & Perban BNPB No. 4/2020) selama masa berlaku SK, termasuk 9 Kemudahan Akses UU 24/2007 Pasal 50."
    ),
    TRANSISI_DARURAT(
        code = "TRANSISI_DARURAT",
        displayLabel = "Transisi Darurat ke Pemulihan",
        shortLabel = "TRANSISI DARURAT",
        commandStatusValue = IncidentCommandRecord.STATUS_PEMULIHAN,
        defaultDurationDays = 30,
        durationPresetsDays = listOf(14, 30, 60, 90),
        legalDefinition = "Keadaan ketika ancaman bencana cenderung menurun eskalasinya dan/atau telah berakhir, sedangkan gangguan kehidupan dan penghidupan masyarakat masih berlangsung (Perban BNPB No. 4/2020 Pasal 1 angka 8).",
        bttDspEligibility = "Tetap tercakup dalam DSP (Perban BNPB No. 4/2020 Pasal 1 angka 9) & pemulihan segera sarana vital (Perban BNPB No. 3/2022) sesuai SK Kepala Daerah dan RKB."
    );

    companion object {
        fun fromCodeOrCommandStatus(value: String): EmergencyLifecyclePhase {
            val clean = value.trim()
            return when {
                clean.equals(NORMAL.code, true) || clean.equals(IncidentCommandRecord.STATUS_KONDUSIF, true) -> NORMAL
                clean.equals(SIAGA_DARURAT.code, true) || clean.equals(IncidentCommandRecord.STATUS_SIAGA, true) -> SIAGA_DARURAT
                clean.equals(TANGGAP_DARURAT.code, true) || clean.equals(IncidentCommandRecord.STATUS_TANGGAP_DARURAT, true) -> TANGGAP_DARURAT
                clean.equals(TRANSISI_DARURAT.code, true) ||
                    clean.equals(IncidentCommandRecord.STATUS_PEMULIHAN, true) ||
                    clean.contains("transisi", true) -> TRANSISI_DARURAT
                else -> NORMAL
            }
        }
    }
}

enum class EmergencyCycleActionType(
    val code: String,
    val label: String
) {
    PENETAPAN("PENETAPAN", "Penetapan SK Baru"),
    PERPANJANGAN("PERPANJANGAN", "Perpanjangan SK"),
    TRANSISI_FASE("TRANSISI_FASE", "Transisi / Perubahan Fase"),
    PENUTUPAN("PENUTUPAN", "Pengakhiran / Kembali Normal");

    companion object {
        fun fromCode(code: String): EmergencyCycleActionType {
            return entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) } ?: PENETAPAN
        }
    }
}

enum class EmergencyCycleAlertSeverity(val badgeLabel: String) {
    NORMAL("NON-AKTIF"),
    AMAN("AKTIF • AMAN"),
    PERINGATAN_H3("EVALUASI ≤ H-3"),
    KRITIS_H1("SEGERA PERPANJANG/TRANSISI"),
    KEDALUWARSA("MASA SK BERAKHIR")
}

data class EmergencyLegalBasisItem(
    val regulationNumber: String,
    val title: String,
    val articleFocus: String,
    val keyProvision: String
)

/**
 * Katalog dasar hukum riil & terverifikasi untuk tata kelola Siklus Status Keadaan Darurat Bencana
 * di Kabupaten Mukomuko.
 */
object EmergencyStatusLegalBasisCatalog {

    val PRIMARY_REGULATIONS: List<EmergencyLegalBasisItem> = listOf(
        EmergencyLegalBasisItem(
            regulationNumber = "UU No. 24 Tahun 2007",
            title = "Penanggulangan Bencana",
            articleFocus = "Pasal 48, Pasal 50 ayat (1), & Pasal 51 ayat (2)",
            keyProvision = "Skala kabupaten/kota ditetapkan Bupati/Wali Kota; memberikan 9 kemudahan akses penanganan darurat bagi BNPB/BPBD."
        ),
        EmergencyLegalBasisItem(
            regulationNumber = "PP No. 21 Tahun 2008",
            title = "Penyelenggaraan Penanggulangan Bencana",
            articleFocus = "Pasal 23 ayat (1)–(2) & Penjelasan Pasal 26",
            keyProvision = "Penetapan status darurat kabupaten/kota oleh Bupati atas rekomendasi BPBD; operasi pencarian & penyelamatan (SAR) optimal 7 hari."
        ),
        EmergencyLegalBasisItem(
            regulationNumber = "PP No. 22 Tahun 2008",
            title = "Pendanaan & Pengelolaan Bantuan Bencana",
            articleFocus = "Pasal 1 (DSP, Dana Kontinjensi, Bantuan Darurat)",
            keyProvision = "Dasar hukum alokasi Dana Siap Pakai (DSP), dana kontinjensi, BTT daerah, serta prinsip transparansi dan akuntabilitas."
        ),
        EmergencyLegalBasisItem(
            regulationNumber = "Perka BNPB No. 3 Tahun 2016",
            title = "Sistem Komando Penanganan Darurat Bencana (SKPDB)",
            articleFocus = "Aktivasi, Perpanjangan, & Demobilisasi Posko PDB",
            keyProvision = "Perpanjangan status darurat wajib diikuti perpanjangan SK Aktivasi SKPDB dan masa tugas Posko PDB melalui Keputusan Kepala Daerah baru."
        ),
        EmergencyLegalBasisItem(
            regulationNumber = "Peraturan BNPB No. 4 Tahun 2020",
            title = "Dana Siap Pakai (memperkuat Perka BNPB No. 6.A/2011)",
            articleFocus = "Pasal 1 angka 8 & angka 9",
            keyProvision = "Mendefinisikan resmi Status Transisi Darurat ke Pemulihan dan menegaskan DSP dapat digunakan dari Siaga, Tanggap, hingga Transisi Darurat."
        ),
        EmergencyLegalBasisItem(
            regulationNumber = "Peraturan BNPB No. 3 Tahun 2022",
            title = "Pemulihan dengan Segera Prasarana & Sarana Vital",
            articleFocus = "Pemulihan Fungsional Layanan Esensial",
            keyProvision = "Acuan teknis pemulihan darurat sementara sarana vital (jalan/jembatan, listrik, air bersih, faskes) pada fase Tanggap & Transisi Darurat."
        ),
        EmergencyLegalBasisItem(
            regulationNumber = "Permendagri No. 77 Tahun 2020",
            title = "Pedoman Teknis Pengelolaan Keuangan Daerah",
            articleFocus = "Belanja Tidak Terduga (BTT) Keadaan Darurat",
            keyProvision = "Dasar hukum pencairan BTT tanpa menunggu perubahan APBD selama masa berlaku resmi status darurat berdasarkan SK Kepala Daerah & RKB."
        ),
        EmergencyLegalBasisItem(
            regulationNumber = "Permendagri No. 83/2022 & Perbup Mukomuko No. 16/2024",
            title = "Kode Klasifikasi Arsip & Tata Naskah Dinas",
            articleFocus = "Kode 300.2.6 (Operasi Darurat) & 100.3.3 (SK Bupati)",
            keyProvision = "Standar penomoran SK penetapan/perpanjangan status darurat serta tata naskah dinas resmi Pemerintah Kabupaten Mukomuko."
        )
    )

    val EASE_OF_ACCESS_PASAL_50: List<String> = listOf(
        "a. Pengerahan sumber daya manusia",
        "b. Pengerahan peralatan",
        "c. Pengerahan logistik",
        "d. Imigrasi, cukai, dan karantina",
        "e. Perizinan",
        "f. Pengadaan barang/jasa",
        "g. Pengelolaan & pertanggungjawaban uang dan/atau barang",
        "h. Penyelamatan",
        "i. Komando untuk memerintahkan sektor/lembaga"
    )

    val BTT_ELIGIBLE_ACTIVITIES_PERMENDAGRI_77: List<String> = listOf(
        "Pencarian dan penyelamatan korban bencana (SAR)",
        "Pertolongan darurat dan evakuasi korban bencana",
        "Pemenuhan kebutuhan air bersih dan sanitasi",
        "Penyediaan pangan, sandang, serta pelayanan kesehatan",
        "Penampungan dan penyediaan tempat hunian sementara (Huntara)"
    )

    fun compactLegalCitationForPhase(phase: EmergencyLifecyclePhase): String = when (phase) {
        EmergencyLifecyclePhase.NORMAL -> "UU 24/2007 • PP 21/2008"
        EmergencyLifecyclePhase.SIAGA_DARURAT -> "UU 24/2007 Ps.51 • PP 21/2008 Ps.23 • Perban BNPB 4/2020 Ps.1(9)"
        EmergencyLifecyclePhase.TANGGAP_DARURAT -> "UU 24/2007 Ps.48,50,51 • PP 21/2008 Ps.23,26 • Perka BNPB 3/2016 • Permendagri 77/2020"
        EmergencyLifecyclePhase.TRANSISI_DARURAT -> "Perban BNPB 4/2020 Ps.1(8)-(9) • Perban BNPB 3/2022 • Perka BNPB 3/2016 • PP 22/2008"
    }
}

/**
 * Snapshot perhitungan siklus waktu SK Status Keadaan Darurat pada tanggal referensi WIB.
 */
data class EmergencyCycleStatusSnapshot(
    val phase: EmergencyLifecyclePhase,
    val skNumber: String,
    val startDateIso: String,
    val endDateIso: String,
    val todayDateIso: String,
    val totalDurationDays: Int,
    val elapsedDays: Int,
    val remainingDays: Int,
    val progressRatio: Float,
    val severity: EmergencyCycleAlertSeverity,
    val extensionCount: Int,
    val sarOptimalRemainingDays: Int?,
    val headline: String,
    val recommendation: String,
    val legalSummary: String
)

/**
 * Permintaan pencatatan tindakan hukum pada siklus status keadaan darurat.
 */
data class EmergencyCycleDecisionRequest(
    val actionType: EmergencyCycleActionType,
    val targetPhase: EmergencyLifecyclePhase,
    val skNumber: String,
    val skDateIso: String,
    val startDateIso: String,
    val durationDays: Int,
    val extensionNumber: Int,
    val rationale: String,
    val sarEvaluated: Boolean,
    val officerName: String,
    val officerNip: String,
    val officerRole: String
)

object EmergencyStatusCycleEvaluator {

    const val SAR_OPTIMAL_DAYS_PP_21_2008 = 7
    const val REMINDER_H3_THRESHOLD_DAYS = 3
    const val REMINDER_H1_THRESHOLD_DAYS = 1

    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val WIB_TZ: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
    private val ID_LOCALE: Locale = Locale("id", "ID")

    fun todayIsoWib(nowMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = WIB_TZ }
        return sdf.format(Date(nowMillis))
    }

    fun isValidIsoDate(value: String): Boolean {
        val clean = value.trim()
        if (!ISO_DATE_REGEX.matches(clean)) return false
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = WIB_TZ
                isLenient = false
            }
            sdf.parse(clean) != null
        }.getOrDefault(false)
    }

    private fun parseIsoToMidnightMillis(iso: String): Long? {
        if (!isValidIsoDate(iso)) return null
        return runCatching {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = WIB_TZ
                isLenient = false
            }
            sdf.parse(iso.trim())?.time
        }.getOrNull()
    }

    fun addDaysToIso(startIso: String, daysToAdd: Int): String {
        val base = parseIsoToMidnightMillis(startIso) ?: parseIsoToMidnightMillis(todayIsoWib()) ?: return startIso
        val cal = Calendar.getInstance(WIB_TZ).apply {
            timeInMillis = base
            add(Calendar.DAY_OF_YEAR, daysToAdd)
        }
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = WIB_TZ }
        return sdf.format(cal.time)
    }

    fun daysBetweenIso(fromIso: String, toIso: String): Int? {
        val fromMs = parseIsoToMidnightMillis(fromIso) ?: return null
        val toMs = parseIsoToMidnightMillis(toIso) ?: return null
        val diff = toMs - fromMs
        return (diff / (24L * 60L * 60L * 1000L)).toInt()
    }

    fun formatIndoDate(iso: String): String {
        val ms = parseIsoToMidnightMillis(iso) ?: return iso
        return SimpleDateFormat("dd MMMM yyyy", ID_LOCALE).apply { timeZone = WIB_TZ }.format(Date(ms))
    }

    /**
     * Menghitung sisa hari SK, peringatan H-3 / H-1 / kedaluwarsa, dan evaluasi SAR 7 hari (PP 21/2008).
     * Perhitungan bersifat inklusif: jika mulai 2026-12-01 dengan durasi 14 hari, maka berakhir 2026-12-14.
     */
    fun evaluate(
        commandRecord: IncidentCommandRecord,
        extensionCount: Int = 0,
        referenceTodayIso: String = todayIsoWib()
    ): EmergencyCycleStatusSnapshot {
        val phase = EmergencyLifecyclePhase.fromCodeOrCommandStatus(commandRecord.status)
        val safeToday = if (isValidIsoDate(referenceTodayIso)) referenceTodayIso.trim() else todayIsoWib()
        val legalSummary = EmergencyStatusLegalBasisCatalog.compactLegalCitationForPhase(phase)

        if (phase == EmergencyLifecyclePhase.NORMAL) {
            return EmergencyCycleStatusSnapshot(
                phase = phase,
                skNumber = commandRecord.skSkpdbNumber.trim().ifBlank { "-" },
                startDateIso = safeToday,
                endDateIso = safeToday,
                todayDateIso = safeToday,
                totalDurationDays = 0,
                elapsedDays = 0,
                remainingDays = 0,
                progressRatio = 0f,
                severity = EmergencyCycleAlertSeverity.NORMAL,
                extensionCount = extensionCount.coerceAtLeast(0),
                sarOptimalRemainingDays = null,
                headline = "Status Normal / Kondusif (Tidak ada SK Darurat aktif)",
                recommendation = "Lanjutkan pemantauan EWS, kesiapsiagaan Destana/SPAB, dan siapkan Kaji Cepat TRC bila ancaman meningkat.",
                legalSummary = legalSummary
            )
        }

        val totalDays = commandRecord.skSkpdbActiveDurationDays.coerceIn(1, 365)
        val startIso = commandRecord.skpdbActivatedAt.trim().takeIf { isValidIsoDate(it) } ?: safeToday
        val endIso = addDaysToIso(startIso, totalDays - 1)
        val rawElapsedFromStart = daysBetweenIso(startIso, safeToday) ?: 0
        val elapsedDays = (rawElapsedFromStart + 1).coerceIn(0, totalDays)
        val remainingDays = daysBetweenIso(safeToday, endIso) ?: 0
        val progressRatio = when {
            remainingDays < 0 -> 1f
            totalDays <= 0 -> 0f
            rawElapsedFromStart < 0 -> 0f
            else -> ((rawElapsedFromStart + 1).toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
        }

        val severity = when {
            remainingDays < 0 -> EmergencyCycleAlertSeverity.KEDALUWARSA
            remainingDays <= REMINDER_H1_THRESHOLD_DAYS -> EmergencyCycleAlertSeverity.KRITIS_H1
            remainingDays <= REMINDER_H3_THRESHOLD_DAYS -> EmergencyCycleAlertSeverity.PERINGATAN_H3
            else -> EmergencyCycleAlertSeverity.AMAN
        }

        val sarOptimalRemaining = if (phase == EmergencyLifecyclePhase.TANGGAP_DARURAT) {
            val sarEndIso = addDaysToIso(startIso, SAR_OPTIMAL_DAYS_PP_21_2008 - 1)
            daysBetweenIso(safeToday, sarEndIso)
        } else {
            null
        }

        val headline = when {
            remainingDays < 0 -> "SK ${phase.shortLabel} TELAH BERAKHIR ${abs(remainingDays)} hari lalu (${formatIndoDate(endIso)})"
            remainingDays == 0 -> "HARI TERAKHIR SK ${phase.shortLabel} (berakhir hari ini, ${formatIndoDate(endIso)})"
            rawElapsedFromStart < 0 -> "SK ${phase.shortLabel} dijadwalkan aktif mulai ${formatIndoDate(startIso)} ($totalDays hari)"
            else -> "Sisa $remainingDays hari • Hari ke-$elapsedDays dari $totalDays (s.d. ${formatIndoDate(endIso)})"
        }

        val recommendation = when (severity) {
            EmergencyCycleAlertSeverity.KEDALUWARSA -> when (phase) {
                EmergencyLifecyclePhase.SIAGA_DARURAT ->
                    "Segera terbitkan SK Perpanjangan Siaga Darurat, naikkan ke Tanggap Darurat (jika bencana terjadi), atau akhiri status ke Normal agar landasan hukum tetap sah."
                EmergencyLifecyclePhase.TANGGAP_DARURAT ->
                    "Wajib segera terbitkan SK Perpanjangan Tanggap Darurat (Perka BNPB 3/2016) atau SK Transisi Darurat ke Pemulihan (Perban BNPB 4/2020) — batas penggunaan BTT mengikuti masa berlaku SK (Permendagri 77/2020)."
                EmergencyLifecyclePhase.TRANSISI_DARURAT ->
                    "Evaluasi capaian pemulihan segera; terbitkan perpanjangan Transisi Darurat atau tutup status menuju Rehabilitasi–Rekonstruksi / Normal."
                EmergencyLifecyclePhase.NORMAL -> ""
            }
            EmergencyCycleAlertSeverity.KRITIS_H1 ->
                "Kritis (≤ H-1): Siapkan rapat evaluasi Posko PDB bersama IC & Kalaksa hari ini untuk menandatangani SK Perpanjangan atau SK Perubahan Fase sebelum batas pukul 24:00 WIB."
            EmergencyCycleAlertSeverity.PERINGATAN_H3 ->
                "Pengingat H-3: Lakukan pemutakhiran Kaji Cepat/DaLA dan siapkan draf rekomendasi perpanjangan SK atau Transisi Darurat ke Pemulihan untuk Setda & Bupati."
            EmergencyCycleAlertSeverity.AMAN -> when {
                sarOptimalRemaining != null && sarOptimalRemaining <= 0 ->
                    "SK masih berlaku, namun operasi pencarian & penyelamatan (SAR) telah melewati batas optimal 7 hari (PP 21/2008). Dokumentasikan evaluasi SAR bersama Basarnas/PMI."
                else ->
                    "Masa berlaku SK sah dan aktif. Pantau serapan BTT/DSP sesuai RKB dan laksanakan evaluasi harian di Posko Utama SKPDB."
            }
            EmergencyCycleAlertSeverity.NORMAL -> ""
        }

        return EmergencyCycleStatusSnapshot(
            phase = phase,
            skNumber = commandRecord.skSkpdbNumber.trim().ifBlank { commandRecord.skNumber.trim().ifBlank { "-" } },
            startDateIso = startIso,
            endDateIso = endIso,
            todayDateIso = safeToday,
            totalDurationDays = totalDays,
            elapsedDays = elapsedDays,
            remainingDays = remainingDays,
            progressRatio = progressRatio,
            severity = severity,
            extensionCount = extensionCount.coerceAtLeast(0),
            sarOptimalRemainingDays = sarOptimalRemaining,
            headline = headline,
            recommendation = recommendation,
            legalSummary = legalSummary
        )
    }

    const val PERLU_PERPANJANGAN_THRESHOLD_DAYS = 2
    const val FLAG_PERLU_PERPANJANGAN = "PERLU_PERPANJANGAN"

    fun isPerluPerpanjangan(snapshot: EmergencyCycleStatusSnapshot): Boolean {
        return snapshot.phase != EmergencyLifecyclePhase.NORMAL &&
            snapshot.remainingDays <= PERLU_PERPANJANGAN_THRESHOLD_DAYS
    }

    /**
     * Helper advisory untuk menandai kesesuaian modul operasional terhadap fase status darurat resmi.
     * Bersifat panduan (advisory), tidak memblokir petugas secara kaku.
     */
    fun isModulAktif(phase: EmergencyLifecyclePhase, moduleKey: String): Boolean {
        val key = moduleKey.trim().lowercase(Locale.ROOT)
        return when (key) {
            "destana", "spab", "ksb", "ews", "krb", "warga_rentan", "routing" -> true
            "posko", "dapur_wash", "kesehatan_posko", "rfl_dvi", "btt_dsp", "ternak" ->
                phase == EmergencyLifecyclePhase.SIAGA_DARURAT ||
                    phase == EmergencyLifecyclePhase.TANGGAP_DARURAT ||
                    phase == EmergencyLifecyclePhase.TRANSISI_DARURAT
            "dala", "jitupasna", "rehab_rumah", "r3p", "huntap" ->
                phase == EmergencyLifecyclePhase.TANGGAP_DARURAT ||
                    phase == EmergencyLifecyclePhase.TRANSISI_DARURAT ||
                    phase == EmergencyLifecyclePhase.NORMAL
            else -> true
        }
    }

    /**
     * Memvalidasi keputusan penetapan/perpanjangan/transisi status darurat berdasarkan RBAC dan kelengkapan hukum.
     */
    fun validateDecision(request: EmergencyCycleDecisionRequest): Result<Unit> {
        if (!UserRole.canEditIncidentCommanderAndSk(request.officerRole)) {
            return Result.failure(
                SecurityException(
                    "ATURAN MUTLAK RBAC: Penetapan, perpanjangan, atau transisi SK Status Keadaan Darurat hanya dapat dilakukan oleh Manajer, Pusdalops, IC, atau Tim SKPDB."
                )
            )
        }
        val cleanSk = request.skNumber.trim()
        if (cleanSk.length < 5 || cleanSk == "-") {
            return Result.failure(
                IllegalArgumentException("Nomor SK Kepala Daerah (Bupati Mukomuko) wajib diisi secara lengkap dan sah (min. 5 karakter).")
            )
        }
        if (!isValidIsoDate(request.skDateIso)) {
            return Result.failure(
                IllegalArgumentException("Tanggal penetapan SK wajib berformat YYYY-MM-DD yang valid.")
            )
        }
        if (request.targetPhase != EmergencyLifecyclePhase.NORMAL) {
            if (!isValidIsoDate(request.startDateIso)) {
                return Result.failure(
                    IllegalArgumentException("Tanggal mulai berlakunya status darurat wajib berformat YYYY-MM-DD.")
                )
            }
            if (request.durationDays !in 1..365) {
                return Result.failure(
                    IllegalArgumentException("Masa berlaku SK wajib antara 1 hingga 365 hari kalender.")
                )
            }
        }
        if (request.actionType == EmergencyCycleActionType.PERPANJANGAN && request.extensionNumber < 1) {
            return Result.failure(
                IllegalArgumentException("Nomor urut perpanjangan SK wajib minimal 1.")
            )
        }
        if (request.rationale.trim().length < 10) {
            return Result.failure(
                IllegalArgumentException("Dasar pertimbangan / ringkasan evaluasi lapangan wajib diisi (min. 10 karakter) untuk jejak audit.")
            )
        }
        return Result.success(Unit)
    }

    fun buildExecutiveShareText(
        incidentName: String,
        location: String,
        icName: String,
        snapshot: EmergencyCycleStatusSnapshot
    ): String = buildString {
        appendLine("RINGKASAN SIKLUS STATUS KEADAAN DARURAT BENCANA")
        appendLine("BPBD KABUPATEN MUKOMUKO (PUSDALOPS-PB)")
        appendLine("==============================================")
        appendLine("Insiden         : $incidentName")
        appendLine("Wilayah         : $location")
        appendLine("IC / Komandan   : $icName")
        appendLine("Status Aktif    : ${snapshot.phase.displayLabel}")
        appendLine("Nomor SK Aktif  : ${snapshot.skNumber}")
        if (snapshot.phase != EmergencyLifecyclePhase.NORMAL) {
            appendLine("Masa Berlaku    : ${formatIndoDate(snapshot.startDateIso)} s.d. ${formatIndoDate(snapshot.endDateIso)} (${snapshot.totalDurationDays} hari)")
            appendLine("Perpanjangan Ke : ${snapshot.extensionCount}")
            appendLine("Status Waktu    : ${snapshot.headline}")
            appendLine("Peringatan      : ${snapshot.severity.badgeLabel}")
            snapshot.sarOptimalRemainingDays?.let { sarRem ->
                val sarLabel = if (sarRem >= 0) "Sisa $sarRem hari optimal (PP 21/2008)" else "Melewati batas optimal 7 hari (${abs(sarRem)} hari lalu)"
                appendLine("Evaluasi SAR    : $sarLabel")
            }
        }
        appendLine("Kelayakan BTT/DSP: ${snapshot.phase.bttDspEligibility}")
        appendLine("Dasar Hukum     : ${snapshot.legalSummary}")
        appendLine("Rekomendasi     : ${snapshot.recommendation}")
        appendLine("Dicetak         : ${SimpleDateFormat("dd MMM yyyy HH:mm 'WIB'", ID_LOCALE).apply { timeZone = WIB_TZ }.format(Date())}")
    }
}
