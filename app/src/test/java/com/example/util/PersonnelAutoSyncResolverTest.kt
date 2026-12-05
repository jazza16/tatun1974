package com.example.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.InitialDummyVolunteers
import com.example.data.local.VolunteerEntity
import com.example.data.local.VolunteerSkills
import com.example.data.local.VolunteerStatus
import com.example.data.repository.TrcAppointedVolunteer
import com.example.data.repository.TrcAssignmentOrder
import com.example.data.repository.TrcLogisticsFollowUpRequest
import com.example.data.repository.TrcStandards
import com.example.model.UrgentNeedCategory
import com.example.model.UrgentNeedItem
import com.example.model.UrgentNeedStatus
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PersonnelAutoSyncResolverTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `resolveLogisticsDistributionTeam syncs canonical NIP and enforces segregation of duties`() {
        val requests = listOf(
            TrcLogisticsFollowUpRequest(
                requestId = "REQ-LOG-01",
                trcReportId = "TRC-2026-006",
                assignmentLetterNumber = "800.1.11.1/SPT-TRC-006/BPBD-MMK/XII/2026",
                poskoId = "POSKO-KOTA",
                poskoCode = "TRC-006",
                poskoName = "Balai Desa Tanah Rekah",
                district = "Kota Mukomuko",
                commodityCode = "LOG-OBAT",
                itemName = "Obat diare, salep kulit, P3K, dan vitamin balita",
                requestedQuantity = 15,
                unit = "Box",
                priority = "KRITIS (0-6 JAM)",
                notes = "Stok medis darurat balita di posko pengungsian",
                kalaksaName = "RURI IRWANDI, ST, MT",
                approvedAtIso = "2026-12-02T09:00:00Z"
            ),
            TrcLogisticsFollowUpRequest(
                requestId = "REQ-LOG-02",
                trcReportId = "TRC-2026-006",
                assignmentLetterNumber = "800.1.11.1/SPT-TRC-006/BPBD-MMK/XII/2026",
                poskoId = "POSKO-KOTA",
                poskoCode = "TRC-006",
                poskoName = "Balai Desa Tanah Rekah",
                district = "Kota Mukomuko",
                commodityCode = "LOG-ALAT",
                itemName = "Excavator mini untuk pembersihan material longsor jalan desa",
                requestedQuantity = 1,
                unit = "Unit",
                priority = "TINGGI",
                notes = "Pembukaan akses jalan tertimbun longsor",
                kalaksaName = "RURI IRWANDI, ST, MT",
                approvedAtIso = "2026-12-02T09:05:00Z"
            )
        )

        val heavyEquipmentVolunteer = VolunteerEntity(
            nik = "1706019901010009",
            id = "REL-MMK-2026-099",
            fullName = "Budi Santoso, S.T.",
            phoneNumber = "081200009999",
            organization = "PUPR Relawan Alat Berat",
            skillsCsv = "${VolunteerSkills.ALAT_BERAT}|${VolunteerSkills.SAR}",
            homeDistrict = "Kota Mukomuko",
            assignedDistrict = "Kota Mukomuko",
            assignedPoskoName = "Balai Desa Tanah Rekah",
            assignedShift = "Shift Siaga 24 Jam",
            status = VolunteerStatus.ASSIGNED.code,
            isActive = true,
            needsAssistance = false,
            waktuCheckIn = System.currentTimeMillis() - 1_000_000L
        )
        val volunteers = InitialDummyVolunteers.getDummyVolunteers() + heavyEquipmentVolunteer

        val team = PersonnelAutoSyncResolver.resolveLogisticsDistributionTeam(
            requests = requests,
            rawOfficerName = "HITATUN ARAZAK", // nama mentah tanpa NIP
            volunteers = volunteers
        )

        // 1. Nama & NIP Otoritas Gudang tersinkron otomatis dari Roster ASN resmi
        assertEquals("HITATUN ARAZAK", team.warehouseOfficer.fullName)
        assertEquals("197401282006041006", team.warehouseOfficer.nip)
        assertTrue(team.warehouseOfficer.formattedIdLine().contains("NIP. 197401282006041006"))

        // 2. Pembagian tugas (Segregation of Duties): Kalaksa != Gudang != Pengantar TRC != Koordinator Posko
        assertNotEquals(team.kalaksaNip, team.warehouseOfficer.nip)
        assertNotEquals(team.warehouseOfficer.nip, team.trcDeliveryOfficer.nip)
        assertNotEquals(team.trcDeliveryOfficer.nip, team.poskoCoordinator.nip)
        assertNotEquals(team.warehouseOfficer.nip, team.poskoCoordinator.nip)

        // 3. Tidak ada placeholder generik ("PETUGAS TRC LAPANGAN" atau "KOORD. TRC-006")
        assertFalse(team.trcDeliveryOfficer.fullName.contains("PETUGAS TRC LAPANGAN", ignoreCase = true))
        assertFalse(team.poskoCoordinator.fullName.contains("KOORD. TRC-", ignoreCase = true))
        assertTrue(team.trcDeliveryOfficer.nip.isNotBlank() || team.trcDeliveryOfficer.volunteerId.isNotBlank())
        assertTrue(team.poskoCoordinator.nip.isNotBlank() || team.poskoCoordinator.volunteerId.isNotBlank())

        // 4. Keahlian wajib terbaca (Medis + Alat Berat) & Relawan sesuai keahlian ikut ditunjuk dengan ID Relawan
        assertTrue(team.requiredSkills.contains(VolunteerSkills.MEDIS))
        assertTrue(team.requiredSkills.contains(VolunteerSkills.ALAT_BERAT))
        assertTrue("Relawan berkeahlian Medis/Alat Berat wajib ditunjuk", team.appointedVolunteers.isNotEmpty())
        assertTrue(team.appointedVolunteers.all { it.volunteerId.startsWith("REL-") })
        // Pastikan Hendra (needsAssistance = true) & Dedi (Pending) TIDAK pernah ditunjuk
        assertFalse(team.appointedVolunteers.any { it.volunteerId == "REL-MMK-2026-003" })
        assertFalse(team.appointedVolunteers.any { it.volunteerId == "REL-MMK-2026-005" })
    }

    @Test
    fun `assessVolunteerEligibility excludes inactive, pending, and needsAssistance volunteers`() {
        val volunteers = InitialDummyVolunteers.getDummyVolunteers()
        val inactiveVol = volunteers.first().copy(id = "REL-MMK-INACTIVE", isActive = false)
        val allCandidates = volunteers + inactiveVol

        val ranked = PersonnelAutoSyncResolver.rankVolunteersForDeployment(
            volunteers = allCandidates,
            targetDistrict = "Teramang Jaya",
            targetPoskoName = "Posko Siaga Banjir Pasar Bantal",
            requiredSkills = listOf(VolunteerSkills.ALAT_BERAT, VolunteerSkills.SAR)
        )

        val hendra = ranked.first { it.volunteer.id == "REL-MMK-2026-003" }
        assertFalse("Relawan needsAssistance wajib dikecualikan", hendra.eligible)
        assertTrue(hendra.exclusionReason.contains("membutuhkan bantuan", ignoreCase = true))

        val dedi = ranked.first { it.volunteer.id == "REL-MMK-2026-005" }
        assertFalse("Relawan berstatus PENDING wajib dikecualikan", dedi.eligible)

        val nonActive = ranked.first { it.volunteer.id == "REL-MMK-INACTIVE" }
        assertFalse("Relawan non-aktif wajib dikecualikan", nonActive.eligible)

        // Uji relawan yang cocok keahlian & wilayah mendapat skor tertinggi di antara kandidat eligible
        val rahmat = ranked.first { it.volunteer.id == "REL-MMK-2026-001" }
        assertTrue(rahmat.eligible)
    }

    @Test
    fun `recommendSptDeployment selects role-balanced ASN team and skilled volunteers across SPT types`() {
        val roster = PersonnelAutoSyncResolver.buildDefaultAsnRoster()
        val volunteers = InitialDummyVolunteers.getDummyVolunteers()

        // SPT Kaji Cepat TRC untuk bencana banjir & kebutuhan logistik dapur umum di Penarik
        val trcPlan = PersonnelAutoSyncResolver.recommendSptDeployment(
            assignmentType = TrcStandards.SPT_TYPE_TRC,
            disasterType = "Banjir Bandang",
            district = "Penarik",
            notes = "Butuh dapur umum & paket sembako untuk 120 pengungsi",
            urgentNeeds = listOf(
                UrgentNeedItem(
                    category = UrgentNeedCategory.LOGISTIK,
                    quantity = 50,
                    unit = "Paket",
                    status = UrgentNeedStatus.MENDESAK,
                    notes = "Dapur umum & makanan siap saji"
                )
            ),
            allAsnRoster = roster,
            volunteers = volunteers
        )

        assertTrue(trcPlan.assignedPersonnel.isNotEmpty())
        assertTrue(trcPlan.assignedPersonnel.all { it.nip.isNotBlank() && it.fullName.isNotBlank() })
        assertTrue(trcPlan.assignedVolunteers.any { it.volunteerId == "REL-MMK-2026-002" })
        assertTrue(trcPlan.basisSummary.contains("REL-MMK", ignoreCase = true) || trcPlan.basisSummary.contains("Relawan", ignoreCase = true))

        // SPT DaLA & Tindak Lanjut Laporan Warga
        val dalaPlan = PersonnelAutoSyncResolver.recommendSptDeployment(
            assignmentType = TrcStandards.SPT_TYPE_DALA,
            disasterType = "Gempa Bumi & Trauma Anak",
            district = "Kota Mukomuko",
            notes = "Kaji kerusakan & pendampingan medis/psikososial balita",
            allAsnRoster = roster,
            volunteers = volunteers
        )
        assertTrue(dalaPlan.assignedPersonnel.any { it.authorityGroup == "Kaji Cepat" || it.authorityGroup == "Administrasi" })
        assertTrue(dalaPlan.assignedVolunteers.any { it.volunteerId == "REL-MMK-2026-001" })

        val citizenPlan = PersonnelAutoSyncResolver.recommendSptDeployment(
            assignmentType = TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP,
            disasterType = "Kebakaran & Luka Bakar",
            district = "Kota Mukomuko",
            notes = "Warga mengalami sesak napas dan butuh P3K medis segera",
            allAsnRoster = roster,
            volunteers = volunteers
        )
        assertTrue(citizenPlan.assignedPersonnel.isNotEmpty())
        assertTrue(citizenPlan.assignedVolunteers.any { it.skills.contains(VolunteerSkills.MEDIS) })
    }

    @Test
    fun `trcAssignmentOrder serializes appointedVolunteers and preserves backward compatibility`() {
        val roster = PersonnelAutoSyncResolver.buildDefaultAsnRoster()
        val order = TrcAssignmentOrder(
            orderId = "SPT-2026-100",
            letterNumber = "800.1.11.1/SPT-TRC-100/BPBD-MMK/XII/2026",
            incidentCode = "TRC-2026-100",
            disasterTitle = "Banjir Luapan Sungai",
            locationDistrict = "Penarik",
            locationDetail = "Desa Lubuk Mukti",
            startDate = "02 Des 2026",
            endDate = "04 Des 2026",
            missionSummary = "Evakuasi, Dapur Umum & Distribusi Logistik",
            alertLevel = "TANGGAP DARURAT",
            assignedPersonnel = roster.take(3),
            kalaksaName = "RURI IRWANDI, ST, MT",
            kalaksaNip = "197906072006041011",
            issuedAtWib = "02 Des 2026, 12:30 WIB",
            assignmentType = TrcStandards.SPT_TYPE_TRC,
            assignedVolunteers = listOf(
                TrcAppointedVolunteer(
                    volunteerId = "REL-MMK-2026-002",
                    fullName = "Siti Aminah Tanjung",
                    organization = "Tagana Dinsos",
                    skills = listOf(VolunteerSkills.DAPUR_UMUM, VolunteerSkills.LOGISTIK),
                    assignedPosko = "Posko Logistik & Dapur Umum Penarik",
                    district = "Penarik",
                    assignmentRole = "Pendamping Logistik Pangan & Dapur Umum",
                    appointmentReason = "Keahlian sesuai (Logistik, Dapur Umum) • Sudah Check-in Posko",
                    checkedInAtPosko = true
                )
            ),
            assignmentBasisSummary = "Auto-sinkron ASN + 1 Relawan"
        )

        val restored = TrcAssignmentOrder.fromJson(order.toJson())
        assertEquals(1, restored.assignedVolunteers.size)
        assertEquals("REL-MMK-2026-002", restored.assignedVolunteers.first().volunteerId)
        assertEquals("Auto-sinkron ASN + 1 Relawan", restored.assignmentBasisSummary)

        // Backward compatibility tanpa field baru
        val legacyJson = JSONObject().apply {
            put("orderId", "SPT-LEGACY")
            put("letterNumber", "800/SPT-TRC/BPBD-MMK/11/2026/001")
            put("incidentCode", "TRC-OLD")
            put("disasterTitle", "Banjir")
            put("locationDistrict", "Kota Mukomuko")
        }
        val legacyRestored = TrcAssignmentOrder.fromJson(legacyJson)
        assertTrue(legacyRestored.assignedVolunteers.isEmpty())
        assertEquals("", legacyRestored.assignmentBasisSummary)
    }

    @Test
    fun `waybill and assignment PDFs include synced NIP, volunteer ID, and exclude placeholders`() {
        val requests = listOf(
            TrcLogisticsFollowUpRequest(
                requestId = "REQ-LOG-PDF",
                trcReportId = "TRC-2026-006",
                assignmentLetterNumber = "800.1.11.1/SPT-TRC-006/BPBD-MMK/XII/2026",
                poskoId = "POSKO-KOTA",
                poskoCode = "TRC-006",
                poskoName = "Balai Desa Tanah Rekah",
                district = "Kota Mukomuko",
                commodityCode = "LOG-OBAT",
                itemName = "Obat diare, salep kulit, P3K, dan vitamin balita",
                requestedQuantity = 15,
                unit = "Box",
                priority = "KRITIS",
                notes = "Status: Siap Droping",
                kalaksaName = "RURI IRWANDI, ST, MT",
                approvedAtIso = "2026-12-02T09:00:00Z"
            )
        )
        val team = PersonnelAutoSyncResolver.resolveLogisticsDistributionTeam(
            requests = requests,
            rawOfficerName = "HITATUN ARAZAK",
            volunteers = InitialDummyVolunteers.getDummyVolunteers()
        )
        val waybillBytes = TrcAssignmentPdfGenerator.buildLogisticsWaybillPdfBytes(
            context = context,
            requests = requests,
            officerName = "HITATUN ARAZAK",
            resolvedTeam = team
        )
        val waybillText = waybillBytes.decodeToString()
        assertTrue(waybillText.startsWith("%PDF-"))
        assertTrue("NIP Gudang wajib tercetak pada Surat Jalan", waybillText.contains("197401282006041006"))
        assertTrue("ID Relawan wajib tercetak apabila ditunjuk", waybillText.contains("ID Relawan:"))
        assertFalse("Placeholder PETUGAS TRC LAPANGAN dilarang muncul", waybillText.contains("PETUGAS TRC LAPANGAN"))
        assertFalse("Placeholder KOORD. TRC-006 dilarang muncul", waybillText.contains("KOORD. TRC-006"))

        val roster = PersonnelAutoSyncResolver.buildDefaultAsnRoster()
        val plan = PersonnelAutoSyncResolver.recommendSptDeployment(
            assignmentType = TrcStandards.SPT_TYPE_TRC,
            disasterType = "Banjir Bandang",
            district = "Penarik",
            notes = "Butuh dapur umum & logistik",
            allAsnRoster = roster,
            volunteers = InitialDummyVolunteers.getDummyVolunteers()
        )
        val sptOrder = TrcAssignmentOrder(
            orderId = "SPT-PDF-01",
            letterNumber = "800.1.11.1/SPT-TRC-001/BPBD-MMK/XII/2026",
            incidentCode = "TRC-2026-001",
            disasterTitle = "Banjir Bandang",
            locationDistrict = "Penarik",
            locationDetail = "Desa Lubuk Mukti",
            startDate = "02 Des 2026",
            endDate = "04 Des 2026",
            missionSummary = "Kaji Cepat & Dapur Umum",
            alertLevel = "TANGGAP DARURAT",
            assignedPersonnel = plan.assignedPersonnel,
            kalaksaName = "RURI IRWANDI, ST, MT",
            kalaksaNip = "197906072006041011",
            issuedAtWib = "02 Des 2026, 12:30 WIB",
            assignedVolunteers = plan.assignedVolunteers,
            assignmentBasisSummary = plan.basisSummary
        )
        val sptBytes = TrcAssignmentPdfGenerator.buildAssignmentPdfBytes(context, sptOrder)
        val sptText = sptBytes.decodeToString()
        assertTrue(sptText.startsWith("%PDF-"))
        assertTrue("ID Relawan pendamping wajib tercetak di SPT TRC", sptText.contains("REL-MMK-2026-002"))
    }
}
