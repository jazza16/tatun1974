package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.PoskoHealthSyncStatus
import com.example.data.local.RehabilitationProgressEntity
import com.example.data.repository.IncidentSummaryRepository
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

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
fun RehabilitationProgressPanel(
    officerName: String,
    officerNip: String,
    officerRole: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(context) { AppDatabase.getDatabase(context).rehabilitationDao() }
    val list by dao.observeAllRehab().collectAsStateWithLifecycle(initialValue = emptyList())
    val summaryRepo = remember(context) { IncidentSummaryRepository.getInstance(context) }
    val incidentSummary by summaryRepo.observeSummary().collectAsStateWithLifecycle(initialValue = summaryRepo.getSnapshot())

    LaunchedEffect(list.isEmpty()) {
        if (list.isEmpty()) {
            val seeds = listOf(
                RehabilitationProgressEntity(
                    rehabId = "RHB-TR-001",
                    beneficiaryName = "Zainal Abidin",
                    nikMasked = "170602******0004",
                    damageLevel = "RUSAK_BERAT",
                    villageName = "Desa Tanah Rekah",
                    stimulantAmount = 60_000_000.0,
                    progressPercent = 100,
                    disburseStatus = "SELESAI",
                    officerNip = officerNip.ifBlank { "198803152010011002" },
                    officerName = officerName.ifBlank { "Petugas Rehab" },
                    syncStatus = PoskoHealthSyncStatus.PENDING_RELAY
                ),
                RehabilitationProgressEntity(
                    rehabId = "RHB-TR-002",
                    beneficiaryName = "Bustanul Arifin",
                    nikMasked = "170602******0012",
                    damageLevel = "RUSAK_BERAT",
                    villageName = "Desa Tanah Rekah",
                    stimulantAmount = 60_000_000.0,
                    progressPercent = 75,
                    disburseStatus = "PROSES",
                    officerNip = officerNip.ifBlank { "198803152010011002" },
                    officerName = officerName.ifBlank { "Petugas Rehab" },
                    syncStatus = PoskoHealthSyncStatus.PENDING_RELAY
                ),
                RehabilitationProgressEntity(
                    rehabId = "RHB-PB-003",
                    beneficiaryName = "Siti Aminah",
                    nikMasked = "170602******0023",
                    damageLevel = "RUSAK_SEDANG",
                    villageName = "Desa Pondok Batu",
                    stimulantAmount = 30_000_000.0,
                    progressPercent = 50,
                    disburseStatus = "PROSES",
                    officerNip = officerNip.ifBlank { "198803152010011002" },
                    officerName = officerName.ifBlank { "Petugas Rehab" },
                    syncStatus = PoskoHealthSyncStatus.PENDING_RELAY
                ),
                RehabilitationProgressEntity(
                    rehabId = "RHB-UP-004",
                    beneficiaryName = "Hendra Wijaya",
                    nikMasked = "170602******0035",
                    damageLevel = "RUSAK_RINGAN",
                    villageName = "Desa Ujung Padang",
                    stimulantAmount = 15_000_000.0,
                    progressPercent = 100,
                    disburseStatus = "SELESAI",
                    officerNip = officerNip.ifBlank { "198803152010011002" },
                    officerName = officerName.ifBlank { "Petugas Rehab" },
                    syncStatus = PoskoHealthSyncStatus.PENDING_RELAY
                )
            )
            seeds.forEach { dao.upsertRehab(it) }
        }
    }

    var selectedFilter by remember { mutableStateOf("SEMUA") }
    var showDialog by remember { mutableStateOf(false) }

    var beneficiaryInput by remember { mutableStateOf("") }
    var villageInput by remember { mutableStateOf("") }
    var damageLevelInput by remember { mutableStateOf("RUSAK_BERAT") }
    var amountInput by remember { mutableStateOf("60000000") }
    var progressInput by remember { mutableStateOf("25") }

    val filteredList = remember(list, selectedFilter) {
        if (selectedFilter == "SEMUA") list else list.filter { it.damageLevel == selectedFilter }
    }

    val totalBeneficiaries = maxOf(list.size, incidentSummary.totalRumahRusak)
    val completedRehab = list.count { it.progressPercent >= 100 }
    val totalDisbursed = if (list.isNotEmpty()) {
        list.sumOf { it.stimulantAmount }
    } else {
        (8 * 60_000_000.0) + (19 * 30_000_000.0) + (34 * 15_000_000.0)
    }
    val idrFormat = remember { NumberFormat.getCurrencyInstance(Locale("id", "ID")) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HudVoid)
            .testTag("rehabilitation_progress_panel"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // HEADER
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = HudSurface),
                border = BorderStroke(1.2.dp, HudCyan),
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
                                    .background(HudCyan.copy(alpha = 0.16f))
                            ) {
                                Icon(Icons.Default.Home, contentDescription = null, tint = HudCyan, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "REHABILITASI & STIMULAN RUMAH",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = HudCyan,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Pasca-DALA • RB/RS/RR",
                                    fontSize = 9.5.sp,
                                    color = HudSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = { showDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = HudCyan),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_add_rehab")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = HudVoid, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tambah Data", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HudVoid)
                        }
                    }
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
                RehabHudMetricCard(
                    label = "TOTAL RUMAH",
                    value = "$totalBeneficiaries",
                    subtext = "Data DALA (${incidentSummary.totalRumahRusak} Rmh)",
                    accent = HudCyan,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                RehabHudMetricCard(
                    label = "SELESAI RENOVASI",
                    value = "$completedRehab",
                    subtext = if (completedRehab > 0) "$completedRehab Unit Selesai" else "Tahap Konstruksi",
                    accent = HudGreen,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                RehabHudMetricCard(
                    label = "TOTAL STIMULAN",
                    value = runCatching { idrFormat.format(totalDisbursed) }.getOrElse { "Rp 0" },
                    subtext = "Alokasi DALA (${incidentSummary.totalRumahRusak} Rmh)",
                    accent = HudAmber,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // FILTER CHIPS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RehabFilterChip(label = "Semua", selected = selectedFilter == "SEMUA") { selectedFilter = "SEMUA" }
                RehabFilterChip(label = "Rusak Berat", selected = selectedFilter == "RUSAK_BERAT") { selectedFilter = "RUSAK_BERAT" }
                RehabFilterChip(label = "Rusak Sedang", selected = selectedFilter == "RUSAK_SEDANG") { selectedFilter = "RUSAK_SEDANG" }
                RehabFilterChip(label = "Rusak Ringan", selected = selectedFilter == "RUSAK_RINGAN") { selectedFilter = "RUSAK_RINGAN" }
            }
        }

        // LIST
        item {
            Text(
                text = "DAFTAR PROGRES PENERIMA STIMULAN (${filteredList.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = HudSlate
            )
        }

        if (filteredList.isEmpty()) {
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
                        Text("Belum ada data rehabilitasi rumah tercatat", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Tekan tombol 'Tambah Data' di atas untuk mulai mencatat progres stimulan rumah.", fontSize = 11.sp, color = HudSlate)
                    }
                }
            }
        } else {
            items(filteredList, key = { it.rehabId }) { item ->
                RehabItemCard(item = item, idrFormat = idrFormat, onProgressUpdate = { newPercent ->
                    val status = if (newPercent >= 100) "SELESAI_RENOVASI" else if (newPercent > 0) "DICAIRKAN" else "PENDING"
                    scope.launch {
                        dao.updateProgress(item.rehabId, newPercent, status)
                        Toast.makeText(context, "Progres diperbarui ke $newPercent%", Toast.LENGTH_SHORT).show()
                    }
                })
            }
        }
    }

    if (showDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = HudSurface,
            title = {
                Text(
                    text = "Tambah Rekaman Rehabilitasi Rumah",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HudCyan
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = beneficiaryInput,
                        onValueChange = { beneficiaryInput = it },
                        label = { Text("Nama Kepala Keluarga") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                    OutlinedTextField(
                        value = villageInput,
                        onValueChange = { villageInput = it },
                        label = { Text("Desa / Kelurahan") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Jumlah Dana Stimulan (Rp)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                    OutlinedTextField(
                        value = progressInput,
                        onValueChange = { progressInput = it },
                        label = { Text("Progres Fisik (%) [0 - 100]") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = beneficiaryInput.trim().ifBlank { "Warga Terdampak" }
                        val village = villageInput.trim().ifBlank { "Mukomuko" }
                        val amount = amountInput.toDoubleOrNull() ?: 60000000.0
                        val prog = progressInput.toIntOrNull() ?: 25
                        val id = "REHAB-${System.currentTimeMillis()}"
                        val entity = RehabilitationProgressEntity(
                            rehabId = id,
                            beneficiaryName = name,
                            nikMasked = "170601********12",
                            damageLevel = damageLevelInput,
                            villageName = village,
                            stimulantAmount = amount,
                            progressPercent = prog,
                            disburseStatus = if (prog >= 100) "SELESAI_RENOVASI" else "DICAIRKAN",
                            officerNip = officerNip,
                            officerName = officerName
                        )
                        scope.launch {
                            dao.upsertRehab(entity)
                            showDialog = false
                            beneficiaryInput = ""
                            villageInput = ""
                            Toast.makeText(context, "Data rehabilitasi rumah berhasil disimpan", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HudCyan)
                ) {
                    Text("Simpan", color = HudVoid, fontWeight = FontWeight.Bold)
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
private fun RehabHudMetricCard(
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
                fontSize = 15.sp,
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
private fun RehabFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
        colors = HudFilterChipDefaults.colors(accent = HudCyan),
        border = HudFilterChipDefaults.border(selected = selected, accent = HudCyan),
        modifier = Modifier.heightIn(min = 48.dp)
    )
}

@Composable
private fun RehabItemCard(
    item: RehabilitationProgressEntity,
    idrFormat: NumberFormat,
    onProgressUpdate: (Int) -> Unit
) {
    val levelColor = when (item.damageLevel) {
        "RUSAK_BERAT" -> HudRed
        "RUSAK_SEDANG" -> HudOrange
        else -> HudAmber
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HudSurface,
        border = BorderStroke(1.dp, levelColor.copy(alpha = 0.6f)),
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
                    text = item.beneficiaryName,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = levelColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = item.damageLevel.replace("_", " "),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = levelColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "Desa: ${item.villageName} • NIK: ${item.nikMasked}",
                fontSize = 11.sp,
                color = HudSlate
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Stimulan: ${runCatching { idrFormat.format(item.stimulantAmount) }.getOrElse { "Rp 0" }}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = HudCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Progres: ${item.progressPercent}% (${item.disburseStatus})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (item.progressPercent >= 100) HudGreen else HudAmber,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (item.progressPercent < 50) {
                        OutlinedButton(
                            onClick = { onProgressUpdate(50) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Set 50%", fontSize = 10.sp, color = HudCyan, maxLines = 1, softWrap = false)
                        }
                    }
                    if (item.progressPercent < 100) {
                        OutlinedButton(
                            onClick = { onProgressUpdate(100) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Selesai (100%)", fontSize = 10.sp, color = HudGreen, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
