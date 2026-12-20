package com.example.ui.components

import android.graphics.Color as AndroidColor
import android.preference.PreferenceManager
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.RoadBlockReportEntity
import com.example.data.local.SarSearchGridEntity
import com.example.model.ComputedEvacuationRoute
import com.example.model.MukomukoDistricts
import com.example.model.RoadBlockObstacleType
import com.example.model.RoadBlockStatus
import com.example.model.SarGridStatus
import com.example.model.SarPriorityLevel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import java.io.File
import java.util.Locale

private val MapVoid = Color(0xFF070B12)
private val MapSurface = Color(0xFF0F172A)
private val MapCard = Color(0xFF162033)
private val MapCyan = Color(0xFF22D3EE)
private val MapAmber = Color(0xFFFBBF24)
private val MapGreen = Color(0xFF22C55E)
private val MapRed = Color(0xFFEF4444)
private val MapBlue = Color(0xFF38BDF8)

@Composable
fun DynamicEvacuationAndSarOsmMap(
    computedRoute: ComputedEvacuationRoute?,
    roadBlocks: List<RoadBlockReportEntity>,
    sarGrids: List<SarSearchGridEntity>,
    onSelectGrid: (SarSearchGridEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var mapRef by remember { mutableStateOf<MapView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            mapRef?.onDetach()
        }
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MapSurface),
        border = BorderStroke(1.dp, MapCyan.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("routing_sar_osm_map_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "PETA RUTE EVAKUASI & GRID SAR GABUNGAN (OSM)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = MapCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Garis Rute • Titik Blokade • Sektor Grid SAR Mukomuko",
                        fontSize = 9.5.sp,
                        color = Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        val target = computedRoute?.polylinePoints?.firstOrNull()
                            ?.let { GeoPoint(it.latitude, it.longitude) }
                            ?: GeoPoint(-2.5833, 101.1167)
                        mapRef?.controller?.animateTo(target)
                        mapRef?.controller?.setZoom(12.5)
                    },
                    modifier = Modifier.testTag("btn_recenter_routing_sar_map")
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = "Pusatkan peta rute dan SAR",
                        tint = MapCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MapVoid)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        val config = Configuration.getInstance()
                        config.load(ctx, PreferenceManager.getDefaultSharedPreferences(ctx))
                        config.userAgentValue = "SIPAGAR-KITA-BPBD-Mukomuko/2.1"
                        val cacheDir = File(ctx.cacheDir, "osmdroid_tiles")
                        if (!cacheDir.exists()) cacheDir.mkdirs()
                        config.osmdroidTileCache = cacheDir

                        MapView(ctx).apply {
                            setTileSource(TileSourceFactory.MAPNIK)
                            setMultiTouchControls(true)
                            controller.setZoom(11.5)
                            controller.setCenter(GeoPoint(-2.5833, 101.1240))
                            mapRef = this
                        }
                    },
                    update = { map ->
                        map.overlays.clear()

                        // 1. Sektor / Grid SAR polygon boxes
                        sarGrids.forEach { grid ->
                            val status = SarGridStatus.fromCode(grid.statusCode)
                            val strokeColor = when (status) {
                                SarGridStatus.VICTIM_FOUND -> AndroidColor.parseColor("#EF4444")
                                SarGridStatus.SEARCHING -> AndroidColor.parseColor("#FBBF24")
                                SarGridStatus.CLEARED_NEGATIVE -> AndroidColor.parseColor("#22C55E")
                                SarGridStatus.PLANNED -> AndroidColor.parseColor("#38BDF8")
                            }
                            val fillColor = AndroidColor.argb(
                                56,
                                AndroidColor.red(strokeColor),
                                AndroidColor.green(strokeColor),
                                AndroidColor.blue(strokeColor)
                            )
                            val rect = Polygon(map).apply {
                                points = listOf(
                                    GeoPoint(grid.centerLat + grid.halfSpanLatDeg, grid.centerLon - grid.halfSpanLonDeg),
                                    GeoPoint(grid.centerLat + grid.halfSpanLatDeg, grid.centerLon + grid.halfSpanLonDeg),
                                    GeoPoint(grid.centerLat - grid.halfSpanLatDeg, grid.centerLon + grid.halfSpanLonDeg),
                                    GeoPoint(grid.centerLat - grid.halfSpanLatDeg, grid.centerLon - grid.halfSpanLonDeg),
                                    GeoPoint(grid.centerLat + grid.halfSpanLatDeg, grid.centerLon - grid.halfSpanLonDeg)
                                )
                                title = "Grid SAR ${grid.gridCode} (${status.label})"
                                snippet = "${grid.sectorName} • Unit: ${grid.assignedUnit} • Temuan: ${grid.victimFoundCount}"
                                outlinePaint.color = strokeColor
                                outlinePaint.strokeWidth = 3.5f
                                fillPaint.color = fillColor
                                setOnClickListener { _, _, _ ->
                                    onSelectGrid(grid)
                                    map.controller.animateTo(GeoPoint(grid.centerLat, grid.centerLon))
                                    true
                                }
                            }
                            map.overlays.add(rect)
                        }

                        // 2. Active evacuation route polyline
                        if (computedRoute != null && computedRoute.polylinePoints.size >= 2) {
                            val line = Polyline(map).apply {
                                setPoints(computedRoute.polylinePoints.map { GeoPoint(it.latitude, it.longitude) })
                                outlinePaint.color = when (computedRoute.sourceTag) {
                                    "OSRM_DETOUR_LIVE" -> AndroidColor.parseColor("#FBBF24")
                                    "OFFLINE_CACHE" -> AndroidColor.parseColor("#22D3EE")
                                    "OFFLINE_ESTIMATE" -> AndroidColor.parseColor("#38BDF8")
                                    else -> AndroidColor.parseColor("#22C55E")
                                }
                                outlinePaint.strokeWidth = 7.5f
                            }
                            map.overlays.add(line)

                            val startPt = computedRoute.polylinePoints.first()
                            val endPt = computedRoute.polylinePoints.last()
                            map.overlays.add(
                                Marker(map).apply {
                                    position = GeoPoint(startPt.latitude, startPt.longitude)
                                    title = "Titik Awal: ${computedRoute.originLabel}"
                                    snippet = "Estimasi: ${"%.1f".format(Locale.US, computedRoute.distanceKm)} km • ${computedRoute.durationMinutes} mnt"
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                }
                            )
                            map.overlays.add(
                                Marker(map).apply {
                                    position = GeoPoint(endPt.latitude, endPt.longitude)
                                    title = "Shelter / Tujuan: ${computedRoute.destinationLabel}"
                                    snippet = "Sumber: ${computedRoute.sourceTag}"
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                }
                            )
                        }

                        // 3. Road block markers
                        roadBlocks.forEach { block ->
                            val st = RoadBlockStatus.fromCode(block.statusCode)
                            if (st != RoadBlockStatus.CLEARED) {
                                map.overlays.add(
                                    Marker(map).apply {
                                        position = GeoPoint(block.latitude, block.longitude)
                                        title = "[${st.label}] ${block.title}"
                                        snippet = "Alternatif: ${block.bypassRecommendation}"
                                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                    }
                                )
                            }
                        }

                        map.invalidate()
                    }
                )
            }

            // Legend row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MapLegendDot(MapGreen, "Rute OSRM")
                MapLegendDot(MapAmber, "Detour / SAR Aktif")
                MapLegendDot(MapBlue, "Estimasi Luring / Rencana SAR")
                MapLegendDot(MapRed, "Blokade / Temuan Korban")
            }
        }
    }
}

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Text(text = label, fontSize = 9.sp, color = Color(0xFFCBD5E1), softWrap = false)
    }
}

@Composable
fun TurnByTurnDirectionsCard(
    route: ComputedEvacuationRoute,
    onOpenExternalNavigation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeColor = when (route.sourceTag) {
        "OSRM_LIVE" -> MapGreen
        "OSRM_DETOUR_LIVE" -> MapAmber
        "OFFLINE_CACHE" -> MapCyan
        else -> MapBlue
    }
    val badgeLabel = when (route.sourceTag) {
        "OSRM_LIVE" -> "OSRM LIVE"
        "OSRM_DETOUR_LIVE" -> "OSRM DETOUR"
        "OFFLINE_CACHE" -> "CACHE LURING"
        else -> "ESTIMASI LURING"
    }

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MapCard),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_turn_by_turn_directions")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.AltRoute, contentDescription = null, tint = badgeColor, modifier = Modifier.size(18.dp))
                    Text(
                        text = "${"%.1f".format(Locale.US, route.distanceKm)} km • ±${route.durationMinutes} menit",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, badgeColor)
                ) {
                    Text(
                        text = badgeLabel,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = badgeColor,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "${route.originLabel} → ${route.destinationLabel}",
                fontSize = 10.5.sp,
                color = MapCyan,
                fontWeight = FontWeight.SemiBold
            )

            if (route.warningMessage.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MapAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MapAmber.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = route.warningMessage,
                        fontSize = 10.sp,
                        color = MapAmber,
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                route.turnByTurnSteps.take(8).forEachIndexed { idx, step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "${idx + 1}. ${step.instruction}",
                            fontSize = 10.5.sp,
                            color = Color(0xFFE2E8F0),
                            modifier = Modifier.weight(1f)
                        )
                        if (step.distanceMeters > 0.0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            val dText = if (step.distanceMeters >= 1000.0) {
                                "${"%.1f".format(Locale.US, step.distanceMeters / 1000.0)} km"
                            } else {
                                "${step.distanceMeters.toInt()} m"
                            }
                            Text(
                                text = dText,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF94A3B8),
                                softWrap = false
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenExternalNavigation,
                border = BorderStroke(1.dp, MapCyan),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_open_external_gmaps_route")
            ) {
                Icon(Icons.Default.Navigation, contentDescription = null, tint = MapCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Buka Panduan Navigasi Eksternal (Maps)",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun RoadBlockInputCard(
    onDismiss: () -> Unit,
    onSubmit: (
        routeRefId: String,
        title: String,
        district: String,
        type: RoadBlockObstacleType,
        status: RoadBlockStatus,
        lat: Double,
        lon: Double,
        note: String,
        bypass: String,
        isSimulation: Boolean
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var district by remember { mutableStateOf(MukomukoDistricts.list.first().name) }
    var obstacleType by remember { mutableStateOf(RoadBlockObstacleType.FLOOD) }
    var status by remember { mutableStateOf(RoadBlockStatus.ACTIVE_BLOCKED) }
    var latText by remember { mutableStateOf("-2.5833") }
    var lonText by remember { mutableStateOf("101.1167") }
    var note by remember { mutableStateOf("") }
    var bypass by remember { mutableStateOf("") }
    var isSimulation by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MapRed,
        unfocusedBorderColor = Color(0xFF334155),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = MapRed,
        unfocusedLabelColor = Color(0xFF94A3B8)
    )

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MapSurface),
        border = BorderStroke(1.2.dp, MapRed),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("form_road_block_input")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "LAPOR BLOKADE / JALAN PUTUS BARU",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = MapRed
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup formulir", tint = Color(0xFF94A3B8))
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Nama Ruas / Lokasi Hambatan", fontSize = 11.sp) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_road_block_title")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MukomukoDistricts.list.take(8).forEach { dist ->
                    FilterChip(
                        selected = district == dist.name,
                        onClick = {
                            district = dist.name
                            latText = String.format(Locale.US, "%.4f", dist.latitude)
                            lonText = String.format(Locale.US, "%.4f", dist.longitude)
                        },
                        label = { Text(dist.name, fontSize = 10.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MapCard,
                            labelColor = Color(0xFFCBD5E1),
                            selectedContainerColor = MapRed.copy(alpha = 0.24f),
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RoadBlockObstacleType.entries.forEach { t ->
                    FilterChip(
                        selected = obstacleType == t,
                        onClick = { obstacleType = t },
                        label = { Text(t.label.substringBefore(" /"), fontSize = 10.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MapCard,
                            labelColor = Color(0xFFCBD5E1),
                            selectedContainerColor = MapAmber.copy(alpha = 0.24f),
                            selectedLabelColor = MapAmber
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = latText,
                    onValueChange = { latText = it },
                    label = { Text("Latitude", fontSize = 10.5.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = lonText,
                    onValueChange = { lonText = it },
                    label = { Text("Longitude", fontSize = 10.5.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = bypass,
                onValueChange = { bypass = it },
                label = { Text("Rekomendasi Jalur Alternatif", fontSize = 11.sp) },
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_road_block_bypass")
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan Kondisi Lapangan", fontSize = 11.sp) },
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                FilterChip(
                    selected = !isSimulation,
                    onClick = { isSimulation = false },
                    label = { Text("DATA LAPANGAN", fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                    colors = HudFilterChipDefaults.colors(accent = MapCyan),
                    border = HudFilterChipDefaults.border(selected = !isSimulation, accent = MapCyan),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = isSimulation,
                    onClick = { isSimulation = true },
                    label = { Text("SIMULASI UJI", fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                    colors = HudFilterChipDefaults.colors(accent = MapAmber),
                    border = HudFilterChipDefaults.border(selected = isSimulation, accent = MapAmber),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }

            Button(
                onClick = {
                    val lat = latText.toDoubleOrNull() ?: 0.0
                    val lon = lonText.toDoubleOrNull() ?: 0.0
                    onSubmit("KORIDOR", title, district, obstacleType, status, lat, lon, note, bypass, isSimulation)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MapRed),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_road_block")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simpan Blokade Jalan (Room + Sync)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SarGridInputCard(
    onDismiss: () -> Unit,
    onSubmit: (
        gridCode: String,
        sectorName: String,
        district: String,
        priority: SarPriorityLevel,
        assignedUnit: String,
        lat: Double,
        lon: Double,
        notes: String,
        isSimulation: Boolean
    ) -> Unit
) {
    var gridCode by remember { mutableStateOf("") }
    var sectorName by remember { mutableStateOf("") }
    var district by remember { mutableStateOf(MukomukoDistricts.list.first().name) }
    var priority by remember { mutableStateOf(SarPriorityLevel.P1_KRITIS) }
    var assignedUnit by remember { mutableStateOf("Basarnas + TRC BPBD") }
    var latText by remember { mutableStateOf("-2.5833") }
    var lonText by remember { mutableStateOf("101.1167") }
    var notes by remember { mutableStateOf("") }
    var isSimulation by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MapCyan,
        unfocusedBorderColor = Color(0xFF334155),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = MapCyan,
        unfocusedLabelColor = Color(0xFF94A3B8)
    )

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MapSurface),
        border = BorderStroke(1.2.dp, MapCyan),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("form_sar_grid_input")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "TAMBAH SEKTOR / GRID SAR GABUNGAN",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = MapCyan
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup formulir", tint = Color(0xFF94A3B8))
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = gridCode,
                    onValueChange = { gridCode = it },
                    label = { Text("Kode (mis. D-1)", fontSize = 10.5.sp) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .weight(0.42f)
                        .testTag("input_sar_grid_code")
                )
                OutlinedTextField(
                    value = assignedUnit,
                    onValueChange = { assignedUnit = it },
                    label = { Text("Unit Pelaksana", fontSize = 10.5.sp) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.weight(0.58f)
                )
            }

            OutlinedTextField(
                value = sectorName,
                onValueChange = { sectorName = it },
                label = { Text("Nama Sektor / Wilayah Pencarian", fontSize = 11.sp) },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_sar_sector_name")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SarPriorityLevel.entries.forEach { p ->
                    FilterChip(
                        selected = priority == p,
                        onClick = { priority = p },
                        label = { Text(p.label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(accent = MapCyan),
                        border = HudFilterChipDefaults.border(selected = priority == p, accent = MapCyan),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = latText,
                    onValueChange = { latText = it },
                    label = { Text("Center Lat", fontSize = 10.5.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = lonText,
                    onValueChange = { lonText = it },
                    label = { Text("Center Lon", fontSize = 10.5.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Instruksi / Metode Penyisiran", fontSize = 11.sp) },
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val lat = latText.toDoubleOrNull() ?: 0.0
                    val lon = lonText.toDoubleOrNull() ?: 0.0
                    onSubmit(gridCode, sectorName, district, priority, assignedUnit, lat, lon, notes, isSimulation)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MapCyan),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_sar_grid")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, tint = Color(0xFF070B12), modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Simpan Grid SAR (Room + Sync)", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF070B12))
            }
        }
    }
}
