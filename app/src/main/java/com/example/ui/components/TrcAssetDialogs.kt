package com.example.ui.components

import android.app.DatePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TrcAssetCategory
import com.example.data.local.TrcAssetDao
import com.example.data.local.TrcAssetEntity
import com.example.data.local.TrcAssetLogType
import com.example.data.local.TrcAssetSyncStatus
import com.example.util.QrCodeGenerator
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val DlgBg = Color(0xFF0F172A)
private val DlgCard = Color(0xFF162033)
private val DlgBorder = Color(0xFF283548)
private val DlgCyan = Color(0xFF22D3EE)
private val DlgGreen = Color(0xFF22C55E)
private val DlgAmber = Color(0xFFFBBF24)
private val DlgOrange = Color(0xFFF97316)
private val DlgRed = Color(0xFFEF4444)
private val DlgSlate = Color(0xFF94A3B8)

internal data class AssetCategoryOption(
    val code: String,
    val label: String
)

internal val ASSET_CATEGORY_OPTIONS = listOf(
    AssetCategoryOption(TrcAssetCategory.PERAHU_KARET, "Perahu Karet"),
    AssetCategoryOption(TrcAssetCategory.GENSET, "Genset"),
    AssetCategoryOption(TrcAssetCategory.POMPA_AIR, "Pompa Air"),
    AssetCategoryOption(TrcAssetCategory.CHAINSAW, "Chainsaw"),
    AssetCategoryOption(TrcAssetCategory.KENDARAAN, "Kendaraan"),
    AssetCategoryOption(TrcAssetCategory.KOMUNIKASI, "Komunikasi"),
    AssetCategoryOption(TrcAssetCategory.LAINNYA, "Lainnya")
)

internal fun assetCategoryLabel(category: String): String =
    ASSET_CATEGORY_OPTIONS.firstOrNull { it.code == category }?.label ?: category

internal fun formatAssetDateTime(millis: Long?): String {
    if (millis == null || millis <= 0L) return "-"
    return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(Date(millis))
}

internal fun formatAssetDateOnly(millis: Long?): String {
    if (millis == null || millis <= 0L) return "-"
    return SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(millis))
}

@Composable
private fun hudInputColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = DlgCyan,
    unfocusedBorderColor = DlgBorder,
    focusedLabelColor = DlgCyan,
    unfocusedLabelColor = DlgSlate,
    cursorColor = DlgCyan,
    focusedContainerColor = DlgCard,
    unfocusedContainerColor = DlgCard
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrcAssetFormDialog(
    initialAsset: TrcAssetEntity?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: String,
        brandType: String,
        serialOrPlate: String,
        yearAcquired: Int?,
        storageLocation: String,
        notes: String?
    ) -> Unit
) {
    var name by remember(initialAsset) { mutableStateOf(initialAsset?.name.orEmpty()) }
    var category by remember(initialAsset) { mutableStateOf(initialAsset?.category ?: TrcAssetCategory.PERAHU_KARET) }
    var brandType by remember(initialAsset) { mutableStateOf(initialAsset?.brandType.orEmpty()) }
    var serialOrPlate by remember(initialAsset) { mutableStateOf(initialAsset?.serialOrPlate.orEmpty()) }
    var yearText by remember(initialAsset) { mutableStateOf(initialAsset?.yearAcquired?.toString().orEmpty()) }
    var storageLocation by remember(initialAsset) { mutableStateOf(initialAsset?.storageLocation.orEmpty()) }
    var notes by remember(initialAsset) { mutableStateOf(initialAsset?.notes.orEmpty()) }
    var catExpanded by remember { mutableStateOf(false) }

    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DlgBg,
        titleContentColor = Color.White,
        title = {
            Text(
                text = if (initialAsset == null) "Tambah Aset / Alat TRC" else "Edit Aset ${initialAsset.assetId}",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = DlgCyan
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Alat / Aset *") },
                    singleLine = true,
                    colors = hudInputColors(),
                    modifier = Modifier.fillMaxWidth().testTag("input_asset_name")
                )

                ExposedDropdownMenuBox(
                    expanded = catExpanded,
                    onExpandedChange = { catExpanded = !catExpanded }
                ) {
                    OutlinedTextField(
                        value = assetCategoryLabel(category),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kategori Aset") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catExpanded) },
                        colors = hudInputColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = catExpanded,
                        onDismissRequest = { catExpanded = false },
                        containerColor = DlgCard
                    ) {
                        ASSET_CATEGORY_OPTIONS.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt.label, color = Color.White, fontSize = 13.sp) },
                                onClick = {
                                    category = opt.code
                                    catExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = brandType,
                    onValueChange = { brandType = it },
                    label = { Text("Merk / Tipe *") },
                    singleLine = true,
                    colors = hudInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = serialOrPlate,
                    onValueChange = { serialOrPlate = it },
                    label = { Text("Nomor Seri / Plat Kendaraan *") },
                    singleLine = true,
                    colors = hudInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Tahun") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = hudInputColors(),
                        modifier = Modifier.weight(0.38f)
                    )
                    OutlinedTextField(
                        value = storageLocation,
                        onValueChange = { storageLocation = it },
                        label = { Text("Lokasi Gudang *") },
                        singleLine = true,
                        colors = hudInputColors(),
                        modifier = Modifier.weight(0.62f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Teknis") },
                    maxLines = 3,
                    colors = hudInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank() || storageLocation.isBlank()) {
                        Toast.makeText(context, "Nama alat dan lokasi gudang wajib diisi.", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    onSave(
                        name.trim(),
                        category,
                        brandType.trim().ifBlank { "-" },
                        serialOrPlate.trim().ifBlank { "-" },
                        yearText.toIntOrNull(),
                        storageLocation.trim(),
                        notes.trim().ifBlank { null }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = DlgCyan, contentColor = Color(0xFF070B12)),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Simpan", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal", color = DlgSlate)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrcAssetCheckoutDialog(
    asset: TrcAssetEntity,
    defaultIncidentId: String?,
    currentLat: Double?,
    currentLon: Double?,
    onRefreshGps: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (incidentId: String, conditionBefore: String, notes: String?) -> Unit
) {
    var incidentText by remember(asset.assetId, defaultIncidentId) {
        mutableStateOf(defaultIncidentId.orEmpty().ifBlank { "OPS-TRC-${asset.assetId.takeLast(4)}" })
    }
    var selectedCondition by remember { mutableStateOf("Baik") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DlgBg,
        title = {
            Text(
                text = "Tugaskan Aset (Checkout)",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = DlgAmber
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${asset.name} (${asset.assetId})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = incidentText,
                    onValueChange = { incidentText = it },
                    label = { Text("ID Insiden / Operasi *") },
                    singleLine = true,
                    colors = hudInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Kondisi Sebelum Ditugaskan:", color = DlgSlate, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Baik", "Perlu Perhatian").forEach { option ->
                        FilterChip(
                            selected = selectedCondition == option,
                            onClick = { selectedCondition = option },
                            label = { Text(option, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DlgAmber.copy(alpha = 0.2f),
                                selectedLabelColor = DlgAmber,
                                containerColor = DlgCard,
                                labelColor = Color.White
                            )
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = DlgCard,
                    border = BorderStroke(1.dp, DlgBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.GpsFixed, contentDescription = "Koordinat GPS", tint = DlgCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (currentLat != null && currentLon != null) {
                                    "GPS: %.5f, %.5f".format(Locale.US, currentLat, currentLon)
                                } else {
                                    "GPS: belum terkunci"
                                },
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White
                            )
                        }
                        TextButton(onClick = onRefreshGps) {
                            Text("Ambil GPS", fontSize = 11.sp, color = DlgCyan)
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Penugasan") },
                    maxLines = 2,
                    colors = hudInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(incidentText.trim(), selectedCondition, notes.trim().ifBlank { null }) },
                colors = ButtonDefaults.buttonColors(containerColor = DlgAmber, contentColor = Color(0xFF070B12)),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Checkout Aset", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal", color = DlgSlate)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrcAssetCheckinDialog(
    asset: TrcAssetEntity,
    currentLat: Double?,
    currentLon: Double?,
    onRefreshGps: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (conditionAfter: String, notes: String?) -> Unit
) {
    var selectedCondition by remember { mutableStateOf("Baik") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DlgBg,
        title = {
            Text(
                text = "Kembalikan Aset (Checkin)",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = DlgGreen
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("${asset.name} (${asset.assetId})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("Kondisi Setelah Penggunaan:", color = DlgSlate, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Baik", "Perlu Servis", "Rusak").forEach { option ->
                        val color = when (option) {
                            "Rusak" -> DlgRed
                            "Perlu Servis" -> DlgOrange
                            else -> DlgGreen
                        }
                        FilterChip(
                            selected = selectedCondition == option,
                            onClick = { selectedCondition = option },
                            label = { Text(option, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = color.copy(alpha = 0.22f),
                                selectedLabelColor = color,
                                containerColor = DlgCard,
                                labelColor = Color.White
                            )
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = DlgCard,
                    border = BorderStroke(1.dp, DlgBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.GpsFixed, contentDescription = "Koordinat GPS", tint = DlgCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (currentLat != null && currentLon != null) {
                                    "GPS: %.5f, %.5f".format(Locale.US, currentLat, currentLon)
                                } else {
                                    "GPS: belum terkunci"
                                },
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White
                            )
                        }
                        TextButton(onClick = onRefreshGps) {
                            Text("Ambil GPS", fontSize = 11.sp, color = DlgCyan)
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Kondisi / Temuan") },
                    maxLines = 2,
                    colors = hudInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedCondition, notes.trim().ifBlank { null }) },
                colors = ButtonDefaults.buttonColors(containerColor = DlgGreen, contentColor = Color(0xFF070B12)),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Checkin Aset", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal", color = DlgSlate)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrcAssetScheduleServiceDialog(
    asset: TrcAssetEntity,
    onDismiss: () -> Unit,
    onConfirm: (nextServiceDate: Long, vendor: String?, cost: Long?, notes: String?) -> Unit
) {
    val context = LocalContext.current
    val defaultNextMillis = remember(asset) {
        asset.nextServiceDate ?: (System.currentTimeMillis() + 30L * 24L * 60L * 60L * 1000L)
    }
    var selectedEpoch by remember(asset) { mutableLongStateOf(defaultNextMillis) }
    var epochInput by remember(asset) { mutableStateOf(defaultNextMillis.toString()) }
    var vendor by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    fun openDatePicker() {
        val cal = Calendar.getInstance().apply { timeInMillis = selectedEpoch }
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val chosen = Calendar.getInstance().apply {
                    set(year, month, dayOfMonth, 9, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                selectedEpoch = chosen
                epochInput = chosen.toString()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DlgBg,
        title = {
            Text(
                text = "Jadwalkan Servis / Pemeliharaan",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = DlgOrange
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${asset.name} (${asset.assetId})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    onClick = ::openDatePicker,
                    border = BorderStroke(1.dp, DlgOrange),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = "Pilih Tanggal Servis", tint = DlgOrange, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Servis Berikutnya: ${formatAssetDateOnly(selectedEpoch)}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7 to "+7 Hari", 30 to "+30 Hari", 90 to "+90 Hari").forEach { (days, lbl) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                val nextMs = System.currentTimeMillis() + days.toLong() * 24L * 60L * 60L * 1000L
                                selectedEpoch = nextMs
                                epochInput = nextMs.toString()
                            },
                            label = { Text(lbl, fontSize = 10.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(containerColor = DlgCard, labelColor = DlgOrange)
                        )
                    }
                }
                OutlinedTextField(
                    value = epochInput,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }
                        epochInput = digits
                        digits.toLongOrNull()?.takeIf { it > 0L }?.let { selectedEpoch = it }
                    },
                    label = { Text("Epoch Timestamp (ms)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = hudInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = vendor,
                    onValueChange = { vendor = it },
                    label = { Text("Bengkel / Vendor") },
                    singleLine = true,
                    colors = hudInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Estimasi Biaya (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = hudInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Pekerjaan Servis") },
                    maxLines = 2,
                    colors = hudInputColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resolvedEpoch = epochInput.toLongOrNull()?.takeIf { it > 0L } ?: selectedEpoch
                    onConfirm(
                        resolvedEpoch,
                        vendor.trim().ifBlank { null },
                        costText.toLongOrNull(),
                        notes.trim().ifBlank { null }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = DlgOrange, contentColor = Color(0xFF070B12)),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Simpan Jadwal", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal", color = DlgSlate)
            }
        }
    )
}

@Composable
internal fun TrcAssetHistoryDialog(
    asset: TrcAssetEntity,
    dao: TrcAssetDao,
    onDismiss: () -> Unit
) {
    val logs by dao.getLogsForAssetFlow(asset.assetId).collectAsState(initial = emptyList())
    val currencyFmt = remember { NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DlgBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.History, contentDescription = "Riwayat Aset", tint = DlgCyan, modifier = Modifier.size(20.dp))
                Column {
                    Text("Riwayat Aset & Pemeliharaan", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text("${asset.name} (${asset.assetId})", fontSize = 11.sp, color = DlgCyan, fontFamily = FontFamily.Monospace)
                }
            }
        },
        text = {
            if (logs.isEmpty()) {
                Text(
                    text = "Belum ada riwayat checkout, checkin, atau servis untuk aset ini.",
                    color = DlgSlate,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(logs, key = { it.logId }) { log ->
                        val typeColor = when (log.type) {
                            TrcAssetLogType.CHECKOUT -> DlgAmber
                            TrcAssetLogType.CHECKIN -> DlgGreen
                            TrcAssetLogType.SERVICE -> DlgOrange
                            TrcAssetLogType.REPAIR -> DlgRed
                            else -> DlgCyan
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = DlgCard,
                            border = BorderStroke(1.dp, typeColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = log.type,
                                        color = typeColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = formatAssetDateTime(log.timestamp),
                                        color = DlgSlate,
                                        fontSize = 10.sp
                                    )
                                }
                                Text(
                                    text = "Petugas: ${log.officerName} (${log.officerNip})",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (!log.conditionBefore.isNullOrBlank() || !log.conditionAfter.isNullOrBlank()) {
                                    Text(
                                        text = "Kondisi: ${log.conditionBefore ?: "-"} -> ${log.conditionAfter ?: "-"}",
                                        color = Color(0xFFCBD5E1),
                                        fontSize = 10.5.sp
                                    )
                                }
                                if (!log.vendor.isNullOrBlank() || (log.cost != null && log.cost > 0L)) {
                                    val costTxt = log.cost?.let { "Rp ${currencyFmt.format(it)}" } ?: "-"
                                    Text(
                                        text = "Vendor: ${log.vendor ?: "-"} • Biaya: $costTxt",
                                        color = DlgOrange,
                                        fontSize = 10.5.sp
                                    )
                                }
                                if (log.latitude != null && log.longitude != null) {
                                    Text(
                                        text = "GPS: %.5f, %.5f".format(Locale.US, log.latitude, log.longitude),
                                        color = DlgCyan,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                if (!log.notes.isNullOrBlank()) {
                                    Text(text = "Catatan: ${log.notes}", color = DlgSlate, fontSize = 10.5.sp)
                                }
                                Text(
                                    text = if (log.syncStatus == TrcAssetSyncStatus.SENT_CLOUD) "Sync: SENT_CLOUD" else "Sync: PENDING_RELAY",
                                    color = if (log.syncStatus == TrcAssetSyncStatus.SENT_CLOUD) DlgGreen else DlgAmber,
                                    fontSize = 9.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Tutup", color = DlgCyan, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
internal fun TrcAssetQrLabelDialog(
    asset: TrcAssetEntity,
    payload: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val qrBitmap = remember(payload) {
        runCatching { QrCodeGenerator.generateBitmap(content = payload, sizePx = 420) }.getOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DlgBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.QrCode2, contentDescription = "QR Label Aset", tint = DlgCyan, modifier = Modifier.size(20.dp))
                Text("Label QR Inventaris TRC", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(asset.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("${assetCategoryLabel(asset.category)} • ${asset.storageLocation}", color = DlgSlate, fontSize = 11.sp)

                if (qrBitmap != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(2.dp, DlgCyan),
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR Code $payload",
                            modifier = Modifier
                                .size(196.dp)
                                .padding(10.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = DlgCard,
                    border = BorderStroke(1.dp, DlgCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = payload,
                            color = DlgCyan,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("QR Aset TRC", payload))
                        Toast.makeText(context, "Payload QR disalin: $payload", Toast.LENGTH_SHORT).show()
                    },
                    border = BorderStroke(1.dp, DlgCyan),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Salin Payload QR", tint = DlgCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Salin Payload QR", color = DlgCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Tutup", color = Color.White)
            }
        }
    )
}
