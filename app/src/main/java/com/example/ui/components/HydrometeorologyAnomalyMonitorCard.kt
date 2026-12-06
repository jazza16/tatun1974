package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Landscape
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.api.BmkgRainfallNature
import com.example.data.api.HydrometeorologyAnomalySnapshot
import com.example.data.api.SoilSaturationRiskLevel
import com.example.model.District
import java.util.Locale

/**
 * Panel Monitor Anomali Perubahan Cuaca, Curah Hujan Kumulatif Multi-Hari,
 * Indeks Kejenuhan Tanah (API), Hari Tanpa Hujan (HTH), Sifat Hujan Dasarian/Bulanan BMKG,
 * serta Matriks Rekomendasi Aksi Pra-Bencana Lintas-OPD.
 *
 * Seluruh metrik dihitung 100% dari deret observasi meteorologi nyata (30 hari ke belakang + 7 hari ke depan)
 * pada koordinat GPS Kecamatan terpilih tanpa menggunakan angka dummy.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HydrometeorologyAnomalyMonitorCard(
    currentDistrict: District,
    snapshot: HydrometeorologyAnomalySnapshot?,
    isLoading: Boolean,
    onRefreshTelemetry: () -> Unit,
    onOpenKrbRpbTab: () -> Unit = {},
    onOpenOfficerWorkspace: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isSynced = snapshot?.isRealTelemetrySynced == true
    val soilLevel = snapshot?.soilSaturationLevel ?: SoilSaturationRiskLevel.NORMAL

    val accentColor = when {
        !isSynced -> Color(0xFF0284C7)
        soilLevel == SoilSaturationRiskLevel.AWAS_KRITIS -> Color(0xFFDC2626)
        soilLevel == SoilSaturationRiskLevel.SIAGA_JENUH || (snapshot?.consecutiveDryDaysHth ?: 0) >= 21 -> Color(0xFFEA580C)
        soilLevel == SoilSaturationRiskLevel.WASPADA_LEMBAB || (snapshot?.consecutiveDryDaysHth ?: 0) >= 11 -> Color(0xFFD97706)
        else -> Color(0xFF0D9488)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hydrometeorology_anomaly_monitor_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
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
                            .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = "Monitor Anomali Hidrometeorologi",
                            tint = accentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Monitor Anomali Cuaca & Hidrometeorologi",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Kec. ${currentDistrict.name} • Observasi Nyata 30 Hari & Prakiraan 7 Hari (Tanpa Dummy)",
                            fontSize = 11.sp,
                            color = accentColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                IconButton(
                    onClick = onRefreshTelemetry,
                    modifier = Modifier.testTag("btn_refresh_hydro_anomaly")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = accentColor
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Sinkronkan Telemetri Anomali Nyata",
                            tint = accentColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (!isSynced || snapshot == null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Menunggu Sinkronisasi Telemetri Observasi 30 Hari Terakhir",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Aplikasi tidak menampilkan angka simulasi/dummy. Tekan tombol di bawah untuk menarik deret curah hujan dan suhu harian nyata 30 hari terakhir pada koordinat Kecamatan ${currentDistrict.name}.",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = onRefreshTelemetry,
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sinkronkan Telemetri Nyata Sekarang", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                // Status Sinkronisasi Nyata
                Surface(
                    color = accentColor.copy(alpha = 0.09f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "DATA OBSERVASI NYATA (${snapshot.observedStartDateIso} s/d ${snapshot.observedEndDateIso})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = snapshot.climateDriverSummary,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 17.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Disinkronkan: ${snapshot.syncedAtWibFormatted}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 1. Akumulasi Curah Hujan Multi-Hari & Prakiraan
                Text(
                    text = "1. Akumulasi Curah Hujan Multi-Hari (Detektor Tanah Jenuh Air):",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricPillBox(
                        title = "Hujan 3 Hari",
                        value = "${String.format(Locale.US, "%.1f", snapshot.rain3DaysCumulativeMm)} mm",
                        subtitle = "Akumulasi H-2..H0",
                        accent = Color(0xFF0284C7),
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillBox(
                        title = "Hujan 7 Hari",
                        value = "${String.format(Locale.US, "%.1f", snapshot.rain7DaysCumulativeMm)} mm",
                        subtitle = "Akumulasi Mingguan",
                        accent = Color(0xFF2563EB),
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillBox(
                        title = "Dasarian (10 Hr)",
                        value = "${String.format(Locale.US, "%.1f", snapshot.rain10DaysDasarianMm)} mm",
                        subtitle = "${snapshot.dasarianRainRatioPercent}% Normal",
                        accent = Color(0xFF4F46E5),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricPillBox(
                        title = "Hujan 30 Hari",
                        value = "${String.format(Locale.US, "%.1f", snapshot.rain30DaysCumulativeMm)} mm",
                        subtitle = "Normal: ${snapshot.climatologicalNormalMonthlyMm.toInt()} mm",
                        accent = Color(0xFF0D9488),
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillBox(
                        title = "Indeks API Tanah",
                        value = "${String.format(Locale.US, "%.1f", snapshot.apiSaturationIndexMm)} mm",
                        subtitle = snapshot.soilSaturationLevel.code,
                        accent = accentColor,
                        modifier = Modifier.weight(1f)
                    )
                    MetricPillBox(
                        title = "Prakiraan +7 Hr",
                        value = "${String.format(Locale.US, "%.1f", snapshot.forecastNext7DaysMm)} mm",
                        subtitle = "+3 Hr: ${String.format(Locale.US, "%.1f", snapshot.forecastNext3DaysMm)} mm",
                        accent = Color(0xFF7C3AED),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Box Status Kejenuhan Tanah (API)
                val soilColor = when (snapshot.soilSaturationLevel) {
                    SoilSaturationRiskLevel.AWAS_KRITIS -> Color(0xFFDC2626)
                    SoilSaturationRiskLevel.SIAGA_JENUH -> Color(0xFFEA580C)
                    SoilSaturationRiskLevel.WASPADA_LEMBAB -> Color(0xFFD97706)
                    SoilSaturationRiskLevel.NORMAL -> Color(0xFF16A34A)
                }
                Surface(
                    color = soilColor.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, soilColor.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Landscape,
                            contentDescription = null,
                            tint = soilColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Status Kejenuhan Tanah: ${snapshot.soilSaturationLevel.label}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = soilColor
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = snapshot.soilSaturationExplanation,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 2. Indikator Sifat Hujan BMKG, Hari Tanpa Hujan (HTH), & Anomali Suhu
                Text(
                    text = "2. Indikator Sifat Hujan BMKG, Hari Tanpa Hujan (HTH) & Deviasi Suhu:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))

                val natureColor = when (snapshot.bmkgRainfallNature) {
                    BmkgRainfallNature.ATAS_NORMAL -> Color(0xFF2563EB)
                    BmkgRainfallNature.BAWAH_NORMAL -> Color(0xFFD97706)
                    BmkgRainfallNature.NORMAL -> Color(0xFF16A34A)
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.WaterDrop,
                                contentDescription = null,
                                tint = natureColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sifat Hujan 30 Hari: ${snapshot.bmkgRainfallNature.label} (${snapshot.monthlyRainRatioPercent}% dari Normal)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = natureColor
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (snapshot.hthDroughtOrKarhutlaAlert) Color(0xFFEA580C) else Color(0xFF16A34A),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Hari Tanpa Hujan (HTH): ${snapshot.hthBmkgCategoryLabel} (Hujan terakhir: ${snapshot.lastRainDateIso})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        val tempSign = if (snapshot.tempAnomalyDeltaC >= 0) "+" else ""
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Thermostat,
                                contentDescription = null,
                                tint = Color(0xFFDC2626),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Suhu Rata-Rata 30 Hari Nyata: ${String.format(Locale.US, "%.1f", snapshot.observed30DayMeanTempC)}°C (Anomali ${tempSign}${String.format(Locale.US, "%.1f", snapshot.tempAnomalyDeltaC)}°C vs Normal ${snapshot.climatologicalNormalTempC}°C)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // 3. Matriks Rekomendasi Aksi Pra-Bencana Lintas-OPD
                if (snapshot.crossOpdRecommendations.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "3. Matriks Rekomendasi Aksi Pra-Bencana Lintas-OPD (Berbasis Data Nyata):",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    snapshot.crossOpdRecommendations.forEach { rec ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = rec.agencyName,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        color = accentColor.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = rec.priorityBadge,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = accentColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = rec.actionInstruction,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                                    lineHeight = 15.sp
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "Dasar Regulasi: ${rec.legalBasisReference}",
                                    fontSize = 10.sp,
                                    color = accentColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onOpenOfficerWorkspace,
                            colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_eoffice_from_anomaly")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Assignment,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Tindak Lanjut E-Office",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenKrbRpbTab,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Acuan KRB & RPB",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPillBox(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accent.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = subtitle,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                maxLines = 1
            )
        }
    }
}
