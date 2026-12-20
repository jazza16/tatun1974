package com.example.ui.components

import android.content.Intent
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.local.RoadBlockReportEntity
import com.example.data.local.SarSearchGridEntity
import com.example.data.repository.DynamicRoutingAndSarManager
import com.example.data.repository.EvacuationRoutingRepository
import com.example.data.repository.HeavyEquipmentAssetRepository
import com.example.model.ComputedEvacuationRoute
import com.example.model.DynamicRoutingAndSarEvaluator
import com.example.model.RoadBlockObstacleType
import com.example.model.RoadBlockStatus
import com.example.model.RoutingAndSarLegalBasisCatalog
import com.example.model.RoutingAndSarSummary
import com.example.model.SarGridStatus
import com.example.util.GoogleMapsHelper
import kotlinx.coroutines.launch

private val HeVoid = Color(0xFF070B12)
private val HeSurface = Color(0xFF0F172A)
private val HeCard = Color(0xFF162033)
private val HeBorder = Color(0xFF283548)
private val HeAmber = Color(0xFFFBBF24)
private val HeOrange = Color(0xFFF97316)
private val HeCyan = Color(0xFF22D3EE)
private val HeGreen = Color(0xFF22C55E)
private val HeRed = Color(0xFFEF4444)
private val HeSlate = Color(0xFF94A3B8)

@Composable
fun HeavyEquipmentAndRoutingPanel(
    officerName: String,
    officerNip: String,
    officerRole: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val heavyRepo = remember { HeavyEquipmentAssetRepository.getInstance() }
    val routingRepo = remember { EvacuationRoutingRepository.getInstance() }
    val routingSarManager = remember { DynamicRoutingAndSarManager(context) }

    LaunchedEffect(Unit) {
        routingSarManager.ensureBaselineSeeded()
    }

    val assets by heavyRepo.assets.collectAsStateWithLifecycle()
    val staticRoutes by routingRepo.routes.collectAsStateWithLifecycle()
    val roadBlocks by routingSarManager.observeRoadBlocks().collectAsStateWithLifecycle(initialValue = emptyList())
    val sarGrids by routingSarManager.observeSarGrids().collectAsStateWithLifecycle(initialValue = emptyList())
    val officialCorridors = remember { MukomukoDisasterMapCatalog.evacuationRoutes }

    // 0 = Rute & OSRM, 1 = Blokade Jalan, 2 = Grid SAR, 3 = Alat Berat
    var subTab by remember { mutableIntStateOf(0) }
    var selectedCorridorIdx by remember { mutableIntStateOf(0) }
    var computedRoute by remember { mutableStateOf<ComputedEvacuationRoute?>(null) }
    var isComputingRoute by remember { mutableStateOf(false) }
    var showRoadBlockForm by remember { mutableStateOf(false) }
    var showSarGridForm by remember { mutableStateOf(false) }
    var showLegalBasis by remember { mutableStateOf(false) }
    var selectedGridId by remember { mutableStateOf<String?>(null) }

    val activeBlockedCount = roadBlocks.count { RoadBlockStatus.fromCode(it.statusCode) == RoadBlockStatus.ACTIVE_BLOCKED }
    val partialCount = roadBlocks.count { RoadBlockStatus.fromCode(it.statusCode) == RoadBlockStatus.PARTIAL_PASSABLE }
    val clearedBlocksCount = roadBlocks.count { RoadBlockStatus.fromCode(it.statusCode) == RoadBlockStatus.CLEARED }
    val activeSarGrids = sarGrids.count { SarGridStatus.fromCode(it.statusCode) == SarGridStatus.SEARCHING }
    val clearedSarGrids = sarGrids.count { SarGridStatus.fromCode(it.statusCode) == SarGridStatus.CLEARED_NEGATIVE }
    val totalVictimFound = sarGrids.sumOf { it.victimFoundCount }
    val readyAssetsCount = assets.count { it.operationalStatus == "SIAP_OPERASI" }

    val summary = remember(roadBlocks, sarGrids) {
        RoutingAndSarSummary(
            totalRoadBlocks = roadBlocks.size,
            activeBlockedCount = activeBlockedCount,
            partialPassableCount = partialCount,
            clearedBlocksCount = clearedBlocksCount,
            totalSarGrids = sarGrids.size,
            activeSearchingGrids = activeSarGrids,
            clearedGrids = clearedSarGrids,
            totalVictimFound = totalVictimFound,
            simulatedItemsCount = roadBlocks.count { it.isSimulation } + sarGrids.count { it.isSimulation },
            realFieldItemsCount = roadBlocks.count { !it.isSimulation } + sarGrids.count { !it.isSimulation }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HeVoid)
            .testTag("heavy_equipment_routing_panel"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // HEADER HUD
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = HeSurface),
                border = BorderStroke(1.2.dp, HeOrange),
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
                                    .background(HeOrange.copy(alpha = 0.16f))
                            ) {
                                Icon(Icons.Default.Engineering, contentDescription = null, tint = HeOrange, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ROUTING OSRM, GRID SAR & ALAT BERAT",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = HeOrange,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Room v36 • OSRM Live + Fallback Luring • Sektor SAR Gabungan",
                                    fontSize = 9.5.sp,
                                    color = HeSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (activeBlockedCount > 0) HeRed.copy(alpha = 0.2f) else HeGreen.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, if (activeBlockedCount > 0) HeRed else HeGreen)
                        ) {
                            Text(
                                text = "$activeBlockedCount BLOKADE",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (activeBlockedCount > 0) HeRed else HeGreen,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = "Petugas: $officerName ($officerRole) • NIP: $officerNip",
                        fontSize = 9.5.sp,
                        color = Color(0xFFCBD5E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showLegalBasis = !showLegalBasis },
                            border = BorderStroke(1.dp, HeCyan.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_toggle_routing_legal_basis")
                        ) {
                            Icon(Icons.Default.Gavel, contentDescription = null, tint = HeCyan, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Dasar Hukum (8)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val report = DynamicRoutingAndSarEvaluator.buildNonPiiShareReport(
                                    summary = summary,
                                    activeBlockLabels = roadBlocks
                                        .filter { RoadBlockStatus.fromCode(it.statusCode) != RoadBlockStatus.CLEARED }
                                        .map { "[${it.statusCode}] ${it.district}: ${it.title} → ${it.bypassRecommendation}" },
                                    sarGridLabels = sarGrids.map {
                                        "[${it.gridCode}/${it.statusCode}] ${it.sectorName} (${it.assignedUnit}, Temuan: ${it.victimFoundCount})"
                                    }
                                )
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, report)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Bagikan Laporan Rute & Grid SAR (Non-PII)"))
                            },
                            border = BorderStroke(1.dp, HeGreen.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_share_routing_sar_report")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = HeGreen, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Bagikan Non-PII", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }

        // METRIC ROW
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeHudMetricCard("BLOKADE AKTIF", "$activeBlockedCount / ${roadBlocks.size}", if (activeBlockedCount > 0) HeRed else HeGreen, Modifier.weight(1f))
                HeHudMetricCard("GRID SAR AKTIF", "$activeSarGrids / ${sarGrids.size}", HeAmber, Modifier.weight(1f))
                HeHudMetricCard("ALAT SIAP", "$readyAssetsCount / ${assets.size}", HeCyan, Modifier.weight(1f))
            }
        }

        // EXPANDABLE LEGAL BASIS
        if (showLegalBasis) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HeSurface),
                    border = BorderStroke(1.dp, HeCyan.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "LANDASAN HUKUM ROUTING, JALAN DARURAT & SAR",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            color = HeCyan
                        )
                        RoutingAndSarLegalBasisCatalog.ALL_REGULATIONS.forEach { reg ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(reg.regulationNumber, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = HeAmber)
                                Text(reg.title, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                Text(reg.operationalImpact, fontSize = 9.5.sp, color = Color(0xFF94A3B8), lineHeight = 13.sp)
                            }
                        }
                    }
                }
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
                    "Rute & OSRM",
                    "Blokade (${roadBlocks.size})",
                    "Grid SAR (${sarGrids.size})",
                    "Alat Berat (${assets.size})"
                ).forEachIndexed { idx, label ->
                    FilterChip(
                        selected = subTab == idx,
                        onClick = { subTab = idx },
                        label = { Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = HeSurface,
                            labelColor = Color(0xFFCBD5E1),
                            selectedContainerColor = HeOrange.copy(alpha = 0.24f),
                            selectedLabelColor = HeOrange
                        ),
                        border = BorderStroke(1.dp, if (subTab == idx) HeOrange else HeBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tab_routing_sub_$idx")
                    )
                }
            }
        }

        // SUB-TAB 0: RUTE & OSRM TURN-BY-TURN + PETA OSM
        if (subTab == 0) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HeCard),
                    border = BorderStroke(1.dp, HeCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "KALKULATOR RUTE EVAKUASI DINAMIS (OSRM ANTI-BLOKADE)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            color = HeCyan
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            officialCorridors.forEachIndexed { idx, corridor ->
                                FilterChip(
                                    selected = selectedCorridorIdx == idx,
                                    onClick = { selectedCorridorIdx = idx },
                                    label = {
                                        Text(
                                            text = corridor.id.uppercase() + " • " + corridor.destinationName.take(20),
                                            fontSize = 10.5.sp,
                                            fontWeight = if (selectedCorridorIdx == idx) FontWeight.Bold else FontWeight.Medium,
                                            softWrap = false
                                        )
                                    },
                                    colors = HudFilterChipDefaults.colors(accent = HeCyan),
                                    border = HudFilterChipDefaults.border(selected = selectedCorridorIdx == idx, accent = HeCyan),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        val chosen = officialCorridors.getOrNull(selectedCorridorIdx) ?: officialCorridors.first()
                        Text(
                            text = "${chosen.name}\nKoridor: ${chosen.roadCorridor}",
                            fontSize = 10.sp,
                            color = Color(0xFFCBD5E1),
                            lineHeight = 14.sp
                        )

                        Button(
                            onClick = {
                                if (!isComputingRoute) {
                                    isComputingRoute = true
                                    scope.launch {
                                        val res = routingSarManager.calculateEvacuationRoute(
                                            originLat = chosen.startLat,
                                            originLon = chosen.startLon,
                                            originLabel = chosen.name.substringBefore("->").trim(),
                                            destLat = chosen.endLat,
                                            destLon = chosen.endLon,
                                            destLabel = chosen.destinationName,
                                            roadBlocks = roadBlocks
                                        )
                                        computedRoute = res
                                        isComputingRoute = false
                                        Toast.makeText(
                                            context,
                                            "Rute dihitung (${res.sourceTag}): ${"%.1f".format(res.distanceKm)} km",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            enabled = !isComputingRoute,
                            colors = ButtonDefaults.buttonColors(containerColor = HeCyan),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_calculate_osrm_route")
                        ) {
                            if (isComputingRoute) {
                                CircularProgressIndicator(color = HeVoid, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Menghitung Rute OSRM...", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = HeVoid)
                            } else {
                                Icon(Icons.Default.Route, contentDescription = null, tint = HeVoid, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Hitung Rute Turn-by-Turn (OSRM / Offline)", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = HeVoid)
                            }
                        }
                    }
                }
            }

            if (computedRoute != null) {
                val route = computedRoute!!
                item {
                    TurnByTurnDirectionsCard(
                        route = route,
                        onOpenExternalNavigation = {
                            val endPt = route.polylinePoints.lastOrNull()
                            if (endPt != null) {
                                GoogleMapsHelper.openNavigationRoute(
                                    context = context,
                                    destLat = endPt.latitude,
                                    destLon = endPt.longitude,
                                    destName = route.destinationLabel
                                )
                            }
                        }
                    )
                }
            }

            item {
                DynamicEvacuationAndSarOsmMap(
                    computedRoute = computedRoute,
                    roadBlocks = roadBlocks,
                    sarGrids = sarGrids,
                    onSelectGrid = { g ->
                        selectedGridId = g.gridId
                        subTab = 2
                    }
                )
            }

            item {
                Text(
                    text = "STATUS KORIDOR EVAKUASI PRIORITAS (IN-MEMORY + ROOM)",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = HeAmber
                )
            }
            items(staticRoutes, key = { it.routeId }) { route ->
                val routeColor = if (route.isBlocked) HeRed else HeGreen
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HeCard),
                    border = BorderStroke(1.dp, routeColor.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("evac_route_card_${route.routeId}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                Icon(Icons.Default.AltRoute, contentDescription = null, tint = routeColor, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(route.routeName, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 2)
                                    Text("${route.startPoint} → ${route.destinationShelter}", fontSize = 10.sp, color = HeCyan)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = routeColor.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, routeColor)
                            ) {
                                Text(
                                    text = if (route.isBlocked) "PUTUS" else "LANCAR",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = routeColor,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = route.obstacleDescription,
                            fontSize = 10.sp,
                            color = if (route.isBlocked) Color(0xFFFCA5A5) else Color(0xFFCBD5E1)
                        )
                        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.DirectionsRun, contentDescription = null, tint = HeAmber, modifier = Modifier.size(15.dp))
                            Text(route.recommendedAlternative, fontSize = 10.sp, color = Color.White)
                        }
                        Button(
                            onClick = { routingRepo.toggleRouteObstacle(route.routeId) },
                            colors = ButtonDefaults.buttonColors(containerColor = if (route.isBlocked) HeGreen else HeRed),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_toggle_route_${route.routeId}")
                        ) {
                            Text(
                                text = if (route.isBlocked) "Tandai Jalur Terbuka / Aman" else "Tandai Jalur Putus",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // SUB-TAB 1: BLOKADE JALAN (ROOM + FIRESTORE)
        if (subTab == 1) {
            item {
                Button(
                    onClick = { showRoadBlockForm = !showRoadBlockForm },
                    colors = ButtonDefaults.buttonColors(containerColor = HeRed),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_road_block_form")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Laporkan Blokade / Jalan Putus Baru", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            if (showRoadBlockForm) {
                item {
                    RoadBlockInputCard(
                        onDismiss = { showRoadBlockForm = false },
                        onSubmit = { routeRef, title, dist, type, st, lat, lon, note, bypass, isSim ->
                            scope.launch {
                                val res = routingSarManager.reportRoadBlock(
                                    routeRefId = routeRef,
                                    title = title,
                                    district = dist,
                                    obstacleType = type,
                                    status = st,
                                    latitude = lat,
                                    longitude = lon,
                                    severityNote = note,
                                    bypassRecommendation = bypass,
                                    isSimulation = isSim,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole
                                )
                                res.onSuccess {
                                    showRoadBlockForm = false
                                    Toast.makeText(context, "Blokade ${it.blockId} tersimpan di Room.", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Gagal menyimpan blokade.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
            }
            items(roadBlocks, key = { it.blockId }) { block ->
                val st = RoadBlockStatus.fromCode(block.statusCode)
                val accent = when (st) {
                    RoadBlockStatus.ACTIVE_BLOCKED -> HeRed
                    RoadBlockStatus.PARTIAL_PASSABLE -> HeAmber
                    RoadBlockStatus.CLEARED -> HeGreen
                }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HeCard),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("road_block_card_${block.blockId}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(block.title, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 2)
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accent.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, accent)
                            ) {
                                Text(
                                    text = if (block.isSimulation) "SIMULASI" else st.code.replace("_", " "),
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "${block.district} • ${RoadBlockObstacleType.fromCode(block.obstacleTypeCode).label} • (${block.latitude}, ${block.longitude})",
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HeCyan
                        )
                        Text(block.severityNote, fontSize = 10.sp, color = Color(0xFFCBD5E1))
                        Text("Alternatif: ${block.bypassRecommendation}", fontSize = 10.sp, color = HeAmber)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            val nextStatus = when (st) {
                                RoadBlockStatus.ACTIVE_BLOCKED -> RoadBlockStatus.PARTIAL_PASSABLE
                                RoadBlockStatus.PARTIAL_PASSABLE -> RoadBlockStatus.CLEARED
                                RoadBlockStatus.CLEARED -> RoadBlockStatus.ACTIVE_BLOCKED
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        routingSarManager.updateRoadBlockStatus(
                                            block = block,
                                            nextStatus = nextStatus,
                                            note = "Diperbarui oleh $officerName menjadi ${nextStatus.label}",
                                            officerRole = officerRole
                                        ).onFailure { err ->
                                            Toast.makeText(context, err.message ?: "Ditolak RBAC.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                border = BorderStroke(1.dp, accent),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Ubah → ${nextStatus.label.substringBefore(" /")}", fontSize = 10.sp, color = Color.White, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // SUB-TAB 2: GRID SAR GABUNGAN (ROOM + FIRESTORE)
        if (subTab == 2) {
            item {
                Button(
                    onClick = { showSarGridForm = !showSarGridForm },
                    colors = ButtonDefaults.buttonColors(containerColor = HeCyan),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_sar_grid_form")
                ) {
                    Icon(Icons.Default.GridOn, contentDescription = null, tint = HeVoid, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Sektor / Grid SAR Gabungan", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = HeVoid)
                }
            }
            if (showSarGridForm) {
                item {
                    SarGridInputCard(
                        onDismiss = { showSarGridForm = false },
                        onSubmit = { code, name, dist, prio, unit, lat, lon, notes, isSim ->
                            scope.launch {
                                val res = routingSarManager.upsertSarGrid(
                                    existingId = null,
                                    gridCode = code,
                                    incidentId = "OPS-AKTIF",
                                    sectorName = name,
                                    district = dist,
                                    priority = prio,
                                    status = SarGridStatus.PLANNED,
                                    assignedUnit = unit,
                                    centerLat = lat,
                                    centerLon = lon,
                                    victimFoundCount = 0,
                                    notes = notes,
                                    isSimulation = isSim,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole
                                )
                                res.onSuccess {
                                    showSarGridForm = false
                                    Toast.makeText(context, "Grid SAR ${it.gridCode} tersimpan.", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, err.message ?: "Gagal menyimpan grid SAR.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    )
                }
            }
            items(sarGrids, key = { it.gridId }) { grid ->
                val st = SarGridStatus.fromCode(grid.statusCode)
                val accent = when (st) {
                    SarGridStatus.VICTIM_FOUND -> HeRed
                    SarGridStatus.SEARCHING -> HeAmber
                    SarGridStatus.CLEARED_NEGATIVE -> HeGreen
                    SarGridStatus.PLANNED -> HeCyan
                }
                val isHighlighted = selectedGridId == grid.gridId
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HeCard),
                    border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sar_grid_card_${grid.gridCode}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "GRID ${grid.gridCode} • ${grid.sectorName}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accent.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, accent)
                            ) {
                                Text(
                                    text = if (grid.isSimulation) "SIMULASI" else st.code,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "${grid.district} • Unit: ${grid.assignedUnit} • Temuan: ${grid.victimFoundCount} jiwa",
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = HeCyan
                        )
                        Text(grid.notes, fontSize = 10.sp, color = Color(0xFFCBD5E1))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            val nextStatus = when (st) {
                                SarGridStatus.PLANNED -> SarGridStatus.SEARCHING
                                SarGridStatus.SEARCHING -> SarGridStatus.CLEARED_NEGATIVE
                                SarGridStatus.CLEARED_NEGATIVE -> SarGridStatus.VICTIM_FOUND
                                SarGridStatus.VICTIM_FOUND -> SarGridStatus.SEARCHING
                            }
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        routingSarManager.advanceSarGridStatus(
                                            grid = grid,
                                            nextStatus = nextStatus,
                                            victimFoundCount = if (nextStatus == SarGridStatus.VICTIM_FOUND) grid.victimFoundCount + 1 else grid.victimFoundCount,
                                            notes = grid.notes,
                                            officerRole = officerRole
                                        ).onFailure { err ->
                                            Toast.makeText(context, err.message ?: "Ditolak RBAC.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                border = BorderStroke(1.dp, accent),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Status → ${nextStatus.label.substringBefore(" (")}", fontSize = 10.sp, color = Color.White, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // SUB-TAB 3: ALAT BERAT (TIDAK DIUBAH LOGIKANYA)
        if (subTab == 3) {
            item {
                Text(
                    text = "INVENTARIS & SERVIS ALAT BERAT / SARANA BPBD",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = HeAmber
                )
            }
            items(assets, key = { it.assetId }) { asset ->
                val statusColor = when (asset.operationalStatus) {
                    "SIAP_OPERASI" -> HeGreen
                    "DIGUNAKAN" -> HeAmber
                    else -> HeRed
                }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HeCard),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("heavy_asset_card_${asset.assetId}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(asset.equipmentName, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 2)
                                Text("${asset.assetId} • SN: ${asset.serialNumber}", fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = HeSlate)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = statusColor.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, statusColor)
                            ) {
                                Text(
                                    text = asset.operationalStatus.replace("_", " "),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = statusColor,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "Operator/Piket: ${asset.assignedDriverOrOperator}\nLokasi: ${asset.location}",
                            fontSize = 10.5.sp,
                            color = Color(0xFFE2E8F0)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = HeVoid,
                            border = BorderStroke(1.dp, HeBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Servis Terakhir: ${asset.lastServiceIso} • Berikutnya: ${asset.nextServiceIso} • Jam Mesin: ${asset.engineHours} jam",
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFF93C5FD),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                val nextStatus = when (asset.operationalStatus) {
                                    "SIAP_OPERASI" -> "DIGUNAKAN"
                                    "DIGUNAKAN" -> "MAINTENANCE"
                                    else -> "SIAP_OPERASI"
                                }
                                heavyRepo.updateAssetStatus(asset.assetId, nextStatus)
                                Toast.makeText(context, "${asset.equipmentName}: status diperbarui ke $nextStatus", Toast.LENGTH_SHORT).show()
                            },
                            border = BorderStroke(1.dp, statusColor),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_cycle_heavy_asset_${asset.assetId}")
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, tint = statusColor, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ubah Status Operasional", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeHudMetricCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = HeSurface,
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
