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
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Engineering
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
import com.example.data.repository.EvacuationRoutingRepository
import com.example.data.repository.HeavyEquipmentAssetRepository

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
    val heavyRepo = remember { HeavyEquipmentAssetRepository.getInstance() }
    val routingRepo = remember { EvacuationRoutingRepository.getInstance() }

    val assets by heavyRepo.assets.collectAsStateWithLifecycle()
    val routes by routingRepo.routes.collectAsStateWithLifecycle()

    var filterMode by remember { mutableIntStateOf(0) } // 0 = Semua, 1 = Alat Berat, 2 = Routing Evakuasi

    val readyAssetsCount = assets.count { it.operationalStatus == "SIAP_OPERASI" }
    val deployedAssetsCount = assets.count { it.operationalStatus == "DIGUNAKAN" }
    val blockedRoutesCount = routes.count { it.isBlocked }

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
                                    text = "PEMELIHARAAN ALAT BERAT & RUTE EVAKUASI",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = HeOrange,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Kesiapan Alat Berat BPBD • Routing Alternatif",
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
                            color = if (blockedRoutesCount > 0) HeRed.copy(alpha = 0.2f) else HeGreen.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, if (blockedRoutesCount > 0) HeRed else HeGreen)
                        ) {
                            Text(
                                text = "$blockedRoutesCount JALUR PUTUS",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (blockedRoutesCount > 0) HeRed else HeGreen,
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
                HeHudMetricCard(
                    label = "ALAT SIAP OPERASI",
                    value = "$readyAssetsCount / ${assets.size}",
                    accent = HeGreen,
                    modifier = Modifier.weight(1f)
                )
                HeHudMetricCard(
                    label = "SEDANG DEPLOY",
                    value = "$deployedAssetsCount Unit",
                    accent = HeAmber,
                    modifier = Modifier.weight(1f)
                )
                HeHudMetricCard(
                    label = "RUTE TERHALANG",
                    value = "$blockedRoutesCount / ${routes.size}",
                    accent = if (blockedRoutesCount > 0) HeRed else HeCyan,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // FILTER CHIPS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Semua", "Alat Berat (${assets.size})", "Rute (${routes.size})").forEachIndexed { idx, label ->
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
                            containerColor = HeSurface,
                            labelColor = Color(0xFFCBD5E1),
                            selectedContainerColor = HeOrange.copy(alpha = 0.22f),
                            selectedLabelColor = HeOrange
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // HEAVY EQUIPMENT SECTION
        if (filterMode == 0 || filterMode == 1) {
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
                                    text = asset.equipmentName,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${asset.assetId} • SN: ${asset.serialNumber}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = HeSlate,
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
                                    text = asset.operationalStatus.replace("_", " "),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = statusColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "Operator/Piket: ${asset.assignedDriverOrOperator}\nLokasi: ${asset.location}",
                            fontSize = 10.5.sp,
                            color = Color(0xFFE2E8F0),
                            lineHeight = 14.5.sp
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
                                Toast.makeText(
                                    context,
                                    "${asset.equipmentName}: status diperbarui ke $nextStatus",
                                    Toast.LENGTH_SHORT
                                ).show()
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
                            Text(
                                text = "Ubah Status Operasional",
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

        // DYNAMIC EVACUATION ROUTING SECTION
        if (filterMode == 0 || filterMode == 2) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "ROUTING JALUR EVAKUASI DINAMIS (ANTI-JALUR PUTUS)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = HeCyan
                )
            }
            items(routes, key = { it.routeId }) { route ->
                val routeColor = if (route.isBlocked) HeRed else HeGreen
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HeCard),
                    border = BorderStroke(1.dp, routeColor.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("evac_route_card_${route.routeId}")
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
                                Icon(Icons.Default.AltRoute, contentDescription = null, tint = routeColor, modifier = Modifier.size(18.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = route.routeName,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${route.startPoint} -> ${route.destinationShelter}",
                                        fontSize = 10.sp,
                                        color = HeCyan,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = routeColor.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, routeColor)
                            ) {
                                Text(
                                    text = if (route.isBlocked) "PUTUS/HAMBATAN" else "LANCAR (${route.travelTimeMinutes}m)",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = routeColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = "Kondisi Lapangan: ${route.obstacleDescription}",
                            fontSize = 10.5.sp,
                            color = if (route.isBlocked) Color(0xFFFCA5A5) else Color(0xFFCBD5E1),
                            lineHeight = 14.5.sp
                        )

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = HeSurface,
                            border = BorderStroke(1.dp, HeAmber.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.DirectionsRun, contentDescription = null, tint = HeAmber, modifier = Modifier.size(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Rekomendasi Rute Alternatif (${route.travelTimeMinutes} menit):",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = HeAmber
                                    )
                                    Text(
                                        text = route.recommendedAlternative,
                                        fontSize = 10.5.sp,
                                        color = Color.White,
                                        lineHeight = 14.5.sp
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                routingRepo.toggleRouteObstacle(route.routeId)
                                val nextLabel = if (!route.isBlocked) "JALUR PUTUS (Dialihkan)" else "LANCAR / AMAN"
                                Toast.makeText(
                                    context,
                                    "Rute ${route.routeId} diperbarui: $nextLabel",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (route.isBlocked) HeGreen else HeRed
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_toggle_route_${route.routeId}")
                        ) {
                            Text(
                                text = if (route.isBlocked) "Tandai Jalur Sudah Terbuka / Aman" else "Laporkan Jalur Putus / Terhalang",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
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
