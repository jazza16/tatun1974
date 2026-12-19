package com.example.model

import com.example.data.local.VulnerableEvacPriorityEntity
import com.example.data.repository.VulnerableEvacPriorityManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VulnerableEvacPriorityEvaluatorTest {

    @Test
    fun evaluatePriorityAssignsCorrectScoresAndTiers() {
        val p1 = VulnerableEvacPriorityEvaluator.evaluatePriority(
            category = EvacVulnerableCategory.ALAT_MEDIS_KRITIS,
            hazardZone = EvacHazardZone.TSUNAMI_MERAH,
            roadAccess = RoadAccessLevel.TERISOLASI_PERAHU,
            needsMedicalDevice = true,
            needsAmbulanceOrStretcher = true,
            livesAloneNoCaregiver = true
        )
        assertEquals(100, p1.score)
        assertEquals(EvacPriorityTier.P1_MERAH, p1.tier)
        assertTrue(p1.reasons.any { it.contains("listrik/oksigen", ignoreCase = true) })

        val p2 = VulnerableEvacPriorityEvaluator.evaluatePriority(
            category = EvacVulnerableCategory.HAMIL_RISIKO_TINGGI,
            hazardZone = EvacHazardZone.BANJIR_BANDANG,
            roadAccess = RoadAccessLevel.RODA_4,
            needsMedicalDevice = false,
            needsAmbulanceOrStretcher = false,
            livesAloneNoCaregiver = false
        )
        assertEquals(50, p2.score)
        assertEquals(EvacPriorityTier.P2_ORANYE, p2.tier)

        val p3 = VulnerableEvacPriorityEvaluator.evaluatePriority(
            category = EvacVulnerableCategory.BALITA_BAYI,
            hazardZone = EvacHazardZone.GEMPA_PESISIR,
            roadAccess = RoadAccessLevel.RODA_4,
            needsMedicalDevice = false,
            needsAmbulanceOrStretcher = false,
            livesAloneNoCaregiver = false
        )
        assertEquals(35, p3.score)
        assertEquals(EvacPriorityTier.P3_KUNING, p3.tier)
    }

    @Test
    fun rbacAllowsAuthorizedRolesAndDeniesPublicRoles() {
        assertTrue(VulnerableEvacPriorityEvaluator.canAccessBnba("Koord. TRC"))
        assertTrue(VulnerableEvacPriorityEvaluator.canAccessBnba("Puskesmas Bandar Ratu"))
        assertTrue(VulnerableEvacPriorityEvaluator.canAccessBnba("Perangkat Desa"))
        assertTrue(VulnerableEvacPriorityEvaluator.canAccessBnba("ULD-PB Relawan"))
        assertTrue(VulnerableEvacPriorityEvaluator.canAccessBnba("Manajer Pusdalops"))

        assertFalse(VulnerableEvacPriorityEvaluator.canAccessBnba("Warga"))
        assertFalse(VulnerableEvacPriorityEvaluator.canAccessBnba("Tamu"))
        assertFalse(VulnerableEvacPriorityEvaluator.canAccessBnba("Masyarakat Umum"))
        assertFalse(VulnerableEvacPriorityEvaluator.canAccessBnba(""))
        assertFalse(VulnerableEvacPriorityEvaluator.canAccessBnba(null))
    }

    @Test
    fun maskingProtectsNameAddressAndPhoneUnderUuPdp() {
        val maskedName = VulnerableEvacPriorityEvaluator.maskFullName("Budi Santoso A")
        assertEquals("Bu*** Sa*** A*", maskedName)
        assertFalse(maskedName.contains("Budi"))

        val maskedWithRt = VulnerableEvacPriorityEvaluator.maskAddress(
            addressDetail = "Jl. Ahmad Yani No. 12 RT 03 RW 01 dekat mushola",
            villageName = "Bandar Ratu",
            district = "Kota Mukomuko"
        )
        assertTrue(maskedWithRt.contains("RT 03 RW 01"))
        assertFalse(maskedWithRt.contains("Ahmad Yani"))
        assertTrue(maskedWithRt.contains("Bandar Ratu"))

        val maskedNoRt = VulnerableEvacPriorityEvaluator.maskAddress(
            addressDetail = "Rumah cat hijau belakang toko",
            villageName = "Ujung Padang",
            district = "Kota Mukomuko"
        )
        assertTrue(maskedNoRt.contains("UU PDP"))
        assertFalse(maskedNoRt.contains("cat hijau"))

        assertEquals("0812****90", VulnerableEvacPriorityEvaluator.maskPhone("081234567890"))
        assertEquals("-", VulnerableEvacPriorityEvaluator.maskPhone(""))
        assertEquals("****", VulnerableEvacPriorityEvaluator.maskPhone("123"))
    }

    @Test
    fun validateInputEnforcesConsentBoundsAndRbac() {
        assertTrue(
            VulnerableEvacPriorityEvaluator.validateInput(
                officerRole = "Koord. TRC",
                fullName = "Siti Rahma",
                villageName = "Bandar Ratu",
                addressDetail = "RT 02 RW 01 dekat jembatan",
                ageYears = 72,
                pdpConsentConfirmed = true,
                latitude = -2.578,
                longitude = 101.124
            ).isSuccess
        )

        assertTrue(
            VulnerableEvacPriorityEvaluator.validateInput(
                officerRole = "Warga",
                fullName = "Siti Rahma",
                villageName = "Bandar Ratu",
                addressDetail = "RT 02 RW 01 dekat jembatan",
                ageYears = 72,
                pdpConsentConfirmed = true,
                latitude = -2.578,
                longitude = 101.124
            ).isFailure
        )

        assertTrue(
            VulnerableEvacPriorityEvaluator.validateInput(
                officerRole = "Koord. TRC",
                fullName = "Siti Rahma",
                villageName = "Bandar Ratu",
                addressDetail = "RT 02 RW 01 dekat jembatan",
                ageYears = 72,
                pdpConsentConfirmed = false,
                latitude = -2.578,
                longitude = 101.124
            ).isFailure
        )

        assertTrue(
            VulnerableEvacPriorityEvaluator.validateInput(
                officerRole = "Koord. TRC",
                fullName = "Siti Rahma",
                villageName = "Bandar Ratu",
                addressDetail = "RT 02 RW 01 dekat jembatan",
                ageYears = 135,
                pdpConsentConfirmed = true,
                latitude = -2.578,
                longitude = 101.124
            ).isFailure
        )

        assertTrue(
            VulnerableEvacPriorityEvaluator.validateInput(
                officerRole = "Koord. TRC",
                fullName = "Siti Rahma",
                villageName = "Bandar Ratu",
                addressDetail = "RT 02 RW 01 dekat jembatan",
                ageYears = 72,
                pdpConsentConfirmed = true,
                latitude = 15.0,
                longitude = 101.124
            ).isFailure
        )

        assertTrue(
            VulnerableEvacPriorityEvaluator.validateInput(
                officerRole = "Koord. TRC",
                fullName = "Siti Rahma",
                villageName = "Bandar Ratu",
                addressDetail = "RT 02 RW 01 dekat jembatan",
                ageYears = 72,
                pdpConsentConfirmed = true,
                latitude = -2.578,
                longitude = 150.0
            ).isFailure
        )
    }

    @Test
    fun nonPiiShareSummaryAndLegalCatalogExcludePii() {
        assertEquals(8, VulnerableEvacLegalBasisCatalog.ALL_REGULATIONS.size)
        val summary = VulnerableEvacPriorityEvaluator.buildNonPiiSummaryShareText(
            totalCount = 12,
            p1Count = 4,
            p2Count = 5,
            p3Count = 3,
            medicalDeviceCount = 2,
            ambulanceNeedCount = 3,
            boatNeedCount = 1,
            evacuatedSafeCount = 6
        )
        assertTrue(summary.contains("NON-PII"))
        assertTrue(summary.contains("12 jiwa"))
        assertTrue(summary.contains("4 jiwa"))
        assertFalse(summary.contains("Budi Santoso"))
        assertFalse(summary.contains("081234567890"))
    }

    @Test
    fun buildFirestoreMapOmitsNullCoordinatesAndMarksSentCloud() {
        val entity = VulnerableEvacPriorityEntity(
            recordId = "VRN-TEST-01",
            fullName = "Budi Santoso",
            maskedName = "Bu*** Sa***",
            ageYears = 75,
            categoryCode = EvacVulnerableCategory.BEDRIDDEN_LUMPUH.code,
            district = "Kota Mukomuko",
            villageName = "Bandar Ratu",
            addressDetail = "RT 01 RW 01",
            latitude = null,
            longitude = null,
            hazardZoneCode = EvacHazardZone.TSUNAMI_MERAH.code,
            roadAccessCode = RoadAccessLevel.JALAN_SEMPIT.code,
            needsMedicalDevice = true,
            needsAmbulanceOrStretcher = true,
            needsWheelchair = false,
            needsSpecialEscort = true,
            needsRubberBoat = false,
            livesAloneNoCaregiver = true,
            medicalNotes = "Oksigen",
            caregiverName = "Siti",
            caregiverPhone = "081234567890",
            dataSourceCode = EvacDataSource.PUSKESMAS_BIDAN.code,
            priorityScore = 95,
            priorityTierCode = EvacPriorityTier.P1_MERAH.code,
            evacStatusCode = EvacReadinessStatus.SIAGA_PRA_BENCANA.code,
            pdpConsentConfirmed = true,
            lastVerifiedAt = 1000L,
            recordedByName = "Petugas TRC",
            recordedByRole = "Koord. TRC",
            createdAt = 1000L,
            updatedAt = 1000L,
            syncStatus = VulnerableEvacPriorityManager.STATUS_PENDING_RELAY
        )

        val map = VulnerableEvacPriorityManager.buildFirestoreMap(entity)
        assertEquals("VRN-TEST-01", map["recordId"])
        assertEquals(true, map["pdpConsentConfirmed"])
        assertEquals(VulnerableEvacPriorityManager.STATUS_SENT_CLOUD, map["syncStatus"])
        assertFalse(map.containsKey("latitude"))
        assertFalse(map.containsKey("longitude"))
    }

    @Test
    fun executiveNarrativeIncludesNonPiiVulnerableEvacAndBttExclusion() {
        val snapshot = CrossModuleOpsSnapshot(
            vulnerableEvacTotalCount = 10,
            vulnerableEvacP1Count = 3,
            vulnerableEvacMedDeviceCount = 2,
            vulnerableEvacSafeCount = 4
        )
        assertTrue(snapshot.hasActiveEventOrData)
        val narrative = CrossModuleOpsFormatter.buildExecutiveNarrative(snapshot)
        assertTrue(narrative.contains("Prioritas Evakuasi Rentan (Non-PII)"))
        assertTrue(narrative.contains("P1 kritis: 3"))
        assertTrue(narrative.contains(CrossModuleOpsFormatter.BTT_DSP_EXCLUSION_NOTE))
    }
}
