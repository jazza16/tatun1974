package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerProfile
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
    val dropdownDisplayLabel: String
        get() = if (nip.isNotBlank()) {
            "$fullName ($roleTitle • NIP. $nip)"
        } else {
            "$fullName ($roleTitle)"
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
    companion object {
        const val COLLECTION_INCIDENT_COMMANDS = "incident_commands"
        const val DEFAULT_COMMAND_DOC_ID = "ics_active_mukomuko"
        const val DEFAULT_BUPATI_IC_NAME = "H. Choirul Huda, S.H."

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

        fun normalizeLegacyBupatiIcName(rawName: String): String {
            val trimmed = rawName.trim()
            return if (trimmed.isBlank() || trimmed.contains("Sapuan", ignoreCase = true)) {
                DEFAULT_BUPATI_IC_NAME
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
        // Pastikan dokumen awal/migrasi dengan nama Bupati "H. Choirul Huda, S.H." langsung tersinkron ke Firestore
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
                                    val hadLegacyBupatiName = data.toString().contains("Sapuan", ignoreCase = true) ||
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

    /**
     * Memperbarui Bagian Header & Status Bencana (`incidentName`, `location`, `status`).
     */
    fun updateIncidentHeaderAndStatus(
        incidentName: String,
        location: String,
        status: String,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<IncidentCommandRecord> {
        val cleanStatus = if (status in IncidentCommandRecord.VALID_STATUSES) {
            status
        } else {
            IncidentCommandRecord.STATUS_TANGGAP_DARURAT
        }
        val updated = _incidentCommand.value.copy(
            incidentName = incidentName.trim().ifBlank { _incidentCommand.value.incidentName },
            location = location.trim().ifBlank { _incidentCommand.value.location },
            status = cleanStatus,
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
     * Memperbarui Bagian Penunjukan Incident Commander (IC) & Nomor/Tanggal SK Penunjukan.
     *
     * KETENTUAN HAK AKSES (RBAC):
     * Hanya user dengan role Manajer (atau pemegang akun Pusdalops) yang bisa mengedit data IC dan Nomor SK ini.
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
                    "Akses Ditolak: Hanya user dengan role Manajer atau pemegang akun Pusdalops yang berwenang mengedit data Incident Commander (IC) dan Nomor SK Penunjukan."
                )
            )
        }
        val cleanIcName = icName.trim()
        val cleanIcTitle = icTitleAgency.trim()
        val cleanSkNumber = skNumber.trim()
        val cleanSkDate = skDate.trim()

        if (cleanIcName.isBlank()) {
            return Result.failure(IllegalArgumentException("Nama Incident Commander (IC) wajib diisi."))
        }
        if (cleanIcTitle.isBlank()) {
            return Result.failure(IllegalArgumentException("Jabatan / Instansi Incident Commander (IC) wajib diisi."))
        }
        if (cleanSkNumber.isBlank()) {
            return Result.failure(IllegalArgumentException("Nomor SK Penunjukan IC wajib diisi sebagai dasar legalitas komando."))
        }
        if (cleanSkDate.isBlank()) {
            return Result.failure(IllegalArgumentException("Tanggal SK Penunjukan IC wajib dipilih."))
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
        val updated = _incidentCommand.value.copy(
            sectionOperationsOfficer = sectionOperationsOfficer.trim(),
            sectionPlanningOfficer = sectionPlanningOfficer.trim(),
            sectionLogisticsOfficer = sectionLogisticsOfficer.trim(),
            sectionAdminOfficer = sectionAdminOfficer.trim(),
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
     * Menyimpan pembaruan lengkap dokumen `incident_commands` ke Firestore dengan penegakan RBAC:
     * - Jika `UserRole.canEditIncidentCommanderAndSk(officerRole)` bernilai `true`, seluruh field termasuk
     *   IC dan Nomor/Tanggal SK disimpan.
     * - Jika `false` dan ada upaya mengubah `icName`, `icTitleAgency`, `skNumber`, atau `skDate`,
     *   maka ditolak dengan `SecurityException`.
     */
    fun saveFullIncidentCommand(
        draft: IncidentCommandRecord,
        officerName: String,
        officerNip: String,
        officerRole: String
    ): Result<IncidentCommandRecord> {
        val current = _incidentCommand.value
        val canEditIc = UserRole.canEditIncidentCommanderAndSk(officerRole)

        val icChanged = draft.icName.trim() != current.icName.trim() ||
            draft.icTitleAgency.trim() != current.icTitleAgency.trim() ||
            draft.skNumber.trim() != current.skNumber.trim() ||
            draft.skDate.trim() != current.skDate.trim()

        if (icChanged && !canEditIc) {
            return Result.failure(
                SecurityException(
                    "Akses Ditolak: Hanya user dengan role Manajer atau pemegang akun Pusdalops yang berwenang mengubah data Incident Commander (IC) dan Nomor SK Penunjukan."
                )
            )
        }

        val cleanStatus = if (draft.status in IncidentCommandRecord.VALID_STATUSES) {
            draft.status
        } else {
            IncidentCommandRecord.STATUS_TANGGAP_DARURAT
        }

        val finalRecord = draft.copy(
            id = draft.id.ifBlank { IncidentCommandRecord.DEFAULT_COMMAND_DOC_ID },
            incidentName = draft.incidentName.trim().ifBlank { current.incidentName },
            location = draft.location.trim().ifBlank { current.location },
            status = cleanStatus,
            icName = if (canEditIc) draft.icName.trim().ifBlank { current.icName } else current.icName,
            icTitleAgency = if (canEditIc) draft.icTitleAgency.trim().ifBlank { current.icTitleAgency } else current.icTitleAgency,
            skNumber = if (canEditIc) draft.skNumber.trim().ifBlank { current.skNumber } else current.skNumber,
            skDate = if (canEditIc) draft.skDate.trim().ifBlank { current.skDate } else current.skDate,
            updatedByName = officerName.trim().ifBlank { "Petugas Pusdalops" },
            updatedByNip = officerNip.trim(),
            updatedByRole = officerRole.trim().ifBlank { "Operator Pusdalops-PB" },
            updatedAt = System.currentTimeMillis()
        )

        _incidentCommand.value = finalRecord
        persistLocalCommand(finalRecord)
        syncToFirestoreAsync(finalRecord)
        return Result.success(finalRecord)
    }

    /**
     * Menambahkan instruksi baru ke Timeline Instruksi Incident Commander (IC) dan menyinkronkan ke `incident_commands`.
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
        val cleanText = instructionText.trim()
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Isi instruksi Incident Commander tidak boleh kosong."))
        }
        val current = _incidentCommand.value
        val nowMs = System.currentTimeMillis()
        val nowWib = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale("id", "ID")).format(Date(nowMs))
        val newEntry = IcInstructionEntry(
            id = "IC-INS-$nowMs",
            timestampWib = nowWib,
            icName = current.icName,
            icTitleAgency = current.icTitleAgency,
            instructionText = cleanText,
            priority = priority.trim().ifBlank { "KOMANDO UTAMA" }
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
                    .set(record.toFirestoreMap(), SetOptions.merge())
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

    private fun loadLocalOfficersDirectory(): List<IcsOfficerOption> {
        val mapByNip = linkedMapOf<String, IcsOfficerOption>()
        val authManager = runCatching { OfficerAuthManager(appContext) }.getOrNull()

        // Utamakan data kredensial riil personil ASN BPBD Kabupaten Mukomuko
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

        try {
            val authRoster = authManager?.getOfficerRoster().orEmpty()
            authRoster.forEach { profile ->
                val nip = profile.nip.trim()
                val fullName = profile.fullName.trim()
                if (fullName.isBlank() || IncidentCommandRecord.isDummyNipOrName(nip, fullName)) return@forEach
                val matchedOfficial = OfficialAsnBpbdPersonnel.findByNipOrName(nip.ifBlank { fullName })
                val canonicalNip = matchedOfficial?.nip ?: nip
                val canonicalName = matchedOfficial?.name ?: fullName
                val canonicalRole = matchedOfficial?.role ?: profile.role.trim().ifBlank { "Personil BPBD" }
                val canonicalUnit = matchedOfficial?.unit ?: profile.unit.trim().ifBlank { "BPBD Kab. Mukomuko" }
                val key = canonicalNip.ifBlank { canonicalName.lowercase(Locale.ROOT) }
                if (!mapByNip.containsKey(key)) {
                    mapByNip[key] = IcsOfficerOption(
                        nip = canonicalNip,
                        fullName = canonicalName,
                        roleTitle = canonicalRole,
                        unit = canonicalUnit
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Fallback loading OfficialAsnBpbdPersonnel for officers directory: ${e.message}")
        }
        return mapByNip.values.toList()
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
            val canonicalRole = matchedOfficial?.role ?: profile.role.trim().ifBlank { "Personil BPBD" }
            val canonicalUnit = matchedOfficial?.unit ?: profile.unit.trim().ifBlank { "BPBD Kab. Mukomuko" }
            val key = canonicalNip.ifBlank { canonicalName.lowercase(Locale.ROOT) }
            if (!mapByNip.containsKey(key)) {
                mapByNip[key] = IcsOfficerOption(
                    nip = canonicalNip,
                    fullName = canonicalName,
                    roleTitle = canonicalRole,
                    unit = canonicalUnit
                )
            }
        }
        return mapByNip.values.toList()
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
            val hadLegacyName = raw.contains("Sapuan", ignoreCase = true) ||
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
