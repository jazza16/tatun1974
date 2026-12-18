package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.EwsSensorRepository
import com.example.data.repository.GeoJsonZonasiRepository

private val EwsVoid = Color(0xFF070B12)
private val EwsSurface = Color(0xFF0F172A)
private val EwsCard = Color(0xFF162033)
private val EwsBorder = Color(0xFF283548)
private val EwsCyan = Color(0xFF22D3EE)
private val EwsGreen = Color(0xFF22C55E)
private val EwsAmber = Color(0xFFFBBF24)
private val EwsOrange = Color(0xFFF97316)
private val EwsRed = Color(0xFFEF4444)
private val EwsSlate = Color(0xFF94A3B8)

@Composable
fun EwsAndGeoJsonZonasiPanel(
    officerName: String,
    officerNip: String,
    officerRole: String
) {
    val context = LocalContext.current
    val ewsRepo = remember { EwsSensorRepository.getInstance() }
    val zonasiRepo = remember { GeoJsonZonasiRepository.getInstance() }

    val sensors by ewsRepo.sensors.collectAsStateWithLifecycle()
    val zones by zonasiRepo.zones.collectAsStateWithLifecycle()

    var filterMode by remember { mutableIntStateOf(0) } // 0 = Semua, 1 = Sensor EWS, 2 = Zonasi GeoJSON

    val alertSensors = sensors.count { it.status == "SIAGA" || it.status == "AWAS" }
    val awasCount = sensors.count { it.status == "AWAS" }
    val totalAffectedPop = zones.filter { it.riskLevel != "AMAN" }.sumOf { it.affectedPop }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(EwsVoid)
            .testTag("ews_geojson_zonasi_panel"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // HEADER HUD
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = EwsSurface),
                border = BorderStroke(1.2.dp, EwsCyan),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(EwsCyan.copy(alpha = 0.16f))
                            ) {
                                Icon(Icons.Default.Sensors, contentDescription = null, tint = EwsCyan, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TELEMETRI EWS IoT & ZONASI GEOJSON",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = EwsCyan,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Rain Gauge • Water Level • KRB GeoJSON",
                                    fontSize = 9.5.sp,
                                    color = EwsSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (awasCount > 0) EwsRed.copy(alpha = 0.2f) else EwsGreen.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, if (awasCount > 0) EwsRed else EwsGreen)
                        ) {
                            Text(
                                text = if (awasCount > 0) "$awasCount AWAS" else "${sensors.size} SENSOR AKTIF",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (awasCount > 0) EwsRed else EwsGreen,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "Petugas Jaga: $officerName ($officerRole) • NIP: $officerNip",
                        fontSize = 10.sp,
                        color = Color(0xFFCBD5E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // METRIC ROW
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EwsHudMetricCard(
                    label = "SENSOR SIAGA/AWAS",
                    value = "$alertSensors / ${sensors.size}",
                    accent = if (alertSensors > 0) EwsAmber else EwsGreen,
                    modifier = Modifier.weight(1f)
                )
                EwsHudMetricCard(
                    label = "ZONA KRB GEOJSON",
                    value = "${zones.size} Poligon",
                    accent = EwsCyan,
                    modifier = Modifier.weight(1f)
                )
                EwsHudMetricCard(
                    label = "JIWA TERPAPAR KRB",
                    value = "$totalAffectedPop",
                    accent = EwsOrange,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // FILTER TABS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Semua", "Sensor EWS (${sensors.size})", "Zonasi (${zones.size})").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = filterMode == idx,
                        onClick = { filterMode = idx },
                        label = {
                            Text(
                                text = label,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = EwsSurface,
                            labelColor = Color(0xFFCBD5E1),
                            selectedContainerColor = EwsCyan.copy(alpha = 0.22f),
                            selectedLabelColor = EwsCyan
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // SENSOR EWS IoT SECTION
        if (filterMode == 0 || filterMode == 1) {
            item {
                Text(
                    text = "TELEMETRI SENSOR EWS / IoT DESA & KECAMATAN",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = EwsAmber
                )
            }
            items(sensors, key = { it.sensorId }) { sensor ->
                val statusColor = when (sensor.status) {
                    "AWAS" -> EwsRed
                    "SIAGA" -> EwsAmber
                    else -> EwsGreen
                }
                val typeLabel = when (sensor.sensorType) {
                    "WATER_LEVEL" -> "Tinggi Muka Air"
                    "RAIN_GAUGE" -> "Curah Hujan (AWS)"
                    else -> "Seismograf / Akselerometer"
                }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = EwsCard),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ews_sensor_card_${sensor.sensorId}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sensor.sensorName,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${sensor.sensorId} • Kec. ${sensor.district} • $typeLabel",
                                    fontSize = 10.sp,
                                    color = EwsSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = statusColor.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, statusColor)
                            ) {
                                Text(
                                    text = sensor.status,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = statusColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Pembacaan: ${sensor.currentValue} ${sensor.unit}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFFE2E8F0),
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.BatteryChargingFull,
                                    contentDescription = "Baterai sensor",
                                    tint = EwsGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${sensor.batteryPct}% • ${sensor.lastPingIso}",
                                    fontSize = 9.5.sp,
                                    color = EwsSlate
                                )
                            }
                        }

                        Text(
                            text = "Koordinat GPS: ${sensor.latitude}, ${sensor.longitude}",
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF94A3B8)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val nextStatus = when (sensor.status) {
                                        "NORMAL" -> "SIAGA"
                                        "SIAGA" -> "AWAS"
                                        else -> "NORMAL"
                                    }
                                    val nextValue = when (sensor.sensorType) {
                                        "WATER_LEVEL" -> if (nextStatus == "AWAS") 4.10 else if (nextStatus == "SIAGA") 3.40 else 1.80
                                        "RAIN_GAUGE" -> if (nextStatus == "AWAS") 125.0 else if (nextStatus == "SIAGA") 88.5 else 14.0
                                        else -> if (nextStatus == "AWAS") 1.45 else if (nextStatus == "SIAGA") 0.45 else 0.02
                                    }
                                    ewsRepo.simulateSensorAlert(sensor.sensorId, nextStatus, nextValue)
                                    Toast.makeText(
                                        context,
                                        "Simulasi ${sensor.sensorId}: status diubah ke $nextStatus ($nextValue)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                border = BorderStroke(1.dp, statusColor),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_toggle_ews_${sensor.sensorId}")
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = statusColor, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (sensor.status == "AWAS") "Reset ke NORMAL" else "Uji Eskalasi Status",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // GEOJSON ZONASI KRB SECTION
        if (filterMode == 0 || filterMode == 2) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "OVERLAY DINAMIS ZONASI KRB & RPB/RTRW (GEOJSON PER DESA)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = EwsCyan
                )
            }
            items(zones, key = { it.zoneId }) { zone ->
                val zoneColor = when (zone.riskLevel) {
                    "TINGGI" -> EwsRed
                    "SEDANG" -> EwsAmber
                    else -> EwsGreen
                }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = EwsCard),
                    border = BorderStroke(1.dp, zoneColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("geojson_zone_card_${zone.zoneId}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Map, contentDescription = null, tint = zoneColor, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = zone.zoneName,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${zone.zoneId} • Kec. ${zone.district} • ${zone.hazardType}",
                                        fontSize = 10.sp,
                                        color = EwsSlate,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = zoneColor.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, zoneColor)
                            ) {
                                Text(
                                    text = zone.riskLevel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = zoneColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = zone.description,
                            fontSize = 11.sp,
                            color = Color(0xFFCBD5E1),
                            lineHeight = 15.5.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = EwsVoid,
                            border = BorderStroke(1.dp, EwsBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Estimasi Populasi Cakupan: ${zone.affectedPop} Jiwa • Layer GeoJSON: ${zone.colorHex}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF93C5FD),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EwsHudMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = EwsSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
