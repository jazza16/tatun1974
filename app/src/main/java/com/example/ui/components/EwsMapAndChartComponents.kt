package com.example.ui.components

import android.content.Context
import android.graphics.Color as AndroidColor
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.example.data.local.EwsReadingHistoryEntity
import com.example.data.local.EwsSensorEntity
import com.example.model.District
import com.example.model.EwsAlertStatus
import com.example.model.EwsSensorType
import com.example.model.EwsTelemetryEvaluator
import com.example.model.KrbPolygonFeature
import com.example.model.KrbRiskLevel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import java.io.File
import java.util.Locale

private val ChartBg = Color(0xFF0A111D)
private val ChartBorder = Color(0xFF283548)
private val ChartCyan = Color(0xFF22D3EE)
private val ChartAmber = Color(0xFFFBBF24)
private val ChartOrange = Color(0xFFF97316)
private val ChartRed = Color(0xFFEF4444)
private val ChartGreen = Color(0xFF22C55E)

@Composable
fun EwsTelemetryHistoryChart(
    sensor: EwsSensorEntity,
    readings: List<EwsReadingHistoryEntity>,
    modifier: Modifier = Modifier
) {
    val sensorReadings = remember(sensor.sensorId, readings) {
        readings.filter { it.sensorId == sensor.sensorId }
            .sortedBy { it.recordedAt }
            .takeLast(16)
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = ChartBg),
        border = BorderStroke(1.dp, ChartBorder),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ews_telemetry_history_chart")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GRAFIK TELEMETRI PERSISTEN • ${sensor.sensorName}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = ChartCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${sensorReadings.size} titik riwayat • Waspada: ${sensor.waspadaThreshold} • Siaga: ${sensor.siagaThreshold} • Awas: ${sensor.awasThreshold} ${sensor.unitLabel}",
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF94A3B8),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (sensorReadings.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F172A))
                ) {
                    Text(
                        text = "Belum ada riwayat pembacaan untuk stasiun ini.",
                        fontSize = 10.5.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            } else {
                val maxChartVal = remember(sensorReadings, sensor) {
                    maxOf(
                        sensor.awasThreshold * 1.15,
                        (sensorReadings.maxOfOrNull { it.readingValue } ?: 1.0) * 1.15,
                        1.0
                    )
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(138.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0F172A))
                        .padding(horizontal = 10.dp, vertical = 12.dp)
                ) {
                    val w = size.width
                    val h = size.height

                    fun yFor(value: Double): Float {
                        val ratio = (value / maxChartVal).coerceIn(0.0, 1.0)
                        return h - (ratio.toFloat() * h)
                    }

                    // Garis ambang Waspada / Siaga / Awas
                    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    val yWaspada = yFor(sensor.waspadaThreshold)
                    val ySiaga = yFor(sensor.siagaThreshold)
                    val yAwas = yFor(sensor.awasThreshold)

                    drawLine(ChartAmber.copy(alpha = 0.65f), Offset(0f, yWaspada), Offset(w, yWaspada), strokeWidth = 2f, pathEffect = dash)
                    drawLine(ChartOrange.copy(alpha = 0.75f), Offset(0f, ySiaga), Offset(w, ySiaga), strokeWidth = 2.2f, pathEffect = dash)
                    drawLine(ChartRed.copy(alpha = 0.85f), Offset(0f, yAwas), Offset(w, yAwas), strokeWidth = 2.5f, pathEffect = dash)

                    val pts = sensorReadings.mapIndexed { idx, rd ->
                        val x = if (sensorReadings.size == 1) w / 2f else (idx.toFloat() / (sensorReadings.size - 1).toFloat()) * w
                        val y = yFor(rd.readingValue)
                        Offset(x, y)
                    }

                    if (pts.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            for (i in 1 until pts.size) {
                                lineTo(pts[i].x, pts[i].y)
                            }
                        }
                        drawPath(
                            path = linePath,
                            color = ChartCyan,
                            style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    pts.forEachIndexed { idx, pt ->
                        val st = EwsAlertStatus.fromCode(sensorReadings[idx].statusCode)
                        val dotColor = when (st) {
                            EwsAlertStatus.AWAS -> ChartRed
                            EwsAlertStatus.SIAGA -> ChartOrange
                            EwsAlertStatus.WASPADA -> ChartAmber
                            EwsAlertStatus.NORMAL -> ChartGreen
                        }
                        drawCircle(color = dotColor, radius = 6.5f, center = pt)
                    }
                }

                val latest = sensorReadings.last()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Terbaru: ${latest.readingValue} ${latest.unitLabel} (${latest.statusCode})",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White
                    )
                    Text(
                        text = EwsTelemetryEvaluator.formatTimestampWib(latest.recordedAt),
                        fontSize = 9.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }
    }
}

@Composable
fun KrbGeoJsonInteractiveOsmMap(
    polygons: List<KrbPolygonFeature>,
    sensors: List<EwsSensorEntity>,
    selectedZoneId: String?,
    onSelectZone: (KrbPolygonFeature) -> Unit,
    onSelectSensor: (EwsSensorEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var mapRef by remember { mutableStateOf<MapView?>(null) }

    LaunchedEffectConfigureOsm(context)

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = ChartBg),
        border = BorderStroke(1.dp, ChartCyan.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("krb_geojson_osm_map_card")
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PETA OVERLAY POLIGON krb_mukomuko.geojson & SENSOR EWS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = ChartCyan,
                    modifier = Modifier.weight(1f),
                    maxLines = 2
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = { runCatching { mapRef?.controller?.zoomIn() } },
                        modifier = Modifier.testTag("btn_krb_map_zoom_in")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Perbesar peta KRB", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = { runCatching { mapRef?.controller?.zoomOut() } },
                        modifier = Modifier.testTag("btn_krb_map_zoom_out")
                    ) {
                        Icon(Icons.Default.Remove, contentDescription = "Perkecil peta KRB", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                mapRef?.controller?.setZoom(10.5)
                                mapRef?.controller?.animateTo(GeoPoint(-2.65, 101.25))
                            }
                        },
                        modifier = Modifier.testTag("btn_krb_map_center")
                    ) {
                        Icon(Icons.Default.MyLocation, contentDescription = "Pusatkan peta Mukomuko", tint = ChartCyan, modifier = Modifier.size(18.dp))
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0F172A))
            ) {
                AndroidView(
                    factory = { ctx ->
                        MapView(ctx).apply {
                            runCatching {
                                setTileSource(TileSourceFactory.MAPNIK)
                                setMultiTouchControls(true)
                                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                                controller.setZoom(10.5)
                                controller.setCenter(GeoPoint(-2.66, 101.25))
                                setOnTouchListener { v, event ->
                                    if (event.action == MotionEvent.ACTION_DOWN) {
                                        v.parent?.requestDisallowInterceptTouchEvent(true)
                                    }
                                    false
                                }
                            }
                            mapRef = this
                        }
                    },
                    update = { map ->
                        runCatching {
                            map.overlays.clear()

                            // 1. Render Poligon GeoJSON (krb_mukomuko.geojson + zona RTRW)
                            polygons.forEach { polyFeature ->
                                if (polyFeature.polygonPoints.size >= 3) {
                                    val baseHex = runCatching { AndroidColor.parseColor(polyFeature.colorRgbHex) }
                                        .getOrDefault(
                                            when (polyFeature.riskLevel) {
                                                KrbRiskLevel.TINGGI -> AndroidColor.parseColor("#DC2626")
                                                KrbRiskLevel.SEDANG -> AndroidColor.parseColor("#FBBF24")
                                                KrbRiskLevel.AMAN -> AndroidColor.parseColor("#22C55E")
                                                else -> AndroidColor.parseColor("#F97316")
                                            }
                                        )
                                    val fillAlpha = if (polyFeature.zoneId == selectedZoneId) 0x66 else 0x38
                                    val fillColor = (baseHex and 0x00FFFFFF) or (fillAlpha shl 24)
                                    val strokeWidth = if (polyFeature.zoneId == selectedZoneId) 5.5f else 3.0f

                                    val osmPoly = Polygon(map).apply {
                                        points = polyFeature.polygonPoints.map { GeoPoint(it.latitude, it.longitude) }
                                        fillPaint.color = fillColor
                                        outlinePaint.color = baseHex
                                        outlinePaint.strokeWidth = strokeWidth
                                        title = "${polyFeature.zoneName} (${polyFeature.district})"
                                        snippet = "${polyFeature.riskLevel.label} • ±${polyFeature.exposedPopulation} jiwa terpapar"
                                        setOnClickListener { _, _, _ ->
                                            onSelectZone(polyFeature)
                                            map.controller.animateTo(GeoPoint(polyFeature.centroid.latitude, polyFeature.centroid.longitude))
                                            true
                                        }
                                    }
                                    map.overlays.add(osmPoly)
                                }
                            }

                            // 2. Render Marker Stasiun Sensor EWS
                            sensors.forEach { sensor ->
                                val marker = Marker(map).apply {
                                    position = GeoPoint(sensor.latitude, sensor.longitude)
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                    title = "${sensor.sensorName} [${sensor.statusCode}]"
                                    snippet = "${sensor.currentValue} ${sensor.unitLabel} • ${sensor.dataSource}"
                                    setOnMarkerClickListener { _, _ ->
                                        onSelectSensor(sensor)
                                        map.controller.animateTo(GeoPoint(sensor.latitude, sensor.longitude))
                                        true
                                    }
                                }
                                map.overlays.add(marker)
                            }
                            map.invalidate()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LegendPill("Merah: KRB Tinggi", Color(0xFFDC2626))
                LegendPill("Kuning: KRB Sedang", Color(0xFFFBBF24))
                LegendPill("Hijau: Zona Aman", Color(0xFF22C55E))
                LegendPill("Pin: Stasiun EWS", ChartCyan)
            }
        }
    }
}

@Composable
private fun LegendPill(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun LaunchedEffectConfigureOsm(context: Context) {
    remember(context) {
        runCatching {
            val appCtx = context.applicationContext ?: context
            val config = Configuration.getInstance()
            val prefs = appCtx.getSharedPreferences("osmdroid_sipagar_prefs", Context.MODE_PRIVATE)
            config.load(appCtx, prefs)
            config.userAgentValue = "${appCtx.packageName}/${BuildConfig.VERSION_NAME} (BPBD-Mukomuko-SIPAGAR)"
            val baseDir = File(appCtx.cacheDir, "osmdroid_sipagar").apply { mkdirs() }
            val tileCacheDir = File(baseDir, "tiles").apply { mkdirs() }
            config.osmdroidBasePath = baseDir
            config.osmdroidTileCache = tileCacheDir
        }
        true
    }
}

@Composable
fun EwsFieldReadingInputCard(
    sensors: List<EwsSensorEntity>,
    selectedSensorId: String,
    onSelectSensorId: (String) -> Unit,
    onSubmitReading: (sensorId: String, value: Double, isSimulation: Boolean, notes: String) -> Unit,
    onDismiss: () -> Unit
) {
    val activeSensor = sensors.firstOrNull { it.sensorId == selectedSensorId } ?: sensors.firstOrNull()
    var readingText by remember(activeSensor?.sensorId) {
        mutableStateOf(activeSensor?.currentValue?.toString() ?: "")
    }
    var notes by remember { mutableStateOf("") }
    var isSimulation by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
        border = BorderStroke(1.2.dp, ChartCyan),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_ews_field_reading_input")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "CATAT PEMBACAAN TELEMETRI AWLR / ARR LAPANGAN",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = ChartCyan
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sensors.forEach { st ->
                    FilterChip(
                        selected = st.sensorId == (activeSensor?.sensorId ?: ""),
                        onClick = { onSelectSensorId(st.sensorId) },
                        label = { Text(st.district, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(accent = ChartCyan),
                        border = HudFilterChipDefaults.border(
                            selected = st.sensorId == (activeSensor?.sensorId ?: ""),
                            accent = ChartCyan
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            if (activeSensor != null) {
                Text(
                    text = "${activeSensor.sensorName} (${activeSensor.unitLabel}) • Siaga >= ${activeSensor.siagaThreshold} • Awas >= ${activeSensor.awasThreshold}",
                    fontSize = 10.sp,
                    color = Color(0xFFCBD5E1)
                )
            }
            OutlinedTextField(
                value = readingText,
                onValueChange = { readingText = it },
                label = { Text("Nilai Pengukuran (${activeSensor?.unitLabel ?: "cm"})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = ChartCyan,
                    unfocusedBorderColor = ChartBorder,
                    focusedLabelColor = ChartCyan,
                    unfocusedLabelColor = Color(0xFFCBD5E1)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_ews_reading_value")
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan Lapangan / Kondisi Pintu Air") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = ChartCyan,
                    unfocusedBorderColor = ChartBorder,
                    focusedLabelColor = ChartCyan,
                    unfocusedLabelColor = Color(0xFFCBD5E1)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isSimulation,
                    onClick = { isSimulation = false },
                    label = { Text("Data Nyata Lapangan", fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                    colors = HudFilterChipDefaults.colors(accent = ChartCyan),
                    border = HudFilterChipDefaults.border(selected = !isSimulation, accent = ChartCyan),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = isSimulation,
                    onClick = { isSimulation = true },
                    label = { Text("Mode Simulasi Uji", fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                    colors = HudFilterChipDefaults.colors(accent = Color(0xFFFBBF24)),
                    border = HudFilterChipDefaults.border(selected = isSimulation, accent = Color(0xFFFBBF24)),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Batal", color = Color(0xFFCBD5E1))
                }
                Button(
                    onClick = {
                        val valDouble = readingText.replace(",", ".").toDoubleOrNull() ?: -1.0
                        if (activeSensor != null) {
                            onSubmitReading(activeSensor.sensorId, valDouble, isSimulation, notes)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ChartCyan, contentColor = Color(0xFF04131D)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_save_ews_reading")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Simpan", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
