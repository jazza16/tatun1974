package com.example.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.data.local.MukomukoVolunteerPoskoCatalog
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.model.CasualtiesAndEvacueesData
import com.example.model.DalaAssessmentState
import com.example.model.DamagesAndLossesData
import com.example.model.EvacuationSite
import com.example.model.UrgentNeedCategory
import com.example.model.UrgentNeedItem
import com.example.model.UrgentNeedStatus
import com.example.model.VulnerableGroupCategory
import com.example.model.VulnerableGroupEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Matriks perbandingan pedoman resmi BNPB antara Kaji Cepat (TRC) dan Kaji Mendalam / DaLA (Jitupasna)
 * agar pengambil kebijakan di BPBD tidak salah dalam mengartikan penugasan maupun sifat akurasi data.
 */
data class TrcDalaComparisonAspect(
    val aspectNumber: Int,
    val aspectTitle: String,
    val trcRapidAssessment: String,
    val dalaInDepthAssessment: String
)

/**
 * Acuan regulasi dan katalog standar operasional Tim Reaksi Cepat (TRC) BPBD
 * sesuai Peraturan Kepala BNPB Nomor 9 Tahun 2008 tentang Prosedur Tetap Tim Reaksi Cepat
 * serta Peraturan Kepala BNPB Nomor 15 Tahun 2011 tentang Pedoman Pengkajian Kebutuhan Pasca Bencana (Jitupasna / DaLA).
 */
object TrcStandards {
    const val LEGAL_BASIS = "Peraturan Kepala BNPB Nomor 9 Tahun 2008 tentang Prosedur Tetap Tim Reaksi Cepat (TRC)"
    const val DALA_LEGAL_BASIS = "Peraturan Kepala BNPB Nomor 15 Tahun 2011 tentang Pedoman Pengkajian Kebutuhan Pasca Bencana (Jitupasna / DaLA)"

    const val EXECUTIVE_POLICY_SUMMARY =
        "Hasil Kaji Cepat TRC (Tim Reaksi Cepat) merupakan data perkiraan awal pada masa tanggap darurat, sedangkan hasil Kaji Mendalam / DaLA (Damage and Loss Assessment / Jitupasna) adalah data terverifikasi secara rinci yang dilakukan setelah kondisi darurat mulai terkendali untuk tahap pemulihan."

    const val SPT_TYPE_TRC = "SPT_TRC"
    const val SPT_TYPE_DALA = "SPT_DALA"
    const val SPT_TYPE_TRC_AND_DALA = "SPT_TRC_DALA"
    const val SPT_TYPE_CITIZEN_FOLLOWUP = "SPT_WARGA"

    val SPT_TYPE_OPTIONS = listOf(
        SPT_TYPE_TRC to "SPT Kaji Cepat TRC (Perka BNPB 9/2008 — Estimasi Awal Tanggap Darurat)",
        SPT_TYPE_DALA to "SPT Pelaksanaan Kaji Mendalam / DaLA (Perka BNPB 15/2011 — Verifikasi Final Pemulihan)",
        SPT_TYPE_TRC_AND_DALA to "SPT Gabungan Kaji Cepat TRC & Pelaksanaan DaLA (Transisi Darurat)",
        SPT_TYPE_CITIZEN_FOLLOWUP to "SPT Tindak Lanjut & Verifikasi Penanganan Laporan Warga (Respon Cepat TRC)"
    )

    val TRC_VS_DALA_COMPARISON_MATRIX = listOf(
        TrcDalaComparisonAspect(
            aspectNumber = 1,
            aspectTitle = "Waktu Pelaksanaan",
            trcRapidAssessment = "Segera setelah bencana terjadi (saat masa tanggap darurat, biasanya dalam hitungan jam hingga 1x24 jam pertama).",
            dalaInDepthAssessment = "Setelah fase darurat mulai mereda atau memasuki masa pascabencana (transisi darurat ke pemulihan)."
        ),
        TrcDalaComparisonAspect(
            aspectNumber = 2,
            aspectTitle = "Tujuan Utama",
            trcRapidAssessment = "Menentukan penetapan status darurat, penyelamatan nyawa, evakuasi, dan distribusi logistik mendesak.",
            dalaInDepthAssessment = "Menghitung nilai kerugian ekonomi dan kerusakan fisik secara presisi untuk rencana rehabilitasi dan rekonstruksi."
        ),
        TrcDalaComparisonAspect(
            aspectNumber = 3,
            aspectTitle = "Sifat & Akurasi Data",
            trcRapidAssessment = "Sementara (estimasi awal) dan dinamis; angka korban atau kerusakan masih bisa berubah seiring penyisiran lapangan.",
            dalaInDepthAssessment = "Final dan terverifikasi melalui pendataan rumah ke rumah (by name by address) serta validasi lintas sektor."
        ),
        TrcDalaComparisonAspect(
            aspectNumber = 4,
            aspectTitle = "Metode & Pelaksana",
            trcRapidAssessment = "Pengamatan visual cepat, wawancara singkat, atau pantauan drone oleh personel TRC BPBD.",
            dalaInDepthAssessment = "Pengukuran teknis, valuasi aset, serta analisis dampak sosial-ekonomi oleh tim lintas OPD/kementerian dan ahli."
        )
    )

    fun sptTypeShortBadge(assignmentType: String): String = when (assignmentType) {
        SPT_TYPE_DALA -> "SPT PELAKSANAAN DALA"
        SPT_TYPE_TRC_AND_DALA -> "SPT TRC & DALA"
        SPT_TYPE_CITIZEN_FOLLOWUP -> "SPT TINDAK LANJUT LAPORAN WARGA"
        else -> "SPT KAJI CEPAT TRC"
    }

    val HYDROMETEORO_HAZARDS = listOf(
        "Banjir / Banjir Bandang",
        "Tanah Longsor",
        "Pohon Tumbang & Angin Kencang",
        "Abrasi / Gelombang Pasang",
        "Gempa Bumi",
        "Kebakaran Hutan & Lahan (Karhutla)",
        "Kekeringan / Krisis Air Bersih"
    )

    val GENERAL_DISASTER_EFFECTS = listOf(
        "Terisolir Total",
        "Sumber Air Bersih Terputus",
        "Listrik & Komunikasi Padam",
        "Aktivitas Ekonomi / Sekolah Terhenti"
    )

    /**
     * Daftar akibat/efek bencana spesifik berdasarkan jenis ancaman (mengacu Perka BNPB 9/2008 & DIBI).
     */
    fun disasterEffectsForHazard(disasterType: String): List<String> = when {
        disasterType.contains("Banjir", ignoreCase = true) -> listOf(
            "Terendam",
            "Terdampak",
            "Mengungsi",
            "Hanyut / Terseret Arus",
            "Akses Terputus / Terisolir",
            "Tanggul / Drainase Jebol",
            "Sawah / Lahan Terendam",
            "Pencemaran Air Bersih / Sumur"
        )
        disasterType.contains("Longsor", ignoreCase = true) -> listOf(
            "Tertimbun",
            "Terdampak",
            "Mengungsi",
            "Akses Jalan Tertutup Material",
            "Bangunan Terancam Amblas",
            "Retakan Tanah Aktif",
            "Lahan Pertanian / Kebun Rusak"
        )
        disasterType.contains("Pohon", ignoreCase = true) ||
            disasterType.contains("Angin", ignoreCase = true) -> listOf(
            "Tertimpa Pohon / Material",
            "Atap Rumah Rusak / Tersapu",
            "Terdampak",
            "Mengungsi",
            "Akses Jalan Tertutup Pohon",
            "Jaringan Listrik / Kabel Putus",
            "Fasilitas Umum / Reklame Roboh"
        )
        disasterType.contains("Abrasi", ignoreCase = true) ||
            disasterType.contains("Gelombang", ignoreCase = true) -> listOf(
            "Terkikis / Terabrasi",
            "Terdampak",
            "Mengungsi",
            "Rob / Genangan Air Pasang",
            "Jalan / Tanggul Pesisir Rusak",
            "Perahu / Tambak Nelayan Rusak",
            "Bangunan Terancam Runtuh"
        )
        disasterType.contains("Gempa", ignoreCase = true) -> listOf(
            "Bangunan Roboh / Rusak Berat",
            "Retak Struktur",
            "Terdampak",
            "Mengungsi (Khawatir Susulan)",
            "Tertimpa Reruntuhan",
            "Likuifaksi / Penurunan Tanah",
            "Potensi Tsunami / Evakuasi Pesisir"
        )
        disasterType.contains("Karhutla", ignoreCase = true) ||
            disasterType.contains("Kebakaran", ignoreCase = true) -> listOf(
            "Lahan / Hutan Terbakar",
            "Terpapar Kabut Asap / ISPA",
            "Terdampak",
            "Mengungsi",
            "Visibilitas Menurun",
            "Bangunan / Kebun Terancam Merembet",
            "Sumber Air Pemadaman Terbatas"
        )
        disasterType.contains("Kekeringan", ignoreCase = true) ||
            disasterType.contains("Air Bersih", ignoreCase = true) -> listOf(
            "Krisis Air Bersih / Minum",
            "Sumur / Mata Air Mengering",
            "Terdampak",
            "Gagal Panen / Puso",
            "Lahan Pertanian Kering",
            "Saluran Irigasi Surut",
            "Risiko Kebakaran Lahan"
        )
        else -> listOf("Terdampak", "Mengungsi")
    }

    fun allValidEffectsForHazard(disasterType: String): Set<String> =
        (disasterEffectsForHazard(disasterType) + GENERAL_DISASTER_EFFECTS).toSet()

    fun parseDistrictList(raw: String): List<String> = raw
        .split(",")
        .map { item ->
            item.trim()
                .removePrefix("Kecamatan ")
                .removePrefix("kecamatan ")
                .removePrefix("Kec. ")
                .removePrefix("kec. ")
                .trim()
        }
        .filter { it.isNotBlank() }
        .distinct()

    fun formatDistrictsLabel(districts: List<String>, totalCatalogCount: Int = 15): String {
        val clean = districts.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        return when {
            clean.isEmpty() -> ""
            clean.size == 1 -> "Kecamatan ${clean.first()}"
            totalCatalogCount > 0 && clean.size >= totalCatalogCount ->
                "Seluruh Wilayah Kabupaten Mukomuko (${clean.size} Kecamatan)"
            clean.size == 2 -> "Kecamatan ${clean[0]} dan ${clean[1]} (2 Kecamatan)"
            else -> "Kecamatan ${clean.dropLast(1).joinToString(", ")}, dan ${clean.last()} (${clean.size} Kecamatan)"
        }
    }

    val ALERT_STATUSES = listOf(
        "SIAGA DARURAT",
        "TANGGAP DARURAT",
        "TRANSISI DARURAT"
    )

    val ACCESS_CONDITIONS = listOf(
        "Lancar (Roda 4 & Truk Logistik)",
        "Terbatas (Hanya Roda 2 / 4x4)",
        "Terputus Total (Butuh Alat Berat / Perahu LCR)"
    )

    val PUBLIC_SERVICES_LIST = listOf(
        "Listrik (PLN)",
        "Air Bersih / PDAM",
        "Jaringan Telekomunikasi & Seluler",
        "Akses Jalan & Jembatan Utama",
        "Layanan Kesehatan (Puskesmas/RS)",
        "Pelayanan Pemerintahan Desa/Kecamatan",
        "Sekolah & Fasilitas Pendidikan"
    )

    val CROSS_SECTOR_AGENCIES = listOf(
        "TNI (Kodim 0428/Mukomuko)",
        "Polri (Polres Mukomuko)",
        "Basarnas Bengkulu (Pos SAR)",
        "Dinas Kesehatan & Puskesmas",
        "Dinas PUPR (Alat Berat & Jalan)",
        "Dinas Sosial & Tagana",
        "PMI Kabupaten Mukomuko",
        "Camat / Kades / Lurah Setempat",
        "Relawan & Komunitas Kebencanaan"
    )

    /**
     * Memetakan jabatan resmi ASN BPBD ke Kewenangan & Fungsi TRC sesuai Perka BNPB No. 9/2008.
     */
    fun mapRoleToTrcAuthority(role: String): Pair<String, String> {
        return when {
            role.contains("Pengawas", ignoreCase = true) || role.contains("Kalak", ignoreCase = true) ->
                "Otorisator & Penanggung Jawab TRC" to "Pimpinan"
            role.contains("Manajer", ignoreCase = true) ->
                "Komandan Lapangan / Koordinator TRC" to "Pimpinan"
            role.contains("Supervisor", ignoreCase = true) ||
                role.contains("Kabid", ignoreCase = true) ||
                role.contains("Sekretaris", ignoreCase = true) ->
                "Pengendali Operasi & Validasi Kaji Cepat (DaLA)" to "Pimpinan"
            role.contains("Koord", ignoreCase = true) || role.contains("Administrasi", ignoreCase = true) ->
                "Koordinator Administrasi, Posko & Logistik" to "Administrasi"
            role.contains("Operator", ignoreCase = true) ->
                "Tim Kaji Cepat Data, Komunikasi & Pemetaan" to "Kaji Cepat"
            else ->
                "Anggota TRC Lapangan (Evakuasi, Posko & Distribusi)" to "TRC Lapangan"
        }
    }
}

/**
 * Profil kontak ASN BPBD yang otomatis dibaca dari direktori resmi ASN untuk penugasan TRC.
 */
data class TrcAsnMember(
    val fullName: String,
    val nip: String,
    val officialRole: String,
    val trcAuthorityTitle: String,
    val authorityGroup: String, // "Pimpinan", "Administrasi", "Kaji Cepat", "TRC Lapangan"
    val unit: String,
    val shift: String,
    val phone: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("fullName", fullName)
        put("nip", nip)
        put("officialRole", officialRole)
        put("trcAuthorityTitle", trcAuthorityTitle)
        put("authorityGroup", authorityGroup)
        put("unit", unit)
        put("shift", shift)
        put("phone", phone)
    }

    companion object {
        fun fromJson(obj: JSONObject): TrcAsnMember {
            val role = obj.optString("officialRole", OfficialAsnBpbdPersonnel.ROLE_STAF_LOGISTIK_TRC)
            val (defaultAuth, defaultGroup) = TrcStandards.mapRoleToTrcAuthority(role)
            return TrcAsnMember(
                fullName = obj.optString("fullName", ""),
                nip = obj.optString("nip", ""),
                officialRole = role,
                trcAuthorityTitle = obj.optString("trcAuthorityTitle", "").ifBlank { defaultAuth },
                authorityGroup = obj.optString("authorityGroup", "").ifBlank { defaultGroup },
                unit = obj.optString("unit", "BPBD Kab. Mukomuko"),
                shift = obj.optString("shift", "Shift Siaga 24 Jam"),
                phone = obj.optString("phone", "")
            )
        }
    }
}

/**
 * Log laporan berkala TRC lapangan kepada Pimpinan BPBD / Kalaksa.
 */
data class TrcPeriodicUpdateLog(
    val id: String = UUID.randomUUID().toString(),
    val timestampWib: String,
    val reporterName: String,
    val summary: String,
    val alertLevel: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("timestampWib", timestampWib)
        put("reporterName", reporterName)
        put("summary", summary)
        put("alertLevel", alertLevel)
    }

    companion object {
        fun fromJson(obj: JSONObject): TrcPeriodicUpdateLog = TrcPeriodicUpdateLog(
            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
            timestampWib = obj.optString("timestampWib", ""),
            reporterName = obj.optString("reporterName", "Petugas TRC"),
            summary = obj.optString("summary", ""),
            alertLevel = obj.optString("alertLevel", "TANGGAP DARURAT")
        )
    }
}

/**
 * Data relawan pendamping yang ditunjuk dalam Surat Perintah Tugas (SPT) berdasarkan
 * keahlian, wilayah/posko bertugas, status verifikasi/check-in, dan pertimbangan lapangan.
 */
data class TrcAppointedVolunteer(
    val volunteerId: String, // ID Relawan resmi (misal: REL-MMK-2026-001)
    val fullName: String,
    val organization: String = "Relawan Kebencanaan",
    val skills: List<String> = emptyList(),
    val assignedPosko: String = "",
    val district: String = "",
    val assignmentRole: String = "Relawan Pendamping Lapangan",
    val appointmentReason: String = "",
    val checkedInAtPosko: Boolean = false
) {
    fun skillsLabel(): String = skills.filter { it.isNotBlank() }.joinToString(", ").ifBlank { "Umum" }

    fun toJson(): JSONObject = JSONObject().apply {
        put("volunteerId", volunteerId)
        put("fullName", fullName)
        put("organization", organization)
        put("skills", JSONArray().apply { skills.forEach { put(it) } })
        put("assignedPosko", assignedPosko)
        put("district", district)
        put("assignmentRole", assignmentRole)
        put("appointmentReason", appointmentReason)
        put("checkedInAtPosko", checkedInAtPosko)
    }

    companion object {
        fun fromJson(obj: JSONObject): TrcAppointedVolunteer {
            val skillsArr = obj.optJSONArray("skills")
            val parsedSkills = buildList {
                if (skillsArr != null) {
                    for (i in 0 until skillsArr.length()) {
                        skillsArr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                    }
                }
            }
            return TrcAppointedVolunteer(
                volunteerId = obj.optString("volunteerId", ""),
                fullName = obj.optString("fullName", ""),
                organization = obj.optString("organization", "Relawan Kebencanaan"),
                skills = parsedSkills,
                assignedPosko = obj.optString("assignedPosko", ""),
                district = obj.optString("district", ""),
                assignmentRole = obj.optString("assignmentRole", "Relawan Pendamping Lapangan"),
                appointmentReason = obj.optString("appointmentReason", ""),
                checkedInAtPosko = obj.optBoolean("checkedInAtPosko", false)
            )
        }
    }
}

/**
 * Dokumen Surat Perintah Tugas (TRC / Pelaksanaan DALA / Gabungan) yang diotorisasi oleh Kalaksa BPBD Kabupaten Mukomuko.
 */
data class TrcAssignmentOrder(
    val orderId: String,
    val letterNumber: String,
    val incidentCode: String,
    val disasterTitle: String,
    val locationDistrict: String,
    val locationDetail: String,
    val startDate: String,
    val endDate: String,
    val missionSummary: String,
    val alertLevel: String,
    val assignedPersonnel: List<TrcAsnMember>,
    val kalaksaName: String,
    val kalaksaNip: String,
    val issuedAtWib: String,
    val pdfFilePath: String = "",
    val assignmentType: String = TrcStandards.SPT_TYPE_TRC,
    val assignedVolunteers: List<TrcAppointedVolunteer> = emptyList(),
    val assignmentBasisSummary: String = "",
    val tteDocId: String = ""
) {
    val assignmentTypeBadge: String
        get() = TrcStandards.sptTypeShortBadge(assignmentType)

    fun toJson(): JSONObject = JSONObject().apply {
        put("orderId", orderId)
        put("letterNumber", letterNumber)
        put("incidentCode", incidentCode)
        put("disasterTitle", disasterTitle)
        put("locationDistrict", locationDistrict)
        put("locationDetail", locationDetail)
        put("startDate", startDate)
        put("endDate", endDate)
        put("missionSummary", missionSummary)
        put("alertLevel", alertLevel)
        put("assignedPersonnel", JSONArray().apply { assignedPersonnel.forEach { put(it.toJson()) } })
        put("kalaksaName", kalaksaName)
        put("kalaksaNip", kalaksaNip)
        put("issuedAtWib", issuedAtWib)
        put("pdfFilePath", pdfFilePath)
        put("assignmentType", assignmentType)
        put("assignedVolunteers", JSONArray().apply { assignedVolunteers.forEach { put(it.toJson()) } })
        put("assignmentBasisSummary", assignmentBasisSummary)
        put("tteDocId", tteDocId)
    }

    companion object {
        fun fromJson(obj: JSONObject): TrcAssignmentOrder {
            val arr = obj.optJSONArray("assignedPersonnel")
            val members = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(TrcAsnMember.fromJson(it)) }
                    }
                }
            }
            val volArr = obj.optJSONArray("assignedVolunteers")
            val volunteers = buildList {
                if (volArr != null) {
                    for (i in 0 until volArr.length()) {
                        volArr.optJSONObject(i)?.let { add(TrcAppointedVolunteer.fromJson(it)) }
                    }
                }
            }
            return TrcAssignmentOrder(
                orderId = obj.optString("orderId", "SPT-${System.currentTimeMillis()}"),
                letterNumber = obj.optString("letterNumber", ""),
                incidentCode = obj.optString("incidentCode", ""),
                disasterTitle = obj.optString("disasterTitle", ""),
                locationDistrict = obj.optString("locationDistrict", "Kota Mukomuko"),
                locationDetail = obj.optString("locationDetail", ""),
                startDate = obj.optString("startDate", ""),
                endDate = obj.optString("endDate", ""),
                missionSummary = obj.optString("missionSummary", ""),
                alertLevel = obj.optString("alertLevel", "TANGGAP DARURAT"),
                assignedPersonnel = members,
                kalaksaName = obj.optString("kalaksaName", "RURI IRWANDI, ST, MT"),
                kalaksaNip = obj.optString("kalaksaNip", "197906072006041011"),
                issuedAtWib = obj.optString("issuedAtWib", ""),
                pdfFilePath = obj.optString("pdfFilePath", ""),
                assignmentType = obj.optString("assignmentType", TrcStandards.SPT_TYPE_TRC)
                    .ifBlank { TrcStandards.SPT_TYPE_TRC },
                assignedVolunteers = volunteers,
                assignmentBasisSummary = obj.optString("assignmentBasisSummary", ""),
                tteDocId = obj.optString("tteDocId", "")
            )
        }
    }
}

/**
 * State lengkap Kaji Cepat TRC (Rapid Assessment) yang tersinkron langsung dengan Form DALA
 * dan Modul Manajemen Posko & Logistik.
 */
data class TrcRapidAssessmentState(
    val incidentCode: String = "TRC-MMK-${System.currentTimeMillis().toString().takeLast(6)}",
    val disasterType: String = "",
    val alertLevel: String = "",
    val district: String = "",
    // Multi-choice kecamatan dalam 1 insiden (tetap tersinkron ke field `district` untuk kompatibilitas)
    val districts: List<String> = emptyList(),
    // Akibat / efek bencana dinamis sesuai jenis bencana (Perka BNPB 9/2008 & DIBI)
    val disasterEffects: List<String> = emptyList(),
    val disasterEffectsOther: String = "",
    val floodWaterDepthCm: Int = 0,
    val villageLocation: String = "",
    val coordinates: String = "",
    val occurrenceTimeWib: String = "",
    val weatherCondition: String = "",
    val accessStatus: String = "",
    // Status Komando (ICS / SKPDB) — Opsi 1: default false (Pra-Penetapan, belum ada IC/SK aktif)
    val isSkpdbActive: Boolean = false,
    // Kronologis & Penyebab Kejadian (Perka BNPB No. 9/2008)
    val chronologyAndCause: String = "",
    // Penduduk Terdampak (terpisah dari pengungsi sesuai standar BNPB)
    val affectedFamilies: Int = 0,
    val affectedPopulation: Int = 0,
    // Korban & Pengungsi (Sinkron 1:1 dengan DALA & PoskoLogisticsRepository)
    val dead: Int = 0,
    val missing: Int = 0,
    val heavyInjured: Int = 0,
    val lightInjured: Int = 0,
    val totalEvacuees: Int = 0,
    val evacuationLocations: String = "",
    val lansia: Int = 0,
    val ibuHamil: Int = 0,
    val balita: Int = 0,
    val disabilitas: Int = 0,
    // Kerusakan Fisik & Estimasi Kerugian (Sinkron 1:1 dengan DALA)
    val houseHeavy: Int = 0,
    val houseModerate: Int = 0,
    val houseLight: Int = 0,
    val schoolUnits: Int = 0,
    val puskesmasUnits: Int = 0,
    val officeUnits: Int = 0,
    val worshipAndOtherPublicUnits: Int = 0,
    val roadMeters: Int = 0,
    val bridgeUnits: Int = 0,
    val irrigationMeters: Int = 0,
    val estimatedLossIdr: Long = 0L,
    // Gangguan Layanan Umum, Sumber Daya & Potensi Ancaman Lanjutan
    val disruptedServices: List<String> = emptyList(),
    val availableResources: String = "",
    val fieldFindingsNarrative: String = "",
    val secondaryHazardRisk: String = "",
    // Kebutuhan Mendesak Lapangan (Sinkron ke DALA & Gudang Logistik)
    val urgentNeeds: List<UrgentNeedItem> = emptyList(),
    // Aktivasi Posko, Koordinasi Lintas Sektor & Penanganan Awal
    val poskoActivated: Boolean = false,
    val activatedPoskoName: String = "",
    val activatedPoskoCode: String = "",
    val crossSectorPartners: List<String> = emptyList(),
    val initialActionsTaken: String = "",
    val recommendationToKalaksa: String = "",
    // Usulan lama masa Status Keadaan Darurat (hari) untuk pertimbangan SK Bupati
    val suggestedDurationDays: Int = 0,
    val lastSyncedDalaAt: String = "",
    val lastSyncedPoskoAt: String = "",
    val leadOfficerName: String = "",
    val leadOfficerNip: String = ""
) {
    val totalVulnerable: Int
        get() = lansia + ibuHamil + balita + disabilitas

    val totalHousesDamaged: Int
        get() = houseHeavy + houseModerate + houseLight

    val effectiveDistricts: List<String>
        get() {
            val fromList = districts.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            return if (fromList.isNotEmpty()) fromList else TrcStandards.parseDistrictList(district)
        }

    fun formattedDistrictsLabel(
        totalCatalogCount: Int = MukomukoVolunteerPoskoCatalog.POSKO_LIST.size
    ): String = TrcStandards.formatDistrictsLabel(effectiveDistricts, totalCatalogCount)

    fun formattedDistrictsCompact(): String = effectiveDistricts.joinToString(", ")

    fun formattedEffectsSummary(): String = buildList {
        disasterEffects.map { it.trim() }.filter { it.isNotBlank() }.distinct().forEach { add(it) }
        if (floodWaterDepthCm > 0 && (disasterType.contains("Banjir", ignoreCase = true) || disasterEffects.any { it.equals("Terendam", ignoreCase = true) })) {
            add("Tinggi Genangan/TMA: $floodWaterDepthCm cm")
        }
        val other = disasterEffectsOther.trim()
        if (other.isNotBlank()) add(other)
    }.joinToString(", ")

    fun toJson(): JSONObject = JSONObject().apply {
        put("incidentCode", incidentCode)
        put("disasterType", disasterType)
        put("alertLevel", alertLevel)
        put("district", formattedDistrictsCompact().ifBlank { district })
        put("districts", JSONArray(effectiveDistricts))
        put("disasterEffects", JSONArray(disasterEffects))
        put("disasterEffectsOther", disasterEffectsOther)
        put("floodWaterDepthCm", floodWaterDepthCm)
        put("villageLocation", villageLocation)
        put("coordinates", coordinates)
        put("occurrenceTimeWib", occurrenceTimeWib)
        put("weatherCondition", weatherCondition)
        put("accessStatus", accessStatus)
        put("isSkpdbActive", isSkpdbActive)
        put("chronologyAndCause", chronologyAndCause)
        put("affectedFamilies", affectedFamilies)
        put("affectedPopulation", affectedPopulation)
        put("dead", dead)
        put("missing", missing)
        put("heavyInjured", heavyInjured)
        put("lightInjured", lightInjured)
        put("totalEvacuees", totalEvacuees)
        put("evacuationLocations", evacuationLocations)
        put("lansia", lansia)
        put("ibuHamil", ibuHamil)
        put("balita", balita)
        put("disabilitas", disabilitas)
        put("houseHeavy", houseHeavy)
        put("houseModerate", houseModerate)
        put("houseLight", houseLight)
        put("schoolUnits", schoolUnits)
        put("puskesmasUnits", puskesmasUnits)
        put("officeUnits", officeUnits)
        put("worshipAndOtherPublicUnits", worshipAndOtherPublicUnits)
        put("roadMeters", roadMeters)
        put("bridgeUnits", bridgeUnits)
        put("irrigationMeters", irrigationMeters)
        put("estimatedLossIdr", estimatedLossIdr)
        put("disruptedServices", JSONArray(disruptedServices))
        put("availableResources", availableResources)
        put("fieldFindingsNarrative", fieldFindingsNarrative)
        put("secondaryHazardRisk", secondaryHazardRisk)
        put("urgentNeeds", JSONArray().apply { urgentNeeds.forEach { put(it.toJson()) } })
        put("poskoActivated", poskoActivated)
        put("activatedPoskoName", activatedPoskoName)
        put("activatedPoskoCode", activatedPoskoCode)
        put("crossSectorPartners", JSONArray(crossSectorPartners))
        put("initialActionsTaken", initialActionsTaken)
        put("recommendationToKalaksa", recommendationToKalaksa)
        put("suggestedDurationDays", suggestedDurationDays)
        put("lastSyncedDalaAt", lastSyncedDalaAt)
        put("lastSyncedPoskoAt", lastSyncedPoskoAt)
        put("leadOfficerName", leadOfficerName)
        put("leadOfficerNip", leadOfficerNip)
    }

    companion object {
        fun fromJson(obj: JSONObject): TrcRapidAssessmentState {
            val services = buildList {
                val arr = obj.optJSONArray("disruptedServices")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).trim()
                        if (v.isNotEmpty()) add(v)
                    }
                }
            }
            val partners = buildList {
                val arr = obj.optJSONArray("crossSectorPartners")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).trim()
                        if (v.isNotEmpty()) add(v)
                    }
                }
            }
            val needs = buildList {
                val arr = obj.optJSONArray("urgentNeeds")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(UrgentNeedItem.fromJson(it)) }
                    }
                }
            }
            val parsedDistricts = buildList {
                val arr = obj.optJSONArray("districts")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).trim()
                        if (v.isNotEmpty()) add(v)
                    }
                }
            }.ifEmpty {
                TrcStandards.parseDistrictList(obj.optString("district", ""))
            }
            val parsedEffects = buildList {
                val arr = obj.optJSONArray("disasterEffects")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).trim()
                        if (v.isNotEmpty()) add(v)
                    }
                }
            }
            val rawDistrict = obj.optString("district", "")
            val resolvedDistrict = if (parsedDistricts.isNotEmpty()) parsedDistricts.joinToString(", ") else rawDistrict
            return TrcRapidAssessmentState(
                incidentCode = obj.optString("incidentCode", ""),
                disasterType = obj.optString("disasterType", ""),
                alertLevel = obj.optString("alertLevel", ""),
                district = resolvedDistrict,
                districts = parsedDistricts,
                disasterEffects = parsedEffects,
                disasterEffectsOther = obj.optString("disasterEffectsOther", ""),
                floodWaterDepthCm = obj.optInt("floodWaterDepthCm", 0).coerceAtLeast(0),
                villageLocation = obj.optString("villageLocation", ""),
                coordinates = obj.optString("coordinates", ""),
                occurrenceTimeWib = obj.optString("occurrenceTimeWib", ""),
                weatherCondition = obj.optString("weatherCondition", ""),
                accessStatus = obj.optString("accessStatus", ""),
                isSkpdbActive = obj.optBoolean("isSkpdbActive", false),
                chronologyAndCause = obj.optString("chronologyAndCause", ""),
                affectedFamilies = obj.optInt("affectedFamilies", 0).coerceAtLeast(0),
                affectedPopulation = obj.optInt("affectedPopulation", 0).coerceAtLeast(0),
                dead = obj.optInt("dead", 0).coerceAtLeast(0),
                missing = obj.optInt("missing", 0).coerceAtLeast(0),
                heavyInjured = obj.optInt("heavyInjured", 0).coerceAtLeast(0),
                lightInjured = obj.optInt("lightInjured", 0).coerceAtLeast(0),
                totalEvacuees = obj.optInt("totalEvacuees", 0).coerceAtLeast(0),
                evacuationLocations = obj.optString("evacuationLocations", ""),
                lansia = obj.optInt("lansia", 0).coerceAtLeast(0),
                ibuHamil = obj.optInt("ibuHamil", 0).coerceAtLeast(0),
                balita = obj.optInt("balita", 0).coerceAtLeast(0),
                disabilitas = obj.optInt("disabilitas", 0).coerceAtLeast(0),
                houseHeavy = obj.optInt("houseHeavy", 0).coerceAtLeast(0),
                houseModerate = obj.optInt("houseModerate", 0).coerceAtLeast(0),
                houseLight = obj.optInt("houseLight", 0).coerceAtLeast(0),
                schoolUnits = obj.optInt("schoolUnits", 0).coerceAtLeast(0),
                puskesmasUnits = obj.optInt("puskesmasUnits", 0).coerceAtLeast(0),
                officeUnits = obj.optInt("officeUnits", 0).coerceAtLeast(0),
                worshipAndOtherPublicUnits = obj.optInt("worshipAndOtherPublicUnits", 0).coerceAtLeast(0),
                roadMeters = obj.optInt("roadMeters", 0).coerceAtLeast(0),
                bridgeUnits = obj.optInt("bridgeUnits", 0).coerceAtLeast(0),
                irrigationMeters = obj.optInt("irrigationMeters", 0).coerceAtLeast(0),
                estimatedLossIdr = obj.optLong("estimatedLossIdr", 0L).coerceAtLeast(0L),
                disruptedServices = services,
                availableResources = obj.optString("availableResources", ""),
                fieldFindingsNarrative = obj.optString("fieldFindingsNarrative", ""),
                secondaryHazardRisk = obj.optString("secondaryHazardRisk", ""),
                urgentNeeds = needs,
                poskoActivated = obj.optBoolean("poskoActivated", false),
                activatedPoskoName = obj.optString("activatedPoskoName", ""),
                activatedPoskoCode = obj.optString("activatedPoskoCode", ""),
                crossSectorPartners = partners,
                initialActionsTaken = obj.optString("initialActionsTaken", ""),
                recommendationToKalaksa = obj.optString("recommendationToKalaksa", ""),
                suggestedDurationDays = obj.optInt("suggestedDurationDays", 0).coerceAtLeast(0),
                lastSyncedDalaAt = obj.optString("lastSyncedDalaAt", ""),
                lastSyncedPoskoAt = obj.optString("lastSyncedPoskoAt", ""),
                leadOfficerName = obj.optString("leadOfficerName", ""),
                leadOfficerNip = obj.optString("leadOfficerNip", "")
            )
        }
    }
}

/**
 * Hasil sinkronisasi terpadu Kaji Cepat TRC -> Form DALA + Manajemen Posko & Logistik.
 */
data class TrcFullSyncResult(
    val syncedDalaState: DalaAssessmentState,
    val syncedPoskoCount: Int,
    val matchingWarehouseItems: List<PoskoLogisticCommodity>,
    val syncedAtWib: String
)

/**
 * Repository Offline-First untuk Modul Komando Insiden, Kaji Cepat TRC (Perka BNPB No. 9/2008),
 * Penugasan Personil ASN TRC, serta Sinkronisasi 2-Arah dengan Form DALA & Manajemen Posko/Logistik.
 */
class TrcRapidAssessmentRepository internal constructor(
    private val prefs: SharedPreferences?,
    private val dalaPrefs: SharedPreferences?,
    private val appContext: Context?,
    private val poskoRepository: PoskoLogisticsRepository
) {
    private val _assessment = MutableStateFlow(defaultInitialAssessment())
    val assessment: StateFlow<TrcRapidAssessmentState> = _assessment.asStateFlow()

    private val _periodicLogs = MutableStateFlow<List<TrcPeriodicUpdateLog>>(emptyList())
    val periodicLogs: StateFlow<List<TrcPeriodicUpdateLog>> = _periodicLogs.asStateFlow()

    private val _assignmentOrders = MutableStateFlow<List<TrcAssignmentOrder>>(emptyList())
    val assignmentOrders: StateFlow<List<TrcAssignmentOrder>> = _assignmentOrders.asStateFlow()

    init {
        loadFromPrefs()
    }

    private fun nowWibString(): String {
        return try {
            val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).apply {
                timeZone = TimeZone.getTimeZone("Asia/Jakarta")
            }
            "${sdf.format(Date())} WIB"
        } catch (_: Exception) {
            "28 Nov 2026, 12:00 WIB"
        }
    }

    private fun loadFromPrefs() {
        val rawState = prefs?.getString(KEY_TRC_STATE, null)
        if (!rawState.isNullOrBlank()) {
            runCatching { TrcRapidAssessmentState.fromJson(JSONObject(rawState)) }
                .getOrNull()
                ?.let { loaded ->
                    val normalized = if (loaded.initialActionsTaken.contains("TRC tiba T+35 menit")) {
                        loaded.copy(
                            initialActionsTaken = loaded.initialActionsTaken.replace(
                                "TRC tiba T+35 menit",
                                "TRC tiba di lokasi 35 menit setelah kejadian"
                            )
                        )
                    } else {
                        loaded
                    }
                    _assessment.value = normalized
                    if (normalized !== loaded) {
                        saveAssessment()
                    }
                }
        } else {
            _assessment.value = defaultInitialAssessment()
            saveAssessment()
        }

        val rawLogs = prefs?.getString(KEY_TRC_PERIODIC_LOGS, null)
        if (!rawLogs.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(rawLogs)
                buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(TrcPeriodicUpdateLog.fromJson(it)) }
                    }
                }
            }.getOrNull()?.let { _periodicLogs.value = it }
        } else {
            _periodicLogs.value = emptyList()
        }

        val rawOrders = prefs?.getString(KEY_TRC_ASSIGNMENT_ORDERS, null)
        if (!rawOrders.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(rawOrders)
                buildList {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(TrcAssignmentOrder.fromJson(it)) }
                    }
                }
            }.getOrNull()?.let { _assignmentOrders.value = it }
        }
    }

    private fun saveAssessment() {
        runCatching {
            prefs?.edit()?.putString(KEY_TRC_STATE, _assessment.value.toJson().toString())?.apply()
        }
    }

    private fun savePeriodicLogs() {
        runCatching {
            val arr = JSONArray()
            _periodicLogs.value.take(100).forEach { arr.put(it.toJson()) }
            prefs?.edit()?.putString(KEY_TRC_PERIODIC_LOGS, arr.toString())?.apply()
        }
    }

    private fun saveAssignmentOrders() {
        runCatching {
            val arr = JSONArray()
            _assignmentOrders.value.take(50).forEach { arr.put(it.toJson()) }
            prefs?.edit()?.putString(KEY_TRC_ASSIGNMENT_ORDERS, arr.toString())?.apply()
        }
    }

    fun updateAssessment(transform: (TrcRapidAssessmentState) -> TrcRapidAssessmentState) {
        _assessment.value = transform(_assessment.value)
        saveAssessment()
    }

    fun resetAssessmentToBlank() {
        _assessment.value = defaultInitialAssessment()
        saveAssessment()
    }

    fun addUrgentNeed(
        category: UrgentNeedCategory,
        quantity: Int,
        unit: String,
        status: UrgentNeedStatus,
        notes: String
    ) {
        val item = UrgentNeedItem(
            category = category,
            quantity = quantity.coerceAtLeast(1),
            unit = unit.trim().ifBlank { category.defaultUnit },
            status = status,
            notes = notes.trim()
        )
        updateAssessment { it.copy(urgentNeeds = it.urgentNeeds + item) }
    }

    fun removeUrgentNeed(needId: String) {
        updateAssessment { it.copy(urgentNeeds = it.urgentNeeds.filterNot { n -> n.id == needId }) }
    }

    fun toggleUrgentNeedStatus(needId: String) {
        updateAssessment { current ->
            current.copy(
                urgentNeeds = current.urgentNeeds.map { n ->
                    if (n.id == needId) {
                        val next = if (n.status == UrgentNeedStatus.MENDESAK) {
                            UrgentNeedStatus.TERSEDIA
                        } else {
                            UrgentNeedStatus.MENDESAK
                        }
                        n.copy(status = next)
                    } else n
                }
            )
        }
    }

    fun addPeriodicReportLog(summary: String, reporterName: String): Result<TrcPeriodicUpdateLog> {
        val clean = summary.trim()
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Isi laporan berkala ke Pimpinan BPBD wajib diisi."))
        }
        val log = TrcPeriodicUpdateLog(
            timestampWib = nowWibString(),
            reporterName = reporterName.ifBlank { "Petugas TRC" },
            summary = clean,
            alertLevel = _assessment.value.alertLevel
        )
        _periodicLogs.value = listOf(log) + _periodicLogs.value
        savePeriodicLogs()
        return Result.success(log)
    }

    /**
     * Membaca otomatis seluruh daftar kontak ASN BPBD Kabupaten Mukomuko dari direktori tersinkronisasi
     * (OfficerAuthManager + OfficialAsnBpbdPersonnel) lengkap dengan pemetaan Kewenangan TRC (Perka BNPB 9/2008).
     */
    fun loadAllAsnTrcRoster(): List<TrcAsnMember> {
        val authRoster = runCatching {
            appContext?.let { OfficerAuthManager(it).getOfficerRoster() }.orEmpty()
        }.getOrDefault(emptyList())

        val mergedByNip = LinkedHashMap<String, TrcAsnMember>()

        // 1. Prioritas dari Roster Tersinkronisasi Cloud/Lokal (memuat perubahan kontak/jabatan terbaru)
        authRoster.forEach { profile ->
            val cleanNip = profile.nip.trim()
            if (cleanNip.isNotBlank() && profile.fullName.isNotBlank()) {
                val (authTitle, group) = TrcStandards.mapRoleToTrcAuthority(profile.role)
                mergedByNip[cleanNip.lowercase(Locale.US)] = TrcAsnMember(
                    fullName = profile.fullName.trim(),
                    nip = cleanNip,
                    officialRole = profile.role.ifBlank { OfficialAsnBpbdPersonnel.ROLE_STAF_LOGISTIK_TRC },
                    trcAuthorityTitle = authTitle,
                    authorityGroup = group,
                    unit = profile.unit.ifBlank { "BPBD Kab. Mukomuko" },
                    shift = profile.shift.ifBlank { "Shift Siaga 24 Jam" },
                    phone = profile.phone.trim()
                )
            }
        }

        // 2. Lengkapi dari daftar kanonik 34 ASN resmi bila belum ada di cache (menghormati tombstone hapus)
        val authManager = appContext?.let { runCatching { OfficerAuthManager(it) }.getOrNull() }
        OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.forEach { asn ->
            val cleanNip = asn.nip.trim()
            val key = cleanNip.lowercase(Locale.US)
            if (authManager?.isNipDeleted(cleanNip) == true) return@forEach
            if (key !in mergedByNip) {
                val (authTitle, group) = TrcStandards.mapRoleToTrcAuthority(asn.role)
                mergedByNip[key] = TrcAsnMember(
                    fullName = asn.name,
                    nip = cleanNip,
                    officialRole = asn.role,
                    trcAuthorityTitle = authTitle,
                    authorityGroup = group,
                    unit = asn.unit,
                    shift = asn.shift,
                    phone = asn.phone
                )
            }
        }

        val groupPriority = mapOf(
            "Pimpinan" to 0,
            "Administrasi" to 1,
            "Kaji Cepat" to 2,
            "TRC Lapangan" to 3
        )
        return mergedByNip.values.sortedWith(
            compareBy<TrcAsnMember> { groupPriority[it.authorityGroup] ?: 9 }
                .thenBy { it.fullName }
        )
    }

    /**
     * Membangun DalaAssessmentState utuh dari hasil Kaji Cepat TRC untuk sinkronisasi penuh ke Form DALA.
     */
    fun buildSyncedDalaState(
        trc: TrcRapidAssessmentState = _assessment.value,
        officerName: String = trc.leadOfficerName,
        officerNip: String = trc.leadOfficerNip
    ): DalaAssessmentState {
        val effDistricts = trc.effectiveDistricts
        val districtLabel = when {
            effDistricts.size == 1 -> "Kec. ${MukomukoVolunteerPoskoCatalog.normalizeDistrictName(effDistricts.first())}"
            effDistricts.size > 1 -> trc.formattedDistrictsLabel()
            else -> "Kabupaten Mukomuko"
        }

        val vulnerableEntries = buildList {
            if (trc.balita > 0) add(VulnerableGroupEntry(id = "trc-vg-balita", category = VulnerableGroupCategory.BALITA, count = trc.balita, notes = "Temuan Kaji Cepat TRC"))
            if (trc.ibuHamil > 0) add(VulnerableGroupEntry(id = "trc-vg-bumil", category = VulnerableGroupCategory.IBU_HAMIL, count = trc.ibuHamil, notes = "Temuan Kaji Cepat TRC"))
            if (trc.lansia > 0) add(VulnerableGroupEntry(id = "trc-vg-lansia", category = VulnerableGroupCategory.LANSIA, count = trc.lansia, notes = "Temuan Kaji Cepat TRC"))
            if (trc.disabilitas > 0) add(VulnerableGroupEntry(id = "trc-vg-disab", category = VulnerableGroupCategory.DISABILITAS, count = trc.disabilitas, notes = "Temuan Kaji Cepat TRC"))
        }

        val sites = if (trc.poskoActivated && trc.activatedPoskoName.isNotBlank()) {
            listOf(
                EvacuationSite(
                    id = "trc_${trc.incidentCode.lowercase(Locale.US)}",
                    locationName = trc.activatedPoskoName.trim(),
                    evacueeCount = trc.totalEvacuees,
                    notes = "Aktivasi TRC (${trc.alertLevel}) • Akses: ${trc.accessStatus}"
                )
            )
        } else {
            emptyList()
        }

        val combinedNarrative = buildString {
            if (trc.chronologyAndCause.isNotBlank()) {
                append("Kronologis & Penyebab: ")
                append(trc.chronologyAndCause.trim())
                append(".\n")
            }
            val effectsText = trc.formattedEffectsSummary()
            if (effectsText.isNotBlank()) {
                append("Akibat / Efek Bencana: ")
                append(effectsText)
                append(".\n")
            }
            append(trc.fieldFindingsNarrative.trim())
            if (trc.evacuationLocations.isNotBlank()) {
                append("\nLokasi Pengungsian Sementara: ")
                append(trc.evacuationLocations.trim())
                append(".")
            }
            if (trc.secondaryHazardRisk.isNotBlank()) {
                append("\nPotensi Bencana Susulan: ")
                append(trc.secondaryHazardRisk.trim())
                append(".")
            }
            if (trc.disruptedServices.isNotEmpty()) {
                append("\nGangguan Layanan Umum/Pemerintahan: ")
                append(trc.disruptedServices.joinToString(", "))
                append(".")
            }
            if (trc.availableResources.isNotBlank()) {
                append("\nSumber Daya Lapangan Tersedia: ")
                append(trc.availableResources.trim())
                append(".")
            }
            if (trc.crossSectorPartners.isNotEmpty()) {
                append("\nKoordinasi Lintas Sektor: ")
                append(trc.crossSectorPartners.joinToString(", "))
                append(".")
            }
            if (trc.initialActionsTaken.isNotBlank()) {
                append("\nPenanganan Awal TRC: ")
                append(trc.initialActionsTaken.trim())
            }
        }.trim()

        return DalaAssessmentState(
            assessmentId = "DALA-${trc.incidentCode}",
            disasterTitle = "${trc.disasterType} — ${trc.villageLocation.ifBlank { districtLabel }}",
            district = districtLabel,
            assessmentDate = nowWibString(),
            officerName = officerName.ifBlank { "Petugas TRC BPBD" },
            officerNip = officerNip,
            casualties = CasualtiesAndEvacueesData(
                dead = trc.dead,
                missing = trc.missing,
                heavyInjured = trc.heavyInjured,
                lightInjured = trc.lightInjured,
                totalEvacuees = trc.totalEvacuees,
                evacuationSites = sites,
                vulnerableGroups = vulnerableEntries
            ),
            damages = DamagesAndLossesData(
                houseHeavy = trc.houseHeavy,
                houseModerate = trc.houseModerate,
                houseLight = trc.houseLight,
                schoolUnits = trc.schoolUnits,
                puskesmasUnits = trc.puskesmasUnits,
                officeUnits = trc.officeUnits,
                roadMeters = trc.roadMeters,
                bridgeUnits = trc.bridgeUnits,
                irrigationMeters = trc.irrigationMeters,
                estimatedLossIdr = trc.estimatedLossIdr,
                damageDescription = combinedNarrative
            ),
            urgentNeeds = trc.urgentNeeds,
            submissionStatus = DalaAssessmentState.STATUS_DRAFT,
            lastAutoSavedAt = System.currentTimeMillis()
        )
    }

    /**
     * SINKRONISASI TERPADU:
     * 1. Menulis hasil Kaji Cepat TRC ke draft resmi Form DALA (`bpbd_dala_autosave_prefs`).
     * 2. Mensinkronkan Posko Lapangan TRC & jumlah pengungsi terpilah ke `PoskoLogisticsRepository`
     *    (termasuk Peta Sebaran Posko & Relawan dan Manajemen Posko 15+ Kecamatan).
     * 3. Memetakan stok Gudang Logistik yang relevan dengan temuan kebutuhan mendesak TRC.
     */
    fun syncToDalaAndPoskoLogistics(
        officerName: String,
        officerNip: String
    ): Result<TrcFullSyncResult> {
        val current = _assessment.value
        if (current.totalVulnerable > current.totalEvacuees && current.totalEvacuees > 0) {
            return Result.failure(
                IllegalArgumentException(
                    "Validasi Pengungsi Gagal: Total Kelompok Rentan (${current.totalVulnerable} jiwa) melebihi Total Pengungsi (${current.totalEvacuees} jiwa)."
                )
            )
        }

        val syncedDala = buildSyncedDalaState(
            trc = current,
            officerName = officerName,
            officerNip = officerNip
        )

        // 1. Tulis ke SharedPreferences Form DALA agar langsung terbuka utuh di Modul Pasca Bencana / DALA
        runCatching {
            dalaPrefs?.edit()?.putString(DALA_DRAFT_KEY, syncedDala.toJson())?.apply()
        }

        // 2. Sinkronkan Posko Baru TRC -> PoskoLogisticsRepository & Peta Relawan
        poskoRepository.syncDalaEvacuationSites(syncedDala)
        val latestLetterNo = _assignmentOrders.value.firstOrNull()?.letterNumber ?: ""
        val latestKalaksa = _assignmentOrders.value.firstOrNull()?.kalaksaName?.takeIf { it.isNotBlank() } ?: "RURI IRWANDI, ST, MT"
        poskoRepository.syncTrcApprovedFindings(
            report = current,
            assignmentLetterNumber = latestLetterNo,
            kalaksaName = latestKalaksa
        )

        // 3. Perbarui juga Posko Induk Kecamatan atau Posko DALA terkait dengan rincian kelompok rentan TRC
        val targetDalaUnitId = "${PoskoLogisticsRepository.DALA_POSKO_ID_PREFIX}trc_${current.incidentCode.lowercase(Locale.US)}"
        val targetUnit = poskoRepository.poskoUnits.value.firstOrNull { it.poskoId == targetDalaUnitId }
            ?: poskoRepository.poskoUnits.value.firstOrNull {
                it.district.equals(MukomukoVolunteerPoskoCatalog.normalizeDistrictName(current.district), ignoreCase = true)
            }

        if (targetUnit != null && current.totalVulnerable <= current.totalEvacuees) {
            poskoRepository.validateAndUpdatePoskoRefugees(
                poskoId = targetUnit.poskoId,
                totalJiwa = current.totalEvacuees,
                lansia = current.lansia,
                ibuHamil = current.ibuHamil,
                balita = current.balita,
                disabilitas = current.disabilitas,
                officerName = officerName.ifBlank { "Petugas TRC" }
            )
        }

        val now = nowWibString()
        updateAssessment {
            it.copy(
                lastSyncedDalaAt = now,
                lastSyncedPoskoAt = now,
                leadOfficerName = officerName.ifBlank { it.leadOfficerName },
                leadOfficerNip = officerNip.ifBlank { it.leadOfficerNip },
                activatedPoskoCode = targetUnit?.poskoCode ?: it.activatedPoskoCode
            )
        }

        return Result.success(
            TrcFullSyncResult(
                syncedDalaState = syncedDala,
                syncedPoskoCount = poskoRepository.poskoUnits.value.size,
                matchingWarehouseItems = findMatchingWarehouseStocks(current.urgentNeeds),
                syncedAtWib = now
            )
        )
    }

    /**
     * Menarik data terbaru dari Form DALA yang sudah diisi petugas ke dalam form Kaji Cepat TRC.
     */
    fun importFromExistingDalaDraft(): Boolean {
        val raw = dalaPrefs?.getString(DALA_DRAFT_KEY, null) ?: return false
        val dala = DalaAssessmentState.fromJson(raw) ?: return false
        val lansia = dala.casualties.vulnerableGroups.firstOrNull { it.category == VulnerableGroupCategory.LANSIA }?.count ?: 0
        val bumil = dala.casualties.vulnerableGroups.firstOrNull { it.category == VulnerableGroupCategory.IBU_HAMIL }?.count ?: 0
        val balita = dala.casualties.vulnerableGroups.firstOrNull { it.category == VulnerableGroupCategory.BALITA }?.count ?: 0
        val disab = dala.casualties.vulnerableGroups.firstOrNull { it.category == VulnerableGroupCategory.DISABILITAS }?.count ?: 0
        val firstSite = dala.casualties.evacuationSites.firstOrNull()

        updateAssessment { cur ->
            cur.copy(
                district = MukomukoVolunteerPoskoCatalog.normalizeDistrictName(dala.district),
                dead = dala.casualties.dead,
                missing = dala.casualties.missing,
                heavyInjured = dala.casualties.heavyInjured,
                lightInjured = dala.casualties.lightInjured,
                totalEvacuees = dala.casualties.totalEvacuees,
                lansia = lansia,
                ibuHamil = bumil,
                balita = balita,
                disabilitas = disab,
                houseHeavy = dala.damages.houseHeavy,
                houseModerate = dala.damages.houseModerate,
                houseLight = dala.damages.houseLight,
                schoolUnits = dala.damages.schoolUnits,
                puskesmasUnits = dala.damages.puskesmasUnits,
                officeUnits = dala.damages.officeUnits,
                roadMeters = dala.damages.roadMeters,
                bridgeUnits = dala.damages.bridgeUnits,
                irrigationMeters = dala.damages.irrigationMeters,
                estimatedLossIdr = dala.damages.estimatedLossIdr,
                fieldFindingsNarrative = dala.damages.damageDescription.ifBlank { cur.fieldFindingsNarrative },
                urgentNeeds = if (dala.urgentNeeds.isNotEmpty()) dala.urgentNeeds else cur.urgentNeeds,
                activatedPoskoName = firstSite?.locationName ?: cur.activatedPoskoName,
                lastSyncedDalaAt = "Ditarik dari DALA (${nowWibString()})"
            )
        }
        return true
    }

    /**
     * Mencocokkan daftar kebutuhan mendesak TRC dengan stok aktual di Gudang Logistik BPBD.
     */
    fun findMatchingWarehouseStocks(needs: List<UrgentNeedItem> = _assessment.value.urgentNeeds): List<PoskoLogisticCommodity> {
        val stocks = poskoRepository.logisticStocks.value
        if (needs.isEmpty()) return stocks
        val categoriesNeeded = needs.map {
            when (it.category) {
                UrgentNeedCategory.LOGISTIK -> "PANGAN"
                UrgentNeedCategory.MEDIS -> "MEDIS"
                UrgentNeedCategory.AIR_BERSIH -> "AIR_SANITASI"
                UrgentNeedCategory.TENDA -> "HUNIAN"
                UrgentNeedCategory.ALAT_BERAT -> "HUNIAN"
            }
        }.toSet()
        return stocks.filter { it.category in categoriesNeeded }.ifEmpty { stocks }
    }

    /**
     * Mengirim / mendroping stok logistik dari Gudang Utama BPBD langsung ke Posko hasil temuan TRC.
     */
    fun dispatchWarehouseItemForTrcFinding(
        commodityCode: String,
        quantity: Int,
        officerName: String
    ): Result<WarehouseMovementRecord> {
        val current = _assessment.value
        val destCode = current.activatedPoskoCode.ifBlank { "POSKO-MM-001" }
        val destName = current.activatedPoskoName.ifBlank { "Posko TRC Kec. ${current.district}" }
        return poskoRepository.dispatchStockToPosko(
            commodityCode = commodityCode,
            quantity = quantity,
            destinationPoskoCode = destCode,
            destinationPoskoName = destName,
            notes = "Droping Cepat sesuai Temuan Kaji Cepat TRC (${current.incidentCode} • ${current.disasterType})",
            officerName = officerName
        )
    }

    /**
     * Mencatat riwayat Surat Perintah Tugas TRC yang diterbitkan atas otorisasi Kalaksa BPBD.
     */
    fun recordAssignmentOrder(order: TrcAssignmentOrder) {
        _assignmentOrders.value = listOf(order) + _assignmentOrders.value.filterNot { it.orderId == order.orderId }
        saveAssignmentOrders()
    }

    /**
     * Menerbitkan Surat Perintah Tugas (SPT) TRC dengan penegakan RBAC & Aturan Mutlak SKPDB:
     * 1. HANYA Pejabat Tier 1 (Manajer Pusdalops-PB) dan Tier 2 (Kalaksa/Pengawas/Supervisor/Koord. Administrasi/IC/SKPDB)
     *    yang berwenang men-generate Surat Tugas TRC guna mencegah penyalahgunaan tugas dan kewenangan.
     * 2. Dalam status Tanggap Darurat (atau saat SKPDB Tanggap Darurat aktif) untuk SPT TRC/DALA,
     *    penerbitan SPT wajib tervalidasi terhadap kelengkapan SKPDB (IC, SK IC, SK SKPDB, Posko Utama, 4 Seksi)
     *    dan menautkan referensi legalitas SKPDB aktif.
     */
    fun issueAssignmentOrderAuthorized(
        officerRole: String?,
        order: TrcAssignmentOrder
    ): Result<TrcAssignmentOrder> {
        if (!com.example.security.UserRole.canGenerateTrcAssignmentOrder(officerRole)) {
            val resolvedTier = com.example.security.UserRole.fromRoleString(officerRole)
            return Result.failure(
                SecurityException(
                    "Akses Ditolak (${resolvedTier.tierCode}): Fungsi Generate Surat Perintah Tugas (SPT) TRC mutlak hanya dapat diakses oleh Pejabat Tier 1 (Manajer) dan Tier 2 (Kalaksa/Pengawas/Supervisor/Koordinator/IC/SKPDB) guna mencegah penyalahgunaan tugas dan kewenangan."
                )
            )
        }
        val ctx = appContext
        var finalOrder = order
        if (ctx != null && order.assignmentType != TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP) {
            val icsRepo = IncidentCommandRepository.getInstance(ctx)
            val icsRecord = icsRepo.incidentCommand.value
            val isTanggapDarurat = order.alertLevel.contains("TANGGAP DARURAT", ignoreCase = true) ||
                icsRecord.status.equals(IncidentCommandRecord.STATUS_TANGGAP_DARURAT, ignoreCase = true)
            if (isTanggapDarurat) {
                val validation = icsRecord.validateMandatorySkpdbRules(icsRepo.officersDirectory.value)
                if (!validation.isCompliant) {
                    return Result.failure(
                        IllegalStateException(
                            "ATURAN MUTLAK SKPDB TANGGAP DARURAT: Penerbitan SPT ${TrcStandards.sptTypeShortBadge(order.assignmentType)} ditolak karena kelengkapan SKPDB belum sah — ${validation.violations.first()}"
                        )
                    )
                }
                if (!order.assignmentBasisSummary.contains("Acuan SKPDB:", ignoreCase = true)) {
                    val skpdbRef = "Acuan SKPDB: SK ${icsRecord.skSkpdbNumber} • IC: ${icsRecord.icName} • Posko Utama: ${icsRecord.poskoUtamaName}"
                    finalOrder = order.copy(
                        assignmentBasisSummary = listOf(order.assignmentBasisSummary.trim(), skpdbRef)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")
                    )
                }
            }
        }
        recordAssignmentOrder(finalOrder)
        return Result.success(finalOrder)
    }

    private fun defaultInitialAssessment(): TrcRapidAssessmentState {
        // Tanpa data dummy: biarkan seluruh isian form kosong (Pra-Penetapan, SKPDB belum aktif).
        return TrcRapidAssessmentState(
            incidentCode = "TRC-MMK-${System.currentTimeMillis().toString().takeLast(6)}",
            isSkpdbActive = false,
            poskoActivated = false,
            urgentNeeds = emptyList()
        )
    }

    companion object {
        private const val PREFS_NAME = "sipagar_trc_rapid_assessment_prefs"
        private const val DALA_PREFS_NAME = "bpbd_dala_autosave_prefs"
        private const val DALA_DRAFT_KEY = "dala_assessment_draft_json"
        private const val KEY_TRC_STATE = "trc_rapid_assessment_state_json"
        private const val KEY_TRC_PERIODIC_LOGS = "trc_periodic_report_logs_json"
        private const val KEY_TRC_ASSIGNMENT_ORDERS = "trc_assignment_orders_json"

        @Volatile
        private var INSTANCE: TrcRapidAssessmentRepository? = null

        fun getInstance(context: Context): TrcRapidAssessmentRepository {
            return INSTANCE ?: synchronized(this) {
                val appCtx = context.applicationContext
                INSTANCE ?: TrcRapidAssessmentRepository(
                    prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                    dalaPrefs = appCtx.getSharedPreferences(DALA_PREFS_NAME, Context.MODE_PRIVATE),
                    appContext = appCtx,
                    poskoRepository = PoskoLogisticsRepository.getInstance(appCtx)
                ).also { INSTANCE = it }
            }
        }

        fun createForInMemoryTest(
            poskoRepository: PoskoLogisticsRepository = PoskoLogisticsRepository.createForInMemoryTest(),
            context: Context? = null
        ): TrcRapidAssessmentRepository {
            return TrcRapidAssessmentRepository(
                prefs = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                dalaPrefs = context?.getSharedPreferences(DALA_PREFS_NAME, Context.MODE_PRIVATE),
                appContext = context?.applicationContext,
                poskoRepository = poskoRepository
            )
        }

        fun resetForTesting() {
            synchronized(this) {
                INSTANCE = null
            }
        }
    }
}
