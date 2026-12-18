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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.ClusteredOpdCoordinationEntity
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
fun ClusteredOpdCoordinationPanel(
    officerName: String,
    officerNip: String,
    officerRole: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dao = remember(context) { AppDatabase.getDatabase(context).clusteredOpdDao() }
    val list by dao.observeAllCoordinations().collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedFilter by remember { mutableStateOf("SEMUA") }
    var showDialog by remember { mutableStateOf(false) }

    var taskTitleInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }
    var clusterInput by remember { mutableStateOf("KESEHATAN_DINKES") }
    var agencyInput by remember { mutableStateOf("Dinas Kesehatan Kab. Mukomuko") }

    val filteredList = remember(list, selectedFilter) {
        if (selectedFilter == "SEMUA") list else list.filter { it.clusterName == selectedFilter }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HudVoid)
            .testTag("clustered_opd_panel"),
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
                                Icon(Icons.Default.Group, contentDescription = null, tint = HudCyan, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "KOORDINASI KLASTER LINTAS OPD",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = HudCyan,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Dinkes • PUPR • Dinsos • TNI/Polri",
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
                                .testTag("btn_add_opd_task")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = HudVoid, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tugas Baru", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HudVoid)
                        }
                    }
                }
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
                ClusteredFilterChip(label = "Semua", selected = selectedFilter == "SEMUA") { selectedFilter = "SEMUA" }
                ClusteredFilterChip(label = "Dinkes", selected = selectedFilter == "KESEHATAN_DINKES") { selectedFilter = "KESEHATAN_DINKES" }
                ClusteredFilterChip(label = "PUPR", selected = selectedFilter == "INFRASTRUKTUR_PUPR") { selectedFilter = "INFRASTRUKTUR_PUPR" }
                ClusteredFilterChip(label = "Dinsos", selected = selectedFilter == "SOSIAL_DINSOS") { selectedFilter = "SOSIAL_DINSOS" }
            }
        }

        // LIST
        item {
            Text(
                text = "DAFTAR TUGAS KLASTER INSTANSI (${filteredList.size})",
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
                        Text("Belum ada tugas koordinasi klaster", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Tekan 'Tugas Baru' di atas untuk memulai penugasan lintas instansi.", fontSize = 11.sp, color = HudSlate)
                    }
                }
            }
        } else {
            items(filteredList, key = { it.coordinationId }) { item ->
                ClusteredTaskCard(item = item, onStatusChange = { newStatus ->
                    scope.launch {
                        dao.updateStatus(item.coordinationId, newStatus)
                        Toast.makeText(context, "Status tugas diperbarui ke $newStatus", Toast.LENGTH_SHORT).show()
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
                    text = "Buat Tugas Lintas Klaster OPD",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HudCyan
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = taskTitleInput,
                        onValueChange = { taskTitleInput = it },
                        label = { Text("Judul Penugasan / Permintaan Bantuan") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                    OutlinedTextField(
                        value = agencyInput,
                        onValueChange = { agencyInput = it },
                        label = { Text("Instansi Tujuan (Dinkes/PUPR/Dinsos)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it },
                        label = { Text("Deskripsi / Kebutuhan Lapangan") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val title = taskTitleInput.trim().ifBlank { "Pengiriman Tim Medis Darurat" }
                        val desc = descInput.trim().ifBlank { "Dibutuhkan penanganan cepat di lokasi posko." }
                        val id = "OPD-${System.currentTimeMillis()}"
                        val entity = ClusteredOpdCoordinationEntity(
                            coordinationId = id,
                            clusterName = clusterInput,
                            taskTitle = title,
                            description = desc,
                            priority = "TINGGI",
                            assignedAgency = agencyInput.trim().ifBlank { "Dinas Kesehatan" },
                            status = "PENDING",
                            officerNip = officerNip,
                            officerName = officerName
                        )
                        scope.launch {
                            dao.upsertCoordination(entity)
                            showDialog = false
                            taskTitleInput = ""
                            descInput = ""
                            Toast.makeText(context, "Tugas klaster berhasil diterbitkan", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HudCyan)
                ) {
                    Text("Terbitkan", color = HudVoid, fontWeight = FontWeight.Bold)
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
private fun ClusteredFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 11.sp) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = HudCard,
            selectedContainerColor = HudCyan.copy(alpha = 0.2f),
            labelColor = HudSlate,
            selectedLabelColor = HudCyan
        ),
        border = BorderStroke(1.dp, if (selected) HudCyan else HudBorder)
    )
}

@Composable
private fun ClusteredTaskCard(item: ClusteredOpdCoordinationEntity, onStatusChange: (String) -> Unit) {
    val statusColor = when (item.status) {
        "SELESAI" -> HudGreen
        "DIPROSES" -> HudAmber
        else -> HudOrange
    }
    val timeLabel = remember(item.timestamp) {
        val fmt = SimpleDateFormat("dd/MM HH:mm", Locale("id", "ID"))
        fmt.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        fmt.format(Date(item.timestamp))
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
                    text = item.taskTitle,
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
                        text = item.status,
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

            Text(
                text = "Instansi: ${item.assignedAgency} • Klaster: ${item.clusterName}",
                fontSize = 11.sp,
                color = HudCyan
            )

            Text(
                text = item.description,
                fontSize = 11.sp,
                color = Color(0xFFCBD5E1),
                lineHeight = 15.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Oleh: ${item.officerName} • $timeLabel",
                    fontSize = 9.5.sp,
                    color = HudSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (item.status != "SELESAI") {
                        OutlinedButton(
                            onClick = { onStatusChange(if (item.status == "PENDING") "DIPROSES" else "SELESAI") },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (item.status == "PENDING") "Proses" else "Selesaikan",
                                fontSize = 10.sp,
                                color = HudCyan,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}
