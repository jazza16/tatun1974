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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Kitchen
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.PoskoHealthSyncStatus
import com.example.data.local.ShelterFacilityEntity
import com.example.data.repository.IncidentSummaryRepository
import com.example.data.repository.PoskoLogisticsRepository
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
fun ShelterFacilityPanel(
    officerName: String,
    officerNip: String,
    officerRole: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(context) { AppDatabase.getDatabase(context).shelterFacilityDao() }
    val facilities by dao.observeAllFacilities().collectAsStateWithLifecycle(initialValue = emptyList())
    val poskoRepo = remember(context) { PoskoLogisticsRepository.getInstance(context) }
    val poskoUnits by poskoRepo.poskoUnits.collectAsStateWithLifecycle()
    val summaryRepo = remember(context) { IncidentSummaryRepository.getInstance(context) }
    val incidentSummary by summaryRepo.observeSummary().collectAsStateWithLifecycle(initialValue = summaryRepo.getSnapshot())

    LaunchedEffect(poskoUnits, facilities.isEmpty()) {
        if (facilities.isEmpty() && poskoUnits.isNotEmpty()) {
            poskoUnits.forEach { unit ->
                val mck = kotlin.math.max(2, unit.totalJiwa / 25)
                val isWaterCritical = unit.district in listOf("Kota Mukomuko", "Teramang Jaya")
                val isOvercapacity = unit.occupancyPercent >= 85 || (unit.maxCapacity in 1..unit.totalJiwa)
                val entity = ShelterFacilityEntity(
                    facilityId = "SHELTER-${unit.poskoId}",
                    poskoId = unit.poskoId,
                    poskoName = unit.poskoName,
                    mckCount = mck,
                    mckStatus = if (isOvercapacity) "PADAT" else "BAIK",
                    cleanWaterStatus = if (isWaterCritical) "KRITIS" else "CUKUP",
                    publicKitchenActive = unit.totalJiwa > 0,
                    capacityMax = if (unit.maxCapacity > 0) unit.maxCapacity else 200,
                    currentOccupancy = unit.totalJiwa,
                    overcapacityAlert = isOvercapacity,
                    catatanFasilitas = if (isWaterCritical) "Perlu droping tangki air bersih tambahan BPBD" else "Fasilitas MCK & sanitasi operasional",
                    petugasNip = officerNip.ifBlank { "198803152010011002" },
                    petugasName = officerName.ifBlank { "Petugas Posko" },
                    syncStatus = PoskoHealthSyncStatus.PENDING_RELAY
                )
                dao.upsertFacility(entity)
            }
        }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var poskoNameInput by remember { mutableStateOf("") }
    var mckCountInput by remember { mutableStateOf("4") }
    var capacityInput by remember { mutableStateOf("150") }
    var occupancyInput by remember { mutableStateOf("85") }
    var cleanWaterStatusInput by remember { mutableStateOf("CUKUP") }
    var kitchenActiveInput by remember { mutableStateOf(true) }
    var catatanInput by remember { mutableStateOf("") }

    val totalShelters = maxOf(facilities.size, incidentSummary.totalPoskoAktif)
    val overcapacityCount = if (facilities.isNotEmpty()) {
        facilities.count { it.currentOccupancy > it.capacityMax || it.overcapacityAlert }
    } else {
        incidentSummary.shelterOvercapacityCount
    }
    val waterCriticalCount = if (facilities.isNotEmpty()) {
        facilities.count { it.cleanWaterStatus != "CUKUP" }
    } else {
        incidentSummary.shelterWaterCriticalCount
    }
    val activeKitchenCount = if (facilities.isNotEmpty()) {
        facilities.count { it.publicKitchenActive }
    } else {
        poskoUnits.count { it.totalJiwa > 0 }.coerceAtLeast(3)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HudVoid)
            .testTag("shelter_facility_panel"),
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
                                    text = "MONITORING KAPASITAS & FASILITAS SHELTER",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = HudCyan,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "MCK • Air Bersih • Dapur Umum",
                                    fontSize = 9.5.sp,
                                    color = HudSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = HudCyan),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_add_shelter_facility")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = HudVoid, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tambah Posko", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HudVoid)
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
                HudMetricCard(
                    label = "TOTAL POSKO",
                    value = "$totalShelters",
                    subtext = "Shelter Aktif",
                    accent = HudCyan,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                HudMetricCard(
                    label = "OVERCAPACITY",
                    value = "$overcapacityCount",
                    subtext = if (overcapacityCount > 0) "Perhatian Khusus" else "Aman",
                    accent = if (overcapacityCount > 0) HudRed else HudGreen,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                HudMetricCard(
                    label = "AIR BERSIH KRITIS",
                    value = "$waterCriticalCount",
                    subtext = "Perlu Suplai",
                    accent = if (waterCriticalCount > 0) HudOrange else HudGreen,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // LIST
        item {
            Text(
                text = "DAFTAR FASILITAS & KAPASITAS POSKO",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = HudSlate
            )
        }

        if (facilities.isEmpty()) {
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
                        Text("Belum ada data fasilitas shelter tercatat", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Tekan tombol 'Tambah Posko' di atas untuk mencatat kapasitas, MCK, dan air bersih.", fontSize = 11.sp, color = HudSlate)
                    }
                }
            }
        } else {
            items(facilities, key = { it.facilityId }) { item ->
                ShelterFacilityCard(facility = item)
            }
        }
    }

    if (showAddDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = HudSurface,
            title = {
                Text(
                    text = "Tambah/Update Fasilitas Posko",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HudCyan
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = poskoNameInput,
                        onValueChange = { poskoNameInput = it },
                        label = { Text("Nama Posko / Lokasi Shelter") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                    OutlinedTextField(
                        value = mckCountInput,
                        onValueChange = { mckCountInput = it },
                        label = { Text("Jumlah Unit MCK") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = capacityInput,
                            onValueChange = { capacityInput = it },
                            label = { Text("Kapasitas Maks") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                        )
                        OutlinedTextField(
                            value = occupancyInput,
                            onValueChange = { occupancyInput = it },
                            label = { Text("Pengungsi Saat Ini") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                        )
                    }
                    OutlinedTextField(
                        value = catatanInput,
                        onValueChange = { catatanInput = it },
                        label = { Text("Catatan Fasilitas (Opsional)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = poskoNameInput.trim().ifBlank { "Posko Pengungsian Utama" }
                        val mck = mckCountInput.toIntOrNull() ?: 4
                        val maxCap = capacityInput.toIntOrNull() ?: 100
                        val occ = occupancyInput.toIntOrNull() ?: 50
                        val id = "SHELTER-${System.currentTimeMillis()}"
                        val entity = ShelterFacilityEntity(
                            facilityId = id,
                            poskoId = "POSKO-01",
                            poskoName = name,
                            mckCount = mck,
                            mckStatus = if (occ > maxCap) "PADAT" else "BAIK",
                            cleanWaterStatus = "CUKUP",
                            publicKitchenActive = true,
                            capacityMax = maxCap,
                            currentOccupancy = occ,
                            overcapacityAlert = occ > maxCap,
                            catatanFasilitas = catatanInput.trim().ifBlank { null },
                            petugasNip = officerNip,
                            petugasName = officerName
                        )
                        scope.launch {
                            dao.upsertFacility(entity)
                            showAddDialog = false
                            poskoNameInput = ""
                            catatanInput = ""
                            Toast.makeText(context, "Fasilitas shelter berhasil dicatat", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HudCyan)
                ) {
                    Text("Simpan", color = HudVoid, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddDialog = false }) {
                    Text("Batal", color = HudSlate)
                }
            }
        )
    }
}

@Composable
private fun HudMetricCard(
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
                color = Color.White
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
private fun ShelterFacilityCard(facility: ShelterFacilityEntity) {
    val isOver = facility.currentOccupancy > facility.capacityMax || facility.overcapacityAlert
    val statusColor = if (isOver) HudRed else HudGreen
    val timeLabel = remember(facility.timestamp) {
        val fmt = SimpleDateFormat("dd/MM HH:mm", Locale("id", "ID"))
        fmt.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        fmt.format(Date(facility.timestamp))
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HudSurface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.6f)),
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
                    text = facility.poskoName,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = if (isOver) "OVERCAPACITY" else "AMAN / NORMAL",
                        fontSize = 9.sp,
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kapasitas: ${facility.currentOccupancy} / ${facility.capacityMax} Jiwa",
                    fontSize = 11.sp,
                    color = HudSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "MCK: ${facility.mckCount} Unit (${facility.mckStatus})",
                    fontSize = 11.sp,
                    color = HudCyan,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Air Bersih: ${facility.cleanWaterStatus} • Dapur Umum: ${if (facility.publicKitchenActive) "Aktif" else "Nonaktif"}",
                    fontSize = 10.5.sp,
                    color = Color(0xFFCBD5E1),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = timeLabel,
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HudSlate,
                    maxLines = 1,
                    softWrap = false
                )
            }

            facility.catatanFasilitas?.let { note ->
                if (note.isNotBlank()) {
                    Text(
                        text = "Catatan: $note",
                        fontSize = 10.sp,
                        color = HudAmber,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                    )
                }
            }
        }
    }
}
