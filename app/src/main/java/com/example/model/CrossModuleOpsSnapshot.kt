package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Ringkasan operasional lintas modul untuk sajian pimpinan pada Laporan Harian Pusdalops.
 *
 * CATATAN KEBIJAKAN:
 * - Data **Penggunaan Anggaran BTT & DSP** secara sengaja **DIKECUALIKAN** karena merupakan
 *   tanggung jawab keuangan spesifik (terpisah dari sajian Laporan Harian Pusdalops).
 * - Data sensitif RFL/DVI & Kanal Aman GBV/TPKS hanya memuat **angka agregat non-PII**
 *   sesuai UU No. 27/2022 (UU PDP) dan UU No. 12/2022 (UU TPKS Pasal 68).
 */
data class CrossModuleOpsSnapshot(
    val incidentName: String = "",
    val disasterStatus: String = "Kondusif",
    val activeSkNumber: String = "",
    val statusCycleLogsCount: Int = 0,
    val totalShelters: Int = 0,
    val overcapacityOrWaterAlertShelters: Int = 0,
    val totalHealthDailyReports: Int = 0,
    val totalPatientReferrals: Int = 0,
    val totalKitchenPortions: Int = 0,
    val totalKitchenSpecialPortions: Int = 0, // MPASI + Busui + Lansia
    val totalWashLogs: Int = 0,
    val washSafeBoothAlertCount: Int = 0,
    val rflActiveMissingCount: Int = 0,
    val rflSeparatedChildrenCount: Int = 0,
    val rflAntemortemReadyCount: Int = 0,
    val rflDviReferredCount: Int = 0,
    val rflReunitedCount: Int = 0,
    val huntaraUnitsCount: Int = 0,
    val huntaraCompliantCount: Int = 0,
    val huntaraRampUnitsCount: Int = 0,
    val huntaraCfsUnitsCount: Int = 0,
    val disabilityAidsNeededQty: Int = 0,
    val disabilityAidsFulfilledQty: Int = 0,
    val gbvAggregateReportCount: Int = 0, // AGREGAT ANONIM SAJA (UU TPKS Ps. 68)
    val livestockSheltersCount: Int = 0,
    val livestockCompliantSheltersCount: Int = 0,
    val livestockAliveCount: Int = 0,
    val livestockDeceasedCount: Int = 0,
    val livelihoodAssetsCount: Int = 0,
    val livelihoodInsuredCount: Int = 0,
    val feedDistributionsCount: Int = 0,
    val opdCoordinationsCount: Int = 0,
    val donationRecordsCount: Int = 0,
    val rehabRecordsCount: Int = 0,
    val destanaCount: Int = 0,
    val destanaUtamaMadyaCount: Int = 0,
    val ksbCount: Int = 0,
    val spabCount: Int = 0,
    val communityDrillsCompletedCount: Int = 0,
    val vulnerableEvacTotalCount: Int = 0, // AGREGAT NON-PII (UU PDP 27/2022)
    val vulnerableEvacP1Count: Int = 0,
    val vulnerableEvacMedDeviceCount: Int = 0,
    val vulnerableEvacSafeCount: Int = 0,
    val jitupasnaDamageCount: Int = 0,
    val jitupasnaLossCount: Int = 0,
    val jitupasnaDamageRupiah: Long = 0L,
    val jitupasnaLossRupiah: Long = 0L,
    val jitupasnaVerifiedCount: Int = 0,
    val r3pProgramCount: Int = 0,
    val r3pCompletedProgramCount: Int = 0,
    val huntapSiteCount: Int = 0,
    val huntapCompletedUnitCount: Int = 0,
    val huntapTargetUnitCount: Int = 0,
    val ewsTotalSensors: Int = 0,
    val ewsActiveAlertCount: Int = 0,
    val ewsAwasCount: Int = 0,
    val ewsReadingHistoryCount: Int = 0,
    val activeRoadBlocksCount: Int = 0,
    val sarActiveGridsCount: Int = 0,
    val sarTotalVictimFoundCount: Int = 0,
    val externalTasksActiveCount: Int = 0,
    val externalBkoPersonnelCount: Int = 0,
    val meshRelayPendingCount: Int = 0,
    val dibiExportsCount: Int = 0,
    val generatedAtMillis: Long = System.currentTimeMillis()
) {
    /**
     * Benar jika sedang terjadi kejadian bencana/status darurat aktif ATAU ada catatan operasional lintas modul.
     */
    val hasActiveEventOrData: Boolean
        get() {
            val statusActive = disasterStatus.isNotBlank() &&
                !disasterStatus.equals("Kondusif", ignoreCase = true) &&
                !disasterStatus.equals("Normal", ignoreCase = true)
            val totalOpsRecords = statusCycleLogsCount +
                totalShelters + totalHealthDailyReports + totalKitchenPortions + totalWashLogs +
                rflActiveMissingCount + rflSeparatedChildrenCount + rflDviReferredCount + rflReunitedCount +
                huntaraUnitsCount + disabilityAidsNeededQty + disabilityAidsFulfilledQty + gbvAggregateReportCount +
                livestockSheltersCount + livelihoodAssetsCount + feedDistributionsCount +
                opdCoordinationsCount + donationRecordsCount + rehabRecordsCount +
                destanaCount + ksbCount + spabCount + communityDrillsCompletedCount +
                vulnerableEvacTotalCount + jitupasnaDamageCount + jitupasnaLossCount +
                r3pProgramCount + huntapSiteCount + ewsTotalSensors + ewsReadingHistoryCount +
                activeRoadBlocksCount + sarActiveGridsCount + sarTotalVictimFoundCount +
                externalTasksActiveCount + externalBkoPersonnelCount + meshRelayPendingCount + dibiExportsCount
            return statusActive || totalOpsRecords > 0
        }

    val totalRflRecords: Int
        get() = rflActiveMissingCount + rflReunitedCount

    val jitupasnaTotalItems: Int
        get() = jitupasnaDamageCount + jitupasnaLossCount

    val r3pHuntapTotalItems: Int
        get() = r3pProgramCount + huntapSiteCount
}

object CrossModuleOpsFormatter {
    const val SYNC_MARKER = "[SINKRON LINTAS MODUL PUSDALOPS]"
    const val BTT_DSP_EXCLUSION_NOTE =
        "Pengecualian: Realisasi anggaran BTT & DSP TIDAK dimuat pada Laporan Harian Pusdalops karena merupakan tanggung jawab keuangan spesifik."

    fun formatTimestampWib(millis: Long): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        sdf.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        return sdf.format(Date(millis))
    }

    /**
     * Menghasilkan narasi ringkas non-PII lintas modul untuk sajian pimpinan pada Laporan Harian Pusdalops & PDF.
     * Menjamin TIDAK pernah memuat nominal/rencana BTT maupun DSP.
     */
    fun buildExecutiveNarrative(snapshot: CrossModuleOpsSnapshot): String = buildString {
        appendLine(SYNC_MARKER)
        appendLine("Pemutakhiran: ${formatTimestampWib(snapshot.generatedAtMillis)}")
        appendLine("• Komando & Status: ${snapshot.disasterStatus.ifBlank { "Kondusif" }}" +
            if (snapshot.activeSkNumber.isNotBlank() && snapshot.activeSkNumber != "-") " • SK: ${snapshot.activeSkNumber}" else "")
        if (snapshot.incidentName.isNotBlank()) {
            appendLine("• Insiden Aktif: ${snapshot.incidentName}")
        }
        appendLine("• Shelter & Kesehatan: ${snapshot.totalShelters} posko/shelter (peringatan kapasitas/air: ${snapshot.overcapacityOrWaterAlertShelters}) • ${snapshot.totalHealthDailyReports} laporan kesehatan • ${snapshot.totalPatientReferrals} rujukan pasien.")
        appendLine("• Dapur Umum & WASH: ${snapshot.totalKitchenPortions} porsi (khusus MPASI/busui/lansia: ${snapshot.totalKitchenSpecialPortions}) • ${snapshot.totalWashLogs} log WASH (peringatan bilik aman: ${snapshot.washSafeBoothAlertCount}).")
        appendLine("• RFL & DVI (Non-PII): ${snapshot.rflActiveMissingCount} pencarian aktif • ${snapshot.rflSeparatedChildrenCount} anak terpisah (<18 th) • ${snapshot.rflAntemortemReadyCount} siap Ante-Mortem • ${snapshot.rflDviReferredCount} rujuk DVI • ${snapshot.rflReunitedCount} reuni selesai.")
        appendLine("• Huntara & GEDSI (Non-PII): ${snapshot.huntaraUnitsCount} bilik (${snapshot.huntaraCompliantCount} layak ≥3,5 m²/jiwa, ramp: ${snapshot.huntaraRampUnitsCount}, CFS: ${snapshot.huntaraCfsUnitsCount}) • alat bantu disabilitas: ${snapshot.disabilityAidsFulfilledQty}/${snapshot.disabilityAidsNeededQty + snapshot.disabilityAidsFulfilledQty} terpenuhi • laporan aman GBV: ${snapshot.gbvAggregateReportCount} kasus (agregat anonim).")
        appendLine("• Ternak & Aset Kerja: ${snapshot.livestockSheltersCount} kandang (${snapshot.livestockCompliantSheltersCount} layak Permentan 14/2024) • ternak hidup: ${snapshot.livestockAliveCount} ekor (mati: ${snapshot.livestockDeceasedCount}) • aset/perahu: ${snapshot.livelihoodAssetsCount} unit (${snapshot.livelihoodInsuredCount} terdaftar asuransi) • distribusi pakan/vet: ${snapshot.feedDistributionsCount} log.")
        appendLine("• Ketangguhan Desa/Sekolah (Non-PII): ${snapshot.destanaCount} Destana (Utama/Madya: ${snapshot.destanaUtamaMadyaCount}) • ${snapshot.ksbCount} KSB • ${snapshot.spabCount} SPAB • gladi selesai/BA: ${snapshot.communityDrillsCompletedCount}.")
        appendLine("• Prioritas Evakuasi Rentan (Non-PII): ${snapshot.vulnerableEvacTotalCount} jiwa terdata (P1 kritis: ${snapshot.vulnerableEvacP1Count}, alat medis/O2: ${snapshot.vulnerableEvacMedDeviceCount}, aman: ${snapshot.vulnerableEvacSafeCount}).")
        appendLine("• JITUPASNA 5 Sektor (Non-PII): ${snapshot.jitupasnaDamageCount} objek kerusakan (Damage) • ${snapshot.jitupasnaLossCount} arus kerugian (Loss) • terverif DALA/R3P: ${snapshot.jitupasnaVerifiedCount} item.")
        appendLine("• R3P & Huntap (Non-PII): ${snapshot.r3pProgramCount} program R3P (selesai: ${snapshot.r3pCompletedProgramCount}) • ${snapshot.huntapSiteCount} tapak Huntap (${snapshot.huntapCompletedUnitCount}/${snapshot.huntapTargetUnitCount} unit selesai).")
        appendLine("• EWS & KRB GeoJSON (Non-PII): ${snapshot.ewsTotalSensors} stasiun (${snapshot.ewsActiveAlertCount} waspada/siaga/awas, ${snapshot.ewsAwasCount} awas) • ${snapshot.ewsReadingHistoryCount} log telemetri.")
        appendLine("• Routing & Grid SAR (Non-PII): ${snapshot.activeRoadBlocksCount} blokade jalan aktif • ${snapshot.sarActiveGridsCount} grid SAR aktif • temuan korban: ${snapshot.sarTotalVictimFoundCount} jiwa.")
        appendLine("• Klaster Eksternal & BKO (Non-PII): ${snapshot.externalTasksActiveCount} disposisi aktif • ${snapshot.externalBkoPersonnelCount} personel BKO aktif.")
        appendLine("• Mesh Multi-Hop & Ekspor DIBI (Non-PII): ${snapshot.meshRelayPendingCount} paket antre relay • ${snapshot.dibiExportsCount} ekspor DIBI/Satu Data.")
        appendLine("• Lintas Klaster: ${snapshot.opdCoordinationsCount} koordinasi OPD • ${snapshot.donationRecordsCount} catatan donasi • ${snapshot.rehabRecordsCount} progres rehabilitasi.")
        appendLine(BTT_DSP_EXCLUSION_NOTE)
    }.trim()

    /**
     * Menyisipkan atau mengganti blok [SINKRON LINTAS MODUL PUSDALOPS] secara aman tanpa menghapus narasi manual operator.
     */
    fun mergeIntoUpayaDilakukan(existingText: String, snapshot: CrossModuleOpsSnapshot): String {
        val block = buildExecutiveNarrative(snapshot)
        val cleanExisting = existingText.trim()
        val markerIdx = cleanExisting.indexOf(SYNC_MARKER)
        return when {
            cleanExisting.isBlank() -> block
            markerIdx >= 0 -> {
                val prefix = cleanExisting.substring(0, markerIdx).trimEnd()
                if (prefix.isBlank()) block else "$prefix\n\n$block"
            }
            else -> "$cleanExisting\n\n$block"
        }
    }
}
