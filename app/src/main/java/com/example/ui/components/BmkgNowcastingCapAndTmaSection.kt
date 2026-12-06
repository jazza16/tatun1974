package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Water
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.api.BmkgNowcastingCapService
import com.example.data.api.BmkgNowcastingCapSyncResult
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.TmaAlertStatus
import com.example.data.repository.TmaMonitoringRepository
import com.example.data.repository.TmaObservationRecord
import com.example.model.District
import java.util.Locale

/**
 * Panel Terpadu:
 * 1. Umpan Resmi Nowcasting BMKG berbasis Common Alerting Protocol (CAP XML) Provinsi Bengkulu & 15 Kecamatan Mukomuko.
 * 2. Monitor & Pencatatan Resmi Tinggi Muka Air (TMA / Peilschaal / AWLR) Bendung Air Manjunto, DAS Selagan,
 *    Pos AWLR Air Dikit, dan Pos AWLR Air Bantal (100% Data Nyata, Tanpa Angka Dummy).
 *    Sambil menunggu daftar resmi Petugas Juru Catat TMA dari dinas terkait, seluruh tombol "+Catat" dan "Endpoint BWS"
 *    dikunci dan hanya dapat diakses oleh Admin (atau Sesi Login Petugas Resmi Pencatat TMA sesuai lokasi posnya).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BmkgNowcastingCapAndTmaSection(
    currentDistrict: District,
    capSyncResult: BmkgNowcastingCapSyncResult?,
    isLoadingCap: Boolean,
    tmaObservations: List<TmaObservationRecord>,
    onRefreshCapAndTma: () -> Unit,
    onRecordTmaObservation: (
        stationId: String,
        waterLevelCm: Double,
        gateStatus: String,
        waterTrend: String,
        upstreamWeather: String,
        observerName: String,
        observerUnitOrRole: String,
        notes: String
    ) -> Unit,
    onDeleteTmaObservation: (String) -> Unit,
    onRequestOfficerLogin: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val officerAuth = remember { OfficerAuthManager(context) }
    val isAdminAuthorized = TmaMonitoringRepository.isAdminAuthorizedForTmaAndEndpoint(context)
    val canRecordAnyStation = TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, null)

    var showRecordTmaDialog by remember { mutableStateOf(false) }
    var selectedStationForInput by remember {
        mutableStateOf(TmaMonitoringRepository.OFFICIAL_STATIONS.first().stationId)
    }
    var showBwsEndpointDialog by remember { mutableStateOf(false) }

    fun requireAdminOrStationRecorderAccess(
        stationId: String?,
        stationLabel: String,
        onAllowed: () -> Unit
    ) {
        if (TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, stationId)) {
            onAllowed()
        } else {
            Toast.makeText(
                context,
                "Akses Dikunci: Sambil menunggu daftar resmi Petugas Juru Catat TMA ($stationLabel) dari dinas terkait, fitur ini hanya dapat diakses oleh Admin.",
                Toast.LENGTH_LONG
            ).show()
            if (!officerAuth.isOfficerLoggedIn() && !officerAuth.isAdminLoggedIn()) {
                onRequestOfficerLogin()
            }
        }
    }

    fun requireStrictAdminAccess(actionDescription: String, onAllowed: () -> Unit) {
        if (TmaMonitoringRepository.isAdminAuthorizedForTmaAndEndpoint(context)) {
            onAllowed()
        } else {
            Toast.makeText(
                context,
                "Akses Dikunci (Khusus Admin): Fitur $actionDescription dikunci sementara agar tidak diakses pihak yang tidak berkompeten.",
                Toast.LENGTH_LONG
            ).show()
            if (!officerAuth.isOfficerLoggedIn() && !officerAuth.isAdminLoggedIn()) {
                onRequestOfficerLogin()
            }
        }
    }

    val latestPerStation = remember(tmaObservations) {
        TmaMonitoringRepository.OFFICIAL_STATIONS.associate { st ->
            st.stationId to tmaObservations
                .filter { it.stationId == st.stationId }
                .maxByOrNull { it.observedAtMillis }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bmkg_nowcasting_cap_and_tma_section"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // =====================================================================
        // PANEL 1: UMPAN RESMI NOWCASTING BMKG (CAP XML PROVINSI BENGKULU)
        // =====================================================================
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bmkg_nowcasting_cap_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.45f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(Color(0xFF0284C7).copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SettingsInputAntenna,
                                contentDescription = "BMKG CAP Nowcasting",
                                tint = Color(0xFF0284C7),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Nowcasting Cuaca Ekstrem BMKG (CAP XML)",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "Umpan Terbuka Resmi: bmkg.go.id/alerts/nowcast/id • 100% Data Nyata",
                                fontSize = 11.sp,
                                color = Color(0xFF0284C7),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    IconButton(
                        onClick = onRefreshCapAndTma,
                        modifier = Modifier.testTag("btn_refresh_bmkg_cap")
                    ) {
                        if (isLoadingCap) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF0284C7)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Periksa Ulang Feed Resmi BMKG CAP",
                                tint = Color(0xFF0284C7)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Status Sinkronisasi Server CAP BMKG
                val hasActiveBengkulu = capSyncResult?.hasActiveBengkuluAlert == true
                val statusBannerColor = if (hasActiveBengkulu) Color(0xFFDC2626) else Color(0xFF16A34A)

                Surface(
                    color = statusBannerColor.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, statusBannerColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (hasActiveBengkulu) Icons.Default.Warning else Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = statusBannerColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hasActiveBengkulu) {
                                    "PERINGATAN DINI CAP BMKG AKTIF DI PROVINSI BENGKULU (${capSyncResult?.bengkuluAlerts?.size ?: 0} RILIS)"
                                } else if (capSyncResult?.isNetworkSynced == true) {
                                    "NIHIL PERINGATAN DINI CAP AKTIF UNTUK BENGKULU / MUKOMUKO SAAT INI"
                                } else {
                                    "MENUNGGU PEMERIKSAAN UMPAN RESMI CAP XML BMKG"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusBannerColor
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        val syncInfoText = if (capSyncResult != null && capSyncResult.lastCheckedEpochMillis > 0L) {
                            buildString {
                                append("Pemeriksaan Server Nyata: ${capSyncResult.lastCheckedWibFormatted}")
                                if (capSyncResult.feedLastBuildDate.isNotBlank()) {
                                    append(" • Rilis Server BMKG: ${capSyncResult.feedLastBuildDate}")
                                }
                                append(" • Provinsi Aktif Nasional: ${capSyncResult.totalNationalActiveProvinces} Provinsi.")
                            }
                        } else {
                            "Tekan tombol segarkan di kanan atas untuk memeriksa rilis peringatan dini cuaca ekstrem langsung dari server BMKG."
                        }

                        Text(
                            text = syncInfoText,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                            lineHeight = 16.sp
                        )

                        if (!hasActiveBengkulu && capSyncResult?.isNetworkSynced == true) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Catatan Jujur: Aplikasi tidak menampilkan peringatan dini fiktif/dummy. Karena saat ini server CAP BMKG tidak merilis peringatan cuaca ekstrem aktif untuk wilayah Bengkulu/Mukomuko, status dinyatakan aman/nihil.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                // Jika ada rilis CAP aktif untuk Bengkulu / Mukomuko, tampilkan detail aslinya
                if (hasActiveBengkulu && capSyncResult != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    capSyncResult.bengkuluAlerts.forEach { alert ->
                        Surface(
                            color = Color(0xFFDC2626).copy(alpha = 0.06f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.3f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "${alert.normalizedBpbdSeverity} • ${alert.headline}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = alert.description,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 17.sp
                                )
                                if (alert.affectedMukomukoDistricts.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Kecamatan Mukomuko Terdampak: ${alert.affectedMukomukoDistricts.joinToString(", ")}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFB45309)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Berlaku: ${alert.effective}${if (alert.expires.isNotBlank()) " s/d ${alert.expires}" else ""} • ${alert.senderName}",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Atribusi Wajib BMKG & Tautan Feed Resmi
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sumber Wajib: BMKG (Badan Meteorologi, Klimatologi, dan Geofisika)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(BmkgNowcastingCapService.OFFICIAL_RSS_URL_ID))
                                )
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Feed CAP BMKG", fontSize = 11.sp)
                    }
                }
            }
        }

        // =====================================================================
        // PANEL 2: MONITOR & CATATAN NYATA TINGGI MUKA AIR (TMA / PEILSCHAAL / AWLR)
        // =====================================================================
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("real_tma_monitoring_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, Color(0xFF0D9488).copy(alpha = 0.45f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(Color(0xFF0D9488).copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Water,
                            contentDescription = "TMA Sungai & Bendung",
                            tint = Color(0xFF0D9488),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tinggi Muka Air (TMA) Bendung Manjunto & DAS Selagan",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Pencatatan Papan Duga (Peilschaal) Nyata & Pos AWLR BWS Sumatera VII • Tanpa Dummy",
                            fontSize = 11.sp,
                            color = Color(0xFF0D9488),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = null,
                            tint = Color(0xFF0D9488),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Integritas Data Nyata: Apabila belum ada input pembacaan papan duga (peilschaal) dari Juru Bendung / Petugas Posko / TRC, status ditampilkan jujur 'BELUM ADA CATATAN TMA NYATA' (tidak menggunakan angka simulasi).",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Banner Status Penguncian Tombol +Catatan & Endpoint BWS (Khusus Admin / Juru Catat TMA Resmi per Lokasi)
                val lockBannerColor = when {
                    isAdminAuthorized -> Color(0xFF0D9488)
                    canRecordAnyStation -> Color(0xFF0284C7)
                    else -> Color(0xFFD97706)
                }
                Surface(
                    color = lockBannerColor.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, lockBannerColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tma_access_lock_notice_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (canRecordAnyStation) Icons.Default.Verified else Icons.Default.Lock,
                            contentDescription = null,
                            tint = lockBannerColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isAdminAuthorized ->
                                    "AKSES ADMIN AKTIF: Seluruh tombol '+ Catat Papan Duga', '+ Input TMA', dan 'Endpoint BWS' terbuka untuk Admin. Skenario login Juru Catat TMA per lokasi pos siap diaktifkan setelah daftar resmi dari dinas terkait diterima."
                                canRecordAnyStation ->
                                    "SESI PETUGAS PENCATAT TMA AKTIF: Akses pencatatan TMA terbuka sesuai lokasi pos hidrologi penugasan resmi Anda."
                                else ->
                                    "TOMBOL '+CATATAN & ENDPOINT' DIKUNCI SEMENTARA (KHUSUS ADMIN): Sambil menunggu daftar nama Petugas Juru Catat TMA dari dinas terkait (BWS Sumatera VII / Dinas PUPR), seluruh tombol '+ Catat Papan Duga', '+ Input TMA', dan 'Endpoint BWS' dikunci agar tidak diakses pihak yang tidak berkompeten. Akan dibuka kembali dengan Sesi Login Petugas Resmi Pencatat TMA sesuai lokasi posnya."
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                            lineHeight = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Daftar 4 Pos Pemantauan Hidrologi Utama Mukomuko
                TmaMonitoringRepository.OFFICIAL_STATIONS.forEach { station ->
                    val latestRec = latestPerStation[station.stationId]
                    val status = latestRec?.status ?: TmaAlertStatus.BELUM_TERCATAT
                    val canRecordThisStation = TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(
                        context = context,
                        stationId = station.stationId
                    )
                    val statusColor = when (status) {
                        TmaAlertStatus.AWAS -> Color(0xFFDC2626)
                        TmaAlertStatus.SIAGA -> Color(0xFFEA580C)
                        TmaAlertStatus.WASPADA -> Color(0xFFD97706)
                        TmaAlertStatus.NORMAL -> Color(0xFF16A34A)
                        TmaAlertStatus.BELUM_TERCATAT -> Color(0xFF64748B)
                    }

                    Surface(
                        color = statusColor.copy(alpha = 0.07f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .testTag("tma_station_card_${station.stationId}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = station.stationName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${station.riverBasinName} • Cakupan: ${station.coveredDistricts.joinToString(", ")}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                    )
                                }

                                Surface(
                                    color = statusColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = status.badgeLabel,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = statusColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            if (latestRec == null) {
                                Text(
                                    text = "Belum ada catatan TMA terverifikasi untuk pos ini. Ambang acuan: Waspada ≥ ${station.waspadaThresholdCm.toInt()} cm • Siaga ≥ ${station.siagaThresholdCm.toInt()} cm • Awas ≥ ${station.awasThresholdCm.toInt()} cm.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                    lineHeight = 15.sp
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "TMA Tercatat Nyata: ${String.format(Locale.US, "%.0f", latestRec.waterLevelCm)} cm (${String.format(Locale.US, "%.2f", latestRec.waterLevelCm / 100.0)} m)",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = statusColor
                                        )
                                        Text(
                                            text = "Pintu Air: ${latestRec.gateStatus} • Tren: ${latestRec.waterTrend} • Hulu: ${latestRec.upstreamWeather}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Waktu: ${latestRec.observedAtWibFormatted} • Dicatat oleh: ${latestRec.observerName} (${latestRec.observerUnitOrRole})",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                        )
                                        if (latestRec.notes.isNotBlank()) {
                                            Text(
                                                text = "Catatan: ${latestRec.notes}",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                                            )
                                        }
                                    }

                                    if (canRecordThisStation) {
                                        IconButton(
                                            onClick = {
                                                requireAdminOrStationRecorderAccess(
                                                    stationId = station.stationId,
                                                    stationLabel = station.stationName
                                                ) {
                                                    onDeleteTmaObservation(latestRec.id)
                                                    Toast.makeText(
                                                        context,
                                                        "Catatan TMA ${station.stationName} dihapus dari arsip.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            },
                                            modifier = Modifier.testTag("btn_delete_tma_${station.stationId}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Hapus/Koreksi Catatan TMA",
                                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                val stationButtonTint = if (canRecordThisStation) {
                                    Color(0xFF0D9488)
                                } else {
                                    Color(0xFF64748B)
                                }
                                TextButton(
                                    onClick = {
                                        requireAdminOrStationRecorderAccess(
                                            stationId = station.stationId,
                                            stationLabel = station.stationName
                                        ) {
                                            selectedStationForInput = station.stationId
                                            showRecordTmaDialog = true
                                        }
                                    },
                                    colors = ButtonDefaults.textButtonColors(contentColor = stationButtonTint),
                                    modifier = Modifier.testTag("btn_input_tma_${station.stationId}")
                                ) {
                                    Icon(
                                        imageVector = if (canRecordThisStation) Icons.Default.Add else Icons.Default.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (canRecordThisStation) {
                                            "Catat Papan Duga (TMA Nyata)"
                                        } else {
                                            "Terkunci (Khusus Admin / Juru Catat Pos)"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Tombol Aksi Utama: Input Cepat TMA & Konfigurasi Endpoint BWS Sumatera VII
                // Dikunci untuk non-Admin sambil menunggu daftar resmi Juru Catat TMA per lokasi pos
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            requireAdminOrStationRecorderAccess(
                                stationId = null,
                                stationLabel = "Seluruh Pos Hidrologi"
                            ) {
                                val firstAllowedStation = TmaMonitoringRepository.OFFICIAL_STATIONS.firstOrNull {
                                    TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, it.stationId)
                                } ?: TmaMonitoringRepository.OFFICIAL_STATIONS.first()
                                selectedStationForInput = firstAllowedStation.stationId
                                showRecordTmaDialog = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (canRecordAnyStation) Color(0xFF0D9488) else Color(0xFF475569),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                            .testTag("btn_open_record_tma_dialog")
                    ) {
                        Icon(
                            imageVector = if (canRecordAnyStation) Icons.Default.Add else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (canRecordAnyStation) {
                                "Input TMA Nyata"
                            } else {
                                "Input TMA (Dikunci)"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            requireStrictAdminAccess("Konfigurasi Endpoint Telemetri BWS Sumatera VII") {
                                showBwsEndpointDialog = true
                            }
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isAdminAuthorized) Color(0xFF0D9488) else Color(0xFF64748B).copy(alpha = 0.65f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = if (isAdminAuthorized) Color(0xFF0D9488) else Color(0xFF64748B)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .heightIn(min = 48.dp)
                            .testTag("btn_configure_bws_endpoint")
                    ) {
                        Icon(
                            imageVector = if (isAdminAuthorized) Icons.Default.Link else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isAdminAuthorized) "Endpoint BWS" else "Endpoint BWS (Terkunci)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    // Dialog Input Catatan TMA Nyata (Papan Duga / Peilschaal) — Hanya terbuka jika lolos verifikasi Admin / Juru Catat TMA Lokasi Pos
    if (showRecordTmaDialog && canRecordAnyStation) {
        val allowedStations = remember(isAdminAuthorized, canRecordAnyStation) {
            TmaMonitoringRepository.OFFICIAL_STATIONS.filter {
                TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, it.stationId)
            }.ifEmpty { TmaMonitoringRepository.OFFICIAL_STATIONS }
        }
        val defaultObserver = remember {
            officerAuth.getOfficerName().ifBlank { "Administrator / Juru Bendung" }
        }
        val defaultUnit = remember {
            officerAuth.getOfficerRole().ifBlank { "Pusdalops BPBD / Juru Bendung BWS Sumatera VII" }
        }
        var stationId by remember {
            mutableStateOf(
                allowedStations.firstOrNull { it.stationId == selectedStationForInput }?.stationId
                    ?: allowedStations.first().stationId
            )
        }
        var waterLevelInput by remember { mutableStateOf("") }
        var gateStatus by remember { mutableStateOf("Pintu Air Normal") }
        var waterTrend by remember { mutableStateOf("Stabil") }
        var upstreamWeather by remember { mutableStateOf("Hujan Sedang di Hulu") }
        var observerName by remember { mutableStateOf(defaultObserver) }
        var observerUnit by remember { mutableStateOf(defaultUnit) }
        var notes by remember { mutableStateOf("") }

        val currentStationSpec = allowedStations.firstOrNull {
            it.stationId == stationId
        } ?: allowedStations.first()

        AlertDialog(
            onDismissRequest = { showRecordTmaDialog = false },
            title = {
                Text(
                    text = "Catat Tinggi Muka Air (TMA) Nyata",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Pilih Pos Bendung / DAS Sesuai Kewenangan:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        allowedStations.forEach { st ->
                            FilterChip(
                                selected = (stationId == st.stationId),
                                onClick = { stationId = st.stationId },
                                label = { Text(text = st.stationName, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text(
                        text = "Ambang ${currentStationSpec.stationName}: Waspada ≥ ${currentStationSpec.waspadaThresholdCm.toInt()} cm • Siaga ≥ ${currentStationSpec.siagaThresholdCm.toInt()} cm • Awas ≥ ${currentStationSpec.awasThresholdCm.toInt()} cm",
                        fontSize = 11.sp,
                        color = Color(0xFF0D9488),
                        fontWeight = FontWeight.SemiBold
                    )

                    OutlinedTextField(
                        value = waterLevelInput,
                        onValueChange = { waterLevelInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text("Angka Papan Duga / TMA Nyata (dalam cm)") },
                        placeholder = { Text("Contoh: 165") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_tma_water_level_cm")
                    )

                    Text(
                        text = "Status Operasional Pintu Air:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Pintu Air Normal", "Buka Sebagian", "Buka Penuh", "Limpas Spillway").forEach { opt ->
                            FilterChip(
                                selected = (gateStatus == opt),
                                onClick = { gateStatus = opt },
                                label = { Text(opt, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text(
                        text = "Tren Muka Air & Cuaca Hulu:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Stabil", "Naik Lambat", "Naik Cepat", "Mulai Surut").forEach { opt ->
                            FilterChip(
                                selected = (waterTrend == opt),
                                onClick = { waterTrend = opt },
                                label = { Text(opt, fontSize = 11.sp) }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Cerah/Berawan", "Hujan Sedang di Hulu", "Hujan Lebat di Hulu").forEach { opt ->
                            FilterChip(
                                selected = (upstreamWeather == opt),
                                onClick = { upstreamWeather = opt },
                                label = { Text(opt, fontSize = 11.sp) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = observerName,
                        onValueChange = { observerName = it },
                        label = { Text("Nama Petugas / Juru Bendung Pencatat") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = observerUnit,
                        onValueChange = { observerUnit = it },
                        label = { Text("Instansi / Unit (BWS / PUPR / TRC BPBD)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Catatan Lapangan (Opsional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!TmaMonitoringRepository.isAuthorizedTmaRecorderForStation(context, stationId)) {
                            Toast.makeText(
                                context,
                                "Akses ditolak: Anda tidak memiliki otorisasi pencatatan TMA untuk lokasi pos ini.",
                                Toast.LENGTH_LONG
                            ).show()
                            return@Button
                        }
                        val parsedCm = waterLevelInput.trim().toDoubleOrNull()
                        if (parsedCm == null || parsedCm < 0.0) {
                            Toast.makeText(
                                context,
                                "Masukkan angka ketinggian air nyata (cm) yang valid.",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@Button
                        }
                        onRecordTmaObservation(
                            stationId,
                            parsedCm,
                            gateStatus,
                            waterTrend,
                            upstreamWeather,
                            observerName,
                            observerUnit,
                            notes
                        )
                        showRecordTmaDialog = false
                        Toast.makeText(
                            context,
                            "Catatan TMA nyata (${parsedCm.toInt()} cm) berhasil disimpan & dievaluasi ke sistem Triase.",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    modifier = Modifier.testTag("btn_confirm_save_real_tma")
                ) {
                    Text("Simpan Catatan Nyata")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecordTmaDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    // Dialog Konfigurasi Endpoint REST JSON Telemetri AWLR BWS Sumatera VII / SIH3 (Khusus Admin)
    if (showBwsEndpointDialog && isAdminAuthorized) {
        var endpointInput by remember {
            mutableStateOf(TmaMonitoringRepository.getCustomBwsEndpointUrl(context))
        }
        AlertDialog(
            onDismissRequest = { showBwsEndpointDialog = false },
            title = {
                Text(
                    text = "Integrasi Endpoint Telemetri AWLR BWS Sumatera VII (Khusus Admin)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Apabila BPBD Kabupaten Mukomuko telah memiliki akses URL JSON telemetri Pos Duga Air (AWLR) dari Unit Hidrologi BWS Sumatera VII Bengkulu (bwss7bengkulu.id / SIH3), masukkan URL endpoint di bawah ini agar tersinkronisasi otomatis:",
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                    OutlinedTextField(
                        value = endpointInput,
                        onValueChange = { endpointInput = it },
                        label = { Text("URL Endpoint REST JSON AWLR (Opsional)") },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (!TmaMonitoringRepository.isAdminAuthorizedForTmaAndEndpoint(context)) {
                            showBwsEndpointDialog = false
                            return@Button
                        }
                        TmaMonitoringRepository.saveCustomBwsEndpointUrl(context, endpointInput)
                        showBwsEndpointDialog = false
                        onRefreshCapAndTma()
                        Toast.makeText(
                            context,
                            "Konfigurasi endpoint telemetri BWS Sumatera VII disimpan.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                ) {
                    Text("Simpan & Sinkronkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBwsEndpointDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }
}
