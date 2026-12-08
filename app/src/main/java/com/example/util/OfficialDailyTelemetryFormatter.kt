package com.example.util

import androidx.annotation.Keep
import com.example.data.api.BmkgNowcastingCapSyncResult
import com.example.data.api.HydrometeorologyAnomalySnapshot
import com.example.data.repository.TmaObservationRecord
import com.example.model.BmkgEarthquake
import com.example.model.District
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formatter standar sumber data resmi & kalibrasi telemetri untuk Laporan Harian Pusdalops-PB
 * BPBD Kabupaten Mukomuko (CAP XML BMKG, Anomali Hidrometeorologi 30 Hari, TMA Sungai Nyata,
 * dan Gempa BMKG WRS khusus Event Lokal Kabupaten Mukomuko).
 *
 * Prinsip Akurasi & Kalibrasi:
 * - Hanya menampilkan event nyata yang benar-benar terjadi di wilayah Kabupaten Mukomuko.
 * - Apabila tidak ada event aktif (Nihil), secara eksplisit menampilkan keterangan "Nihil — Tidak ada kejadian ...".
 */
@Keep
object OfficialDailyTelemetryFormatter {

    const val NIHIL_CAP_BMKG =
        "Nihil — Tidak ada kejadian peringatan dini cuaca ekstrem CAP BMKG aktif di wilayah Kabupaten Mukomuko."
    const val NIHIL_ANOMALI_30_HARI =
        "Nihil — Tidak ada kejadian anomali hidrometeorologi signifikan di wilayah Kabupaten Mukomuko."
    const val NIHIL_TMA_SUNGAI =
        "Nihil — Tidak ada kejadian kenaikan TMA sungai tercatat di wilayah Kabupaten Mukomuko."
    const val NIHIL_GEMPA_MUKOMUKO =
        "Nihil — Tidak ada kejadian gempa bumi lokal khusus wilayah Kabupaten Mukomuko."

    val CALIBRATION_STATUS_OPTIONS = listOf(
        "Sesuai Peringatan Resmi (Terkalibrasi)",
        "Dampak Lebih Berat / Eskalasi",
        "Dampak Lebih Ringan / Kondusif",
        "Kejadian Lokal Tanpa Peringatan Awal",
        "Nihil Kejadian (Pemantauan Rutin)"
    )

    @Keep
    data class DailyTelemetryBundle(
        val referensiCapBmkg: String,
        val ringkasanAnomali30Hari: String,
        val ringkasanTmaSungai: String,
        val referensiGempaBmkg: String,
        val statusKalibrasiDefault: String,
        val waktuSinkronDataResmi: String
    )

    fun buildTelemetryBundle(
        district: District,
        capSyncResult: BmkgNowcastingCapSyncResult?,
        hydroAnomalySnapshot: HydrometeorologyAnomalySnapshot?,
        tmaObservations: List<TmaObservationRecord>,
        latestEarthquake: BmkgEarthquake?,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyTelemetryBundle {
        val capText = formatCapBmkgReference(capSyncResult)
        val hydroText = formatHydroAnomalyReference(hydroAnomalySnapshot, district)
        val tmaText = formatTmaReference(tmaObservations)
        val quakeText = formatMukomukoEarthquakeReference(latestEarthquake)

        val hasAnyActiveSignal =
            (capSyncResult?.hasActiveMukomukoAlert == true) ||
                (latestEarthquake != null && !latestEarthquake.isFallbackData && latestEarthquake.isMukomukoLocalEvent) ||
                tmaObservations.any { it.status.name != "NORMAL" }

        val defaultCalibration = if (hasAnyActiveSignal) {
            CALIBRATION_STATUS_OPTIONS.first()
        } else {
            CALIBRATION_STATUS_OPTIONS.last()
        }

        val syncTime = SimpleDateFormat("dd/MM/yyyy HH:mm 'WIB'", Locale.forLanguageTag("id-ID")).format(Date(nowMillis))

        return DailyTelemetryBundle(
            referensiCapBmkg = capText,
            ringkasanAnomali30Hari = hydroText,
            ringkasanTmaSungai = tmaText,
            referensiGempaBmkg = quakeText,
            statusKalibrasiDefault = defaultCalibration,
            waktuSinkronDataResmi = syncTime
        )
    }

    fun formatCapBmkgReference(capSyncResult: BmkgNowcastingCapSyncResult?): String {
        if (capSyncResult == null || !capSyncResult.isNetworkSynced) {
            return NIHIL_CAP_BMKG
        }
        val mukomukoAlerts = capSyncResult.mukomukoAlerts
        if (mukomukoAlerts.isNotEmpty()) {
            val primary = mukomukoAlerts.first()
            val title = primary.headline.ifBlank { primary.title }.ifBlank { primary.event.ifBlank { "Peringatan Dini Cuaca Ekstrem" } }
            val districts = primary.affectedMukomukoDistricts.joinToString(", ").ifBlank { "Kab. Mukomuko" }
            val validWindow = listOf(primary.effective, primary.expires)
                .filter { it.isNotBlank() }
                .joinToString(" s.d. ")
            val syncInfo = capSyncResult.lastCheckedWibFormatted.ifBlank { "Tersinkron" }
            return buildString {
                append("AKTIF (${mukomukoAlerts.size} Rilis CAP BMKG • ${primary.normalizedBpbdSeverity}): ")
                append(title)
                append(" | Wilayah: $districts")
                if (validWindow.isNotBlank()) {
                    append(" | Berlaku: $validWindow")
                }
                append(" (Sync: $syncInfo)")
            }
        }
        return NIHIL_CAP_BMKG
    }

    fun formatHydroAnomalyReference(
        snapshot: HydrometeorologyAnomalySnapshot?,
        district: District
    ): String {
        if (snapshot == null || !snapshot.isRealTelemetrySynced) {
            return NIHIL_ANOMALI_30_HARI
        }
        val rain30 = String.format(Locale.US, "%.1f", snapshot.rain30DaysCumulativeMm)
        val rain7 = String.format(Locale.US, "%.1f", snapshot.rain7DaysCumulativeMm)
        val api = String.format(Locale.US, "%.1f", snapshot.apiSaturationIndexMm)
        val syncInfo = snapshot.syncedAtWibFormatted.ifBlank { "Tersinkron" }
        val areaLabel = snapshot.districtName.ifBlank { district.name }
        return "$areaLabel: Hujan 30h $rain30 mm (7h: $rain7 mm, Sifat: ${snapshot.bmkgRainfallNature.code}) | API Kejenuhan $api mm (${snapshot.soilSaturationLevel.code}) | HTH ${snapshot.consecutiveDryDaysHth} hari (Sync: $syncInfo)"
    }

    fun formatTmaReference(tmaObservations: List<TmaObservationRecord>): String {
        if (tmaObservations.isEmpty()) {
            return NIHIL_TMA_SUNGAI
        }
        val latestPerStation = tmaObservations
            .sortedByDescending { it.observedAtMillis }
            .distinctBy { it.stationId.ifBlank { it.stationName } }
            .take(2)
        if (latestPerStation.isEmpty()) {
            return NIHIL_TMA_SUNGAI
        }
        return latestPerStation.joinToString(" ; ") { obs ->
            val levelStr = String.format(Locale.US, "%.0f", obs.waterLevelCm)
            "${obs.stationName}: $levelStr cm (${obs.status.badgeLabel}, Tren: ${obs.waterTrend.ifBlank { "Stabil" }}) • ${obs.observedAtWibFormatted}"
        }
    }

    /**
     * Memformat Referensi Gempa BMKG WRS KHUSUS Event Lokal Wilayah Kabupaten Mukomuko.
     * Gempa di luar wilayah Kabupaten Mukomuko (termasuk kabupaten lain di Bengkulu atau provinsi lain)
     * TIDAK ditampilkan dan otomatis diganti dengan keterangan Nihil.
     */
    fun formatMukomukoEarthquakeReference(latestEarthquake: BmkgEarthquake?): String {
        if (latestEarthquake == null || latestEarthquake.isFallbackData || !latestEarthquake.isMukomukoLocalEvent) {
            return NIHIL_GEMPA_MUKOMUKO
        }
        val magStr = String.format(Locale.US, "%.1f", latestEarthquake.magnitude)
        val latStr = String.format(Locale.US, "%.2f", latestEarthquake.latitude)
        val lonStr = String.format(Locale.US, "%.2f", latestEarthquake.longitude)
        val feltSuffix = latestEarthquake.feltDescription
            .trim()
            .takeIf { it.isNotBlank() && it != "-" }
            ?.let { " | Dirasakan: $it" }
            .orEmpty()
        return "GEMPA LOKAL MUKOMUKO: M$magStr | Kedalaman: ${latestEarthquake.depth.ifBlank { "-" }} | Koordinat: $latStr, $lonStr | Waktu: ${latestEarthquake.date} ${latestEarthquake.timeWib} | Wilayah: ${latestEarthquake.region}$feltSuffix"
    }
}
