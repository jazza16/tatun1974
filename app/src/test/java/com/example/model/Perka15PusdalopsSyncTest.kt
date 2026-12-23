package com.example.model

import com.example.data.glossary.GlossaryRegistry
import com.example.data.sop.SopRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifikasi sinkronisasi Perka BNPB No. 15 Tahun 2012 (Pedoman Pusdalops-PB)
 * pada standar domain, SOP terpusat, glosarium, dan katalog regulasi.
 */
class Perka15PusdalopsSyncTest {

    @Test
    fun perka15Standard_coversAllCorePillarsFromRegulation() {
        assertTrue(Perka15PusdalopsStandard.LEGAL_BASIS.contains("15 Tahun 2012"))
        assertTrue(Perka15PusdalopsStandard.POSITIONING_BPBD.contains("Kepala Pelaksana"))
        assertFalse(Perka15PusdalopsStandard.POSITIONING_BPBD.contains("Bidang Kedaruratan"))
        assertEquals(6, Perka15PusdalopsStandard.WORK_PRINCIPLES.size)
        assertEquals(4, Perka15PusdalopsStandard.FOUR_MAIN_FUNCTIONS.size)
        assertTrue(Perka15PusdalopsStandard.OPERATOR_SEVEN_DUTIES.size >= 7)
        assertEquals(3, Perka15PusdalopsStandard.OPERATOR_TEAM_FOUR_ROLES.size)
        assertEquals(4, Perka15PusdalopsStandard.FOUR_STANDARD_REPORT_FORMS.size)
        assertEquals(
            setOf("LOG_BOOK", "SMS_BERITA", "LAPORAN_HARIAN", "LAPORAN_KHUSUS"),
            Perka15PusdalopsStandard.FOUR_STANDARD_REPORT_FORMS.map { it.code }.toSet()
        )

        val shifts = Perka15PusdalopsStandard.SHIFT_PRESETS_NORMAL_AND_EMERGENCY
        assertTrue(shifts.any { it.contains("08.00 – 16.00") })
        assertTrue(shifts.any { it.contains("16.00 – 24.00") })
        assertTrue(shifts.any { it.contains("24.00 – 08.00") })
        assertTrue(shifts.any { it.contains("08.00 – 20.00") })
        assertTrue(shifts.any { it.contains("20.00 – 08.00") })
    }

    @Test
    fun sopRegistry_pusdalopsSopsCitePerka15InsteadOfMisattributingPerka3ToPusdalops() {
        val pusdalopsSopIds = listOf(
            "SOP_LAPORAN_WARGA",
            "SOP_KAJI_CEPAT",
            "SOP_MESH_TRC",
            "SOP_ASET_TRC",
            "SOP_STATUS_DARURAT",
            "SOP_PERSONIL_SPT",
            "SOP_EWS"
        )

        pusdalopsSopIds.forEach { sopId ->
            val sop = SopRegistry.all[sopId]
            assertNotNull("SOP $sopId harus terdaftar di SopRegistry", sop)
            val acuanText = sop!!.acuan.joinToString("\n")
            assertTrue(
                "SOP $sopId wajib mencantumkan Perka BNPB No. 15 Tahun 2012",
                acuanText.contains("15 Tahun 2012")
            )
            assertFalse(
                "SOP $sopId tidak boleh melabeli Perka BNPB No. 3 Tahun 2016 sebagai pedoman Pusdalops-PB",
                acuanText.contains("Perka BNPB No. 3 Tahun 2016 tentang Pusdalops")
            )
        }
    }

    @Test
    fun glossaryRegistry_containsPerka15EntriesAndZeroDeadCrossLinks() {
        val requiredIds = listOf(
            "PUSDALOPS",
            "PERKA_BNPB_15_2012",
            "OPERATOR_PUSDALOPS",
            "SUPERVISOR_PUSDALOPS",
            "LOG_BOOK_BENCANA",
            "LAPORAN_KHUSUS",
            "TTE",
            "HOAX"
        )
        requiredIds.forEach { id ->
            assertNotNull("Glosarium wajib memuat entri '$id'", GlossaryRegistry.all[id])
        }

        val perka15 = GlossaryRegistry.all.getValue("PERKA_BNPB_15_2012")
        assertTrue(perka15.definisiPanjang.contains("Log Book"))
        assertTrue(perka15.definisiPanjang.contains("Laporan Harian"))

        // Pastikan seluruh tautan silang 'terkait' valid tanpa dead link
        val allIds = GlossaryRegistry.all.keys
        GlossaryRegistry.all.values.forEach { entry ->
            entry.terkait.forEach { relatedId ->
                assertTrue(
                    "Entri glosarium '${entry.id}' mereferensikan ID terkait '$relatedId' yang tidak ada",
                    relatedId in allIds
                )
            }
        }
    }

    @Test
    fun disasterRegulationCatalog_perka15CompleteAndNoStale2MbLimit() {
        val perka15Rule = DisasterRegulationCatalog.bnpbRegulations
            .firstOrNull { it.regulationNumber.contains("15 Tahun 2012") }
        assertNotNull("Katalog BNPB wajib memuat Perka BNPB No. 15 Tahun 2012", perka15Rule)
        assertTrue(perka15Rule!!.scopeSummary.contains("Kalaksa BPBD"))
        assertFalse(perka15Rule.scopeSummary.contains("Bidang Kedaruratan"))
        assertTrue(perka15Rule.scopeSummary.contains("3 shift normal"))
        assertTrue(perka15Rule.scopeSummary.contains("Log Book"))

        val archiveRule = DisasterRegulationCatalog.digitalArchivingRegulations
            .firstOrNull { it.regulationNumber.contains("15 Tahun 2012") }
        assertNotNull("Katalog Arsip Digital wajib memuat Perka BNPB No. 15 Tahun 2012", archiveRule)
        assertTrue(archiveRule!!.scopeSummary.contains("Laporan Harian Operator+Supervisor"))
        assertTrue(archiveRule.appliedModules.contains("Operator Ajukan -> Supervisor/Manajer Sahkan"))

        val spbeArchiveRule = DisasterRegulationCatalog.digitalArchivingRegulations
            .firstOrNull { it.regulationNumber.contains("Perpres No. 95 Tahun 2018") }
        assertNotNull("Katalog Arsip Digital wajib memuat Perpres No. 95 Tahun 2018", spbeArchiveRule)
        assertTrue(spbeArchiveRule!!.appliedModules.contains("<= 5 MB"))

        val combinedCatalogText = (
            DisasterRegulationCatalog.digitalArchivingRegulations.map {
                "${it.scopeSummary} ${it.studyAndRationale} ${it.appliedModules}"
            }
        ).joinToString("\n")
        assertFalse("Katalog tidak boleh lagi menyebut batas lama 2 MB", combinedCatalogText.contains("<= 2 MB"))
    }
}
