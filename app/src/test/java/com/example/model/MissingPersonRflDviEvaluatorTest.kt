package com.example.model

import com.example.data.local.MissingPersonRflDviEntity
import com.example.data.repository.MissingPersonRflDviManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MissingPersonRflDviEvaluatorTest {

    @Test
    fun maskingProtectsPersonalDataPerUuPdp() {
        assertEquals("B*** S***", RflDviEvaluator.maskNameForPublicSearch("Budi Santoso"))
        assertEquals("R***", RflDviEvaluator.maskNameForPublicSearch("Rina"))
        assertEquals("0812****890", RflDviEvaluator.maskPhone("081234567890"))
    }

    @Test
    fun validateMissingReportEnforcesRbacAndUuPdpConsentForChildOrDvi() {
        val base = RflReportInput(
            fullName = "Andi Pratama",
            ageYears = 10,
            gender = GenderCategory.LAKI_LAKI,
            category = MissingCaseCategory.ANAK_TERPISAH_UUP,
            district = "Kota Mukomuko",
            villageOrPosko = "Pasar Mukomuko",
            lastSeenLocation = "Jl. Ahmad Yani RT 02",
            lastSeenDateIso = "2026-12-18",
            reporterName = "Siti Aminah",
            reporterRelation = "Ibu",
            reporterPhone = "081234567890",
            pdpConsentGranted = false,
            officerRole = "Operator"
        )
        // Anak tanpa persetujuan wali wajib ditolak (UU PDP Ps. 4 ayat 2)
        assertTrue(RflDviEvaluator.validateMissingReport(base).isFailure)
        // Role Warga wajib ditolak
        assertTrue(RflDviEvaluator.validateMissingReport(base.copy(pdpConsentGranted = true, officerRole = "Warga")).isFailure)
        // Valid dengan persetujuan & role petugas
        assertTrue(RflDviEvaluator.validateMissingReport(base.copy(pdpConsentGranted = true)).isSuccess)
    }

    @Test
    fun assessAntemortemReadinessMatchesPerkap12_2011Rules() {
        val primaryReady = RflDviEvaluator.assessAntemortemReadiness(
            hasFingerprintRef = true,
            hasDentalRecord = false,
            hasDnaFamilySample = false,
            physicalMarks = "",
            clothingAndProperty = "",
            medicalNotes = ""
        )
        assertEquals(AntemortemReadinessLevel.PRIMARY_READY, primaryReady.level)

        val secondaryReady = RflDviEvaluator.assessAntemortemReadiness(
            hasFingerprintRef = false,
            hasDentalRecord = false,
            hasDnaFamilySample = false,
            physicalMarks = "Tahi lalat di pipi kanan",
            clothingAndProperty = "Jaket biru dongker",
            medicalNotes = ""
        )
        assertEquals(AntemortemReadinessLevel.SECONDARY_READY, secondaryReady.level)

        val incomplete = RflDviEvaluator.assessAntemortemReadiness(
            hasFingerprintRef = false,
            hasDentalRecord = false,
            hasDnaFamilySample = false,
            physicalMarks = "Tahi",
            clothingAndProperty = "",
            medicalNotes = ""
        )
        assertEquals(AntemortemReadinessLevel.NEEDS_MORE_DATA, incomplete.level)
    }

    @Test
    fun sarWindowComputesSevenDaysLimitPerUu29_2014() {
        val now = 100L * RflDviEvaluator.MILLIS_PER_DAY
        assertEquals(7, RflDviEvaluator.computeSarDaysRemaining(now, now))
        assertEquals(2, RflDviEvaluator.computeSarDaysRemaining(now - 5L * RflDviEvaluator.MILLIS_PER_DAY, now))
        assertEquals(-1, RflDviEvaluator.computeSarDaysRemaining(now - 8L * RflDviEvaluator.MILLIS_PER_DAY, now))
    }

    @Test
    fun publicSafeSearchMasksNameAndLegalCatalogHasRealRegulations() {
        val rec = MissingPersonRflDviEntity(
            caseId = "RFL-001",
            incidentId = "INC-1",
            caseCategory = MissingCaseCategory.TERPISAH_KELUARGA.code,
            status = MissingCaseStatus.TERIDENTIFIKASI_POSKO.code,
            fullName = "Rahmad Hidayat",
            ageYears = 34,
            gender = GenderCategory.LAKI_LAKI.code,
            isChildUnder18 = false,
            district = "Ipuh",
            villageOrPosko = "Pasar Ipuh",
            lastSeenLocation = "Dermaga Ipuh",
            lastSeenDateIso = "2026-12-18",
            reporterName = "Dewi Lestari",
            reporterRelation = "Istri",
            reporterPhone = "081399998888",
            pdpConsentGranted = true,
            currentPoskoId = "P-1",
            currentPoskoName = "Posko Pantai Pasar Ipuh",
            reunionNotes = "",
            dviStage = DviReconciliationStage.FASE_1_TKP.code,
            amHasFingerprintRef = true,
            amHasDentalRecord = false,
            amHasDnaFamilySample = false,
            amPhysicalMarks = "Tato jangkar kecil",
            amClothingAndProperty = "Kaos hitam",
            amMedicalNotes = "Asma kronis",
            amBloodType = "O",
            referralAgency = ReferralAgency.PMI_RFL.code,
            notes = "",
            recordedByName = "Petugas",
            recordedByNip = "19850101",
            recordedByRole = "Operator",
            createdAt = 1L,
            updatedAt = 2L,
            syncStatus = MissingPersonRflDviManager.STATUS_PENDING_RELAY
        )
        val safe = MissingPersonRflDviManager.buildSafePublicMatches(listOf(rec), "Rahmad")
        assertEquals(1, safe.size)
        assertEquals("R*** H***", safe.first().maskedName)
        assertFalse(safe.first().toString().contains("081399998888"))
        assertFalse(safe.first().toString().contains("Asma kronis"))

        val numbers = RflDviLegalBasisCatalog.ALL_REGULATIONS.map { it.regulationNumber }
        assertTrue(numbers.size == 8)
        assertTrue(numbers.any { it.contains("29 Tahun 2014") })
        assertTrue(numbers.any { it.contains("1 Tahun 2018") && it.contains("7 Tahun 2019") })
        assertTrue(numbers.any { it.contains("Perkap No. 12 Tahun 2011") })
        assertTrue(numbers.any { it.contains("27 Tahun 2022") })
        assertTrue(numbers.any { it.contains("35 Tahun 2014") })
        assertTrue(numbers.any { it.contains("9 Tahun 2023") })
    }

    @Test
    fun nikAndLast4PhoneMaskingAndStatusMachineProtectAuditTrail() {
        assertEquals("170601**********", RflDviEvaluator.maskNikForAudit("1706011234567890"))
        assertEquals("****7890", RflDviEvaluator.maskPhoneLast4("081234567890"))

        assertTrue(
            RflDviEvaluator.canTransitionStatus(
                MissingCaseStatus.PENCARIAN_AKTIF,
                MissingCaseStatus.TERIDENTIFIKASI_POSKO
            )
        )
        assertTrue(
            RflDviEvaluator.canTransitionStatus(
                MissingCaseStatus.RUJUK_DVI_POLRI,
                MissingCaseStatus.MENINGGAL_TERIDENTIFIKASI
            )
        )
        assertFalse(
            RflDviEvaluator.canTransitionStatus(
                MissingCaseStatus.REUNI_SELESAI,
                MissingCaseStatus.PENCARIAN_AKTIF
            )
        )
        assertFalse(
            RflDviEvaluator.canTransitionStatus(
                MissingCaseStatus.MENINGGAL_TERIDENTIFIKASI,
                MissingCaseStatus.TERIDENTIFIKASI_POSKO
            )
        )
        assertTrue(
            RflDviEvaluator.canTransitionStatus(
                MissingCaseStatus.REUNI_SELESAI,
                MissingCaseStatus.REUNI_SELESAI
            )
        )
    }

    @Test
    fun findCandidatesRanksSimilarityAndKeepsNameMasked() {
        val candidates = listOf(
            RflDviEvaluator.RflCandidateInput(
                caseId = "RFL-A",
                fullName = "Budi Santoso",
                ageYears = 41,
                gender = GenderCategory.LAKI_LAKI.code,
                district = "Kota Mukomuko",
                status = MissingCaseStatus.TERIDENTIFIKASI_POSKO.code
            ),
            RflDviEvaluator.RflCandidateInput(
                caseId = "RFL-B",
                fullName = "Budi Hartono",
                ageYears = 25,
                gender = GenderCategory.LAKI_LAKI.code,
                district = "Ipuh",
                status = MissingCaseStatus.PENCARIAN_AKTIF.code
            ),
            RflDviEvaluator.RflCandidateInput(
                caseId = "RFL-C",
                fullName = "Siti Aminah",
                ageYears = 40,
                gender = GenderCategory.PEREMPUAN.code,
                district = "Penarik",
                status = MissingCaseStatus.PENCARIAN_AKTIF.code
            )
        )
        val matches = RflDviEvaluator.findCandidates(
            targetName = "Budi Santoso",
            targetAgeYears = 40,
            targetGender = GenderCategory.LAKI_LAKI.code,
            candidates = candidates
        )
        assertEquals(2, matches.size)
        assertEquals("RFL-A", matches.first().caseId)
        assertEquals("B*** S***", matches.first().maskedName)
        assertEquals(100, matches.first().similarityScore)
        assertTrue(matches.first().matchReason.contains("Usia ±3 th"))
    }
}
