package com.example.util

import android.content.Context
import com.example.data.local.InitialDummyVolunteers
import com.example.data.local.MukomukoVolunteerPoskoCatalog
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.data.local.VolunteerEntity
import com.example.data.local.VolunteerSkills
import com.example.data.local.VolunteerStatus
import com.example.data.repository.DocumentSettingsRepository
import com.example.data.repository.PoskoLogisticsRepository
import com.example.data.repository.TrcAppointedVolunteer
import com.example.data.repository.TrcAsnMember
import com.example.data.repository.TrcAssignmentOrder
import com.example.data.repository.TrcLogisticsFollowUpRequest
import com.example.data.repository.TrcRapidAssessmentRepository
import com.example.data.repository.TrcStandards
import com.example.model.DocumentSettings
import com.example.model.UrgentNeedCategory
import com.example.model.UrgentNeedItem
import java.util.Locale

data class ResolvedRoleIdentity(
    val fullName: String,
    val nip: String = "",
    val volunteerId: String = "",
    val isVolunteer: Boolean = false,
    val officialRole: String = "",
    val authorityTitle: String = "",
    val skillsSummary: String = "",
    val companionText: String = "",
    val selectionBasis: String = ""
) {
    /**
     * Baris identitas resmi untuk dokumen cetak (NIP ASN dan/atau ID Relawan).
     */
    fun formattedIdLine(): String = buildString {
        if (nip.isNotBlank() && nip != "-") {
            append("NIP. $nip")
        }
        if (volunteerId.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append("ID Relawan: $volunteerId")
        }
    }.ifBlank { "-" }
}

data class LogisticsDistributionTeam(
    val kalaksaName: String,
    val kalaksaNip: String,
    val warehouseOfficer: ResolvedRoleIdentity,
    val trcDeliveryOfficer: ResolvedRoleIdentity,
    val poskoCoordinator: ResolvedRoleIdentity,
    val appointedVolunteers: List<TrcAppointedVolunteer>,
    val requiredSkills: List<String>,
    val divisionOfDutiesSummary: String
)

data class VolunteerEligibilityAssessment(
    val volunteer: VolunteerEntity,
    val eligible: Boolean,
    val score: Int,
    val matchedSkills: List<String>,
    val reasons: List<String>,
    val exclusionReason: String = ""
)

data class SptDeploymentRecommendation(
    val assignedPersonnel: List<TrcAsnMember>,
    val assignedVolunteers: List<TrcAppointedVolunteer>,
    val requiredSkills: List<String>,
    val basisSummary: String
)

/**
 * Mesin Auto-Sinkronisasi Penugasan Personil ASN (Nama & NIP) dan Relawan (ID Relawan)
 * berdasarkan Keahlian, Lokasi/Posko, Kesiapan Lapangan, Kewenangan (RBAC), dan Pembagian Tugas (Segregation of Duties).
 */
object PersonnelAutoSyncResolver {

    @Volatile
    private var cachedVolunteers: List<VolunteerEntity> = emptyList()

    fun updateCachedVolunteers(volunteers: List<VolunteerEntity>) {
        if (volunteers.isNotEmpty()) {
            cachedVolunteers = volunteers
        }
    }

    fun getCachedOrSeededVolunteers(): List<VolunteerEntity> {
        return cachedVolunteers.ifEmpty { InitialDummyVolunteers.getDummyVolunteers() }
    }

    fun buildDefaultAsnRoster(): List<TrcAsnMember> {
        val groupPriority = mapOf(
            "Pimpinan" to 0,
            "Administrasi" to 1,
            "Kaji Cepat" to 2,
            "TRC Lapangan" to 3
        )
        return OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.map { asn ->
            val (authTitle, group) = TrcStandards.mapRoleToTrcAuthority(asn.role)
            TrcAsnMember(
                fullName = asn.name,
                nip = asn.nip,
                officialRole = asn.role,
                trcAuthorityTitle = authTitle,
                authorityGroup = group,
                unit = asn.unit,
                shift = asn.shift,
                phone = asn.phone
            )
        }.sortedWith(
            compareBy<TrcAsnMember> { groupPriority[it.authorityGroup] ?: 9 }
                .thenBy { it.fullName }
        )
    }

    fun inferRequiredSkills(
        disasterType: String = "",
        notes: String = "",
        requests: List<TrcLogisticsFollowUpRequest> = emptyList(),
        urgentNeeds: List<UrgentNeedItem> = emptyList()
    ): List<String> {
        val detected = linkedSetOf<String>()
        val combinedText = buildString {
            append(disasterType).append(' ')
            append(notes).append(' ')
            requests.forEach {
                append(it.itemName).append(' ')
                    .append(it.commodityCode).append(' ')
                    .append(it.notes).append(' ')
            }
            urgentNeeds.forEach {
                append(it.category.label).append(' ').append(it.notes).append(' ')
            }
        }.lowercase(Locale.ROOT)

        urgentNeeds.forEach { need ->
            when (need.category) {
                UrgentNeedCategory.MEDIS -> detected += VolunteerSkills.MEDIS
                UrgentNeedCategory.ALAT_BERAT -> {
                    detected += VolunteerSkills.ALAT_BERAT
                    detected += VolunteerSkills.SAR
                }
                UrgentNeedCategory.LOGISTIK -> {
                    detected += VolunteerSkills.LOGISTIK
                    detected += VolunteerSkills.DAPUR_UMUM
                }
                UrgentNeedCategory.AIR_BERSIH -> detected += VolunteerSkills.LOGISTIK
                UrgentNeedCategory.TENDA -> {
                    detected += VolunteerSkills.SAR
                    detected += VolunteerSkills.LOGISTIK
                }
            }
        }

        if (combinedText.contains("obat") || combinedText.contains("medis") ||
            combinedText.contains("p3k") || combinedText.contains("vitamin") ||
            combinedText.contains("salep") || combinedText.contains("luka") ||
            combinedText.contains("korban") || combinedText.contains("kesehatan") ||
            combinedText.contains("puskesmas")
        ) {
            detected += VolunteerSkills.MEDIS
        }
        if (combinedText.contains("alat berat") || combinedText.contains("excavator") ||
            combinedText.contains("bulldozer") || combinedText.contains("chainsaw") ||
            combinedText.contains("longsor") || combinedText.contains("material") ||
            combinedText.contains("jalan") || combinedText.contains("pohon tumbang")
        ) {
            detected += VolunteerSkills.ALAT_BERAT
            detected += VolunteerSkills.SAR
        }
        if (combinedText.contains("sembako") || combinedText.contains("pangan") ||
            combinedText.contains("makanan") || combinedText.contains("dapur") ||
            combinedText.contains("beras") || combinedText.contains("logistik") ||
            combinedText.contains("air bersih") || combinedText.contains("air") ||
            combinedText.contains("tenda") || combinedText.contains("pengungsi")
        ) {
            detected += VolunteerSkills.LOGISTIK
            if (combinedText.contains("sembako") || combinedText.contains("makanan") || combinedText.contains("dapur")) {
                detected += VolunteerSkills.DAPUR_UMUM
            }
        }
        if (combinedText.contains("banjir") || combinedText.contains("evakuasi") ||
            combinedText.contains("sar") || combinedText.contains("perahu") ||
            combinedText.contains("gempa") || combinedText.contains("karhutla") ||
            combinedText.contains("kebakaran") || combinedText.contains("hanyut")
        ) {
            detected += VolunteerSkills.SAR
        }
        if (combinedText.contains("trauma") || combinedText.contains("psikososial") ||
            combinedText.contains("balita") || combinedText.contains("lansia") ||
            combinedText.contains("ibu hamil") || combinedText.contains("anak")
        ) {
            detected += VolunteerSkills.PSIKOSOSIAL
        }

        if (detected.isEmpty()) {
            detected += VolunteerSkills.LOGISTIK
            detected += VolunteerSkills.SAR
        }
        return detected.toList()
    }

    fun assessVolunteerEligibility(
        volunteer: VolunteerEntity,
        targetDistrict: String,
        targetPoskoName: String = "",
        requiredSkills: List<String> = emptyList()
    ): VolunteerEligibilityAssessment {
        val normalizedTargetDistrict = if (targetDistrict.isNotBlank()) {
            MukomukoVolunteerPoskoCatalog.normalizeDistrictName(targetDistrict)
        } else ""
        val statusEnum = volunteer.statusEnum()

        if (!volunteer.isActive) {
            return VolunteerEligibilityAssessment(
                volunteer = volunteer,
                eligible = false,
                score = -100,
                matchedSkills = emptyList(),
                reasons = emptyList(),
                exclusionReason = "Status relawan non-aktif"
            )
        }
        if (volunteer.needsAssistance) {
            return VolunteerEligibilityAssessment(
                volunteer = volunteer,
                eligible = false,
                score = -50,
                matchedSkills = emptyList(),
                reasons = emptyList(),
                exclusionReason = "Sedang membutuhkan bantuan lapangan (dikecualikan dari penugasan baru)"
            )
        }
        if (statusEnum == VolunteerStatus.PENDING || statusEnum == VolunteerStatus.DONE) {
            return VolunteerEligibilityAssessment(
                volunteer = volunteer,
                eligible = false,
                score = -20,
                matchedSkills = emptyList(),
                reasons = emptyList(),
                exclusionReason = if (statusEnum == VolunteerStatus.PENDING) {
                    "Belum terverifikasi admin Pusdalops"
                } else {
                    "Masa penugasan selesai"
                }
            )
        }

        var score = 0
        val reasons = mutableListOf<String>()
        val matchedSkills = requiredSkills.filter { reqSkill ->
            VolunteerSkills.matchesSkillFilter(volunteer.skillsCsv, reqSkill)
        }
        if (matchedSkills.isNotEmpty()) {
            score += matchedSkills.size * 40
            reasons += "Keahlian sesuai (${matchedSkills.joinToString(", ")})"
        }

        val volEffectiveDistrict = MukomukoVolunteerPoskoCatalog.normalizeDistrictName(volunteer.effectivePoskoDistrict())
        val volHomeDistrict = MukomukoVolunteerPoskoCatalog.normalizeDistrictName(volunteer.homeDistrict)
        if (normalizedTargetDistrict.isNotBlank() && volEffectiveDistrict.equals(normalizedTargetDistrict, ignoreCase = true)) {
            score += 30
            reasons += "Bertugas di Kec. $normalizedTargetDistrict"
        } else if (normalizedTargetDistrict.isNotBlank() && volHomeDistrict.equals(normalizedTargetDistrict, ignoreCase = true)) {
            score += 15
            reasons += "Domisili Kec. $normalizedTargetDistrict"
        }

        if (targetPoskoName.isNotBlank() && volunteer.assignedPoskoName.isNotBlank() &&
            (volunteer.assignedPoskoName.contains(targetPoskoName, ignoreCase = true) ||
                targetPoskoName.contains(volunteer.assignedPoskoName, ignoreCase = true))
        ) {
            score += 20
            reasons += "Terplot di Posko tujuan"
        }

        if (volunteer.isCurrentlyCheckedInAtPosko()) {
            score += 25
            reasons += "Sudah Check-in Posko"
        } else if (statusEnum == VolunteerStatus.ASSIGNED) {
            score += 15
            reasons += "Status Ditugaskan"
        } else if (statusEnum == VolunteerStatus.VERIFIED) {
            score += 8
            reasons += "Terverifikasi Siap Tugas"
        }

        return VolunteerEligibilityAssessment(
            volunteer = volunteer,
            eligible = true,
            score = score,
            matchedSkills = matchedSkills,
            reasons = reasons
        )
    }

    fun rankVolunteersForDeployment(
        volunteers: List<VolunteerEntity>,
        targetDistrict: String,
        targetPoskoName: String = "",
        requiredSkills: List<String> = emptyList()
    ): List<VolunteerEligibilityAssessment> {
        return volunteers
            .map { assessVolunteerEligibility(it, targetDistrict, targetPoskoName, requiredSkills) }
            .sortedWith(
                compareByDescending<VolunteerEligibilityAssessment> { it.eligible }
                    .thenByDescending { it.score }
                    .thenByDescending { it.matchedSkills.size }
                    .thenBy { it.volunteer.id }
            )
    }

    /**
     * Mencocokkan nama/NIP petugas mentah ke roster ASN agar selalu menghasilkan Nama + NIP sinkron.
     */
    fun resolveCanonicalAsnMember(
        rawName: String = "",
        rawNip: String = "",
        roster: List<TrcAsnMember>,
        defaultRole: String = OfficialAsnBpbdPersonnel.ROLE_OPERATOR
    ): TrcAsnMember? {
        val (cleanPassedName, embeddedNip) = OfficialAsnBpbdPersonnel.extractCleanNameAndNip(rawName)
        val effectiveNip = rawNip.trim().takeIf { it.isNotBlank() && it != "-" } ?: embeddedNip
        val effectiveName = cleanPassedName.ifBlank { rawName.trim() }

        if (effectiveNip.isNotBlank()) {
            roster.firstOrNull { it.nip.equals(effectiveNip, ignoreCase = true) }?.let { return it }
        }
        if (effectiveName.isNotBlank() && effectiveName != "-" &&
            !effectiveName.equals("Petugas Pusdalops", ignoreCase = true) &&
            !effectiveName.equals("Petugas Gudang BPBD", ignoreCase = true) &&
            !effectiveName.equals("PETUGAS TRC LAPANGAN", ignoreCase = true)
        ) {
            roster.firstOrNull { it.fullName.equals(effectiveName, ignoreCase = true) }?.let { return it }
            val basePassed = effectiveName.substringBefore(",").trim()
            if (basePassed.length >= 4) {
                roster.firstOrNull {
                    it.fullName.substringBefore(",").trim().equals(basePassed, ignoreCase = true) ||
                        it.fullName.startsWith(basePassed, ignoreCase = true)
                }?.let { return it }
            }
            val canonical = OfficialAsnBpbdPersonnel.findByNipOrName(effectiveNip.ifBlank { effectiveName })
            if (canonical != null) {
                val (authTitle, group) = TrcStandards.mapRoleToTrcAuthority(canonical.role)
                return TrcAsnMember(
                    fullName = canonical.name,
                    nip = canonical.nip,
                    officialRole = canonical.role,
                    trcAuthorityTitle = authTitle,
                    authorityGroup = group,
                    unit = canonical.unit,
                    shift = canonical.shift,
                    phone = canonical.phone
                )
            }
            if (effectiveNip.isNotBlank()) {
                val (authTitle, group) = TrcStandards.mapRoleToTrcAuthority(defaultRole)
                return TrcAsnMember(
                    fullName = effectiveName,
                    nip = effectiveNip,
                    officialRole = defaultRole,
                    trcAuthorityTitle = authTitle,
                    authorityGroup = group,
                    unit = "BPBD Kab. Mukomuko",
                    shift = "Shift Siaga 24 Jam",
                    phone = ""
                )
            }
        }
        return null
    }

    /**
     * Auto-sinkronisasi Tim Penyalur Logistik & Surat Jalan berdasarkan:
     * 1. Kewenangan & Pemisahan Tugas (Kalaksa != Gudang != Kurir TRC != Koordinator Posko).
     * 2. Sinkronisasi Nama & NIP ASN dari Roster Resmi / DocumentSettings.
     * 3. Penunjukan Relawan (Nama & ID Relawan) apabila relevan dengan keahlian komoditas, wilayah Posko, & kesiapan.
     */
    fun resolveLogisticsDistributionTeam(
        requests: List<TrcLogisticsFollowUpRequest>,
        rawOfficerName: String = "",
        rawOfficerNip: String = "",
        rawOfficerRole: String = "",
        kalaksaName: String = "RURI IRWANDI, ST, MT",
        kalaksaNip: String = "197906072006041011",
        koordAdminName: String = "AAN FITRADINATA, SE",
        koordAdminNip: String = "197903122006041007",
        allAsnRoster: List<TrcAsnMember> = buildDefaultAsnRoster(),
        volunteers: List<VolunteerEntity> = emptyList(),
        assignmentOrders: List<TrcAssignmentOrder> = emptyList(),
        poskoUpdatedByOfficer: String = "",
        overrideWarehouseNip: String = "",
        overrideCourierNip: String = "",
        overrideCourierVolunteerId: String = "",
        overridePoskoCoordNip: String = "",
        overridePoskoCoordVolunteerId: String = "",
        includeSkilledVolunteers: Boolean = true,
        manualVolunteerIds: Set<String> = emptySet()
    ): LogisticsDistributionTeam {
        val roster = allAsnRoster.ifEmpty { buildDefaultAsnRoster() }
        val primary = requests.firstOrNull()
        val targetDistrict = primary?.district.orEmpty().ifBlank { "Kota Mukomuko" }
        val targetPoskoName = primary?.poskoName.orEmpty()
        val requiredSkills = inferRequiredSkills(
            notes = requests.joinToString(" ") { "${it.itemName} ${it.notes}" },
            requests = requests
        )

        val resolvedKalaksaMember = resolveCanonicalAsnMember(
            rawName = kalaksaName,
            rawNip = kalaksaNip,
            roster = roster,
            defaultRole = OfficialAsnBpbdPersonnel.ROLE_PENGAWAS
        )
        val finalKalaksaName = resolvedKalaksaMember?.fullName ?: kalaksaName.ifBlank { "RURI IRWANDI, ST, MT" }
        val finalKalaksaNip = resolvedKalaksaMember?.nip ?: kalaksaNip.ifBlank { "197906072006041011" }

        val usedNips = mutableSetOf(finalKalaksaNip.lowercase(Locale.ROOT))
        val usedVolunteerIds = mutableSetOf<String>()

        // 1. OTORITAS GUDANG BPBD (Yang Menyerahkan)
        val warehouseAsn = run {
            if (overrideWarehouseNip.isNotBlank()) {
                roster.firstOrNull { it.nip.equals(overrideWarehouseNip, ignoreCase = true) }
            } else {
                null
            }
        } ?: run {
            val activeCandidate = resolveCanonicalAsnMember(
                rawName = rawOfficerName,
                rawNip = rawOfficerNip,
                roster = roster,
                defaultRole = rawOfficerRole.ifBlank { OfficialAsnBpbdPersonnel.ROLE_KOORD_ADMINISTRASI }
            )
            if (activeCandidate != null && !activeCandidate.nip.equals(finalKalaksaNip, ignoreCase = true)) {
                activeCandidate
            } else {
                resolveCanonicalAsnMember(
                    rawName = koordAdminName,
                    rawNip = koordAdminNip,
                    roster = roster,
                    defaultRole = OfficialAsnBpbdPersonnel.ROLE_KOORD_ADMINISTRASI
                ) ?: roster.firstOrNull {
                    it.authorityGroup == "Administrasi" && it.nip.lowercase(Locale.ROOT) !in usedNips
                } ?: roster.first { it.nip.lowercase(Locale.ROOT) !in usedNips }
            }
        }
        usedNips += warehouseAsn.nip.lowercase(Locale.ROOT)

        val warehouseOfficer = ResolvedRoleIdentity(
            fullName = warehouseAsn.fullName,
            nip = warehouseAsn.nip,
            isVolunteer = false,
            officialRole = warehouseAsn.officialRole,
            authorityTitle = "Otoritas Gudang & Administrasi Logistik",
            selectionBasis = if (rawOfficerName.isNotBlank() &&
                warehouseAsn.fullName.equals(
                    OfficialAsnBpbdPersonnel.extractCleanNameAndNip(rawOfficerName).first.ifBlank { rawOfficerName },
                    ignoreCase = true
                )
            ) {
                "Petugas aktif berwenang (auto-sinkron NIP)"
            } else {
                "Koordinator Administrasi & Logistik BPBD"
            }
        )

        // Skor kandidat relawan berdasarkan keahlian komoditas, wilayah, check-in, & status aktif
        val rankedVolunteers = rankVolunteersForDeployment(
            volunteers = volunteers,
            targetDistrict = targetDistrict,
            targetPoskoName = targetPoskoName,
            requiredSkills = requiredSkills
        )
        val eligibleVolunteers = rankedVolunteers.filter { it.eligible }

        // 2. TIM REAKSI CEPAT (TRC) — Petugas Penyalur / Pengantar
        val matchingOrder = assignmentOrders.firstOrNull { order ->
            primary != null && (
                (primary.trcReportId.isNotBlank() && order.incidentCode.equals(primary.trcReportId, ignoreCase = true)) ||
                    (primary.assignmentLetterNumber.isNotBlank() && order.letterNumber.equals(primary.assignmentLetterNumber, ignoreCase = true))
                )
        } ?: assignmentOrders.firstOrNull { order ->
            MukomukoVolunteerPoskoCatalog.normalizeDistrictName(order.locationDistrict)
                .equals(MukomukoVolunteerPoskoCatalog.normalizeDistrictName(targetDistrict), ignoreCase = true)
        }

        val overrideCourierVol = overrideCourierVolunteerId.takeIf { it.isNotBlank() }?.let { id ->
            volunteers.firstOrNull { it.id.equals(id, ignoreCase = true) }
        }
        val trcCourierAsn: TrcAsnMember? = if (overrideCourierVol == null) {
            (overrideCourierNip.takeIf { it.isNotBlank() }?.let { nip ->
                roster.firstOrNull { it.nip.equals(nip, ignoreCase = true) }
            })
                ?: matchingOrder?.assignedPersonnel
                    ?.filter { it.nip.lowercase(Locale.ROOT) !in usedNips }
                    ?.sortedWith(compareBy {
                        when (it.authorityGroup) {
                            "TRC Lapangan" -> 0
                            "Kaji Cepat" -> 1
                            "Administrasi" -> 2
                            else -> 3
                        }
                    })
                    ?.firstOrNull()
                ?: roster
                    .filter { it.nip.lowercase(Locale.ROOT) !in usedNips }
                    .sortedWith(compareBy<TrcAsnMember> {
                        when (it.authorityGroup) {
                            "TRC Lapangan" -> 0
                            "Kaji Cepat" -> 1
                            "Administrasi" -> 2
                            else -> 3
                        }
                    }.thenBy { it.fullName })
                    .firstOrNull()
        } else {
            null
        }

        val trcDeliveryOfficer: ResolvedRoleIdentity = when {
            overrideCourierVol != null -> {
                usedVolunteerIds += overrideCourierVol.id.lowercase(Locale.ROOT)
                ResolvedRoleIdentity(
                    fullName = overrideCourierVol.fullName,
                    volunteerId = overrideCourierVol.id,
                    isVolunteer = true,
                    officialRole = "Relawan (${overrideCourierVol.organization})",
                    authorityTitle = "Relawan Penyalur / Pengawal Logistik",
                    skillsSummary = overrideCourierVol.skillsList().joinToString(", "),
                    selectionBasis = "Ditunjuk sebagai petugas pengantar sesuai keahlian"
                )
            }
            trcCourierAsn != null -> {
                usedNips += trcCourierAsn.nip.lowercase(Locale.ROOT)
                val fromSpt = matchingOrder?.assignedPersonnel?.any { it.nip.equals(trcCourierAsn.nip, ignoreCase = true) } == true
                ResolvedRoleIdentity(
                    fullName = trcCourierAsn.fullName,
                    nip = trcCourierAsn.nip,
                    isVolunteer = false,
                    officialRole = trcCourierAsn.officialRole,
                    authorityTitle = trcCourierAsn.trcAuthorityTitle,
                    selectionBasis = if (fromSpt) {
                        "Tersinkron dari SPT TRC ${matchingOrder?.letterNumber.orEmpty()}"
                    } else {
                        "Auto-sinkron TRC Lapangan (pemisahan tugas dari Otoritas Gudang)"
                    }
                )
            }
            eligibleVolunteers.isNotEmpty() -> {
                val leadVol = eligibleVolunteers.first().volunteer
                usedVolunteerIds += leadVol.id.lowercase(Locale.ROOT)
                ResolvedRoleIdentity(
                    fullName = leadVol.fullName,
                    volunteerId = leadVol.id,
                    isVolunteer = true,
                    officialRole = "Relawan (${leadVol.organization})",
                    authorityTitle = "Relawan Penyalur / Pengawal Logistik",
                    skillsSummary = leadVol.skillsList().joinToString(", "),
                    selectionBasis = eligibleVolunteers.first().reasons.joinToString(" • ")
                )
            }
            else -> {
                ResolvedRoleIdentity(
                    fullName = warehouseAsn.fullName,
                    nip = warehouseAsn.nip,
                    isVolunteer = false,
                    officialRole = warehouseAsn.officialRole,
                    authorityTitle = "Petugas Penyalur TRC",
                    selectionBasis = "Fallback personil tunggal"
                )
            }
        }

        // 3. KOORDINATOR POSKO PENERIMA (Yang Menerima di Lokasi)
        val overridePoskoVol = overridePoskoCoordVolunteerId.takeIf { it.isNotBlank() }?.let { id ->
            volunteers.firstOrNull { it.id.equals(id, ignoreCase = true) }
        }
        val poskoOfficerFromHistory = poskoUpdatedByOfficer
            .takeUnless {
                it.startsWith("TRC (Acc Kalaksa", ignoreCase = true) ||
                    it.equals("Petugas Posko", ignoreCase = true) ||
                    it.equals("Petugas TRC", ignoreCase = true)
            }
            ?.let { raw ->
                resolveCanonicalAsnMember(rawName = raw, roster = roster)
            }
            ?.takeIf { it.nip.lowercase(Locale.ROOT) !in usedNips }

        val poskoCoordAsn: TrcAsnMember? = if (overridePoskoVol == null) {
            (overridePoskoCoordNip.takeIf { it.isNotBlank() }?.let { nip ->
                roster.firstOrNull { it.nip.equals(nip, ignoreCase = true) }
            })
                ?: poskoOfficerFromHistory
                ?: roster
                    .filter { it.nip.lowercase(Locale.ROOT) !in usedNips }
                    .sortedWith(compareBy<TrcAsnMember> {
                        when {
                            it.officialRole.contains("Koord", ignoreCase = true) -> 0
                            it.officialRole.contains("Supervisor", ignoreCase = true) -> 1
                            it.authorityGroup == "Administrasi" -> 2
                            it.authorityGroup == "TRC Lapangan" -> 3
                            it.authorityGroup == "Kaji Cepat" -> 4
                            else -> 5
                        }
                    }.thenBy { it.fullName })
                    .firstOrNull()
        } else {
            null
        }

        // Cari Relawan yang sedang check-in / ditugaskan di Posko penerima (jika ada)
        val checkedInPoskoVolunteer = eligibleVolunteers
            .firstOrNull { assess ->
                val v = assess.volunteer
                v.id.lowercase(Locale.ROOT) !in usedVolunteerIds &&
                    MukomukoVolunteerPoskoCatalog.normalizeDistrictName(v.effectivePoskoDistrict())
                        .equals(MukomukoVolunteerPoskoCatalog.normalizeDistrictName(targetDistrict), ignoreCase = true) &&
                    (v.isCurrentlyCheckedInAtPosko() || v.statusEnum() == VolunteerStatus.ASSIGNED)
            }

        val poskoCoordinator: ResolvedRoleIdentity = when {
            overridePoskoVol != null -> {
                usedVolunteerIds += overridePoskoVol.id.lowercase(Locale.ROOT)
                ResolvedRoleIdentity(
                    fullName = overridePoskoVol.fullName,
                    volunteerId = overridePoskoVol.id,
                    isVolunteer = true,
                    officialRole = "Koordinator Relawan Posko (${overridePoskoVol.organization})",
                    authorityTitle = "Penerima Logistik di ${targetPoskoName.ifBlank { "Posko $targetDistrict" }}",
                    skillsSummary = overridePoskoVol.skillsList().joinToString(", "),
                    selectionBasis = "Ditunjuk sebagai Koordinator Penerima di Posko"
                )
            }
            poskoCoordAsn != null -> {
                usedNips += poskoCoordAsn.nip.lowercase(Locale.ROOT)
                val companionVol = if (includeSkilledVolunteers) checkedInPoskoVolunteer?.volunteer else null
                val companionLabel = companionVol?.let {
                    usedVolunteerIds += it.id.lowercase(Locale.ROOT)
                    "Didampingi ${it.fullName} (ID Relawan: ${it.id})"
                }.orEmpty()
                ResolvedRoleIdentity(
                    fullName = poskoCoordAsn.fullName,
                    nip = poskoCoordAsn.nip,
                    volunteerId = companionVol?.id.orEmpty(),
                    isVolunteer = false,
                    officialRole = poskoCoordAsn.officialRole,
                    authorityTitle = "Koordinator Penerima Posko $targetDistrict",
                    companionText = companionLabel,
                    selectionBasis = buildString {
                        append("Auto-sinkron Koordinator Posko (kewenangan terpisah dari Pengirim & Pengantar)")
                        if (companionVol != null) {
                            append(" + Relawan Posko Check-in (${companionVol.id})")
                        }
                    }
                )
            }
            checkedInPoskoVolunteer != null -> {
                val v = checkedInPoskoVolunteer.volunteer
                usedVolunteerIds += v.id.lowercase(Locale.ROOT)
                ResolvedRoleIdentity(
                    fullName = v.fullName,
                    volunteerId = v.id,
                    isVolunteer = true,
                    officialRole = "Koordinator Relawan Posko (${v.organization})",
                    authorityTitle = "Penerima Logistik di ${targetPoskoName.ifBlank { "Posko $targetDistrict" }}",
                    skillsSummary = v.skillsList().joinToString(", "),
                    selectionBasis = checkedInPoskoVolunteer.reasons.joinToString(" • ")
                )
            }
            else -> {
                ResolvedRoleIdentity(
                    fullName = koordAdminName.ifBlank { warehouseAsn.fullName },
                    nip = koordAdminNip.ifBlank { warehouseAsn.nip },
                    isVolunteer = false,
                    officialRole = OfficialAsnBpbdPersonnel.ROLE_KOORD_ADMINISTRASI,
                    authorityTitle = "Koordinator Posko Penerima",
                    selectionBasis = "Fallback Koordinator Administrasi"
                )
            }
        }

        // 4. RELAWAN PENDAMPING YANG DITUNJUK BERDASARKAN KEAHLIAN & PERTIMBANGAN LAPANGAN
        val appointedVolunteers: List<TrcAppointedVolunteer> = buildList {
            if (manualVolunteerIds.isNotEmpty()) {
                volunteers
                    .filter { it.id in manualVolunteerIds }
                    .forEach { v ->
                        val assess = assessVolunteerEligibility(v, targetDistrict, targetPoskoName, requiredSkills)
                        add(
                            TrcAppointedVolunteer(
                                volunteerId = v.id,
                                fullName = v.fullName,
                                organization = v.organization,
                                skills = v.skillsList(),
                                assignedPosko = v.effectivePoskoName(),
                                district = v.effectivePoskoDistrict(),
                                assignmentRole = deriveVolunteerLogisticsRole(v, requiredSkills),
                                appointmentReason = assess.reasons.joinToString(" • ").ifBlank {
                                    "Ditunjuk petugas gudang sesuai kebutuhan distribusi"
                                },
                                checkedInAtPosko = v.isCurrentlyCheckedInAtPosko()
                            )
                        )
                    }
            } else if (includeSkilledVolunteers) {
                // Sertakan relawan Posko yang sudah terikat di Slot 3 bila belum masuk
                checkedInPoskoVolunteer?.takeIf { poskoCoordinator.volunteerId == it.volunteer.id && !poskoCoordinator.isVolunteer }?.let { assess ->
                    val v = assess.volunteer
                    add(
                        TrcAppointedVolunteer(
                            volunteerId = v.id,
                            fullName = v.fullName,
                            organization = v.organization,
                            skills = v.skillsList(),
                            assignedPosko = v.effectivePoskoName(),
                            district = v.effectivePoskoDistrict(),
                            assignmentRole = "Petugas Penerima Posko Tujuan",
                            appointmentReason = assess.reasons.joinToString(" • "),
                            checkedInAtPosko = v.isCurrentlyCheckedInAtPosko()
                        )
                    )
                }

                // Pilih relawan pendamping pengawalan/teknis sesuai keahlian komoditas (max 2 total)
                eligibleVolunteers
                    .filter { it.volunteer.id.lowercase(Locale.ROOT) !in usedVolunteerIds && it.matchedSkills.isNotEmpty() }
                    .take(2 - size)
                    .forEach { assess ->
                        val v = assess.volunteer
                        usedVolunteerIds += v.id.lowercase(Locale.ROOT)
                        add(
                            TrcAppointedVolunteer(
                                volunteerId = v.id,
                                fullName = v.fullName,
                                organization = v.organization,
                                skills = v.skillsList(),
                                assignedPosko = v.effectivePoskoName(),
                                district = v.effectivePoskoDistrict(),
                                assignmentRole = deriveVolunteerLogisticsRole(v, requiredSkills),
                                appointmentReason = assess.reasons.joinToString(" • "),
                                checkedInAtPosko = v.isCurrentlyCheckedInAtPosko()
                            )
                        )
                    }
            }
        }

        // Jika ada relawan pendamping pengawalan untuk TRC dan Slot 2 adalah ASN, tambahkan label pendamping ringkas
        val escortVol = appointedVolunteers.firstOrNull { it.volunteerId != poskoCoordinator.volunteerId || poskoCoordinator.isVolunteer }
        val finalCourierOfficer = if (!trcDeliveryOfficer.isVolunteer && escortVol != null) {
            trcDeliveryOfficer.copy(
                companionText = "Relawan: ${escortVol.fullName} (ID: ${escortVol.volunteerId} • ${escortVol.skillsLabel()})"
            )
        } else {
            trcDeliveryOfficer
        }

        val summary = buildString {
            append("Gudang: ${warehouseOfficer.fullName} (NIP. ${warehouseOfficer.nip}) | ")
            append("Pengantar TRC: ${finalCourierOfficer.fullName} (${finalCourierOfficer.formattedIdLine()}) | ")
            append("Penerima Posko: ${poskoCoordinator.fullName} (${poskoCoordinator.formattedIdLine()})")
            if (appointedVolunteers.isNotEmpty()) {
                append(" | Relawan Ditunjuk (${appointedVolunteers.size}): ")
                append(appointedVolunteers.joinToString("; ") { "${it.fullName} [${it.volunteerId} - ${it.skillsLabel()}]" })
            }
            if (requiredSkills.isNotEmpty()) {
                append(" • Keahlian Acuan: ${requiredSkills.joinToString(", ")}")
            }
        }

        return LogisticsDistributionTeam(
            kalaksaName = finalKalaksaName,
            kalaksaNip = finalKalaksaNip,
            warehouseOfficer = warehouseOfficer,
            trcDeliveryOfficer = finalCourierOfficer,
            poskoCoordinator = poskoCoordinator,
            appointedVolunteers = appointedVolunteers,
            requiredSkills = requiredSkills,
            divisionOfDutiesSummary = summary
        )
    }

    private fun deriveVolunteerLogisticsRole(volunteer: VolunteerEntity, requiredSkills: List<String>): String {
        val skills = volunteer.skillsList()
        return when {
            requiredSkills.contains(VolunteerSkills.ALAT_BERAT) &&
                skills.any { it.contains("Alat Berat", ignoreCase = true) } ->
                "Pendamping Alat Berat & Pembukaan Akses"
            requiredSkills.contains(VolunteerSkills.MEDIS) &&
                skills.any { it.contains("Medis", ignoreCase = true) } ->
                "Pendamping Distribusi Obat & Medis"
            requiredSkills.contains(VolunteerSkills.DAPUR_UMUM) &&
                skills.any { it.contains("Dapur", ignoreCase = true) } ->
                "Pendamping Logistik Pangan & Dapur Umum"
            skills.any { it.contains("Logistik", ignoreCase = true) } ->
                "Pendamping Gudang & Penyaluran Logistik"
            skills.any { it.contains("SAR", ignoreCase = true) } ->
                "Pengawal Jalur Lapangan & Evakuasi (SAR)"
            else -> "Relawan Pendamping Lapangan"
        }
    }

    /**
     * Auto-rekomendasi tim ASN + Relawan (apabila diperlukan sesuai keahlian & pertimbangan lapangan)
     * untuk Surat Perintah Tugas (SPT) TRC, Pelaksanaan DaLA, Gabungan, maupun Tindak Lanjut Laporan Warga.
     */
    fun recommendSptDeployment(
        assignmentType: String,
        disasterType: String,
        district: String,
        notes: String = "",
        urgentNeeds: List<UrgentNeedItem> = emptyList(),
        allAsnRoster: List<TrcAsnMember> = buildDefaultAsnRoster(),
        volunteers: List<VolunteerEntity> = emptyList(),
        maxAsnCount: Int = 5,
        maxVolunteerCount: Int = 2,
        includeVolunteers: Boolean = true
    ): SptDeploymentRecommendation {
        val roster = allAsnRoster.ifEmpty { buildDefaultAsnRoster() }
        val requiredSkills = inferRequiredSkills(
            disasterType = disasterType,
            notes = notes,
            urgentNeeds = urgentNeeds
        )

        val selectedAsn = mutableListOf<TrcAsnMember>()
        val usedNips = mutableSetOf<String>()

        fun pickFromGroup(predicate: (TrcAsnMember) -> Boolean, limit: Int) {
            roster.filter { it.nip.lowercase(Locale.ROOT) !in usedNips && predicate(it) }
                .take(limit)
                .forEach { member ->
                    if (selectedAsn.size < maxAsnCount && usedNips.add(member.nip.lowercase(Locale.ROOT))) {
                        selectedAsn += member
                    }
                }
        }

        when (assignmentType) {
            TrcStandards.SPT_TYPE_DALA -> {
                // DaLA (Perka 15/2011): Pengendali/Supervisor + Koord. Administrasi + Kaji Cepat/Data + Staf Lapangan
                pickFromGroup({
                    it.officialRole.contains("Supervisor", ignoreCase = true) ||
                        it.officialRole.contains("Kabid", ignoreCase = true) ||
                        it.authorityGroup == "Pimpinan"
                }, 1)
                pickFromGroup({ it.authorityGroup == "Administrasi" }, 1)
                pickFromGroup({ it.authorityGroup == "Kaji Cepat" }, 2)
                pickFromGroup({ it.authorityGroup == "TRC Lapangan" }, maxAsnCount)
            }
            TrcStandards.SPT_TYPE_TRC_AND_DALA -> {
                pickFromGroup({ it.officialRole.contains("Manajer", ignoreCase = true) }, 1)
                pickFromGroup({ it.authorityGroup == "Administrasi" }, 1)
                pickFromGroup({ it.authorityGroup == "Kaji Cepat" }, 1)
                pickFromGroup({ it.authorityGroup == "TRC Lapangan" }, maxAsnCount)
            }
            TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP -> {
                pickFromGroup({
                    it.officialRole.contains("Manajer", ignoreCase = true) ||
                        it.officialRole.contains("Supervisor", ignoreCase = true)
                }, 1)
                pickFromGroup({ it.authorityGroup == "Kaji Cepat" }, 1)
                pickFromGroup({ it.authorityGroup == "TRC Lapangan" }, maxAsnCount)
            }
            else -> {
                // SPT Kaji Cepat TRC (Perka 9/2008)
                pickFromGroup({ it.officialRole.contains("Manajer", ignoreCase = true) }, 1)
                pickFromGroup({ it.authorityGroup == "Kaji Cepat" }, 1)
                pickFromGroup({ it.authorityGroup == "Administrasi" }, 1)
                pickFromGroup({ it.authorityGroup == "TRC Lapangan" }, maxAsnCount)
            }
        }
        if (selectedAsn.size < maxAsnCount) {
            pickFromGroup({ true }, maxAsnCount - selectedAsn.size)
        }

        val rankedVolunteers = if (includeVolunteers && volunteers.isNotEmpty()) {
            rankVolunteersForDeployment(
                volunteers = volunteers,
                targetDistrict = district,
                requiredSkills = requiredSkills
            ).filter { it.eligible && (it.matchedSkills.isNotEmpty() || it.score >= 30) }
                .take(maxVolunteerCount)
        } else {
            emptyList()
        }

        val appointedVolunteers = rankedVolunteers.map { assess ->
            val v = assess.volunteer
            TrcAppointedVolunteer(
                volunteerId = v.id,
                fullName = v.fullName,
                organization = v.organization,
                skills = v.skillsList(),
                assignedPosko = v.effectivePoskoName(),
                district = v.effectivePoskoDistrict(),
                assignmentRole = deriveVolunteerLogisticsRole(v, requiredSkills),
                appointmentReason = assess.reasons.joinToString(" • ").ifBlank { "Siap tugas sesuai keahlian" },
                checkedInAtPosko = v.isCurrentlyCheckedInAtPosko()
            )
        }

        val basisSummary = buildString {
            append("Tim ASN (${selectedAsn.size} personel) disusun berdasarkan kewenangan ${TrcStandards.sptTypeShortBadge(assignmentType)}")
            if (requiredSkills.isNotEmpty()) {
                append(" dengan kebutuhan keahlian: ${requiredSkills.joinToString(", ")}")
            }
            if (appointedVolunteers.isNotEmpty()) {
                append(". Menunjuk ${appointedVolunteers.size} Relawan terverifikasi/aktif di luar status butuh-bantuan sesuai kecocokan keahlian & wilayah Kec. $district.")
            }
        }

        return SptDeploymentRecommendation(
            assignedPersonnel = selectedAsn,
            assignedVolunteers = appointedVolunteers,
            requiredSkills = requiredSkills,
            basisSummary = basisSummary
        )
    }

    /**
     * Helper terpadu berbasis Android [Context] untuk langsung menyelesaikan tim distribusi Surat Jalan Logistik.
     */
    fun resolveLogisticsTeamFromContext(
        context: Context,
        requests: List<TrcLogisticsFollowUpRequest>,
        rawOfficerName: String = "",
        volunteersOverride: List<VolunteerEntity>? = null,
        overrideWarehouseNip: String = "",
        overrideCourierNip: String = "",
        overrideCourierVolunteerId: String = "",
        overridePoskoCoordNip: String = "",
        overridePoskoCoordVolunteerId: String = "",
        includeSkilledVolunteers: Boolean = true,
        manualVolunteerIds: Set<String> = emptySet()
    ): LogisticsDistributionTeam {
        val docSettings = DocumentSettingsRepository.getCachedOrDefaultSettings(context).clamped()
        val signatories = DocumentSettingsRepository.resolveSignatories(context, docSettings)
        val kalaksaSig = signatories[DocumentSettings.SLOT_PENGAWAS]
        val koordSig = signatories[DocumentSettings.SLOT_KOORD_ADMIN]

        val authManager = runCatching { OfficerAuthManager(context) }.getOrNull()
        val activeName = rawOfficerName.trim().ifBlank { authManager?.getOfficerName().orEmpty() }
        val activeNip = if (rawOfficerName.isBlank() || rawOfficerName.equals(authManager?.getOfficerName(), ignoreCase = true)) {
            authManager?.getOfficerBadgeId().orEmpty()
        } else {
            ""
        }
        val activeRole = authManager?.getOfficerRole().orEmpty()

        val trcRepo = runCatching { TrcRapidAssessmentRepository.getInstance(context) }.getOrNull()
        val poskoRepo = runCatching { PoskoLogisticsRepository.getInstance(context) }.getOrNull()
        val asnRoster = trcRepo?.loadAllAsnTrcRoster().orEmpty().ifEmpty { buildDefaultAsnRoster() }
        val assignmentOrders = trcRepo?.assignmentOrders?.value.orEmpty()

        val primaryPoskoId = requests.firstOrNull()?.poskoId.orEmpty()
        val poskoUpdatedBy = poskoRepo?.poskoUnits?.value
            ?.firstOrNull { it.poskoId == primaryPoskoId }
            ?.updatedByOfficer
            .orEmpty()

        val effectiveVolunteers = volunteersOverride?.takeIf { it.isNotEmpty() }
            ?: getCachedOrSeededVolunteers()

        return resolveLogisticsDistributionTeam(
            requests = requests,
            rawOfficerName = activeName,
            rawOfficerNip = activeNip,
            rawOfficerRole = activeRole,
            kalaksaName = kalaksaSig?.formattedName?.takeIf { it.isNotBlank() && it != "-" } ?: "RURI IRWANDI, ST, MT",
            kalaksaNip = kalaksaSig?.nip?.takeIf { it.isNotBlank() && it != "-" } ?: "197906072006041011",
            koordAdminName = koordSig?.formattedName?.takeIf { it.isNotBlank() && it != "-" } ?: "AAN FITRADINATA, SE",
            koordAdminNip = koordSig?.nip?.takeIf { it.isNotBlank() && it != "-" } ?: "197903122006041007",
            allAsnRoster = asnRoster,
            volunteers = effectiveVolunteers,
            assignmentOrders = assignmentOrders,
            poskoUpdatedByOfficer = poskoUpdatedBy,
            overrideWarehouseNip = overrideWarehouseNip,
            overrideCourierNip = overrideCourierNip,
            overrideCourierVolunteerId = overrideCourierVolunteerId,
            overridePoskoCoordNip = overridePoskoCoordNip,
            overridePoskoCoordVolunteerId = overridePoskoCoordVolunteerId,
            includeSkilledVolunteers = includeSkilledVolunteers,
            manualVolunteerIds = manualVolunteerIds
        )
    }
}
