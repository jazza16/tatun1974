package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.local.AppDatabase
import com.example.data.local.EwsSensorEntity
import com.example.data.repository.EwsTelemetryManager
import com.example.model.EwsAlertStatus
import com.example.model.EwsLegalBasisCatalog
import com.example.model.EwsSensorType
import com.example.model.EwsTelemetryEvaluator
import com.example.model.KrbRiskLevel
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()
    val manager = remember(context) { EwsTelemetryManager.createDefault(context) }
    val db = remember(context) { AppDatabase.getInstance(context) }

    val sensors by manager.observeSensors().collectAsStateWithLifecycle(initialValue = emptyList())
    val readings by manager.observeRecentReadings().collectAsStateWithLifecycle(initialValue = emptyList())
    val vulnerableList by db.vulnerableEvacPriorityDao().observeAll().collectAsStateWithLifecycle(initialValue = emptyList())
    val krbPolygons = remember(context) { EwsTelemetryManager.loadMukomukoKrbPolygons(context) }

    var activeSubTab by remember { mutableIntStateOf(0) } // 0 = EWS & Grafik, 1 = Peta & GeoJSON, 2 = Riwayat, 3 = Hukum
    var selectedSensorId by remember { mutableStateOf("") }
    var selectedZoneId by remember { mutableStateOf<String?>(null) }
    var showReadingForm by remember { mutableStateOf(false) }

    LaunchedEffect(manager) {
        manager.ensureSeededStations()
        manager.cacheKrbZonesIfNeeded(context)
    }

    DisposableEffect(manager, context) {
        manager.observeConnectivityAndSync(context, scope)
        onDispose { manager.unregisterConnectivityObserver(context) }
    }

    LaunchedEffect(sensors) {
        if (selectedSensorId.isBlank() && sensors.isNotEmpty()) {
            selectedSensorId = sensors.first().sensorId
        }
    }

    val selectedSensor: EwsSensorEntity? = remember(sensors, selectedSensorId) {
        sensors.firstOrNull { it.sensorId == selectedSensorId } ?: sensors.firstOrNull()
    }

    val summary = remember(krbPolygons, sensors, vulnerableList) {
        EwsTelemetryEvaluator.computeExposedPopulationSummary(
            polygons = krbPolygons,
            sensors = sensors.map {
                EwsTelemetryEvaluator.SensorSummaryMetric(
                    sensorId = it.sensorId,
                    district = it.district,
                    statusCode = it.statusCode,
                    isSimulation = it.isSimulation,
                    latitude = it.latitude,
                    longitude = it.longitude
                )
            },
            crossLinkedVulnerableResidents = vulnerableList.size
        )
    }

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
                                    text = "TELEMETRI EWS AWLR/ARR & OVERLAY KRB",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = EwsCyan,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Room v35 • Jembatan TMA BWS • Open-Meteo • krb_mukomuko.geojson",
                                    fontSize = 9.5.sp,
                                    color = EwsSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                val report = EwsTelemetryEvaluator.buildEwsNonPiiShareReport(
                                    summary = summary,
                                    polygons = krbPolygons,
                                    sensorLabels = sensors.map {
                                        val tag = if (it.isSimulation) "SIMULASI" else "NYATA"
                                        "[${it.statusCode}/$tag] ${it.sensorName}: ${it.currentValue} ${it.unitLabel}"
                                    }
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Telemetri EWS & KRB Mukomuko (Non-PII)")
                                    putExtra(Intent.EXTRA_TEXT, report)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, "Bagikan Laporan EWS & KRB"))
                                }
                            },
                            modifier = Modifier.testTag("btn_share_ews_report")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Bagikan rekap EWS non-PII", tint = EwsCyan, modifier = Modifier.size(20.dp))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Petugas: $officerName • NIP: ${officerNip.ifBlank { "-" }}",
                            fontSize = 9.5.sp,
                            color = Color(0xFFCBD5E1),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (summary.awasSensors > 0) EwsRed.copy(alpha = 0.2f) else EwsGreen.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, if (summary.awasSensors > 0) EwsRed else EwsGreen)
                        ) {
                            Text(
                                text = if (summary.awasSensors > 0) "${summary.awasSensors} AWAS" else "${summary.totalSensors} STASIUN",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                color = if (summary.awasSensors > 0) EwsRed else EwsGreen,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        // KPI ROW
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EwsHudMetricCard(
                    label = "WASPADA/SIAGA/AWAS",
                    value = "${summary.activeAlertSensors}/${summary.totalSensors}",
                    accent = if (summary.activeAlertSensors > 0) EwsAmber else EwsGreen,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                EwsHudMetricCard(
                    label = "TERPAPAR KRB TOTAL",
                    value = "${summary.totalRiskExposedPopulation}",
                    accent = EwsOrange,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                EwsHudMetricCard(
                    label = "RADIUS SIAGA (JIWA)",
                    value = "${summary.alertedExposedPopulation}",
                    accent = if (summary.alertedExposedPopulation > 0) EwsRed else EwsCyan,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // ACTION BAR: TARIK TMA BWS, SYNC OPEN-METEO LIVE, CATAT LAPANGAN
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showReadingForm = !showReadingForm },
                    colors = ButtonDefaults.buttonColors(containerColor = EwsCyan, contentColor = Color(0xFF04131D)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_ews_reading_form")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Catat AWLR/ARR", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            manager.syncFromTmaObservations(context, officerName, officerNip, officerRole)
                                .onSuccess { n ->
                                    Toast.makeText(context, "Berhasil tarik $n pos TMA nyata BWS Sumatera VII.", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Belum ada catatan TMA baru.", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    border = BorderStroke(1.dp, EwsGreen),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_sync_ews_from_tma")
                ) {
                    Icon(Icons.Default.WaterDrop, contentDescription = null, tint = EwsGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tarik TMA BWS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EwsGreen)
                }

                OutlinedButton(
                    onClick = {
                        scope.launch {
                            manager.fetchLiveOpenMeteoRainTelemetry(officerName, officerNip, officerRole, context)
                                .onSuccess { n ->
                                    Toast.makeText(context, "Curah hujan Open-Meteo Live diperbarui ($n pos ARR).", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Sinkronisasi live tertunda.", Toast.LENGTH_SHORT).show()
                                }
                        }
                    },
                    border = BorderStroke(1.dp, EwsAmber),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_sync_ews_openmeteo")
                ) {
                    Icon(Icons.Default.CloudSync, contentDescription = null, tint = EwsAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sync Hujan Live", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EwsAmber)
                }
            }
        }

        if (showReadingForm && sensors.isNotEmpty()) {
            item {
                EwsFieldReadingInputCard(
                    sensors = sensors,
                    selectedSensorId = selectedSensorId,
                    onSelectSensorId = { selectedSensorId = it },
                    onSubmitReading = { sid, value, isSim, notes ->
                        scope.launch {
                            manager.recordReading(
                                sensorId = sid,
                                readingValue = value,
                                isSimulation = isSim,
                                dataSource = if (isSim) EwsTelemetryManager.SOURCE_PRESET_SIMULASI else EwsTelemetryManager.SOURCE_PETUGAS_LAPANGAN,
                                notes = notes,
                                officerName = officerName,
                                officerNip = officerNip,
                                officerRole = officerRole,
                                context = context
                            ).onSuccess {
                                showReadingForm = false
                                Toast.makeText(context, "Pembacaan EWS disimpan (${it.statusCode}).", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(context, err.message ?: "Gagal menyimpan pembacaan.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onDismiss = { showReadingForm = false }
                )
            }
        }

        // SUB-TABS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Sensor & Grafik (${sensors.size})",
                    "Peta & KRB GeoJSON (${krbPolygons.size})",
                    "Riwayat (${readings.size})",
                    "Dasar Hukum (8)"
                ).forEachIndexed { idx, label ->
                    FilterChip(
                        selected = activeSubTab == idx,
                        onClick = { activeSubTab = idx },
                        label = {
                            Text(
                                text = label,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = EwsSurface,
                            labelColor = Color(0xFFCBD5E1),
                            selectedContainerColor = EwsCyan.copy(alpha = 0.22f),
                            selectedLabelColor = EwsCyan
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tab_ews_sub_$idx")
                    )
                }
            }
        }

        when (activeSubTab) {
            0 -> {
                if (selectedSensor != null) {
                    item {
                        EwsTelemetryHistoryChart(
                            sensor = selectedSensor,
                            readings = readings
                        )
                    }
                }
                items(sensors, key = { it.sensorId }) { sensor ->
                    EwsStationCard(
                        sensor = sensor,
                        isSelected = sensor.sensorId == selectedSensor?.sensorId,
                        onSelectForChart = { selectedSensorId = sensor.sensorId },
                        onSimulateEscalation = {
                            val current = EwsAlertStatus.fromCode(sensor.statusCode)
                            val nextValue = when (current) {
                                EwsAlertStatus.NORMAL -> sensor.waspadaThreshold + 5.0
                                EwsAlertStatus.WASPADA -> sensor.siagaThreshold + 5.0
                                EwsAlertStatus.SIAGA -> sensor.awasThreshold + 10.0
                                EwsAlertStatus.AWAS -> (sensor.waspadaThreshold * 0.7).coerceAtLeast(1.0)
                            }
                            scope.launch {
                                manager.recordReading(
                                    sensorId = sensor.sensorId,
                                    readingValue = nextValue,
                                    isSimulation = true,
                                    dataSource = EwsTelemetryManager.SOURCE_PRESET_SIMULASI,
                                    notes = "Uji eskalasi simulasi oleh $officerName",
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole,
                                    context = context
                                ).onSuccess { updated ->
                                    selectedSensorId = updated.sensorId
                                    Toast.makeText(
                                        context,
                                        "Simulasi ${updated.sensorId}: ${updated.statusCode} (${updated.currentValue} ${updated.unitLabel})",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Gagal uji simulasi.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
            }

            1 -> {
                item {
                    KrbGeoJsonInteractiveOsmMap(
                        polygons = krbPolygons,
                        sensors = sensors,
                        selectedZoneId = selectedZoneId,
                        onSelectZone = { selectedZoneId = it.zoneId },
                        onSelectSensor = {
                            selectedSensorId = it.sensorId
                            activeSubTab = 0
                        }
                    )
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = EwsSurface,
                        border = BorderStroke(1.dp, EwsOrange.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Integrasi Non-PII KRB & Rentan: ${summary.totalRiskExposedPopulation} jiwa di zona risiko • ${summary.crossLinkedVulnerableResidents} warga rentan prioritas evakuasi (Tab 22).",
                            fontSize = 10.5.sp,
                            color = Color(0xFFFED7AA),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                items(krbPolygons, key = { it.zoneId }) { zone ->
                    val zoneColor = when (zone.riskLevel) {
                        KrbRiskLevel.TINGGI -> EwsRed
                        KrbRiskLevel.SEDANG -> EwsAmber
                        KrbRiskLevel.AMAN -> EwsGreen
                        else -> EwsOrange
                    }
                    val isSelected = selectedZoneId == zone.zoneId
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = EwsCard),
                        border = BorderStroke(if (isSelected) 1.8.dp else 1.dp, zoneColor.copy(alpha = if (isSelected) 0.95f else 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedZoneId = zone.zoneId }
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
                                            text = "${zone.zoneId} • Kec. ${zone.district} • ${zone.sourceTag}",
                                            fontSize = 10.sp,
                                            color = EwsSlate,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = zoneColor.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, zoneColor)
                                ) {
                                    Text(
                                        text = zone.riskLevel.code,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = zoneColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(text = zone.description, fontSize = 11.sp, color = Color(0xFFCBD5E1))
                            Text(
                                text = "Estimasi Jiwa Terpapar: ${zone.exposedPopulation} Jiwa • Titik Poligon: ${zone.polygonPoints.size}",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF93C5FD)
                            )
                        }
                    }
                }
            }

            2 -> {
                items(readings, key = { it.readingId }) { rd ->
                    val badgeColor = when (EwsAlertStatus.fromCode(rd.statusCode)) {
                        EwsAlertStatus.AWAS -> EwsRed
                        EwsAlertStatus.SIAGA -> EwsOrange
                        EwsAlertStatus.WASPADA -> EwsAmber
                        EwsAlertStatus.NORMAL -> EwsGreen
                    }
                    Card(
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = EwsCard),
                        border = BorderStroke(1.dp, EwsBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${rd.sensorName} • ${rd.readingValue} ${rd.unitLabel}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = rd.statusCode,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = badgeColor
                                )
                            }
                            Text(
                                text = "${if (rd.isSimulation) "[SIMULASI]" else "[TELEMETRI NYATA]"} ${rd.dataSource} • ${rd.notes}",
                                fontSize = 10.sp,
                                color = Color(0xFFCBD5E1)
                            )
                            Text(
                                text = "${EwsTelemetryEvaluator.formatTimestampWib(rd.recordedAt)} • ${rd.recordedByName} (${rd.syncStatus})",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                color = EwsSlate
                            )
                        }
                    }
                }
            }

            else -> {
                items(EwsLegalBasisCatalog.ALL_REGULATIONS, key = { it.id }) { reg ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = EwsCard),
                        border = BorderStroke(1.dp, EwsBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Gavel, contentDescription = null, tint = EwsCyan, modifier = Modifier.size(16.dp))
                                Text(
                                    text = reg.regulationNumber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = EwsCyan
                                )
                            }
                            Text(text = reg.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(text = reg.keyProvision, fontSize = 10.5.sp, color = Color(0xFFCBD5E1))
                            Text(text = "Penerapan: ${reg.operationalImpact}", fontSize = 10.sp, color = EwsGreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EwsStationCard(
    sensor: EwsSensorEntity,
    isSelected: Boolean,
    onSelectForChart: () -> Unit,
    onSimulateEscalation: () -> Unit
) {
    val st = EwsAlertStatus.fromCode(sensor.statusCode)
    val statusColor = when (st) {
        EwsAlertStatus.AWAS -> EwsRed
        EwsAlertStatus.SIAGA -> EwsOrange
        EwsAlertStatus.WASPADA -> EwsAmber
        EwsAlertStatus.NORMAL -> EwsGreen
    }
    val typeLabel = EwsSensorType.fromCode(sensor.sensorTypeCode).shortLabel

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = EwsCard),
        border = BorderStroke(if (isSelected) 1.6.dp else 1.dp, statusColor.copy(alpha = if (isSelected) 0.95f else 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectForChart() }
            .testTag("ews_sensor_card_${sensor.sensorId}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, statusColor)
                ) {
                    Text(
                        text = sensor.statusCode,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = statusColor,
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
                    text = "Nilai: ${sensor.currentValue} ${sensor.unitLabel}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = Color.White
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (sensor.isSimulation) EwsAmber.copy(alpha = 0.16f) else EwsGreen.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = if (sensor.isSimulation) "MODE SIMULASI" else "TELEMETRI NYATA",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = if (sensor.isSimulation) EwsAmber else EwsGreen,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sumber: ${sensor.dataSource} • ${sensor.syncStatus}",
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = EwsSlate,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = "Baterai sensor", tint = EwsGreen, modifier = Modifier.size(14.dp))
                    Text(text = "${sensor.batteryPct}%", fontSize = 9.5.sp, color = EwsSlate)
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onSelectForChart,
                    border = BorderStroke(1.dp, EwsCyan.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = EwsCyan, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Lihat Grafik", fontSize = 10.5.sp, color = EwsCyan, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onSimulateEscalation,
                    border = BorderStroke(1.dp, statusColor),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_toggle_ews_${sensor.sensorId}")
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = statusColor, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (sensor.statusCode == "AWAS") "Reset Normal" else "Uji Simulasi",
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
