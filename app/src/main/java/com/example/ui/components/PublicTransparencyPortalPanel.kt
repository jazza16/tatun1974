package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.local.PublicTransparencySummaryEntity
import com.example.data.repository.IncidentSummaryRepository
import com.example.model.BudgetPlanStatus
import com.example.model.EmergencyBudgetEvaluator
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val HudVoid = Color(0xFF070B12)
private val HudSurface = Color(0xFF0F172A)
private val HudCard = Color(0xFF162033)
private val HudBorder = Color(0xFF283548)
private val HudCyan = Color(0xFF22D3EE)
private val HudGreen = Color(0xFF22C55E)
private val HudAmber = Color(0xFFFBBF24)
private val HudOrange = Color(0xFFF97316)
private val HudRed = Color(0xFFEF4444)
private val HudSlate = Color(0xFF94A3B8)

@Composable
fun PublicTransparencyPortalPanel(
    officerName: String,
    officerNip: String,
    officerRole: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(context) { AppDatabase.getDatabase(context).publicTransparencyDao() }
    val budgetDao = remember(context) { AppDatabase.getDatabase(context).emergencyBudgetDao() }
    val summaryRepo = remember(context) { IncidentSummaryRepository.getInstance(context) }
    val summaries by dao.observeAllSummaries().collectAsStateWithLifecycle(initialValue = emptyList())
    val budgetPlans by budgetDao.observePlans().collectAsStateWithLifecycle(initialValue = emptyList())
    val budgetExpenses by budgetDao.observeExpenses().collectAsStateWithLifecycle(initialValue = emptyList())
    val liveSsot by summaryRepo.observeSummary().collectAsStateWithLifecycle(
        initialValue = remember(summaryRepo) { summaryRepo.getSnapshot() }
    )

    val approvedPlanIds = remember(budgetPlans) {
        budgetPlans.filter {
            it.status == BudgetPlanStatus.DISETUJUI.code || it.status == BudgetPlanStatus.SELESAI_LPJ.code
        }.map { it.planId }.toSet()
    }
    val totalApprovedBttDspPagu = remember(budgetPlans, approvedPlanIds) {
        budgetPlans.filter { it.planId in approvedPlanIds }.sumOf { it.totalPaguRupiah.coerceAtLeast(0L) }
    }
    val totalRealizedBttDsp = remember(budgetExpenses, approvedPlanIds) {
        budgetExpenses.filter { approvedPlanIds.isEmpty() || it.planId in approvedPlanIds }
            .sumOf { it.amountRupiah.coerceAtLeast(0L) }
    }
    val bttDspAbsorptionPct = remember(totalApprovedBttDspPagu, totalRealizedBttDsp) {
        if (totalApprovedBttDspPagu > 0L) {
            ((totalRealizedBttDsp.toDouble() / totalApprovedBttDspPagu.toDouble()) * 100.0).toInt().coerceIn(0, 999)
        } else 0
    }

    var showDialog by remember { mutableStateOf(false) }
    var districtInput by remember { mutableStateOf(liveSsot.primaryDistrict) }
    var refugeesInput by remember { mutableStateOf(liveSsot.totalPengungsi.toString()) }
    var heavyInput by remember { mutableStateOf(liveSsot.houseHeavyDamaged.toString()) }
    var moderateInput by remember { mutableStateOf(liveSsot.houseModerateDamaged.toString()) }
    var lightInput by remember { mutableStateOf(liveSsot.houseLightDamaged.toString()) }
    var logisticInput by remember { mutableStateOf(liveSsot.totalLogistikTersalur.toString()) }

    val totalRefugees = summaries.sumOf { it.totalRefugees }
    val totalHousesDamaged = summaries.sumOf { it.housesHeavyDamaged + it.housesModerateDamaged + it.housesLightDamaged }
    val totalLogistic = summaries.sumOf { it.logisticPackagesDistributed }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HudVoid)
            .testTag("public_transparency_portal_panel"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // HEADER & UU PDP NOTICE
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = HudSurface),
                border = BorderStroke(1.2.dp, HudCyan),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    .background(HudCyan.copy(alpha = 0.16f))
                            ) {
                                Icon(Icons.Default.Public, contentDescription = null, tint = HudCyan, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PORTAL TRANSPARANSI PUBLIK",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = HudCyan,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Tanpa PII (UU PDP No. 27/2022)",
                                    fontSize = 9.5.sp,
                                    color = HudSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = {
                                districtInput = liveSsot.primaryDistrict
                                refugeesInput = liveSsot.totalPengungsi.toString()
                                heavyInput = liveSsot.houseHeavyDamaged.toString()
                                moderateInput = liveSsot.houseModerateDamaged.toString()
                                lightInput = liveSsot.houseLightDamaged.toString()
                                logisticInput = liveSsot.totalLogistikTersalur.toString()
                                showDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = HudCyan),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_add_transparency_summary")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = HudVoid, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Input Agregat", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HudVoid)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF0369A1).copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = HudCyan, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Privasi Terjaga: Seluruh data disajikan secara kolektif per kecamatan tanpa menampilkan NIK, nomor telepon, atau nama individu pengungsi.",
                                fontSize = 10.5.sp,
                                color = Color(0xFFE2E8F0),
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }

        // LIVE SSOT READ-ONLY CARD (PUSDALOPS & DALA)
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = HudCard,
                border = BorderStroke(1.dp, HudGreen.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_transparency_live_ssot")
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
                        Text(
                            text = "RINGKASAN SSOT LIVE (PUSDALOPS & DALA)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            color = HudGreen,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = HudGreen.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "NON-PII • OTOMATIS",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                color = HudGreen,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${liveSsot.totalPoskoAktif} Posko Aktif • ${liveSsot.totalPengungsi} Pengungsi • ${liveSsot.totalKelompokRentan} Kelompok Rentan • ${liveSsot.totalLogistikTersalur} Paket Salur",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                    Text(
                        text = "Kerusakan DALA (${liveSsot.primaryDistrict}): ${liveSsot.totalRumahRusak} Rumah (RB ${liveSsot.houseHeavyDamaged} • RS ${liveSsot.houseModerateDamaged} • RR ${liveSsot.houseLightDamaged})",
                        fontSize = 11.sp,
                        color = HudAmber
                    )
                    Text(
                        text = "Sumber: ${liveSsot.dataSourceLabel} • KLB: ${liveSsot.statusKlbRingkas} (${liveSsot.lastUpdatedIso})",
                        fontSize = 9.5.sp,
                        color = HudSlate
                    )
                }
            }
        }

        // SUMMARY METRICS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TransparencyHudMetricCard(
                    label = "TOTAL PENGUNGSI",
                    value = "$totalRefugees Jiwa",
                    subtext = "Agregat Wilayah",
                    accent = HudCyan,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                TransparencyHudMetricCard(
                    label = "RUMAH RUSAK",
                    value = "$totalHousesDamaged Unit",
                    subtext = "RB + RS + RR",
                    accent = HudOrange,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                TransparencyHudMetricCard(
                    label = "LOGISTIK SALUR",
                    value = "$totalLogistic Paket",
                    subtext = "Distribusi Tepat Sasaran",
                    accent = HudGreen,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // AGREGAT ANONIM BTT/DSP (KHUSUS PORTAL TRANSPARANSI PUBLIK — NON-PII)
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = HudCard,
                border = BorderStroke(1.dp, HudAmber.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_transparency_btt_dsp_aggregate")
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
                        Text(
                            text = "AGREGAT ANGGARAN BTT / DSP (NON-PII)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            color = HudAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = HudAmber.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "SERAPAN $bttDspAbsorptionPct%",
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                color = HudAmber,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pagu Disetujui", fontSize = 9.5.sp, color = HudSlate)
                            Text(
                                text = EmergencyBudgetEvaluator.formatRupiah(totalApprovedBttDspPagu),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Total Realisasi", fontSize = 9.5.sp, color = HudSlate)
                            Text(
                                text = EmergencyBudgetEvaluator.formatRupiah(totalRealizedBttDsp),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace,
                                color = HudGreen,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "Hanya menampilkan total agregat anonim tanpa nama vendor, nomor SPJ, atau identitas petugas (PP 22/2008 & UU PDP 27/2022).",
                        fontSize = 9.sp,
                        color = HudSlate,
                        lineHeight = 12.5.sp
                    )
                }
            }
        }

        // LIST
        item {
            Text(
                text = "STATISTIK AGREGAT PER KECAMATAN (${summaries.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = HudSlate
            )
        }

        if (summaries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = HudSurface,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = HudSlate, modifier = Modifier.size(24.dp))
                        Text("Belum ada data agregat publik tercatat", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Gunakan tombol 'Input Agregat' di atas untuk mempublikasikan rekap wilayah.", fontSize = 11.sp, color = HudSlate)
                    }
                }
            }
        } else {
            items(summaries, key = { it.summaryId }) { item ->
                TransparencySummaryCard(item = item)
            }
        }
    }

    if (showDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = HudSurface,
            title = {
                Text(
                    text = "Input Agregat Kecamatan (Tanpa PII)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HudCyan
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = districtInput,
                        onValueChange = { districtInput = it },
                        label = { Text("Nama Kecamatan (Contoh: Kota Mukomuko)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                    OutlinedTextField(
                        value = refugeesInput,
                        onValueChange = { refugeesInput = it },
                        label = { Text("Total Pengungsi (Jiwa)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = heavyInput,
                            onValueChange = { heavyInput = it },
                            label = { Text("Rusak Berat") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                        )
                        OutlinedTextField(
                            value = moderateInput,
                            onValueChange = { moderateInput = it },
                            label = { Text("Rusak Sedang") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                        )
                        OutlinedTextField(
                            value = lightInput,
                            onValueChange = { lightInput = it },
                            label = { Text("Rusak Ringan") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                        )
                    }
                    OutlinedTextField(
                        value = logisticInput,
                        onValueChange = { logisticInput = it },
                        label = { Text("Paket Logistik Disalurkan") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val district = districtInput.trim().ifBlank { "Kec. Kota Mukomuko" }
                        val ref = refugeesInput.toIntOrNull() ?: 100
                        val heavy = heavyInput.toIntOrNull() ?: 10
                        val mod = moderateInput.toIntOrNull() ?: 20
                        val light = lightInput.toIntOrNull() ?: 30
                        val log = logisticInput.toIntOrNull() ?: 150
                        val id = "SUM-${System.currentTimeMillis()}"
                        val entity = PublicTransparencySummaryEntity(
                            summaryId = id,
                            districtName = district,
                            totalRefugees = ref,
                            housesHeavyDamaged = heavy,
                            housesModerateDamaged = mod,
                            housesLightDamaged = light,
                            logisticPackagesDistributed = log
                        )
                        scope.launch {
                            dao.upsertSummary(entity)
                            showDialog = false
                            districtInput = ""
                            Toast.makeText(context, "Agregat transparansi berhasil diperbarui", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HudCyan)
                ) {
                    Text("Publikasikan", color = HudVoid, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDialog = false }) {
                    Text("Batal", color = HudSlate)
                }
            }
        )
    }
}

@Composable
private fun TransparencyHudMetricCard(
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HudCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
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
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                fontSize = 9.sp,
                color = HudSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TransparencySummaryCard(item: PublicTransparencySummaryEntity) {
    val timeLabel = remember(item.lastUpdated) {
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("id", "ID"))
        fmt.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        fmt.format(Date(item.lastUpdated))
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HudSurface,
        border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.districtName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = HudCyan.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "AGREGAT AMAN PII",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = HudCyan,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "Total Pengungsi: ${item.totalRefugees} Jiwa • Logistik Salur: ${item.logisticPackagesDistributed} Paket",
                fontSize = 11.5.sp,
                color = Color(0xFFCBD5E1)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Kerusakan Rumah: Berat (${item.housesHeavyDamaged}) • Sedang (${item.housesModerateDamaged}) • Ringan (${item.housesLightDamaged})",
                    fontSize = 11.sp,
                    color = HudAmber
                )
            }

            Text(
                text = "Pembaruan Terakhir: $timeLabel WIB",
                fontSize = 9.5.sp,
                color = HudSlate
            )
        }
    }
}
