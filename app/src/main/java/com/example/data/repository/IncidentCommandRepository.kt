package com.example.data.repository

import android.content.Context
import com.example.util.setMergeWithVersion
import android.util.Log
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerProfile
import com.example.data.local.OfficerRoles
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.security.UserRole
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Item timeline instruksi komando dari Incident Commander (IC).
 */
data class IcInstructionEntry(
    val id: String,
    val timestampWib: String,
    val icName: String,
    val icTitleAgency: String,
    val instructionText: String,
    val priority: String = "KOMANDO UTAMA"
)

/**
 * Representasi petugas dari database `officers` untuk dropdown penunjukan Struktur Seksi ICS.
 */
data class IcsOfficerOption(
    val nip: String,
    val fullName: String,
    val roleTitle: String,
    val unit: String
) {
    val isIcAssigned: Boolean
        get() = OfficerRoles.isIcRole(roleTitle)

    val isSkpdbAssigned: Boolean
        get() = OfficerRoles.isSkpdbRole(roleTitle)

    val isEmergencyCommandAssigned: Boolean
        get() = isIcAssigned || isSkpdbAssigned

    val emergencyTag: String
        get() = when {
            isIcAssigned -> "🚨 IC"
            isSkpdbAssigned -> "🛡️ SKPDB"
            else -> ""
        }

    val dropdownDisplayLabel: String
        get() {
            val base = if (nip.isNotBlank()) {
                "$fullName ($roleTitle • NIP. $nip)"
            } else {
                "$fullName ($roleTitle)"
            }
            return if (emergencyTag.isNotBlank()) "$emergencyTag • $base" else base
        }
}

/**
 * Hasil evaluasi kepatuhan Aturan Mutlak SKPDB (Perka BNPB No. 3 Tahun 2016).
 */
data class SkpdbMandatoryValidationResult(
    val isCompliant: Boolean,
    val violations: List<String>,
    val assignedIcOfficerCount: Int,
    val assignedSkpdbOfficerCount: Int
) {
    val hasEmergencyRoleAdvisory: Boolean
        get() = assignedIcOfficerCount == 0 && assignedSkpdbOfficerCount == 0

    val summaryHeadline: String
        get() = if (isCompliant) {
            "ATURAN MUTLAK SKPDB TERPENUHI • IC, SK, Posko Utama, Staf Komando & 4 Seksi Lengkap"
        } else {
            "BELUM MEMENUHI SYARAT MUTLAK SKPDB (${violations.size} item wajib belum lengkap)"
        }
}

/**
 * Data dokumen koleksi `incident_commands` di Cloud Firestore untuk
 * Sistem Komando Insiden (Incident Command System / ICS).
 *
 * Ketentuan Penunjukan IC:
 * - `icName` & `icTitleAgency` diinput secara manual (Text Field), BUKAN dropdown ASN BPBD,
 *   karena Incident Commander bersifat dinamis berdasarkan kebijakan Kepala Daerah
 *   (dapat berasal dari luar instansi BPBD seperti Bupati, Wakil Bupati, Dandim/TNI, Kapolres/Polri, atau Kalaksa BPBD).
 * - `skNumber` & `skDate` mencatat nomor dan tanggal Surat Keputusan (SK) Penunjukan IC.
 * - Hak Akses (RBAC): Hanya user dengan role Manajer atau pemegang akun Pusdalops yang dapat mengedit
 *   data IC (`icName`, `icTitleAgency`) dan Nomor/Tanggal SK (`skNumber`, `skDate`).
 */
data class IncidentCommandRecord(
    val id: String = DEFAULT_COMMAND_DOC_ID,
    // 1. Bagian Header & Status Bencana
    val incidentName: String = "Penanganan Darurat Bencana Hidrometeorologi Kab. Mukomuko",
    val location: String = "Kec. Kota Mukomuko & Wilayah Terdampak",
    val status: String = STATUS_TANGGAP_DARURAT,
    // 2. Bagian Penunjukan Incident Commander (IC) - Input Manual & Legalitas SK
    val icName: String = DEFAULT_BUPATI_IC_NAME,
    val icTitleAgency: String = "Bupati Mukomuko / Incident Commander (IC)",
    val skNumber: String = com.example.model.OfficialDocumentNumbering.DEFAULT_IC_SK_NUMBER,
    val skDate: String = "2026-11-29",
    // 3. Bagian Struktur Seksi (Kredensial Resmi Personil BPBD Kab. Mukomuko)
    val sectionOperationsOfficer: String = DEFAULT_SECTION_OPERATIONS_OFFICER,
    val sectionPlanningOfficer: String = DEFAULT_SECTION_PLANNING_OFFICER,
    val sectionLogisticsOfficer: String = DEFAULT_SECTION_LOGISTICS_OFFICER,
    val sectionAdminOfficer: String = DEFAULT_SECTION_ADMIN_OFFICER,
    // 3B. Skema Khusus SKPDB (Perka BNPB No. 3/2016): Posko Utama, Pos Lapangan, Wakil Komandan & Staf Komando
    val poskoUtamaName: String = DEFAULT_POSKO_UTAMA_NAME,
    val poskoUtamaLocation: String = DEFAULT_POSKO_UTAMA_LOCATION,
    val poskoLapanganSummary: String = DEFAULT_POSKO_LAPANGAN_SUMMARY,
    val deputyCommander: String = DEFAULT_DEPUTY_COMMANDER,
    val commandStaffSafety: String = DEFAULT_STAFF_SAFETY,
    val commandStaffHumas: String = DEFAULT_STAFF_HUMAS,
    val commandStaffLiaison: String = DEFAULT_STAFF_LIAISON,
    val skSkpdbNumber: String = DEFAULT_SK_SKPDB_NUMBER,
    val skpdbActivatedAt: String = "2026-11-29",
    val skSkpdbActiveDurationDays: Int = 14,
    // 3C. Lampiran Berkas SK Aktivasi SKPDB Resmi dari Sekretariat Daerah (Setda) — Opsional
    val skSkpdbSource: String = SK_SOURCE_SYSTEM,
    val uploadedSkSetdaUrl: String = "",
    val uploadedSkSetdaFileName: String = "",
    val uploadedSkSetdaMimeType: String = "",
    val uploadedSkSetdaSizeBytes: Long = 0L,
    val uploadedSkSetdaUploadedBy: String = "",
    val uploadedSkSetdaUploadedAt: Long = 0L,
    // 4. Bagian Papan Status & Timeline Instruksi IC
    val casualtiesSummary: String = "110 Pengungsi • 0 Meninggal • 2 Luka Berat • 5 Luka Ringan",
    val volunteersSummary: String = "18 Relawan Terverifikasi Aktif di 5 Posko Kecamatan",
    val logisticsSummary: String = "61 Rumah Terdampak • 16 Posko Siaga • Distribusi Logistik Aktif",
    val icInstructions: List<IcInstructionEntry> = defaultInitialInstructions(),
    // Metadata Audit & RBAC
    val updatedByName: String = "HITATUN ARAZAK",
    val updatedByNip: String = "197401282006041006",
    val updatedByRole: String = "Manajer Pusdalops-PB",
    val updatedAt: Long = System.currentTimeMillis()
) {
    val hasUploadedSetdaSk: Boolean
        get() = uploadedSkSetdaUrl.trim().startsWith("https://", ignoreCase = true) &&
            uploadedSkSetdaFileName.isNotBlank()

    companion object {
        const val COLLECTION_INCIDENT_COMMANDS = "incident_commands"
        const val DEFAULT_COMMAND_DOC_ID = "ics_active_mukomuko"
        const val DEFAULT_BUPATI_IC_NAME = "CHOIRUL HUDA"

        const val DEFAULT_POSKO_UTAMA_NAME =
            "Pos Komando Utama Penanganan Darurat Bencana Kab. Mukomuko"
        const val DEFAULT_POSKO_UTAMA_LOCATION =
            "Kantor BPBD Kab. Mukomuko (Komp. Perkantoran Pemda, Kec. Kota Mukomuko)"
        const val DEFAULT_POSKO_LAPANGAN_SUMMARY =
            "Pos Lapangan Kecamatan Terdampak & Titik Pengungsian Terpadu"
        const val LEGACY_DEFAULT_SK_SKPDB_NUMBER =
            "300.2.6/001-SKPDB/BPBD-MMK/XII/2026"
        const val DEFAULT_SK_SKPDB_NUMBER =
            "300.2.6/001-SKPDB/BUPATI-MMK/XII/2026"

        const val DEFAULT_DEPUTY_COMMANDER =
            "RURI IRWANDI, ST, MT (Pengawas BPBD • NIP. 197906072006041011)"
        const val DEFAULT_STAFF_SAFETY =
            "DESTRI GANDALIA, S.STP, M.A.P (Supervisor BPBD • NIP. 198812242010102001)"
        const val DEFAULT_STAFF_HUMAS =
            "YUDHA SOFRIANTO, S.A.P. (Operator Pusdalops • NIP. 199807202025061002)"
        const val DEFAULT_STAFF_LIAISON =
            "AAN FITRADINATA, SE (Koord. Administrasi • NIP. 197903122006041007)"

        const val DEFAULT_SECTION_OPERATIONS_OFFICER =
            "HITATUN ARAZAK (Manajer Pusdalops-PB • NIP. 197401282006041006)"
        const val DEFAULT_SECTION_PLANNING_OFFICER =
            "DESTRI GANDALIA, S.STP, M.A.P (Supervisor BPBD • NIP. 198812242010102001)"
        const val DEFAULT_SECTION_LOGISTICS_OFFICER =
            "AHMAD HIDAYAT SYAH (Staf Logistik/TRC • NIP. 197302182006041005)"
        const val DEFAULT_SECTION_ADMIN_OFFICER =
            "AAN FITRADINATA, SE (Koord. Administrasi • NIP. 197903122006041007)"

        private val LEGACY_DUMMY_NIPS = setOf(
            "196905121995031002",
            "198204152009011004"
        )

        const val STATUS_KONDUSIF = "Kondusif"
        const val STATUS_SIAGA = "Siaga"
        const val STATUS_TANGGAP_DARURAT = "Tanggap Darurat"
        const val STATUS_PEMULIHAN = "Pemulihan"

        val VALID_STATUSES = listOf(
            STATUS_KONDUSIF,
            STATUS_SIAGA,
            STATUS_TANGGAP_DARURAT,
            STATUS_PEMULIHAN
        )

        const val SK_SOURCE_SYSTEM = "SISTEM"
        const val SK_SOURCE_SETDA = "SETDA"
        val VALID_SK_SOURCES = setOf(SK_SOURCE_SYSTEM, SK_SOURCE_SETDA)
        val ALLOWED_SETDA_SK_MIME_TYPES = setOf(
            "application/pdf",
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp"
        )
        const val MAX_SETDA_SK_SIZE_BYTES = 5L * 1024L * 1024L // 5_242_880 bytes

        fun hasLegacyBupatiNameFormat(rawText: String): Boolean {
            if (rawText.contains("Sapuan", ignoreCase = true)) return true
            if (rawText.contains("H. Choirul", ignoreCase = true)) return true
            if (rawText.contains("Choirul Huda", ignoreCase = false)) return true
            if (rawText.contains("CHOIRUL HUDA, S.H", ignoreCase = true)) return true
            if (rawText.contains("CHOIRUL HUDA, SH", ignoreCase = true)) return true
            return false
        }

        fun normalizeLegacyBupatiIcName(rawName: String): String {
            val trimmed = rawName.trim()
            if (trimmed.isBlank() || trimmed.contains("Sapuan", ignoreCase = true)) {
                return DEFAULT_BUPATI_IC_NAME
            }
            // Seluruh penamaan Bupati Mukomuko wajib kapital tanpa gelar & tanpa NIP: "CHOIRUL HUDA"
            if (trimmed.contains("choirul huda", ignoreCase = true) &&
                !trimmed.contains("rahmadi", ignoreCase = true)
            ) {
                return DEFAULT_BUPATI_IC_NAME
            }
            return trimmed
        }

        fun normalizeLegacySkSkpdbNumber(rawSkNumber: String): String {
            val trimmed = rawSkNumber.trim()
            return if (trimmed.isBlank() || trimmed.equals(LEGACY_DEFAULT_SK_SKPDB_NUMBER, ignoreCase = true)) {
                DEFAULT_SK_SKPDB_NUMBER
            } else {
                trimmed
            }
        }

        fun hasLegacyDummySectionOfficer(rawValue: String): Boolean {
            val trimmed = rawValue.trim()
            if (trimmed.isBlank()) return false
            return trimmed.contains("Hitatun Arazak, S.Sos", ignoreCase = true) ||
                trimmed.contains("Drs. H. Ruri Irwandi", ignoreCase = true) ||
                trimmed.contains("196905121995031002") ||
                trimmed.contains("Ahmad Hidayat, S.IP", ignoreCase = true) ||
                trimmed.contains("198204152009011004") ||
                trimmed.contains("Yudha Sofrianto, S.A.P. (Operator Pusdalops-PB", ignoreCase = true)
        }

        fun normalizeSectionOfficerToRealCredential(
            rawValue: String,
            fallbackDefault: String
        ): String {
            val trimmed = rawValue.trim()
            if (trimmed.isBlank()) return fallbackDefault

            // Ganti data dummy lama ke data kredensial riil ASN BPBD Kabupaten Mukomuko
            if (trimmed.contains("Hitatun Arazak, S.Sos", ignoreCase = true)) {
                return DEFAULT_SECTION_OPERATIONS_OFFICER
            }
            if (trimmed.contains("Drs. H. Ruri Irwandi", ignoreCase = true) ||
                trimmed.contains("196905121995031002")
            ) {
                return DEFAULT_SECTION_PLANNING_OFFICER
            }
            if (trimmed.contains("Ahmad Hidayat, S.IP", ignoreCase = true) ||
                trimmed.contains("198204152009011004")
            ) {
                return DEFAULT_SECTION_LOGISTICS_OFFICER
            }
            if (trimmed.contains("Yudha Sofrianto, S.A.P. (Operator Pusdalops-PB", ignoreCase = true)) {
                return DEFAULT_SECTION_ADMIN_OFFICER
            }

            val matched = OfficialAsnBpbdPersonnel.findByNipOrName(trimmed)
            return if (matched != null) {
                IcsOfficerOption(
                    nip = matched.nip,
                    fullName = matched.name,
                    roleTitle = matched.role,
                    unit = matched.unit
                ).dropdownDisplayLabel
            } else {
                trimmed
            }
        }

        fun isDummyNipOrName(nip: String, fullName: String): Boolean {
            val cleanNip = nip.trim()
            val cleanName = fullName.trim()
            if (cleanNip in LEGACY_DUMMY_NIPS) return true
            return cleanName.contains("Hitatun Arazak, S.Sos", ignoreCase = true) ||
                cleanName.contains("Drs. H. Ruri Irwandi", ignoreCase = true) ||
                cleanName.contains("Ahmad Hidayat, S.IP", ignoreCase = true)
        }

        fun defaultInitialInstructions(): List<IcInstructionEntry> = listOf(
            IcInstructionEntry(
                id = "IC-INS-001",
                timestampWib = "29 Nov 2026, 08:15 WIB",
                icName = DEFAULT_BUPATI_IC_NAME,
                icTitleAgency = "Bupati Mukomuko / Incident Commander (IC)",
                instructionText = "Aktifkan Pos Komando Tanggap Darurat Terpadu lintas sektor (BPBD, TNI Kodim 0428/MM, Polres Mukomuko, Basarnas, Dinsos, Dinkes, PUPR). Prioritaskan evakuasi kelompok rentan dalam 1x24 jam pertama.",
                priority = "KOMANDO UTAMA"
            ),
            IcInstructionEntry(
                id = "IC-INS-002",
                timestampWib = "29 Nov 2026, 09:40 WIB",
                icName = DEFAULT_BUPATI_IC_NAME,
                icTitleAgency = "Bupati Mukomuko / Incident Commander (IC)",
                instructionText = "Seksi Operasi (TRC) segera kirim hasil Kaji Cepat ke Seksi Perencanaan (DALA) dan Seksi Logistik untuk pelepasan stok cadangan pangan & tenda keluarga ke posko terdampak.",
                priority = "OPERASI & LOGISTIK"
            )
        )
    }

    /**
     * Memvalidasi kepatuhan Aturan Mutlak SKPDB (Perka BNPB No. 3 Tahun 2016):
     * 1. Identitas insiden & lokasi terdampak wajib terisi.
     * 2. Incident Commander (IC) & SK Penunjukan IC (Nomor + Tanggal YYYY-MM-DD) wajib valid.
     * 3. Pos Komando Utama, lokasi Posko Utama, dan Pos Lapangan wajib ditetapkan.
     * 4. SK Aktivasi SKPDB (300.2.6), tanggal aktivasi, & durasi 1-365 hari wajib valid.
     * 5. Wakil Komandan, 3 Staf Komando (Keselamatan, Humas, LO), serta 4 Seksi Komando wajib terisi lengkap.
     */
    fun validateMandatorySkpdbRules(
        officersDirectory: List<IcsOfficerOption> = emptyList()
    ): SkpdbMandatoryValidationResult {
        val violations = mutableListOf<String>()
        val cleanIc = icName.trim()
        val cleanSk = skNumber.trim()
        val cleanSkDate = skDate.trim()
        val cleanSkpdbNo = skSkpdbNumber.trim()

        if (incidentName.trim().length < 3) {
            violations.add("Nama Insiden Komando wajib diisi (min. 3 karakter).")
        }
        if (location.trim().length < 3) {
            violations.add("Lokasi / Cakupan Wilayah Insiden wajib diisi.")
        }
        if (cleanIc.isBlank() || cleanIc.equals("Belum Ditunjuk", ignoreCase = true)) {
            violations.add("Nama Incident Commander (IC) wajib ditetapkan.")
        }
        if (icTitleAgency.trim().isBlank()) {
            violations.add("Jabatan / Instansi Incident Commander (IC) wajib diisi.")
        }
        if (cleanSk.isBlank() || cleanSk == "-") {
            violations.add("Nomor SK Penunjukan IC wajib diisi sebagai legalitas komando.")
        }
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanSkDate)) {
            violations.add("Tanggal SK Penunjukan IC wajib berformat YYYY-MM-DD.")
        }
        if (poskoUtamaName.trim().length < 3) {
            violations.add("Nama Pos Komando Utama (Posko Utama SKPDB) wajib diisi.")
        }
        if (poskoUtamaLocation.trim().length < 3) {
            violations.add("Alamat / Lokasi Posko Utama wajib diisi.")
        }
        if (poskoLapanganSummary.trim().isBlank()) {
            violations.add("Pos Lapangan & Sektor Terdampak wajib diisi.")
        }
        if (cleanSkpdbNo.isBlank() || cleanSkpdbNo == "-") {
            violations.add("Nomor SK Aktivasi SKPDB (300.2.6) wajib ditetapkan.")
        }
        if (skpdbActivatedAt.trim().isBlank()) {
            violations.add("Tanggal Aktivasi SKPDB wajib diisi.")
        }
        if (skSkpdbActiveDurationDays !in 1..365) {
            violations.add("Masa berlaku SK Aktivasi SKPDB wajib antara 1 s.d. 365 hari.")
        }
        if (deputyCommander.trim().isBlank()) {
            violations.add("Wakil Komandan (Wadan SKPDB) wajib ditunjuk.")
        }
        if (commandStaffSafety.trim().isBlank()) {
            violations.add("Perwira Keselamatan & Keamanan (Safety Officer) wajib ditunjuk.")
        }
        if (commandStaffHumas.trim().isBlank()) {
            violations.add("Staf Humas & Informasi Publik (PIO) wajib ditunjuk.")
        }
        if (commandStaffLiaison.trim().isBlank()) {
            violations.add("Perwira Penghubung / LO Lintas Sektor wajib ditunjuk.")
        }
        if (sectionOperationsOfficer.trim().isBlank()) {
            violations.add("Kepala Seksi Operasi (TRC) wajib ditunjuk.")
        }
        if (sectionPlanningOfficer.trim().isBlank()) {
            violations.add("Kepala Seksi Perencanaan (DALA) wajib ditunjuk.")
        }
        if (sectionLogisticsOfficer.trim().isBlank()) {
            violations.add("Kepala Seksi Logistik wajib ditunjuk.")
        }
        if (sectionAdminOfficer.trim().isBlank()) {
            violations.add("Kepala Seksi Administrasi wajib ditunjuk.")
        }

        val icCount = officersDirectory.count { it.isIcAssigned }
        val skpdbCount = officersDirectory.count { it.isSkpdbAssigned }

        return SkpdbMandatoryValidationResult(
            isCompliant = violations.isEmpty(),
            violations = violations,
            assignedIcOfficerCount = icCount,
            assignedSkpdbOfficerCount = skpdbCount
        )
    }

    fun toFirestoreMap(): Map<String, Any> {
        val instructionsList = icInstructions.take(100).map { entry ->
            mapOf(
                "id" to entry.id,
                "timestampWib" to entry.timestampWib,
                "icName" to entry.icName,
                "icTitleAgency" to entry.icTitleAgency,
                "instructionText" to entry.instructionText,
                "priority" to entry.priority
            )
        }
        return mapOf(
            "id" to id.ifBlank { DEFAULT_COMMAND_DOC_ID },
            "incidentName" to incidentName.trim().ifBlank { "Insiden Bencana Kab. Mukomuko" }.take(200),
            "location" to location.trim().ifBlank { "Kabupaten Mukomuko" }.take(200),
            "status" to (if (status in VALID_STATUSES) status else STATUS_TANGGAP_DARURAT),
            "icName" to icName.trim().ifBlank { "Belum Ditunjuk" }.take(150),
            "icTitleAgency" to icTitleAgency.trim().ifBlank { "Komandan Insiden" }.take(150),
            "skNumber" to skNumber.trim().ifBlank { "-" }.take(120),
            "skDate" to skDate.trim().ifBlank { "2026-11-29" }.take(40),
            "sectionOperationsOfficer" to sectionOperationsOfficer.trim().take(150),
            "sectionPlanningOfficer" to sectionPlanningOfficer.trim().take(150),
            "sectionLogisticsOfficer" to sectionLogisticsOfficer.trim().take(150),
            "sectionAdminOfficer" to sectionAdminOfficer.trim().take(150),
            "poskoUtamaName" to poskoUtamaName.trim().ifBlank { DEFAULT_POSKO_UTAMA_NAME }.take(200),
            "poskoUtamaLocation" to poskoUtamaLocation.trim().ifBlank { DEFAULT_POSKO_UTAMA_LOCATION }.take(250),
            "poskoLapanganSummary" to poskoLapanganSummary.trim().ifBlank { DEFAULT_POSKO_LAPANGAN_SUMMARY }.take(300),
            "deputyCommander" to deputyCommander.trim().take(180),
            "commandStaffSafety" to commandStaffSafety.trim().take(180),
            "commandStaffHumas" to commandStaffHumas.trim().take(180),
            "commandStaffLiaison" to commandStaffLiaison.trim().take(180),
            "skSkpdbNumber" to skSkpdbNumber.trim().ifBlank { DEFAULT_SK_SKPDB_NUMBER }.take(120),
            "skpdbActivatedAt" to skpdbActivatedAt.trim().ifBlank { skDate.ifBlank { "2026-11-29" } }.take(40),
            "skSkpdbActiveDurationDays" to skSkpdbActiveDurationDays.coerceIn(1, 365),
            "skSkpdbSource" to (if (skSkpdbSource in VALID_SK_SOURCES) skSkpdbSource else SK_SOURCE_SYSTEM),
            "uploadedSkSetdaUrl" to uploadedSkSetdaUrl.trim().let {
                if (it.startsWith("https://", ignoreCase = true)) it.take(2048) else ""
            },
            "uploadedSkSetdaFileName" to uploadedSkSetdaFileName.trim().take(160),
            "uploadedSkSetdaMimeType" to uploadedSkSetdaMimeType.trim().lowercase(Locale.ROOT).let {
                if (it in ALLOWED_SETDA_SK_MIME_TYPES) it else ""
            },
            "uploadedSkSetdaSizeBytes" to uploadedSkSetdaSizeBytes.coerceIn(0L, MAX_SETDA_SK_SIZE_BYTES),
            "uploadedSkSetdaUploadedBy" to uploadedSkSetdaUploadedBy.trim().take(150),
            "uploadedSkSetdaUploadedAt" to uploadedSkSetdaUploadedAt.coerceAtLeast(0L),
            "casualtiesSummary" to casualtiesSummary.trim().take(400),
            "volunteersSummary" to volunteersSummary.trim().take(400),
            "logisticsSummary" to logisticsSummary.trim().take(400),
            "icInstructions" to instructionsList,
            "updatedByName" to updatedByName.trim().ifBlank { "Petugas Pusdalops" }.take(150),
            "updatedByNip" to updatedByNip.trim().take(64),
            "updatedByRole" to updatedByRole.trim().ifBlank { "Operator Pusdalops-PB" }.take(80),
            "updatedAt" to updatedAt
        )
    }
}

/**
 * Repository terpusat untuk fitur "Insiden Komando" (Incident Command System / ICS).
 * Menyimpan dan menyinkronkan data secara real-time dengan koleksi `incident_commands` di Cloud Firestore,
 * serta membaca daftar petugas dari database `officers` (Firestore `officers` + direktori petugas resmi).
 */
class IncidentCommandRepository private constructor(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _incidentCommand = MutableStateFlow(loadLocalCommand())
    val incidentCommand: StateFlow<IncidentCommandRecord> = _incidentCommand.asStateFlow()

    private val _officersDirectory = MutableStateFlow<List<IcsOfficerOption>>(loadLocalOfficersDirectory())
    val officersDirectory: StateFlow<List<IcsOfficerOption>> = _officersDirectory.asStateFlow()

    private val _lastCloudSyncStatus = MutableStateFlow("Siap sinkronisasi koleksi incident_commands")
    val lastCloudSyncStatus: StateFlow<String> = _lastCloudSyncStatus.asStateFlow()

    private var commandListener: ListenerRegistration? = null
    private var officersListener: ListenerRegistration? = null

    init {
        startRealtimeListeners()
        // Pastikan dokumen awal/migrasi dengan nama Bupati "CHOIRUL HUDA" (kapital tanpa gelar & tanpa NIP) langsung tersinkron ke Firestore
        syncToFirestoreAsync(_incidentCommand.value)
    }

    /**
     * Memulai listener real-time ke koleksi `incident_commands` dan `officers` di Cloud Firestore.
     */
    fun startRealtimeListeners() {
        // 1. Listener koleksi `incident_commands/{DEFAULT_COMMAND_DOC_ID}`
        if (commandListener == null) {
            try {
                val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull()
                if (db != null) {
                    commandListener = db.collection(IncidentCommandRecord.COLLECTION_INCIDENT_COMMANDS)
                        .document(IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                Log.w(TAG, "incident_commands snapshot listener warning: ${error.message}")
                                return@addSnapshotListener
                            }
                            if (snapshot != null && snapshot.exists()) {
                                val data = snapshot.data
                                if (data != null) {
                                    val hadLegacyBupatiName = IncidentCommandRecord.hasLegacyBupatiNameFormat(data.toString()) ||
                                        IncidentCommandRecord.hasLegacyDummySectionOfficer(data["sectionOperationsOfficer"]?.toString().orEmpty()) ||
                                        IncidentCommandRecord.hasLegacyDummySectionOfficer(data["sectionPlanningOfficer"]?.toString().orEmpty()) ||
                                        IncidentCommandRecord.hasLegacyDummySectionOfficer(data["sectionLogisticsOfficer"]?.toString().orEmpty()) ||
                                        IncidentCommandRecord.hasLegacyDummySectionOfficer(data["sectionAdminOfficer"]?.toString().orEmpty())
                                    val parsed = parseFromFirestoreMap(snapshot.id, data)
                                    val current = _incidentCommand.value
                                    if (parsed.updatedAt >= current.updatedAt || hadLegacyBupatiName) {
                                        val cleanRecord = if (hadLegacyBupatiName) {
                                            parsed.copy(updatedAt = maxOf(parsed.updatedAt, System.currentTimeMillis()))
                                        } else {
                                            parsed
                                        }
                                        _incidentCommand.value = cleanRecord
                                        persistLocalCommand(cleanRecord)
                                        if (hadLegacyBupatiName) {
                                            syncToFirestoreAsync(cleanRecord)
                                        }
                                        dispatchPrimaryNotificationIfIncoming(cleanRecord)
                                        _lastCloudSyncStatus.value = "Tersinkron real-time dengan Cloud"
                                    } else {
                                        dispatchPrimaryNotificationIfIncoming(parsed)
                                    }
                                }
                            }
                        }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Firestore incident_commands listener fallback to offline-first cache: ${e.message}")
            }
        }

        // 2. Listener koleksi `officers` untuk mengisi dropdown Struktur Seksi
        if (officersListener == null) {
            try {
                officersListener = FirestoreHelper.listenOfficersRealtime(
                    onUpdate = { cloudProfiles ->
                        val merged = mergeOfficersFromCloudAndLocal(cloudProfiles)
                        if (merged.isNotEmpty()) {
                            _officersDirectory.value = merged
                        }
                    }
                )
            } catch (e: Exception) {
                Log.w(TAG, "Firestore officers listener fallback to local database: ${e.message}")
            }
        }
    }

    /**
     * Memuat direktori petugas gabungan dari database `officers` (OfficerAuthManager + ASN Resmi BPBD + Cloud Firestore).
     */
    fun refreshOfficersDirectory(): List<IcsOfficerOption> {
        val currentCloud = _officersDirectory.value
        val localList = loadLocalOfficersDirectory()
        val byNip = linkedMapOf<String, IcsOfficerOption>()
        (localList + currentCloud).forEach { item ->
            val key = item.nip.ifBlank { item.fullName.lowercase(Locale.ROOT) }
            if (!byNip.containsKey(key)) {
                byNip[key] = item
            }
        }
        val result = byNip.values.toList()
        _officersDirectory.value = result
        return result
    }

    private fun isValidOfficerTier(role: String): Boolean {
        return com.example.security.PrdOperationalRole.fromRoleString(role).isOfficerTier
    }

    /**
     * Memperbarui Bagian Header & Status Bencana (`incidentName`, `location`, `status`).
     *
     * ATURAN MUTLAK:
     * 1. Non-petugas (Warga/Relawan) dilarang mengubah status komando.
     * 2. Perubahan status bencana (terutama ke/dari `Tanggap Darurat`) wajib dilakukan oleh pejabat
     *    berwenang (`Manajer`, `Pusdalops`, `IC`, atau `SKPDB`).
     * 3. Penetapan status `Tanggap Darurat` ditolak apabila syarat mutlak SKPDB (IC, SK IC, SK SKPDB,
     *    Posko Utama, Wadan/Staf Komando, dan 4 Seksi Komando) belum lengkap.
     */
    fun updateIncidentHeaderAndStatus(
        incidentName: String,
        location: String,
        status: String,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<IncidentCommandRecord> {
        if (!isValidOfficerTier(officerRole)) {
            return Result.failure(
                SecurityException("Akses Ditolak: Hanya petugas resmi BPBD yang berwenang mengubah data Insiden Komando.")
            )
        }
        val cleanStatus = if (status in IncidentCommandRecord.VALID_STATUSES) {
            status
        } else {
            return Result.failure(IllegalArgumentException("Status bencana '$status' tidak valid sesuai standar SKPDB."))
        }

        val current = _incidentCommand.value
        val statusChanged = !cleanStatus.equals(current.status, ignoreCase = true)
        if (statusChanged && !UserRole.canEditIncidentCommanderAndSk(officerRole)) {
            return Result.failure(
                SecurityException(
                    "ATURAN MUTLAK RBAC: Perubahan Status Komando Bencana ($cleanStatus) hanya dapat ditetapkan oleh Manajer, pemegang akun Pusdalops, IC, atau Tim SKPDB."
                )
            )
        }

        val cleanIncidentName = incidentName.trim()
        val cleanLocation = location.trim()
        if (cleanIncidentName.isBlank()) {
            return Result.failure(IllegalArgumentException("Nama Insiden Komando tidak boleh kosong."))
        }
        if (cleanLocation.isBlank()) {
            return Result.failure(IllegalArgumentException("Lokasi / Cakupan Wilayah Insiden tidak boleh kosong."))
        }

        val candidate = current.copy(
            incidentName = cleanIncidentName,
            location = cleanLocation,
            status = cleanStatus,
            updatedByName = officerName.trim().ifBlank { "Petugas BPBD" },
            updatedByNip = officerNip.trim(),
            updatedByRole = officerRole.trim().ifBlank { "Operator Pusdalops-PB" },
            updatedAt = System.currentTimeMillis()
        )

        if (cleanStatus == IncidentCommandRecord.STATUS_TANGGAP_DARURAT) {
            val validation = candidate.validateMandatorySkpdbRules(_officersDirectory.value)
            if (!validation.isCompliant) {
                return Result.failure(
                    IllegalStateException(
                        "ATURAN MUTLAK TANGGAP DARURAT (Perka BNPB 3/2016): Status Tanggap Darurat ditolak karena belum lengkap — ${validation.violations.first()}"
                    )
                )
            }
        }

        _incidentCommand.value = candidate
        persistLocalCommand(candidate)
        syncToFirestoreAsync(candidate)
        return Result.success(candidate)
    }

    /**
     * Memperbarui Bagian Penunjukan Incident Commander (IC) & Nomor/Tanggal SK Penunjukan.
     *
     * KETENTUAN HAK AKSES (RBAC):
     * Hanya user dengan role Manajer, Pusdalops, IC, atau SKPDB yang bisa mengedit data IC dan Nomor SK ini.
     */
    fun updateIncidentCommanderAndSk(
        icName: String,
        icTitleAgency: String,
        skNumber: String,
        skDate: String,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<IncidentCommandRecord> {
        if (!UserRole.canEditIncidentCommanderAndSk(officerRole)) {
            return Result.failure(
                SecurityException(
                    "Akses Ditolak: Hanya user dengan role Manajer, pemegang akun Pusdalops, IC, atau SKPDB yang berwenang mengedit data Incident Commander (IC) dan Nomor SK Penunjukan."
                )
            )
        }
        val rawTrimmedIcName = icName.trim()
        val cleanIcTitle = icTitleAgency.trim()
        val cleanSkNumber = skNumber.trim()
        val cleanSkDate = skDate.trim()

        if (rawTrimmedIcName.isBlank() || rawTrimmedIcName.equals("Belum Ditunjuk", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Nama Incident Commander (IC) wajib diisi secara sah."))
        }
        val cleanIcName = IncidentCommandRecord.normalizeLegacyBupatiIcName(rawTrimmedIcName)
        if (cleanIcTitle.isBlank()) {
            return Result.failure(IllegalArgumentException("Jabatan / Instansi Incident Commander (IC) wajib diisi."))
        }
        if (cleanSkNumber.isBlank() || cleanSkNumber == "-") {
            return Result.failure(IllegalArgumentException("Nomor SK Penunjukan IC wajib diisi sebagai dasar legalitas komando."))
        }
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(cleanSkDate)) {
            return Result.failure(IllegalArgumentException("Tanggal SK Penunjukan IC wajib dipilih dengan format YYYY-MM-DD."))
        }

        val updated = _incidentCommand.value.copy(
            icName = cleanIcName,
            icTitleAgency = cleanIcTitle,
            skNumber = cleanSkNumber,
            skDate = cleanSkDate,
            updatedByName = officerName.trim().ifBlank { "Manajer Pusdalops-PB" },
            updatedByNip = officerNip.trim(),
            updatedByRole = officerRole.trim(),
            updatedAt = System.currentTimeMillis()
        )
        _incidentCommand.value = updated
        persistLocalCommand(updated)
        syncToFirestoreAsync(updated)
        return Result.success(updated)
    }

    /**
     * Memperbarui Bagian Struktur Seksi (Seksi Operasi TRC, Seksi Perencanaan DALA, Seksi Logistik, Seksi Administrasi)
     * yang dipilih dari database `officers`.
     *
     * ATURAN MUTLAK: Seluruh 4 Seksi Komando wajib terisi pejabat aktif (tidak boleh dikosongkan).
     */
    fun updateSectionOfficers(
        sectionOperationsOfficer: String,
        sectionPlanningOfficer: String,
        sectionLogisticsOfficer: String,
        sectionAdminOfficer: String,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<IncidentCommandRecord> {
        if (!isValidOfficerTier(officerRole)) {
            return Result.failure(
                SecurityException("Akses Ditolak: Hanya petugas resmi BPBD yang berwenang memperbarui Struktur Seksi Komando.")
            )
        }
        val cleanOps = sectionOperationsOfficer.trim()
        val cleanPlan = sectionPlanningOfficer.trim()
        val cleanLog = sectionLogisticsOfficer.trim()
        val cleanAdm = sectionAdminOfficer.trim()

        if (cleanOps.isBlank() || cleanPlan.isBlank() || cleanLog.isBlank() || cleanAdm.isBlank()) {
            return Result.failure(
                IllegalArgumentException(
                    "ATURAN MUTLAK SKPDB: Keempat Seksi Komando (Operasi, Perencanaan, Logistik, Administrasi) wajib terisi lengkap dan tidak boleh kosong."
                )
            )
        }

        val updated = _incidentCommand.value.copy(
            sectionOperationsOfficer = cleanOps,
            sectionPlanningOfficer = cleanPlan,
            sectionLogisticsOfficer = cleanLog,
            sectionAdminOfficer = cleanAdm,
            updatedByName = officerName.trim().ifBlank { "Petugas BPBD" },
            updatedByNip = officerNip.trim(),
            updatedByRole = officerRole.trim().ifBlank { "Operator Pusdalops-PB" },
            updatedAt = System.currentTimeMillis()
        )
        _incidentCommand.value = updated
        persistLocalCommand(updated)
        syncToFirestoreAsync(updated)
        return Result.success(updated)
    }

    /**
     * Memperbarui Skema Khusus SKPDB (Pos Komando Utama, Pos Lapangan, Wakil Komandan,
     * Staf Komando Keselamatan/Humas/Penghubung, dan Nomor/Durasi SK Aktivasi SKPDB).
     *
     * ATURAN MUTLAK:
     * 1. Seluruh field Posko Utama, Pos Lapangan, Wadan, 3 Staf Komando, & SK Aktivasi wajib terisi sah.
     * 2. Perubahan Nomor SK SKPDB, Tanggal Aktivasi, atau Durasi Berlaku wajib oleh pejabat berwenang
     *    (`Manajer`, `Pusdalops`, `IC`, atau `SKPDB`).
     */
    fun updateSkpdbPoskoAndCommandStaff(
        poskoUtamaName: String,
        poskoUtamaLocation: String,
        poskoLapanganSummary: String,
        deputyCommander: String,
        commandStaffSafety: String,
        commandStaffHumas: String,
        commandStaffLiaison: String,
        skSkpdbNumber: String,
        skpdbActivatedAt: String,
        skSkpdbActiveDurationDays: Int,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<IncidentCommandRecord> {
        if (!isValidOfficerTier(officerRole)) {
            return Result.failure(
                SecurityException("Akses Ditolak: Hanya petugas resmi BPBD yang berwenang mengatur Posko & Staf Komando SKPDB.")
            )
        }

        val cleanPoskoName = poskoUtamaName.trim()
        val cleanPoskoLocation = poskoUtamaLocation.trim()
        val cleanPosLapangan = poskoLapanganSummary.trim()
        val cleanDeputy = deputyCommander.trim()
        val cleanSafety = commandStaffSafety.trim()
        val cleanHumas = commandStaffHumas.trim()
        val cleanLiaison = commandStaffLiaison.trim()
        val cleanSkSkpdb = skSkpdbNumber.trim()
        val cleanActivatedAt = skpdbActivatedAt.trim()

        if (cleanPoskoName.length < 3) {
            return Result.failure(IllegalArgumentException("ATURAN MUTLAK SKPDB: Nama Pos Komando Utama wajib diisi (min. 3 karakter)."))
        }
        if (cleanPoskoLocation.length < 3) {
            return Result.failure(IllegalArgumentException("ATURAN MUTLAK SKPDB: Lokasi Pos Komando Utama wajib diisi."))
        }
        if (cleanPosLapangan.isBlank()) {
            return Result.failure(IllegalArgumentException("ATURAN MUTLAK SKPDB: Pos Lapangan & Sektor Terdampak wajib diisi."))
        }
        if (cleanDeputy.isBlank() || cleanSafety.isBlank() || cleanHumas.isBlank() || cleanLiaison.isBlank()) {
            return Result.failure(
                IllegalArgumentException("ATURAN MUTLAK SKPDB: Wakil Komandan serta Staf Keselamatan, Humas, dan LO wajib ditunjuk lengkap.")
            )
        }
        if (cleanSkSkpdb.isBlank() || cleanSkSkpdb == "-") {
            return Result.failure(IllegalArgumentException("ATURAN MUTLAK SKPDB: Nomor SK Aktivasi SKPDB (300.2.6) wajib diisi."))
        }
        if (cleanActivatedAt.isBlank()) {
            return Result.failure(IllegalArgumentException("ATURAN MUTLAK SKPDB: Tanggal Aktivasi SKPDB wajib diisi."))
        }
        if (skSkpdbActiveDurationDays !in 1..365) {
            return Result.failure(IllegalArgumentException("ATURAN MUTLAK SKPDB: Masa berlaku SK SKPDB harus antara 1 hingga 365 hari."))
        }

        val current = _incidentCommand.value
        val canEditSkAndStatus = UserRole.canEditIncidentCommanderAndSk(officerRole)
        val skSkpdbChanged = cleanSkSkpdb != current.skSkpdbNumber.trim() ||
            cleanActivatedAt != current.skpdbActivatedAt.trim() ||
            skSkpdbActiveDurationDays != current.skSkpdbActiveDurationDays

        if (skSkpdbChanged && !canEditSkAndStatus) {
            return Result.failure(
                SecurityException(
                    "ATURAN MUTLAK RBAC: Perubahan Nomor/Tanggal/Durasi SK Aktivasi SKPDB hanya dapat dilakukan oleh Manajer, pemegang akun Pusdalops, IC, atau Tim SKPDB."
                )
            )
        }

        val updated = current.copy(
            poskoUtamaName = cleanPoskoName,
            poskoUtamaLocation = cleanPoskoLocation,
            poskoLapanganSummary = cleanPosLapangan,
            deputyCommander = cleanDeputy,
            commandStaffSafety = cleanSafety,
            commandStaffHumas = cleanHumas,
            commandStaffLiaison = cleanLiaison,
            skSkpdbNumber = if (canEditSkAndStatus) cleanSkSkpdb else current.skSkpdbNumber,
            skpdbActivatedAt = if (canEditSkAndStatus) cleanActivatedAt else current.skpdbActivatedAt,
            skSkpdbActiveDurationDays = if (canEditSkAndStatus) skSkpdbActiveDurationDays else current.skSkpdbActiveDurationDays,
            updatedByName = officerName.trim().ifBlank { "Petugas BPBD" },
            updatedByNip = officerNip.trim(),
            updatedByRole = officerRole.trim().ifBlank { "Operator Pusdalops-PB" },
            updatedAt = System.currentTimeMillis()
        )
        _incidentCommand.value = updated
        persistLocalCommand(updated)
        syncToFirestoreAsync(updated)
        return Result.success(updated)
    }

    /**
     * Melampirkan berkas resmi SK Aktivasi SKPDB yang difasilitasi oleh Sekretariat Daerah (Setda)
     * hasil unggahan ke Cloud Storage (PDF atau Foto/Scan <= 5 MB) dan menyinkronkannya ke Firestore.
     *
     * ATURAN MUTLAK RBAC: Hanya Manajer, Pusdalops, IC, atau Tim SKPDB yang berwenang.
     */
    fun attachUploadedSetdaSk(
        downloadUrl: String,
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<IncidentCommandRecord> {
        if (!isValidOfficerTier(officerRole)) {
            return Result.failure(
                SecurityException("Akses Ditolak: Hanya petugas resmi BPBD yang berwenang mengunggah SK Resmi Setda.")
            )
        }
        if (!UserRole.canEditIncidentCommanderAndSk(officerRole)) {
            return Result.failure(
                SecurityException(
                    "ATURAN MUTLAK RBAC: Pengunggahan berkas SK Resmi Setda hanya dapat dilakukan oleh Manajer, pemegang akun Pusdalops, IC, atau Tim SKPDB."
                )
            )
        }

        val cleanUrl = downloadUrl.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true) || cleanUrl.length > 2048) {
            return Result.failure(
                IllegalArgumentException("Tautan berkas SK Resmi Setda tidak valid (wajib menggunakan HTTPS).")
            )
        }
        val cleanFileName = fileName
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .trim()
            .take(160)
        if (cleanFileName.isBlank()) {
            return Result.failure(
                IllegalArgumentException("Nama berkas SK Resmi Setda tidak boleh kosong.")
            )
        }
        val cleanMime = mimeType.trim().lowercase(Locale.ROOT)
        if (cleanMime !in IncidentCommandRecord.ALLOWED_SETDA_SK_MIME_TYPES) {
            return Result.failure(
                IllegalArgumentException("Format berkas ($cleanMime) tidak didukung. Gunakan PDF atau gambar (JPG/PNG/WEBP).")
            )
        }
        if (sizeBytes <= 0L || sizeBytes > IncidentCommandRecord.MAX_SETDA_SK_SIZE_BYTES) {
            return Result.failure(
                IllegalArgumentException("Ukuran berkas SK Resmi Setda tidak valid (wajib 1 byte s.d. 5 MB).")
            )
        }

        val now = System.currentTimeMillis()
        val uploaderLabel = officerName.trim().ifBlank { "Petugas BPBD" }.take(150)
        val current = _incidentCommand.value
        val updated = current.copy(
            skSkpdbSource = IncidentCommandRecord.SK_SOURCE_SETDA,
            uploadedSkSetdaUrl = cleanUrl,
            uploadedSkSetdaFileName = cleanFileName,
            uploadedSkSetdaMimeType = cleanMime,
            uploadedSkSetdaSizeBytes = sizeBytes,
            uploadedSkSetdaUploadedBy = uploaderLabel,
            uploadedSkSetdaUploadedAt = now,
            updatedByName = uploaderLabel,
            updatedByNip = officerNip.trim(),
            updatedByRole = officerRole.trim().ifBlank { "Manajer Pusdalops-PB" },
            updatedAt = now
        )
        _incidentCommand.value = updated
        persistLocalCommand(updated)
        syncToFirestoreAsync(updated)
        return Result.success(updated)
    }

    /**
     * Menghapus tautan berkas SK Resmi Setda yang diunggah dan mengembalikan mode aktif ke Generate Sistem.
     *
     * ATURAN MUTLAK RBAC: Hanya Manajer, Pusdalops, IC, atau Tim SKPDB yang berwenang.
     */
    fun clearUploadedSetdaSk(
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<IncidentCommandRecord> {
        if (!isValidOfficerTier(officerRole)) {
            return Result.failure(
                SecurityException("Akses Ditolak: Hanya petugas resmi BPBD yang berwenang mengelola SK Resmi Setda.")
            )
        }
        if (!UserRole.canEditIncidentCommanderAndSk(officerRole)) {
            return Result.failure(
                SecurityException(
                    "ATURAN MUTLAK RBAC: Penghapusan berkas SK Resmi Setda hanya dapat dilakukan oleh Manajer, pemegang akun Pusdalops, IC, atau Tim SKPDB."
                )
            )
        }

        val now = System.currentTimeMillis()
        val current = _incidentCommand.value
        val updated = current.copy(
            skSkpdbSource = IncidentCommandRecord.SK_SOURCE_SYSTEM,
            uploadedSkSetdaUrl = "",
            uploadedSkSetdaFileName = "",
            uploadedSkSetdaMimeType = "",
            uploadedSkSetdaSizeBytes = 0L,
            uploadedSkSetdaUploadedBy = "",
            uploadedSkSetdaUploadedAt = 0L,
            updatedByName = officerName.trim().ifBlank { "Petugas BPBD" }.take(150),
            updatedByNip = officerNip.trim(),
            updatedByRole = officerRole.trim().ifBlank { "Manajer Pusdalops-PB" },
            updatedAt = now
        )
        _incidentCommand.value = updated
        persistLocalCommand(updated)
        syncToFirestoreAsync(updated)
        return Result.success(updated)
    }

    /**
     * Menyimpan pembaruan lengkap dokumen `incident_commands` ke Firestore dengan penegakan RBAC & SKPDB mutlak.
     */
    fun saveFullIncidentCommand(
        draft: IncidentCommandRecord,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<IncidentCommandRecord> {
        if (!isValidOfficerTier(officerRole)) {
            return Result.failure(SecurityException("Akses Ditolak: Hanya petugas resmi BPBD yang berwenang."))
        }
        val current = _incidentCommand.value
        val canEditIc = UserRole.canEditIncidentCommanderAndSk(officerRole)

        val icChanged = draft.icName.trim() != current.icName.trim() ||
            draft.icTitleAgency.trim() != current.icTitleAgency.trim() ||
            draft.skNumber.trim() != current.skNumber.trim() ||
            draft.skDate.trim() != current.skDate.trim()

        val statusChanged = !draft.status.trim().equals(current.status.trim(), ignoreCase = true)
        val skSkpdbChanged = draft.skSkpdbNumber.trim() != current.skSkpdbNumber.trim() ||
            draft.skpdbActivatedAt.trim() != current.skpdbActivatedAt.trim() ||
            draft.skSkpdbActiveDurationDays != current.skSkpdbActiveDurationDays

        if ((icChanged || statusChanged || skSkpdbChanged) && !canEditIc) {
            return Result.failure(
                SecurityException(
                    "ATURAN MUTLAK RBAC: Perubahan Status Darurat, Data IC, Nomor SK IC, atau SK Aktivasi SKPDB hanya dapat dilakukan oleh Manajer, Pusdalops, IC, atau Tim SKPDB."
                )
            )
        }

        val cleanStatus = if (draft.status in IncidentCommandRecord.VALID_STATUSES) {
            draft.status
        } else {
            return Result.failure(IllegalArgumentException("Status bencana '${draft.status}' tidak valid."))
        }

        val finalRecord = draft.copy(
            id = draft.id.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID },
            incidentName = draft.incidentName.trim(),
            location = draft.location.trim(),
            status = cleanStatus,
            icName = if (canEditIc) IncidentCommandRecord.normalizeLegacyBupatiIcName(draft.icName) else current.icName,
            icTitleAgency = if (canEditIc) draft.icTitleAgency.trim() else current.icTitleAgency,
            skNumber = if (canEditIc) draft.skNumber.trim() else current.skNumber,
            skDate = if (canEditIc) draft.skDate.trim() else current.skDate,
            skSkpdbNumber = if (canEditIc) draft.skSkpdbNumber.trim() else current.skSkpdbNumber,
            skpdbActivatedAt = if (canEditIc) draft.skpdbActivatedAt.trim() else current.skpdbActivatedAt,
            skSkpdbActiveDurationDays = if (canEditIc) draft.skSkpdbActiveDurationDays else current.skSkpdbActiveDurationDays,
            // Pertahankan lampiran SK Resmi Setda yang telah diunggah agar tidak terhapus saat menyimpan perubahan form lain
            skSkpdbSource = current.skSkpdbSource,
            uploadedSkSetdaUrl = current.uploadedSkSetdaUrl,
            uploadedSkSetdaFileName = current.uploadedSkSetdaFileName,
            uploadedSkSetdaMimeType = current.uploadedSkSetdaMimeType,
            uploadedSkSetdaSizeBytes = current.uploadedSkSetdaSizeBytes,
            uploadedSkSetdaUploadedBy = current.uploadedSkSetdaUploadedBy,
            uploadedSkSetdaUploadedAt = current.uploadedSkSetdaUploadedAt,
            updatedByName = officerName.trim().ifBlank { "Petugas Pusdalops" },
            updatedByNip = officerNip.trim(),
            updatedByRole = officerRole.trim().ifBlank { "Operator Pusdalops-PB" },
            updatedAt = System.currentTimeMillis()
        )

        if (cleanStatus == IncidentCommandRecord.STATUS_TANGGAP_DARURAT) {
            val validation = finalRecord.validateMandatorySkpdbRules(_officersDirectory.value)
            if (!validation.isCompliant) {
                return Result.failure(
                    IllegalStateException(
                        "ATURAN MUTLAK TANGGAP DARURAT: Data tidak dapat disimpan karena ${validation.violations.first()}"
                    )
                )
            }
        }

        _incidentCommand.value = finalRecord
        persistLocalCommand(finalRecord)
        syncToFirestoreAsync(finalRecord)
        return Result.success(finalRecord)
    }

    /**
     * Menambahkan instruksi baru ke Timeline Instruksi Incident Commander (IC) dan menyinkronkan ke `incident_commands`.
     *
     * ATURAN MUTLAK:
     * 1. Non-petugas ditolak.
     * 2. Siaran prioritas `"MANDAT IC"` hanya dapat dikirim oleh pejabat Komando (`canEditIncidentCommanderAndSk` atau Tier 1/2).
     * 3. IC & Nomor SK aktif wajib sudah ditetapkan sebelum menyiarkan instruksi komando.
     */
    fun addIcInstruction(
        instructionText: String,
        priority: String = "KOMANDO UTAMA",
        casualtiesSummary: String? = null,
        volunteersSummary: String? = null,
        logisticsSummary: String? = null,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<IcInstructionEntry> {
        if (!isValidOfficerTier(officerRole)) {
            return Result.failure(
                SecurityException("Akses Ditolak: Hanya petugas resmi BPBD yang dapat mencatat instruksi komando.")
            )
        }
        val cleanPriority = priority.trim().ifBlank { "MANDAT IC" }
        val isMandatIc = cleanPriority.equals("MANDAT IC", ignoreCase = true) ||
            cleanPriority.equals("KOMANDO UTAMA", ignoreCase = true)
        if (isMandatIc &&
            !UserRole.canEditIncidentCommanderAndSk(officerRole) &&
            UserRole.fromRoleString(officerRole) == UserRole.OPERATOR_LAPANGAN
        ) {
            return Result.failure(
                SecurityException(
                    "ATURAN MUTLAK KOMANDO: Siaran prioritas 'MANDAT IC' hanya berhak diterbitkan oleh IC, Tim SKPDB, Pusdalops, atau Pejabat Tier 1/2."
                )
            )
        }

        val cleanText = instructionText.trim()
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Isi instruksi Incident Commander tidak boleh kosong."))
        }
        val current = _incidentCommand.value
        if (current.icName.isBlank() || current.icName.equals("Belum Ditunjuk", ignoreCase = true) ||
            current.skNumber.isBlank() || current.skNumber == "-"
        ) {
            return Result.failure(
                IllegalStateException("ATURAN MUTLAK SKPDB: Tetapkan Incident Commander (IC) & Nomor SK Penunjukan terlebih dahulu sebelum menyiarkan instruksi.")
            )
        }
        val nowMs = System.currentTimeMillis()
        val nowWib = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale("id", "ID")).format(Date(nowMs))
        val newEntry = IcInstructionEntry(
            id = "IC-INS-$nowMs",
            timestampWib = nowWib,
            icName = current.icName,
            icTitleAgency = current.icTitleAgency,
            instructionText = cleanText,
            priority = cleanPriority
        )
        val updatedList = (listOf(newEntry) + current.icInstructions).take(60)
        val updatedRecord = current.copy(
            casualtiesSummary = casualtiesSummary?.trim()?.ifBlank { current.casualtiesSummary } ?: current.casualtiesSummary,
            volunteersSummary = volunteersSummary?.trim()?.ifBlank { current.volunteersSummary } ?: current.volunteersSummary,
            logisticsSummary = logisticsSummary?.trim()?.ifBlank { current.logisticsSummary } ?: current.logisticsSummary,
            icInstructions = updatedList,
            updatedByName = officerName.trim().ifBlank { "Petugas Pusdalops" },
            updatedByNip = officerNip.trim(),
            updatedByRole = officerRole.trim().ifBlank { "Operator Pusdalops-PB" },
            updatedAt = nowMs
        )
        _incidentCommand.value = updatedRecord
        persistLocalCommand(updatedRecord)
        try {
            com.example.util.IcCommandNotificationHelper.postPrimaryIcCommandNotification(
                context = appContext,
                commandRecord = updatedRecord,
                entry = newEntry,
                forceAlert = true
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Notifikasi primer IC gagal diposting saat siaran: ${t.message}")
        }
        syncToFirestoreAsync(updatedRecord)
        return Result.success(newEntry)
    }

    private fun dispatchPrimaryNotificationIfIncoming(record: IncidentCommandRecord) {
        try {
            val isOfficerDevice = com.example.data.sync.OfficerPushNotificationHelper.isDeviceLoggedInAsOfficer(appContext) ||
                OfficerAuthManager(appContext).isOfficerLoggedIn()
            if (!isOfficerDevice) return

            val allNonSeedIds = record.icInstructions
                .map { it.id }
                .filter { !com.example.util.IcCommandNotificationHelper.isSeededDefaultId(it) }

            if (!com.example.util.IcCommandNotificationHelper.isBaselineInitialized(appContext)) {
                val olderIds = record.icInstructions
                    .filter { !com.example.util.IcCommandNotificationHelper.isFreshInstruction(it) }
                    .map { it.id }
                com.example.util.IcCommandNotificationHelper.markBaselineInitialized(appContext, olderIds)
            }

            val unseenEntry = record.icInstructions.firstOrNull { entry ->
                !com.example.util.IcCommandNotificationHelper.isSeededDefaultId(entry.id) &&
                    !com.example.util.IcCommandNotificationHelper.hasNotifiedInstruction(appContext, entry.id) &&
                    (allNonSeedIds.size == 1 || com.example.util.IcCommandNotificationHelper.isFreshInstruction(entry) || entry == record.icInstructions.firstOrNull())
            }
            if (unseenEntry != null) {
                com.example.util.IcCommandNotificationHelper.postPrimaryIcCommandNotification(
                    context = appContext,
                    commandRecord = record,
                    entry = unseenEntry,
                    forceAlert = false
                )
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Evaluasi notifikasi primer IC listener dilewati: ${t.message}")
        }
    }

    /**
     * Menyinkronkan Papan Status (Ringkasan Korban, Relawan, Logistik) dari temuan Kaji Cepat TRC & Posko.
     */
    fun refreshStatusBoardSummaries(
        casualtiesSummary: String,
        volunteersSummary: String,
        logisticsSummary: String
    ) {
        val current = _incidentCommand.value
        if (current.casualtiesSummary == casualtiesSummary &&
            current.volunteersSummary == volunteersSummary &&
            current.logisticsSummary == logisticsSummary
        ) {
            return
        }
        val updated = current.copy(
            casualtiesSummary = casualtiesSummary,
            volunteersSummary = volunteersSummary,
            logisticsSummary = logisticsSummary
        )
        _incidentCommand.value = updated
        persistLocalCommand(updated)
    }

    private fun syncToFirestoreAsync(record: IncidentCommandRecord) {
        if (OfficerAuthManager.isDemoSessionActive(appContext) ||
            com.example.training.SandboxTrainingManager.isSandboxModeActive()
        ) {
            _lastCloudSyncStatus.value = "Mode Demo/Sandbox — Perubahan hanya simulasi lokal (Cloud terlindungi)"
            return
        }
        ioScope.launch {
            try {
                val db = FirestoreHelper.getFirestoreOrThrow(appContext).getOrNull()
                if (db == null) {
                    _lastCloudSyncStatus.value = "Tersimpan di cache lokal (Offline-First)"
                    return@launch
                }
                val docId = record.id.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID }
                db.collection(IncidentCommandRecord.COLLECTION_INCIDENT_COMMANDS)
                    .document(docId)
                    .setMergeWithVersion(record.toFirestoreMap())
                    .addOnSuccessListener {
                        val timeStr = SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(Date())
                        _lastCloudSyncStatus.value = "Tersimpan di Firestore incident_commands ($timeStr WIB)"
                    }
                    .addOnFailureListener { err ->
                        Log.w(TAG, "Gagal sinkronisasi incident_commands ke Firestore: ${err.message}")
                        _lastCloudSyncStatus.value = "Tersimpan lokal (menunggu jaringan Firestore)"
                    }
            } catch (e: Exception) {
                Log.w(TAG, "Firestore belum aktif, tersimpan di cache lokal: ${e.message}")
                _lastCloudSyncStatus.value = "Tersimpan di cache lokal (Offline-First)"
            }
        }
    }

    private fun sortDirectoryWithSkpdbPriority(list: List<IcsOfficerOption>): List<IcsOfficerOption> {
        return list.sortedWith(
            compareBy<IcsOfficerOption>(
                {
                    when {
                        it.isIcAssigned -> 0
                        it.isSkpdbAssigned -> 1
                        else -> 2
                    }
                },
                { OfficerRoles.getRoleRank(it.roleTitle) },
                { it.fullName }
            )
        )
    }

    private fun loadLocalOfficersDirectory(): List<IcsOfficerOption> {
        val mapByNip = linkedMapOf<String, IcsOfficerOption>()
        val authManager = runCatching { OfficerAuthManager(appContext) }.getOrNull()

        // 1. Muat baseline ASN resmi BPBD Kab. Mukomuko
        OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.forEach { asn ->
            val nip = asn.nip.trim()
            if (authManager?.isNipDeleted(nip) == true) return@forEach
            val key = nip.ifBlank { asn.name.lowercase(Locale.ROOT) }
            mapByNip[key] = IcsOfficerOption(
                nip = nip,
                fullName = asn.name.trim(),
                roleTitle = asn.role.trim(),
                unit = asn.unit.trim()
            )
        }

        // 2. Timpa dengan penugasan hidup dari Direktori Personil (mis. IC / SKPDB Tanggap Darurat)
        try {
            val authRoster = authManager?.getOfficerRoster().orEmpty()
            authRoster.forEach { profile ->
                val nip = profile.nip.trim()
                val fullName = profile.fullName.trim()
                if (fullName.isBlank() || IncidentCommandRecord.isDummyNipOrName(nip, fullName)) return@forEach
                val matchedOfficial = OfficialAsnBpbdPersonnel.findByNipOrName(nip.ifBlank { fullName })
                val canonicalNip = matchedOfficial?.nip ?: nip
                val canonicalName = matchedOfficial?.name ?: fullName
                val liveRole = profile.role.trim().ifBlank { matchedOfficial?.role ?: "Personil BPBD" }
                val liveUnit = profile.unit.trim().ifBlank { matchedOfficial?.unit ?: "BPBD Kab. Mukomuko" }
                val key = canonicalNip.ifBlank { canonicalName.lowercase(Locale.ROOT) }
                mapByNip[key] = IcsOfficerOption(
                    nip = canonicalNip,
                    fullName = canonicalName,
                    roleTitle = liveRole,
                    unit = liveUnit
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Fallback loading OfficialAsnBpbdPersonnel for officers directory: ${e.message}")
        }
        return sortDirectoryWithSkpdbPriority(mapByNip.values.toList())
    }

    private fun mergeOfficersFromCloudAndLocal(cloudProfiles: List<OfficerProfile>): List<IcsOfficerOption> {
        val mapByNip = linkedMapOf<String, IcsOfficerOption>()
        loadLocalOfficersDirectory().forEach { local ->
            val key = local.nip.ifBlank { local.fullName.lowercase(Locale.ROOT) }
            mapByNip[key] = local
        }
        cloudProfiles.forEach { profile ->
            val fullName = profile.fullName.trim()
            val nip = profile.nip.trim()
            if (fullName.isBlank() || IncidentCommandRecord.isDummyNipOrName(nip, fullName)) return@forEach
            val matchedOfficial = OfficialAsnBpbdPersonnel.findByNipOrName(nip.ifBlank { fullName })
            val canonicalNip = matchedOfficial?.nip ?: nip
            val canonicalName = matchedOfficial?.name ?: fullName
            val liveRole = profile.role.trim().ifBlank { matchedOfficial?.role ?: "Personil BPBD" }
            val liveUnit = profile.unit.trim().ifBlank { matchedOfficial?.unit ?: "BPBD Kab. Mukomuko" }
            val key = canonicalNip.ifBlank { canonicalName.lowercase(Locale.ROOT) }
            // Prioritaskan role emergency command (IC/SKPDB) jika cloud/lokal salah satunya sudah di-assign
            val existing = mapByNip[key]
            val finalRole = when {
                existing != null && (OfficerRoles.isIcRole(existing.roleTitle) || OfficerRoles.isSkpdbRole(existing.roleTitle)) ->
                    if (OfficerRoles.isIcRole(liveRole) || OfficerRoles.isSkpdbRole(liveRole)) liveRole else existing.roleTitle
                else -> liveRole
            }
            mapByNip[key] = IcsOfficerOption(
                nip = canonicalNip,
                fullName = canonicalName,
                roleTitle = finalRole,
                unit = liveUnit
            )
        }
        return sortDirectoryWithSkpdbPriority(mapByNip.values.toList())
    }

    private fun parseFromFirestoreMap(docId: String, map: Map<String, Any>): IncidentCommandRecord {
        val rawInstructions = map["icInstructions"] as? List<*>
        val parsedInstructions = rawInstructions?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val text = (m["instructionText"] as? String)?.trim().orEmpty()
            if (text.isBlank()) return@mapNotNull null
            IcInstructionEntry(
                id = (m["id"] as? String).orEmpty().ifBlank { "IC-INS" },
                timestampWib = (m["timestampWib"] as? String).orEmpty(),
                icName = IncidentCommandRecord.normalizeLegacyBupatiIcName((m["icName"] as? String).orEmpty()),
                icTitleAgency = (m["icTitleAgency"] as? String).orEmpty(),
                instructionText = text,
                priority = (m["priority"] as? String).orEmpty().ifBlank { "KOMANDO UTAMA" }
            )
        }?.takeIf { it.isNotEmpty() } ?: IncidentCommandRecord.defaultInitialInstructions()

        val statusRaw = (map["status"] as? String)?.trim().orEmpty()
        val validStatus = if (statusRaw in IncidentCommandRecord.VALID_STATUSES) {
            statusRaw
        } else {
            IncidentCommandRecord.STATUS_TANGGAP_DARURAT
        }

        return IncidentCommandRecord(
            id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: docId,
            incidentName = (map["incidentName"] as? String).orEmpty().ifBlank { "Penanganan Darurat Bencana Kab. Mukomuko" },
            location = (map["location"] as? String).orEmpty().ifBlank { "Kabupaten Mukomuko" },
            status = validStatus,
            icName = IncidentCommandRecord.normalizeLegacyBupatiIcName((map["icName"] as? String).orEmpty()),
            icTitleAgency = (map["icTitleAgency"] as? String).orEmpty().ifBlank { "Bupati Mukomuko / Incident Commander (IC)" },
            skNumber = com.example.model.OfficialDocumentNumbering.normalizeLegacyIcSkNumber(
                (map["skNumber"] as? String).orEmpty()
            ),
            skDate = (map["skDate"] as? String).orEmpty().ifBlank { "2026-11-29" },
            sectionOperationsOfficer = IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                (map["sectionOperationsOfficer"] as? String).orEmpty(),
                IncidentCommandRecord.DEFAULT_SECTION_OPERATIONS_OFFICER
            ),
            sectionPlanningOfficer = IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                (map["sectionPlanningOfficer"] as? String).orEmpty(),
                IncidentCommandRecord.DEFAULT_SECTION_PLANNING_OFFICER
            ),
            sectionLogisticsOfficer = IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                (map["sectionLogisticsOfficer"] as? String).orEmpty(),
                IncidentCommandRecord.DEFAULT_SECTION_LOGISTICS_OFFICER
            ),
            sectionAdminOfficer = IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                (map["sectionAdminOfficer"] as? String).orEmpty(),
                IncidentCommandRecord.DEFAULT_SECTION_ADMIN_OFFICER
            ),
            poskoUtamaName = (map["poskoUtamaName"] as? String).orEmpty().ifBlank {
                IncidentCommandRecord.DEFAULT_POSKO_UTAMA_NAME
            },
            poskoUtamaLocation = (map["poskoUtamaLocation"] as? String).orEmpty().ifBlank {
                IncidentCommandRecord.DEFAULT_POSKO_UTAMA_LOCATION
            },
            poskoLapanganSummary = (map["poskoLapanganSummary"] as? String).orEmpty().ifBlank {
                IncidentCommandRecord.DEFAULT_POSKO_LAPANGAN_SUMMARY
            },
            deputyCommander = (map["deputyCommander"] as? String).orEmpty().ifBlank {
                IncidentCommandRecord.DEFAULT_DEPUTY_COMMANDER
            },
            commandStaffSafety = (map["commandStaffSafety"] as? String).orEmpty().ifBlank {
                IncidentCommandRecord.DEFAULT_STAFF_SAFETY
            },
            commandStaffHumas = (map["commandStaffHumas"] as? String).orEmpty().ifBlank {
                IncidentCommandRecord.DEFAULT_STAFF_HUMAS
            },
            commandStaffLiaison = (map["commandStaffLiaison"] as? String).orEmpty().ifBlank {
                IncidentCommandRecord.DEFAULT_STAFF_LIAISON
            },
            skSkpdbNumber = IncidentCommandRecord.normalizeLegacySkSkpdbNumber(
                (map["skSkpdbNumber"] as? String).orEmpty()
            ),
            skpdbActivatedAt = (map["skpdbActivatedAt"] as? String).orEmpty().ifBlank {
                (map["skDate"] as? String).orEmpty().ifBlank { "2026-11-29" }
            },
            skSkpdbActiveDurationDays = ((map["skSkpdbActiveDurationDays"] as? Number)?.toInt() ?: 14).coerceIn(1, 365),
            skSkpdbSource = (map["skSkpdbSource"] as? String)?.trim().orEmpty().let {
                if (it in IncidentCommandRecord.VALID_SK_SOURCES) it else IncidentCommandRecord.SK_SOURCE_SYSTEM
            },
            uploadedSkSetdaUrl = (map["uploadedSkSetdaUrl"] as? String)?.trim().orEmpty().let {
                if (it.startsWith("https://", ignoreCase = true)) it.take(2048) else ""
            },
            uploadedSkSetdaFileName = (map["uploadedSkSetdaFileName"] as? String)?.trim().orEmpty().take(160),
            uploadedSkSetdaMimeType = (map["uploadedSkSetdaMimeType"] as? String)?.trim()?.lowercase(Locale.ROOT).orEmpty().let {
                if (it in IncidentCommandRecord.ALLOWED_SETDA_SK_MIME_TYPES) it else ""
            },
            uploadedSkSetdaSizeBytes = ((map["uploadedSkSetdaSizeBytes"] as? Number)?.toLong() ?: 0L)
                .coerceIn(0L, IncidentCommandRecord.MAX_SETDA_SK_SIZE_BYTES),
            uploadedSkSetdaUploadedBy = (map["uploadedSkSetdaUploadedBy"] as? String)?.trim().orEmpty().take(150),
            uploadedSkSetdaUploadedAt = ((map["uploadedSkSetdaUploadedAt"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
            casualtiesSummary = (map["casualtiesSummary"] as? String).orEmpty(),
            volunteersSummary = (map["volunteersSummary"] as? String).orEmpty(),
            logisticsSummary = (map["logisticsSummary"] as? String).orEmpty(),
            icInstructions = parsedInstructions,
            updatedByName = (map["updatedByName"] as? String).orEmpty(),
            updatedByNip = (map["updatedByNip"] as? String).orEmpty(),
            updatedByRole = (map["updatedByRole"] as? String).orEmpty(),
            updatedAt = (map["updatedAt"] as? Number)?.toLong() ?: 0L
        )
    }

    private fun persistLocalCommand(record: IncidentCommandRecord) {
        try {
            val arr = JSONArray()
            record.icInstructions.forEach { entry ->
                arr.put(
                    JSONObject()
                        .put("id", entry.id)
                        .put("timestampWib", entry.timestampWib)
                        .put("icName", entry.icName)
                        .put("icTitleAgency", entry.icTitleAgency)
                        .put("instructionText", entry.instructionText)
                        .put("priority", entry.priority)
                )
            }
            val obj = JSONObject()
                .put("id", record.id)
                .put("incidentName", record.incidentName)
                .put("location", record.location)
                .put("status", record.status)
                .put("icName", record.icName)
                .put("icTitleAgency", record.icTitleAgency)
                .put("skNumber", record.skNumber)
                .put("skDate", record.skDate)
                .put("sectionOperationsOfficer", record.sectionOperationsOfficer)
                .put("sectionPlanningOfficer", record.sectionPlanningOfficer)
                .put("sectionLogisticsOfficer", record.sectionLogisticsOfficer)
                .put("sectionAdminOfficer", record.sectionAdminOfficer)
                .put("poskoUtamaName", record.poskoUtamaName)
                .put("poskoUtamaLocation", record.poskoUtamaLocation)
                .put("poskoLapanganSummary", record.poskoLapanganSummary)
                .put("deputyCommander", record.deputyCommander)
                .put("commandStaffSafety", record.commandStaffSafety)
                .put("commandStaffHumas", record.commandStaffHumas)
                .put("commandStaffLiaison", record.commandStaffLiaison)
                .put("skSkpdbNumber", record.skSkpdbNumber)
                .put("skpdbActivatedAt", record.skpdbActivatedAt)
                .put("skSkpdbActiveDurationDays", record.skSkpdbActiveDurationDays)
                .put("skSkpdbSource", record.skSkpdbSource)
                .put("uploadedSkSetdaUrl", record.uploadedSkSetdaUrl)
                .put("uploadedSkSetdaFileName", record.uploadedSkSetdaFileName)
                .put("uploadedSkSetdaMimeType", record.uploadedSkSetdaMimeType)
                .put("uploadedSkSetdaSizeBytes", record.uploadedSkSetdaSizeBytes)
                .put("uploadedSkSetdaUploadedBy", record.uploadedSkSetdaUploadedBy)
                .put("uploadedSkSetdaUploadedAt", record.uploadedSkSetdaUploadedAt)
                .put("casualtiesSummary", record.casualtiesSummary)
                .put("volunteersSummary", record.volunteersSummary)
                .put("logisticsSummary", record.logisticsSummary)
                .put("icInstructions", arr)
                .put("updatedByName", record.updatedByName)
                .put("updatedByNip", record.updatedByNip)
                .put("updatedByRole", record.updatedByRole)
                .put("updatedAt", record.updatedAt)

            prefs.edit().putString(KEY_INCIDENT_COMMAND_JSON, obj.toString()).apply()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to persist local IncidentCommandRecord: ${e.message}")
        }
    }

    private fun loadLocalCommand(): IncidentCommandRecord {
        val raw = prefs.getString(KEY_INCIDENT_COMMAND_JSON, null) ?: return IncidentCommandRecord()
        return try {
            val obj = JSONObject(raw)
            val hadLegacyName = IncidentCommandRecord.hasLegacyBupatiNameFormat(raw) ||
                IncidentCommandRecord.hasLegacyDummySectionOfficer(obj.optString("sectionOperationsOfficer")) ||
                IncidentCommandRecord.hasLegacyDummySectionOfficer(obj.optString("sectionPlanningOfficer")) ||
                IncidentCommandRecord.hasLegacyDummySectionOfficer(obj.optString("sectionLogisticsOfficer")) ||
                IncidentCommandRecord.hasLegacyDummySectionOfficer(obj.optString("sectionAdminOfficer"))
            val arr = obj.optJSONArray("icInstructions")
            val instructions = mutableListOf<IcInstructionEntry>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val text = item.optString("instructionText").trim()
                    if (text.isNotBlank()) {
                        instructions.add(
                            IcInstructionEntry(
                                id = item.optString("id", "IC-INS-$i"),
                                timestampWib = item.optString("timestampWib", ""),
                                icName = IncidentCommandRecord.normalizeLegacyBupatiIcName(item.optString("icName", "")),
                                icTitleAgency = item.optString("icTitleAgency", ""),
                                instructionText = text,
                                priority = item.optString("priority", "KOMANDO UTAMA")
                            )
                        )
                    }
                }
            }
            val d = IncidentCommandRecord()
            val loaded = IncidentCommandRecord(
                id = obj.optString("id", d.id),
                incidentName = obj.optString("incidentName", d.incidentName),
                location = obj.optString("location", d.location),
                status = obj.optString("status", d.status).let {
                    if (it in IncidentCommandRecord.VALID_STATUSES) it else d.status
                },
                icName = IncidentCommandRecord.normalizeLegacyBupatiIcName(obj.optString("icName", d.icName)),
                icTitleAgency = obj.optString("icTitleAgency", d.icTitleAgency),
                skNumber = com.example.model.OfficialDocumentNumbering.normalizeLegacyIcSkNumber(
                    obj.optString("skNumber", d.skNumber)
                ),
                skDate = obj.optString("skDate", d.skDate),
                sectionOperationsOfficer = IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                    obj.optString("sectionOperationsOfficer", d.sectionOperationsOfficer),
                    IncidentCommandRecord.DEFAULT_SECTION_OPERATIONS_OFFICER
                ),
                sectionPlanningOfficer = IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                    obj.optString("sectionPlanningOfficer", d.sectionPlanningOfficer),
                    IncidentCommandRecord.DEFAULT_SECTION_PLANNING_OFFICER
                ),
                sectionLogisticsOfficer = IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                    obj.optString("sectionLogisticsOfficer", d.sectionLogisticsOfficer),
                    IncidentCommandRecord.DEFAULT_SECTION_LOGISTICS_OFFICER
                ),
                sectionAdminOfficer = IncidentCommandRecord.normalizeSectionOfficerToRealCredential(
                    obj.optString("sectionAdminOfficer", d.sectionAdminOfficer),
                    IncidentCommandRecord.DEFAULT_SECTION_ADMIN_OFFICER
                ),
                poskoUtamaName = obj.optString("poskoUtamaName", d.poskoUtamaName).ifBlank { d.poskoUtamaName },
                poskoUtamaLocation = obj.optString("poskoUtamaLocation", d.poskoUtamaLocation).ifBlank { d.poskoUtamaLocation },
                poskoLapanganSummary = obj.optString("poskoLapanganSummary", d.poskoLapanganSummary).ifBlank { d.poskoLapanganSummary },
                deputyCommander = obj.optString("deputyCommander", d.deputyCommander).ifBlank { d.deputyCommander },
                commandStaffSafety = obj.optString("commandStaffSafety", d.commandStaffSafety).ifBlank { d.commandStaffSafety },
                commandStaffHumas = obj.optString("commandStaffHumas", d.commandStaffHumas).ifBlank { d.commandStaffHumas },
                commandStaffLiaison = obj.optString("commandStaffLiaison", d.commandStaffLiaison).ifBlank { d.commandStaffLiaison },
                skSkpdbNumber = IncidentCommandRecord.normalizeLegacySkSkpdbNumber(
                    obj.optString("skSkpdbNumber", d.skSkpdbNumber)
                ),
                skpdbActivatedAt = obj.optString("skpdbActivatedAt", d.skpdbActivatedAt).ifBlank { d.skpdbActivatedAt },
                skSkpdbActiveDurationDays = obj.optInt("skSkpdbActiveDurationDays", d.skSkpdbActiveDurationDays).coerceIn(1, 365),
                skSkpdbSource = obj.optString("skSkpdbSource", d.skSkpdbSource).let {
                    if (it in IncidentCommandRecord.VALID_SK_SOURCES) it else IncidentCommandRecord.SK_SOURCE_SYSTEM
                },
                uploadedSkSetdaUrl = obj.optString("uploadedSkSetdaUrl", d.uploadedSkSetdaUrl).trim().let {
                    if (it.startsWith("https://", ignoreCase = true)) it.take(2048) else ""
                },
                uploadedSkSetdaFileName = obj.optString("uploadedSkSetdaFileName", d.uploadedSkSetdaFileName).trim().take(160),
                uploadedSkSetdaMimeType = obj.optString("uploadedSkSetdaMimeType", d.uploadedSkSetdaMimeType).trim().lowercase(Locale.ROOT).let {
                    if (it in IncidentCommandRecord.ALLOWED_SETDA_SK_MIME_TYPES) it else ""
                },
                uploadedSkSetdaSizeBytes = obj.optLong("uploadedSkSetdaSizeBytes", d.uploadedSkSetdaSizeBytes)
                    .coerceIn(0L, IncidentCommandRecord.MAX_SETDA_SK_SIZE_BYTES),
                uploadedSkSetdaUploadedBy = obj.optString("uploadedSkSetdaUploadedBy", d.uploadedSkSetdaUploadedBy).trim().take(150),
                uploadedSkSetdaUploadedAt = obj.optLong("uploadedSkSetdaUploadedAt", d.uploadedSkSetdaUploadedAt).coerceAtLeast(0L),
                casualtiesSummary = obj.optString("casualtiesSummary", d.casualtiesSummary),
                volunteersSummary = obj.optString("volunteersSummary", d.volunteersSummary),
                logisticsSummary = obj.optString("logisticsSummary", d.logisticsSummary),
                icInstructions = instructions.ifEmpty { IncidentCommandRecord.defaultInitialInstructions() },
                updatedByName = obj.optString("updatedByName", d.updatedByName),
                updatedByNip = obj.optString("updatedByNip", d.updatedByNip),
                updatedByRole = obj.optString("updatedByRole", d.updatedByRole),
                updatedAt = obj.optLong("updatedAt", d.updatedAt)
            )
            if (hadLegacyName) {
                persistLocalCommand(loaded)
            }
            loaded
        } catch (_: Exception) {
            IncidentCommandRecord()
        }
    }

    companion object {
        private const val TAG = "IncidentCommandRepo"
        private const val PREFS_NAME = "bpbd_incident_command_ics_v1"
        private const val KEY_INCIDENT_COMMAND_JSON = "incident_command_active_json"

        @Volatile
        private var INSTANCE: IncidentCommandRepository? = null

        fun getInstance(context: Context): IncidentCommandRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: IncidentCommandRepository(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
