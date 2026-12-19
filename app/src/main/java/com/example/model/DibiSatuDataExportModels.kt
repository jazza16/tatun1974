package com.example.model

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class DibiExportFormat(val code: String, val label: String, val extension: String, val mimeType: String) {
    JSON_SATUDATA("JSON_SATUDATA", "JSON Satu Data", "json", "application/json"),
    CSV_EXCEL_DIBI("CSV_EXCEL_DIBI", "CSV / Excel DIBI", "csv", "text/csv"),
    XML_DIBI_BNPB("XML_DIBI_BNPB", "XML DIBI BNPB", "xml", "application/xml");

    companion object {
        fun fromCode(code: String?): DibiExportFormat =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: JSON_SATUDATA
    }
}

enum class DibiHazardCode(val code: String, val label: String) {
    BANJIR("101", "Banjir"),
    TANAH_LONGSOR("102", "Tanah Longsor"),
    GELOMBANG_PASANG("103", "Gelombang Pasang / Abrasi"),
    PUTING_BELIUNG("104", "Angin Puting Beliung"),
    KEKERINGAN("105", "Kekeringan"),
    KARHUTLA("106", "Kebakaran Hutan & Lahan"),
    GEMPA_BUMI("107", "Gempa Bumi"),
    TSUNAMI("108", "Tsunami"),
    BANJIR_BANDANG("109", "Banjir Bandang");

    companion object {
        fun fromCode(code: String?): DibiHazardCode =
            entries.firstOrNull { it.code == code?.trim() } ?: BANJIR
    }
}

object MukomukoKemendagriCodeCatalog {
    const val REGENCY_CODE = "17.06"
    const val REGENCY_NAME = "Kabupaten Mukomuko"
    const val PROVINCE_CODE = "17"
    const val PROVINCE_NAME = "Bengkulu"

    val DISTRICT_CODES: Map<String, String> = linkedMapOf(
        "Lubuk Pinang" to "17.06.01",
        "Kota Mukomuko" to "17.06.02",
        "Teras Terunjam" to "17.06.03",
        "Pondok Suguh" to "17.06.04",
        "Ipuh" to "17.06.05",
        "Malin Deman" to "17.06.06",
        "Air Rami" to "17.06.07",
        "Teramang Jaya" to "17.06.08",
        "Selagan Raya" to "17.06.09",
        "Penarik" to "17.06.10",
        "V Koto" to "17.06.11",
        "Air Manjunto" to "17.06.12",
        "Air Dikit" to "17.06.13",
        "XIV Koto" to "17.06.14",
        "Sungai Rumbai" to "17.06.15"
    )

    fun resolveDistrictCode(districtName: String): String {
        val clean = districtName.trim()
        DISTRICT_CODES.entries.firstOrNull { it.key.equals(clean, ignoreCase = true) }?.let { return it.value }
        DISTRICT_CODES.entries.firstOrNull { clean.contains(it.key, ignoreCase = true) }?.let { return it.value }
        return REGENCY_CODE
    }
}

data class DibiExportPayload(
    val mapperVersion: String = DibiSatuDataMapper.MAPPER_VERSION,
    val incidentId: String,
    val incidentName: String,
    val disasterStatus: String,
    val hazardCode: String,
    val hazardLabel: String,
    val regencyCode: String = MukomukoKemendagriCodeCatalog.REGENCY_CODE,
    val regencyName: String = MukomukoKemendagriCodeCatalog.REGENCY_NAME,
    val districtCode: String,
    val districtName: String,
    val eventDateIso: String,
    val activeShelters: Int,
    val activeMissingPersons: Int,
    val reunitedPersons: Int,
    val sarFoundVictims: Int,
    val vulnerableResidentsRegistered: Int,
    val jitupasnaDamageItems: Int,
    val jitupasnaLossItems: Int,
    val jitupasnaDamageRupiah: Long,
    val jitupasnaLossRupiah: Long,
    val r3pProgramCount: Int,
    val huntapCompletedUnits: Int,
    val huntapTargetUnits: Int,
    val destanaCount: Int,
    val spabCount: Int,
    val ewsSensorCount: Int,
    val activeRoadBlocksCount: Int,
    val exportedByNip: String,
    val exportedAtMillis: Long = System.currentTimeMillis()
)

data class DibiLegalBasisEntry(
    val id: String,
    val regulationNumber: String,
    val title: String,
    val keyProvision: String
)

object DibiSatuDataLegalBasisCatalog {
    val ALL_REGULATIONS: List<DibiLegalBasisEntry> = listOf(
        DibiLegalBasisEntry(
            id = "perban_bnpb_1_2023",
            regulationNumber = "Peraturan BNPB No. 1 Tahun 2023",
            title = "Satu Data Bencana",
            keyProvision = "Standar data, metadata, dan interoperabilitas data kejadian bencana daerah menuju DIBI BNPB."
        ),
        DibiLegalBasisEntry(
            id = "perpres_39_2019",
            regulationNumber = "Perpres No. 39 Tahun 2019",
            title = "Satu Data Indonesia",
            keyProvision = "Prinsip satu standar data, metadata baku, kode referensi, dan kemudahan berbagi pakai antarinstansi."
        ),
        DibiLegalBasisEntry(
            id = "perpres_95_2018",
            regulationNumber = "Perpres No. 95 Tahun 2018",
            title = "Sistem Pemerintahan Berbasis Elektronik (SPBE)",
            keyProvision = "Interoperabilitas layanan elektronik daerah melalui format terbuka JSON/XML/CSV."
        ),
        DibiLegalBasisEntry(
            id = "kepmendagri_kode_wilayah",
            regulationNumber = "Kepmendagri No. 100.1.1-6117 Tahun 2022",
            title = "Kode dan Data Wilayah Administrasi Pemerintahan",
            keyProvision = "Pemetaan kode wilayah resmi Kabupaten Mukomuko (17.06) beserta 15 kecamatan (17.06.01–17.06.15)."
        ),
        DibiLegalBasisEntry(
            id = "uu_27_2022_dibi",
            regulationNumber = "UU No. 27 Tahun 2022 (UU PDP)",
            title = "Pelindungan Data Pribadi",
            keyProvision = "Ekspor DIBI & Satu Data bersifat agregat non-PII tanpa nama lengkap, NIK, atau nomor telepon warga."
        ),
        DibiLegalBasisEntry(
            id = "uu_43_2009_kearsipan",
            regulationNumber = "UU No. 43 Tahun 2009",
            title = "Kearsipan",
            keyProvision = "Setiap ekspor dicatat sebagai log audit append-only lengkap dengan checksum SHA-256 dan NIP petugas."
        )
    )
}

object DibiSatuDataMapper {

    const val MAPPER_VERSION = "DIBI-2.1-2026"
    private val KEMENDAGRI_REGEX = Regex("^\\d{2}\\.\\d{2}(\\.\\d{2})?$")

    fun canExportDibi(role: String?): Boolean {
        val lower = role?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (lower.isBlank() || lower.contains("warga") || lower.contains("tamu") || lower.contains("masyarakat")) {
            return false
        }
        return listOf("manajer", "kalak", "kepala pelaksana", "operator", "pusdalops", "koord", "administrasi", "sekretaris", "kabid", "pengawas", "supervisor", "admin")
            .any { lower.contains(it) }
    }

    fun validatePayload(payload: DibiExportPayload, officerRole: String): Result<Unit> {
        if (!canExportDibi(officerRole)) {
            return Result.failure(SecurityException("RBAC: Ekspor DIBI & Satu Data khusus Manajer/Operator/Koord. Administrasi."))
        }
        if (!KEMENDAGRI_REGEX.matches(payload.regencyCode.trim())) {
            return Result.failure(IllegalArgumentException("Kode kabupaten Kemendagri tidak valid (${payload.regencyCode})."))
        }
        if (!KEMENDAGRI_REGEX.matches(payload.districtCode.trim())) {
            return Result.failure(IllegalArgumentException("Kode kecamatan Kemendagri tidak valid (${payload.districtCode})."))
        }
        if (DibiHazardCode.entries.none { it.code == payload.hazardCode }) {
            return Result.failure(IllegalArgumentException("Kode taksonomi bencana DIBI tidak dikenal (${payload.hazardCode})."))
        }
        if (payload.activeShelters < 0 || payload.jitupasnaDamageRupiah < 0L || payload.jitupasnaLossRupiah < 0L) {
            return Result.failure(IllegalArgumentException("Nilai agregat DIBI tidak boleh negatif."))
        }
        return Result.success(Unit)
    }

    fun formatIsoWib(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss+07:00", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(millis))
    }

    fun toJson(payload: DibiExportPayload): String {
        val root = JSONObject().apply {
            put("schema", "SATU_DATA_BENCANA_DIBI_BNPB")
            put("mapperVersion", payload.mapperVersion)
            put("privacyClassification", "NON_PII_AGGREGATE_UU_PDP_27_2022")
            put("exportedAtWib", formatIsoWib(payload.exportedAtMillis))
            put("exportedByNip", payload.exportedByNip)
            put("wilayah", JSONObject().apply {
                put("provinsiKode", MukomukoKemendagriCodeCatalog.PROVINCE_CODE)
                put("provinsiNama", MukomukoKemendagriCodeCatalog.PROVINCE_NAME)
                put("kabupatenKode", payload.regencyCode)
                put("kabupatenNama", payload.regencyName)
                put("kecamatanKode", payload.districtCode)
                put("kecamatanNama", payload.districtName)
            })
            put("kejadian", JSONObject().apply {
                put("incidentId", payload.incidentId)
                put("incidentName", payload.incidentName)
                put("disasterStatus", payload.disasterStatus)
                put("dibiHazardCode", payload.hazardCode)
                put("dibiHazardLabel", payload.hazardLabel)
                put("eventDateIso", payload.eventDateIso)
            })
            put("agregatNonPii", JSONObject().apply {
                put("poskoShelterAktif", payload.activeShelters)
                put("pencarianAktifRfl", payload.activeMissingPersons)
                put("reuniSelesaiRfl", payload.reunitedPersons)
                put("temuanKorbanSar", payload.sarFoundVictims)
                put("wargaRentanTerdata", payload.vulnerableResidentsRegistered)
                put("jitupasnaObjekDamage", payload.jitupasnaDamageItems)
                put("jitupasnaArusLoss", payload.jitupasnaLossItems)
                put("jitupasnaDamageRupiah", payload.jitupasnaDamageRupiah)
                put("jitupasnaLossRupiah", payload.jitupasnaLossRupiah)
                put("programR3p", payload.r3pProgramCount)
                put("huntapSelesaiUnit", payload.huntapCompletedUnits)
                put("huntapTargetUnit", payload.huntapTargetUnits)
                put("destanaAktif", payload.destanaCount)
                put("spabAktif", payload.spabCount)
                put("sensorEws", payload.ewsSensorCount)
                put("blokadeJalanAktif", payload.activeRoadBlocksCount)
            })
        }
        return root.toString(2)
    }

    fun toCsv(payload: DibiExportPayload): String {
        val header = listOf(
            "mapper_version", "tanggal_kejadian", "kode_kabupaten", "kode_kecamatan", "kecamatan",
            "kode_dibi", "jenis_bencana", "incident_id", "status_darurat",
            "shelter_aktif", "rfl_pencarian_aktif", "rfl_reuni_selesai", "temuan_sar", "warga_rentan_non_pii",
            "jitupasna_item_damage", "jitupasna_item_loss", "jitupasna_damage_rp", "jitupasna_loss_rp",
            "program_r3p", "huntap_selesai", "huntap_target", "destana", "spab", "sensor_ews", "blokade_aktif"
        ).joinToString(",")
        val row = listOf(
            payload.mapperVersion,
            payload.eventDateIso,
            payload.regencyCode,
            payload.districtCode,
            payload.districtName,
            payload.hazardCode,
            payload.hazardLabel,
            payload.incidentId,
            payload.disasterStatus,
            payload.activeShelters.toString(),
            payload.activeMissingPersons.toString(),
            payload.reunitedPersons.toString(),
            payload.sarFoundVictims.toString(),
            payload.vulnerableResidentsRegistered.toString(),
            payload.jitupasnaDamageItems.toString(),
            payload.jitupasnaLossItems.toString(),
            payload.jitupasnaDamageRupiah.toString(),
            payload.jitupasnaLossRupiah.toString(),
            payload.r3pProgramCount.toString(),
            payload.huntapCompletedUnits.toString(),
            payload.huntapTargetUnits.toString(),
            payload.destanaCount.toString(),
            payload.spabCount.toString(),
            payload.ewsSensorCount.toString(),
            payload.activeRoadBlocksCount.toString()
        ).joinToString(",") { escapeCsv(it) }
        return "\uFEFF$header\n$row\n"
    }

    fun toXml(payload: DibiExportPayload): String = buildString {
        appendLine("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
        appendLine("<DibiSatuDataExport mapperVersion=\"${escapeXml(payload.mapperVersion)}\" privacy=\"NON_PII_AGGREGATE\">")
        appendLine("  <ExportedAtWib>${escapeXml(formatIsoWib(payload.exportedAtMillis))}</ExportedAtWib>")
        appendLine("  <ExportedByNip>${escapeXml(payload.exportedByNip)}</ExportedByNip>")
        appendLine("  <Wilayah>")
        appendLine("    <KodeKabupaten>${escapeXml(payload.regencyCode)}</KodeKabupaten>")
        appendLine("    <NamaKabupaten>${escapeXml(payload.regencyName)}</NamaKabupaten>")
        appendLine("    <KodeKecamatan>${escapeXml(payload.districtCode)}</KodeKecamatan>")
        appendLine("    <NamaKecamatan>${escapeXml(payload.districtName)}</NamaKecamatan>")
        appendLine("  </Wilayah>")
        appendLine("  <Kejadian>")
        appendLine("    <IncidentId>${escapeXml(payload.incidentId)}</IncidentId>")
        appendLine("    <NamaKejadian>${escapeXml(payload.incidentName)}</NamaKejadian>")
        appendLine("    <StatusDarurat>${escapeXml(payload.disasterStatus)}</StatusDarurat>")
        appendLine("    <KodeDibi>${escapeXml(payload.hazardCode)}</KodeDibi>")
        appendLine("    <JenisBencana>${escapeXml(payload.hazardLabel)}</JenisBencana>")
        appendLine("    <TanggalKejadian>${escapeXml(payload.eventDateIso)}</TanggalKejadian>")
        appendLine("  </Kejadian>")
        appendLine("  <AgregatNonPii>")
        appendLine("    <ShelterAktif>${payload.activeShelters}</ShelterAktif>")
        appendLine("    <RflPencarianAktif>${payload.activeMissingPersons}</RflPencarianAktif>")
        appendLine("    <RflReuniSelesai>${payload.reunitedPersons}</RflReuniSelesai>")
        appendLine("    <TemuanKorbanSar>${payload.sarFoundVictims}</TemuanKorbanSar>")
        appendLine("    <WargaRentanTerdata>${payload.vulnerableResidentsRegistered}</WargaRentanTerdata>")
        appendLine("    <JitupasnaItemDamage>${payload.jitupasnaDamageItems}</JitupasnaItemDamage>")
        appendLine("    <JitupasnaItemLoss>${payload.jitupasnaLossItems}</JitupasnaItemLoss>")
        appendLine("    <JitupasnaDamageRupiah>${payload.jitupasnaDamageRupiah}</JitupasnaDamageRupiah>")
        appendLine("    <JitupasnaLossRupiah>${payload.jitupasnaLossRupiah}</JitupasnaLossRupiah>")
        appendLine("    <ProgramR3p>${payload.r3pProgramCount}</ProgramR3p>")
        appendLine("    <HuntapSelesai>${payload.huntapCompletedUnits}</HuntapSelesai>")
        appendLine("    <HuntapTarget>${payload.huntapTargetUnits}</HuntapTarget>")
        appendLine("    <DestanaAktif>${payload.destanaCount}</DestanaAktif>")
        appendLine("    <SpabAktif>${payload.spabCount}</SpabAktif>")
        appendLine("    <SensorEws>${payload.ewsSensorCount}</SensorEws>")
        appendLine("    <BlokadeJalanAktif>${payload.activeRoadBlocksCount}</BlokadeJalanAktif>")
        appendLine("  </AgregatNonPii>")
        appendLine("</DibiSatuDataExport>")
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r", " ").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else clean
    }

    private fun escapeXml(value: String): String =
        value.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
