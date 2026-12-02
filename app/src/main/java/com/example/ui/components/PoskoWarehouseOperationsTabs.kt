package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.PoskoLogisticCommodity
import com.example.data.repository.PoskoRefugeeUnit
import com.example.data.repository.ReorderRecommendation
import com.example.data.repository.TrcLogisticsFollowUpRequest
import com.example.data.repository.WarehouseAnalyticsSummary
import com.example.data.repository.WarehouseMovementRecord
import com.example.data.repository.WarehouseStandards

private val WmsCardBg = Color(0xFF1E293B)
private val WmsSurfaceDark = Color(0xFF0F172A)
private val WmsBorder = Color(0xFF334155)
private val WmsCyan = Color(0xFF38BDF8)
private val WmsAmber = Color(0xFFFBBF24)
private val WmsGreen = Color(0xFF16A34A)
private val WmsRed = Color(0xFFDC2626)
private val WmsOrange = Color(0xFFEA580C)

/**
 * Panel KPI Manajemen Gudang (WMS) & Peta Utilisasi Zona Penyimpanan (Zona A–D).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WarehouseSupplyChainKpiBanner(
    analytics: WarehouseAnalyticsSummary,
    onSelectZoneFilter: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = WmsCardBg),
        border = BorderStroke(1.dp, WmsCyan.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_wms_kpi_banner")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warehouse,
                        contentDescription = null,
                        tint = WmsCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SISTEM GUDANG & RANTAI PASOK (WMS)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WmsCyan
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = WmsSurfaceDark,
                    border = BorderStroke(1.dp, WmsCyan.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "UTILISASI ${analytics.overallUtilizationPercent}%",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Progress Bar Utilisasi Kapasitas Rak Gudang
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { (analytics.overallUtilizationPercent / 100f).coerceIn(0f, 1f) },
                    color = when {
                        analytics.overallUtilizationPercent < 30 -> WmsAmber
                        analytics.overallUtilizationPercent > 90 -> WmsOrange
                        else -> WmsCyan
                    },
                    trackColor = WmsSurfaceDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = "${analytics.totalSku} SKU Aktif • ${analytics.totalUnitsStored}/${analytics.totalMaxCapacity} Unit Tersimpan • Kritis: ${analytics.criticalCount} • Perlu ROP: ${analytics.belowRopCount} • FEFO <=30 Hr: ${analytics.fefoExpiringCount}",
                    fontSize = 10.5.sp,
                    color = Color(0xFFCBD5E1),
                    lineHeight = 14.sp
                )
            }

            // Ringkasan Slotting Zona Gudang (Zona A–D)
            if (analytics.zoneSummaries.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    analytics.zoneSummaries.forEach { zone ->
                        val shortLabel = zone.zoneName.substringBefore(" - ")
                        val accentColor = when {
                            zone.criticalCount > 0 -> WmsRed
                            zone.belowRopCount > 0 -> WmsAmber
                            else -> WmsGreen
                        }
                        Surface(
                            onClick = { onSelectZoneFilter(zone.zoneName) },
                            shape = RoundedCornerShape(10.dp),
                            color = WmsSurfaceDark,
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.7f)),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "$shortLabel (${zone.skuCount} SKU)",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "${zone.totalUnits} Unit • Isi ${zone.utilizationPercent}%",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tombol Cepat 3 Operasi Utama Gudang: Inbound (Terima), Outbound (Kirim ke Posko), & Stock Opname Fisik.
 */
@Composable
fun WarehouseQuickOperationsBar(
    onOpenInbound: () -> Unit,
    onOpenOutbound: () -> Unit,
    onOpenOpname: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onOpenInbound,
            colors = ButtonDefaults.buttonColors(containerColor = WmsGreen),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .testTag("btn_wms_inbound_receive")
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.CallReceived,
                    contentDescription = "Terima Barang Masuk Gudang",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Terima Masuk",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Button(
            onClick = onOpenOutbound,
            colors = ButtonDefaults.buttonColors(containerColor = WmsOrange),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .testTag("btn_wms_outbound_dispatch")
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.CallMade,
                    contentDescription = "Kirim Logistik ke Posko",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Kirim Posko",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Button(
            onClick = onOpenOpname,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .testTag("btn_wms_stock_opname")
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.FactCheck,
                    contentDescription = "Stock Opname Fisik",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Opname Fisik",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// =================================================================================================
// SUB-TAB 4: MUTASI GUDANG, ANTREAN FEFO & REKOMENDASI REORDER POINT (RANTAI PASOK)
// =================================================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WarehouseMovementAndSupplyChainTab(
    fefoQueue: List<PoskoLogisticCommodity>,
    reorderRecommendations: List<ReorderRecommendation>,
    movementLedger: List<WarehouseMovementRecord>,
    trcFollowUpRequests: List<TrcLogisticsFollowUpRequest> = emptyList(),
    onFulfillTrcRequest: (String) -> Result<WarehouseMovementRecord> = {
        Result.failure(IllegalStateException("Otoritas gudang belum terhubung"))
    },
    onQuickInbound: (PoskoLogisticCommodity) -> Unit,
    onQuickDispatch: (PoskoLogisticCommodity) -> Unit
) {
    val context = LocalContext.current
    var selectedFilter by rememberSaveable { mutableStateOf("SEMUA") }
    val filteredMovements = remember(movementLedger, selectedFilter) {
        if (selectedFilter == "SEMUA") movementLedger
        else movementLedger.filter { it.movementType == selectedFilter }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("list_posko_warehouse_movements"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Antrean Tindak Lanjut Rekomendasi Kaji Cepat TRC (Eksekusi Mutlak Petugas Logistik/Gudang)
        if (trcFollowUpRequests.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = WmsCardBg),
                    border = BorderStroke(1.2.dp, WmsOrange.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_wms_trc_followup_queue")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalShipping,
                                    contentDescription = null,
                                    tint = WmsAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "TINDAK LANJUT REKOMENDASI TRC (OTORITAS GUDANG)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = WmsAmber
                                )
                            }
                        }
                        Text(
                            text = "Daftar rekomendasi kebutuhan mendesak dari Kaji Cepat TRC. Hanya Petugas Logistik/Gudang yang memiliki otoritas mengeksekusi droping & menerbitkan Surat Jalan.",
                            fontSize = 11.sp,
                            color = Color(0xFFCBD5E1),
                            lineHeight = 15.sp
                        )

                        // Tombol Cetak SPT Petugas & Surat Jalan Distribusi Gabungan (Seluruh Daftar Barang)
                        Button(
                            onClick = {
                                val activeOfficer = com.example.data.local.OfficerAuthManager(context).getOfficerName()
                                com.example.util.TrcAssignmentPdfGenerator.generateAndDownloadLogisticsWaybillPdf(
                                    context = context,
                                    requests = trcFollowUpRequests,
                                    officerName = activeOfficer,
                                    launchShareIntent = true
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                            shape = RoundedCornerShape(9.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .testTag("btn_print_combined_waybill_spt_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalShipping,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cetak SPT Petugas & Surat Jalan Distribusi (${trcFollowUpRequests.size} Barang)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }

                        trcFollowUpRequests.forEach { req ->
                            val isPending = req.isPending
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = WmsSurfaceDark,
                                border = BorderStroke(1.dp, if (isPending) WmsAmber else WmsGreen),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${req.itemName} • ${req.requestedQuantity} ${req.unit}",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "Tujuan: ${req.poskoName} (Kec. ${req.district})",
                                                fontSize = 11.sp,
                                                color = WmsCyan
                                            )
                                            if (req.notes.isNotBlank()) {
                                                Text(
                                                    text = req.notes,
                                                    fontSize = 10.5.sp,
                                                    color = Color(0xFF94A3B8)
                                                )
                                            }
                                            if (!isPending && req.fulfilledRefDocNo.isNotBlank()) {
                                                Text(
                                                    text = "Terkirim • Surat Jalan: ${req.fulfilledRefDocNo}",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF86EFAC)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        if (isPending) {
                                            Button(
                                                onClick = {
                                                    val res = onFulfillTrcRequest(req.requestId)
                                                    res.onSuccess { mov ->
                                                        Toast.makeText(
                                                            context,
                                                            "Droping Gudang ${mov.referenceDocNo} ke ${req.poskoName} berhasil dieksekusi!",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }.onFailure { err ->
                                                        Toast.makeText(
                                                            context,
                                                            err.message ?: "Gagal eksekusi droping",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = WmsOrange),
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                modifier = Modifier.heightIn(min = 42.dp)
                                            ) {
                                                Text(
                                                    text = "Proses Droping",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White
                                                )
                                            }
                                        } else {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFF052E16),
                                                border = BorderStroke(1.dp, WmsGreen)
                                            ) {
                                                Text(
                                                    text = "SELESAI",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = Color(0xFF86EFAC),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Tombol Cetak SPT & Surat Jalan per Item / Posko Tujuan
                                    OutlinedButton(
                                        onClick = {
                                            val activeOfficer = com.example.data.local.OfficerAuthManager(context).getOfficerName()
                                            com.example.util.TrcAssignmentPdfGenerator.generateAndDownloadLogisticsWaybillPdf(
                                                context = context,
                                                requests = listOf(req),
                                                officerName = activeOfficer,
                                                launchShareIntent = true
                                            )
                                        },
                                        border = BorderStroke(1.dp, WmsCyan.copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 36.dp)
                                            .testTag("btn_print_waybill_item_${req.requestId}")
                                    ) {
                                        Text(
                                            text = if (isPending) {
                                                "Cetak Draft SPT & Surat Jalan (${req.itemName})"
                                            } else {
                                                "Cetak SPT & Surat Jalan Droping (${req.fulfilledRefDocNo.ifBlank { req.itemName }})"
                                            },
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WmsCyan
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1. Rekomendasi Pengadaan Ulang (Reorder Point / ROP)
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = WmsCardBg),
                border = BorderStroke(1.2.dp, WmsAmber.copy(alpha = 0.7f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_wms_reorder_recommendations")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ShoppingCart,
                            contentDescription = null,
                            tint = WmsAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "REKOMENDASI ISI ULANG / REORDER POINT (${reorderRecommendations.size} SKU)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WmsAmber
                        )
                    }

                    if (reorderRecommendations.isEmpty()) {
                        Text(
                            text = "Seluruh komoditas gudang berada di atas ambang Reorder Point (ROP) dan dalam kondisi layak pakai.",
                            fontSize = 11.5.sp,
                            color = Color(0xFF86EFAC)
                        )
                    } else {
                        reorderRecommendations.forEach { rec ->
                            val badgeColor = if (rec.commodity.isCritical) WmsRed else WmsAmber
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = WmsSurfaceDark,
                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.7f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = rec.commodity.name,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = badgeColor
                                        ) {
                                            Text(
                                                text = rec.urgencyLevel,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                color = if (badgeColor == WmsAmber) Color.Black else Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = rec.rationale,
                                        fontSize = 11.sp,
                                        color = Color(0xFFCBD5E1),
                                        lineHeight = 15.sp
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Saran Order: +${rec.suggestedOrderQty} ${rec.commodity.unit} • ${rec.commodity.rackBinLocation}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WmsCyan
                                        )
                                        OutlinedButton(
                                            onClick = { onQuickInbound(rec.commodity) },
                                            border = BorderStroke(1.dp, WmsGreen),
                                            shape = RoundedCornerShape(8.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            modifier = Modifier.heightIn(min = 40.dp)
                                        ) {
                                            Text(
                                                text = "+ Terima Stok",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF86EFAC)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Antrean Picking FEFO Prioritas
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = WmsCardBg),
                border = BorderStroke(1.dp, WmsCyan.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_wms_fefo_queue")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = WmsCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "ANTREAN PICKING FEFO (KELUAR PERTAMA)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WmsCyan
                        )
                    }
                    Text(
                        text = "Urutan pengambilan barang dari rak berdasarkan tanggal kedaluwarsa terdekat untuk mencegah limbah logistik.",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )

                    fefoQueue.take(5).forEachIndexed { idx, item ->
                        val isBlocked = item.isExpired || item.itemCondition == "KARANTINA_FEFO"
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = WmsSurfaceDark,
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isBlocked -> WmsRed
                                    item.isExpiringSoonFefo -> WmsAmber
                                    else -> WmsBorder
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "#${idx + 1} ${item.name}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${item.rackBinLocation} • Batch ${item.batchNumber} • Stok: ${item.currentStock} ${item.unit}",
                                        fontSize = 10.5.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = when {
                                            isBlocked -> "KARANTINA / EXP (${item.expiryDateIso ?: "-"}) — JANGAN DISTRIBUSIKAN"
                                            item.expiryDateIso != null -> "Exp: ${item.expiryDateIso} (${item.daysUntilExpiry ?: 0} hari lagi)"
                                            else -> "Non-Kedaluwarsa (Peralatan / Hunian)"
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = when {
                                            isBlocked -> Color(0xFFF87171)
                                            item.isExpiringSoonFefo -> WmsAmber
                                            else -> Color(0xFF86EFAC)
                                        }
                                    )
                                }
                                if (!isBlocked && item.currentStock > 0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { onQuickDispatch(item) },
                                        border = BorderStroke(1.dp, WmsOrange),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.heightIn(min = 40.dp)
                                    ) {
                                        Text(
                                            text = "Kirim",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WmsAmber
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Filter & Buku Besar Mutasi Gudang
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "BUKU BESAR MUTASI GUDANG & RANTAI PASOK (${filteredMovements.size} LOG)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WmsCyan
                )
                val filterItems = listOf(
                    "SEMUA" to "Semua",
                    "INBOUND" to "Masuk",
                    "OUTBOUND_POSKO" to "Kirim Posko",
                    "ADJUSTMENT_OPNAME" to "Opname",
                    "DISTRIBUSI_NIK" to "Distribusi NIK"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filterItems) { (key, label) ->
                        FilterChip(
                            selected = selectedFilter == key,
                            onClick = { selectedFilter = key },
                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = WmsSurfaceDark,
                                labelColor = Color(0xFFCBD5E1),
                                selectedContainerColor = WmsOrange,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 40.dp)
                        )
                    }
                }
            }
        }

        items(filteredMovements, key = { it.movementId }) { mov ->
            val typeColor = when (mov.movementType) {
                "INBOUND" -> WmsGreen
                "OUTBOUND_POSKO" -> WmsOrange
                "ADJUSTMENT_OPNAME" -> WmsCyan
                else -> Color(0xFFA855F7)
            }
            val typeLabel = when (mov.movementType) {
                "INBOUND" -> "MASUK GUDANG"
                "OUTBOUND_POSKO" -> "DROPING POSKO"
                "ADJUSTMENT_OPNAME" -> "OPNAME FISIK"
                else -> "DISTRIBUSI NIK"
            }
            val deltaText = if (mov.quantityDelta >= 0) "+${mov.quantityDelta}" else "${mov.quantityDelta}"

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = WmsCardBg),
                border = BorderStroke(1.dp, typeColor.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = typeColor
                        ) {
                            Text(
                                text = "$typeLabel • ${mov.referenceDocNo}",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "$deltaText ${mov.unit}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = if (mov.quantityDelta >= 0) Color(0xFF86EFAC) else Color(0xFFFCA5A5)
                        )
                    }

                    Text(
                        text = "${mov.commodityName} (${mov.stockBefore} → ${mov.stockAfter} ${mov.unit})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Lokasi: ${mov.rackBinLocation} • Batch: ${mov.batchNumber}",
                        fontSize = 11.sp,
                        color = WmsCyan
                    )
                    Text(
                        text = "Sumber/Tujuan: ${mov.sourceOrDestination}",
                        fontSize = 11.sp,
                        color = Color(0xFFCBD5E1)
                    )
                    if (mov.notes.isNotBlank()) {
                        Text(
                            text = "Catatan: ${mov.notes}",
                            fontSize = 10.5.sp,
                            color = Color(0xFF94A3B8)
                        )
                    }
                    Text(
                        text = "Petugas: ${mov.officerName} • ${mov.timestampIso}",
                        fontSize = 10.sp,
                        color = Color(0xFF64748B)
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(36.dp)) }
    }
}

// =================================================================================================
// DIALOG 1: PENERIMAAN BARANG MASUK GUDANG (INBOUND RECEIVING / PUT-AWAY)
// =================================================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseInboundReceivingDialog(
    commodities: List<PoskoLogisticCommodity>,
    initialCommodity: PoskoLogisticCommodity?,
    onDismiss: () -> Unit,
    onConfirm: (
        commodityCode: String,
        quantity: Int,
        batchNumber: String,
        expiryDateIso: String?,
        warehouseZone: String,
        rackBinLocation: String,
        sourceFund: String,
        referenceDocNo: String,
        notes: String
    ) -> Result<WarehouseMovementRecord>
) {
    val context = LocalContext.current
    var selectedCode by remember { mutableStateOf(initialCommodity?.code ?: commodities.firstOrNull()?.code.orEmpty()) }
    val selectedItem = commodities.firstOrNull { it.code == selectedCode } ?: commodities.firstOrNull()

    var qtyInput by remember { mutableStateOf("20") }
    var batchInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.batchNumber ?: "BCH-2026-IN01") }
    var expiryInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.expiryDateIso.orEmpty()) }
    var zoneInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.warehouseZone ?: WarehouseStandards.ZONE_A_PANGAN) }
    var rackInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.rackBinLocation ?: "RAK-A1-01") }
    var sourceInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.sourceFund ?: WarehouseStandards.SOURCE_FUND_OPTIONS.first()) }
    var refDocInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }

    var skuExpanded by remember { mutableStateOf(false) }
    var zoneExpanded by remember { mutableStateOf(false) }
    var sourceExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WmsCardBg,
        titleContentColor = Color.White,
        title = {
            Column {
                Text("Penerimaan Barang Gudang (Inbound)", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text("Put-away ke Zona, Rak/Bin, Nomor Batch & FEFO", fontSize = 11.sp, color = Color(0xFF86EFAC))
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = skuExpanded, onExpandedChange = { skuExpanded = !skuExpanded }) {
                    OutlinedTextField(
                        value = selectedItem?.let { "${it.name} (Stok: ${it.currentStock} ${it.unit})" } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pilih Komoditas (SKU)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = skuExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = skuExpanded, onDismissRequest = { skuExpanded = false }) {
                        commodities.forEach { item ->
                            DropdownMenuItem(
                                text = { Text("${item.name} (${item.currentStock} ${item.unit})") },
                                onClick = {
                                    selectedCode = item.code
                                    skuExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyInput,
                        onValueChange = { qtyInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Jumlah Masuk") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_wms_inbound_qty")
                    )
                    OutlinedTextField(
                        value = batchInput,
                        onValueChange = { batchInput = it },
                        label = { Text("No. Batch") },
                        singleLine = true,
                        colors = wmsFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                ExposedDropdownMenuBox(expanded = zoneExpanded, onExpandedChange = { zoneExpanded = !zoneExpanded }) {
                    OutlinedTextField(
                        value = zoneInput,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Zona Penyimpanan Gudang") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = zoneExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = zoneExpanded, onDismissRequest = { zoneExpanded = false }) {
                        WarehouseStandards.ALL_ZONES.forEach { zone ->
                            DropdownMenuItem(
                                text = { Text(zone) },
                                onClick = {
                                    zoneInput = zone
                                    zoneExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rackInput,
                        onValueChange = { rackInput = it },
                        label = { Text("Lokasi Rak / Bin") },
                        placeholder = { Text("RAK-A1-02") },
                        singleLine = true,
                        colors = wmsFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = expiryInput,
                        onValueChange = { expiryInput = it },
                        label = { Text("Exp FEFO (YYYY-MM-DD)") },
                        singleLine = true,
                        colors = wmsFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                ExposedDropdownMenuBox(expanded = sourceExpanded, onExpandedChange = { sourceExpanded = !sourceExpanded }) {
                    OutlinedTextField(
                        value = sourceInput,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Sumber Pengadaan / Donatur") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = sourceExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = sourceExpanded, onDismissRequest = { sourceExpanded = false }) {
                        WarehouseStandards.SOURCE_FUND_OPTIONS.forEach { src ->
                            DropdownMenuItem(
                                text = { Text(src) },
                                onClick = {
                                    sourceInput = src
                                    sourceExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = refDocInput,
                    onValueChange = { refDocInput = it },
                    label = { Text("No. BAST / Surat Jalan (Opsional)") },
                    placeholder = { Text("Otomatis jika dikosongkan") },
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Catatan Penerimaan") },
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), fontSize = 11.sp, color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val res = onConfirm(
                        selectedCode,
                        qtyInput.toIntOrNull() ?: 0,
                        batchInput,
                        expiryInput.trim().ifBlank { null },
                        zoneInput,
                        rackInput,
                        sourceInput,
                        refDocInput,
                        notesInput
                    )
                    res.onSuccess { mov ->
                        Toast.makeText(
                            context,
                            "Inbound +${mov.quantityDelta} ${mov.unit} ${mov.commodityName} disimpan ke ${mov.rackBinLocation}!",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    }.onFailure { err ->
                        errorMsg = err.message
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = WmsGreen),
                modifier = Modifier.testTag("btn_confirm_wms_inbound")
            ) {
                Text("Simpan Penerimaan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = Color(0xFF94A3B8))
            }
        }
    )
}

// =================================================================================================
// DIALOG 2: PENGIRIMAN / DROPING LOGISTIK KE SALAH SATU DARI 15+ POSKO (OUTBOUND DISPATCH)
// =================================================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseOutboundDispatchDialog(
    commodities: List<PoskoLogisticCommodity>,
    poskoUnits: List<PoskoRefugeeUnit>,
    initialCommodity: PoskoLogisticCommodity?,
    onDismiss: () -> Unit,
    onConfirm: (
        commodityCode: String,
        quantity: Int,
        destinationPoskoCode: String,
        destinationPoskoName: String,
        notes: String
    ) -> Result<WarehouseMovementRecord>
) {
    val context = LocalContext.current
    var selectedCode by remember { mutableStateOf(initialCommodity?.code ?: commodities.firstOrNull()?.code.orEmpty()) }
    val selectedItem = commodities.firstOrNull { it.code == selectedCode } ?: commodities.firstOrNull()

    var selectedPoskoId by remember { mutableStateOf(poskoUnits.firstOrNull()?.poskoId.orEmpty()) }
    val selectedPosko = poskoUnits.firstOrNull { it.poskoId == selectedPoskoId } ?: poskoUnits.firstOrNull()

    var qtyInput by remember { mutableStateOf("5") }
    var notesInput by remember { mutableStateOf("") }
    var skuExpanded by remember { mutableStateOf(false) }
    var poskoExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WmsCardBg,
        titleContentColor = Color.White,
        title = {
            Column {
                Text("Kirim / Droping Logistik ke Posko", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text("Cetak otomatis Nomor Surat Jalan & Potong Stok Gudang", fontSize = 11.sp, color = WmsAmber)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = skuExpanded, onExpandedChange = { skuExpanded = !skuExpanded }) {
                    OutlinedTextField(
                        value = selectedItem?.let {
                            "${it.name} (Sisa: ${it.currentStock} ${it.unit} • ${it.rackBinLocation})"
                        } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Komoditas yang Dikirim (Prioritas FEFO)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = skuExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = skuExpanded, onDismissRequest = { skuExpanded = false }) {
                        commodities.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Text("${item.name} • Sisa ${item.currentStock} ${item.unit} (${item.rackBinLocation})")
                                },
                                onClick = {
                                    selectedCode = item.code
                                    skuExpanded = false
                                }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = poskoExpanded, onExpandedChange = { poskoExpanded = !poskoExpanded }) {
                    OutlinedTextField(
                        value = selectedPosko?.let {
                            "${it.poskoCode} • ${it.district} (${it.totalJiwa} Jiwa)"
                        } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Posko Tujuan (${poskoUnits.size} Posko Tersedia)") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = poskoExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = poskoExpanded, onDismissRequest = { poskoExpanded = false }) {
                        poskoUnits.forEach { posko ->
                            DropdownMenuItem(
                                text = {
                                    Text("${posko.poskoCode} • ${posko.poskoName} (${posko.totalJiwa} Jiwa)")
                                },
                                onClick = {
                                    selectedPoskoId = posko.poskoId
                                    poskoExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Jumlah Kirim (${selectedItem?.unit ?: "Unit"})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_wms_outbound_qty")
                )

                OutlinedTextField(
                    value = notesInput,
                    onValueChange = { notesInput = it },
                    label = { Text("Keterangan Pengiriman / Armada") },
                    placeholder = { Text("Misal: Armada Truk Logistik BPBD 01") },
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), fontSize = 11.sp, color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val dest = selectedPosko
                    val res = onConfirm(
                        selectedCode,
                        qtyInput.toIntOrNull() ?: 0,
                        dest?.poskoCode ?: "POSKO-MM-001",
                        dest?.poskoName ?: "Posko Utama",
                        notesInput
                    )
                    res.onSuccess { mov ->
                        Toast.makeText(
                            context,
                            "Surat Jalan ${mov.referenceDocNo}: ${-mov.quantityDelta} ${mov.unit} dikirim ke ${dest?.district ?: mov.sourceOrDestination}!",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    }.onFailure { err ->
                        errorMsg = err.message
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = WmsOrange),
                modifier = Modifier.testTag("btn_confirm_wms_outbound")
            ) {
                Text("Kirim Sekarang", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = Color(0xFF94A3B8))
            }
        }
    )
}

// =================================================================================================
// DIALOG 3: STOCK OPNAME FISIK & REKONSILIASI SELISIH GUDANG (CYCLE COUNT)
// =================================================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WarehouseStockOpnameDialog(
    commodities: List<PoskoLogisticCommodity>,
    initialCommodity: PoskoLogisticCommodity?,
    onDismiss: () -> Unit,
    onConfirm: (
        commodityCode: String,
        physicalCount: Int,
        itemCondition: String,
        reasonNotes: String
    ) -> Result<WarehouseMovementRecord>
) {
    val context = LocalContext.current
    var selectedCode by remember { mutableStateOf(initialCommodity?.code ?: commodities.firstOrNull()?.code.orEmpty()) }
    val selectedItem = commodities.firstOrNull { it.code == selectedCode } ?: commodities.firstOrNull()

    var physicalInput by remember(selectedItem?.code) { mutableStateOf((selectedItem?.currentStock ?: 0).toString()) }
    var conditionInput by remember(selectedItem?.code) { mutableStateOf(selectedItem?.itemCondition ?: "BAIK") }
    var reasonInput by remember { mutableStateOf("") }
    var skuExpanded by remember { mutableStateOf(false) }
    var condExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val systemStock = selectedItem?.currentStock ?: 0
    val parsedPhysical = physicalInput.toIntOrNull() ?: systemStock
    val variance = parsedPhysical - systemStock

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WmsCardBg,
        titleContentColor = Color.White,
        title = {
            Column {
                Text("Stock Opname Fisik & Rekonsiliasi", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                Text("Cocokkan stok sistem dengan hasil hitung fisik rak gudang", fontSize = 11.sp, color = WmsCyan)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(expanded = skuExpanded, onExpandedChange = { skuExpanded = !skuExpanded }) {
                    OutlinedTextField(
                        value = selectedItem?.let {
                            "${it.name} • Sistem: ${it.currentStock} ${it.unit}"
                        } ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pilih Komoditas untuk Opname") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = skuExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = skuExpanded, onDismissRequest = { skuExpanded = false }) {
                        commodities.forEach { item ->
                            DropdownMenuItem(
                                text = { Text("${item.name} • ${item.rackBinLocation} (${item.currentStock} ${item.unit})") },
                                onClick = {
                                    selectedCode = item.code
                                    skuExpanded = false
                                }
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WmsSurfaceDark,
                    border = BorderStroke(1.dp, WmsBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Lokasi Rak: ${selectedItem?.rackBinLocation ?: "-"} • Batch: ${selectedItem?.batchNumber ?: "-"}",
                            fontSize = 11.sp,
                            color = WmsCyan,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Stok Tercatat di Sistem: $systemStock ${selectedItem?.unit ?: "Unit"}",
                            fontSize = 11.5.sp,
                            color = Color.White
                        )
                        val varianceStr = when {
                            variance > 0 -> "Selisih Lebih: +$variance ${selectedItem?.unit ?: ""}"
                            variance < 0 -> "Selisih Kurang: $variance ${selectedItem?.unit ?: ""}"
                            else -> "Cocok 100% (Selisih 0)"
                        }
                        Text(
                            text = varianceStr,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = when {
                                variance == 0 -> Color(0xFF86EFAC)
                                variance > 0 -> WmsCyan
                                else -> Color(0xFFFCA5A5)
                            }
                        )
                    }
                }

                OutlinedTextField(
                    value = physicalInput,
                    onValueChange = { physicalInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Hasil Hitung Fisik Aktual (${selectedItem?.unit ?: "Unit"})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_wms_opname_physical")
                )

                ExposedDropdownMenuBox(expanded = condExpanded, onExpandedChange = { condExpanded = !condExpanded }) {
                    OutlinedTextField(
                        value = conditionInput,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kondisi Fisik Barang") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = condExpanded) },
                        colors = wmsFieldColors(),
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = condExpanded, onDismissRequest = { condExpanded = false }) {
                        WarehouseStandards.ITEM_CONDITIONS.forEach { cond ->
                            DropdownMenuItem(
                                text = { Text(cond) },
                                onClick = {
                                    conditionInput = cond
                                    condExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reasonInput,
                    onValueChange = { reasonInput = it },
                    label = { Text("Catatan Berita Acara Opname") },
                    placeholder = { Text("Misal: Hasil hitung fisik berkala gudang BPBD") },
                    singleLine = true,
                    colors = wmsFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), fontSize = 11.sp, color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val res = onConfirm(
                        selectedCode,
                        physicalInput.toIntOrNull() ?: 0,
                        conditionInput,
                        reasonInput
                    )
                    res.onSuccess { mov ->
                        Toast.makeText(
                            context,
                            "BA Opname ${mov.referenceDocNo} tersimpan! Stok aktual: ${mov.stockAfter} ${mov.unit}.",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismiss()
                    }.onFailure { err ->
                        errorMsg = err.message
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                modifier = Modifier.testTag("btn_confirm_wms_opname")
            ) {
                Text("Simpan Opname", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = Color(0xFF94A3B8))
            }
        }
    )
}

@Composable
private fun wmsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = WmsCyan,
    unfocusedLabelColor = Color(0xFF94A3B8)
)
