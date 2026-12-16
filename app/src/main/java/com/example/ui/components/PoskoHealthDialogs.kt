package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MyLocation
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ShelterMedicineStockEntity
import com.example.data.repository.PoskoHealthManager
import java.util.Locale
import kotlin.math.max

internal object HealthHudColors {
    val Void = Color(0xFF070B12)
    val Surface = Color(0xFF0F172A)
    val Card = Color(0xFF162033)
    val Border = Color(0xFF283548)
    val Cyan = Color(0xFF22D3EE)
    val Green = Color(0xFF22C55E)
    val Amber = Color(0xFFFBBF24)
    val Orange = Color(0xFFF97316)
    val Red = Color(0xFFEF4444)
    val Slate = Color(0xFF94A3B8)
}

internal val MEDICINE_CATEGORY_OPTIONS = listOf(
    "Analgesik & Antipiretik",
    "Oralit & Diare",
    "Antibiotik & Antiseptik",
    "Perban & P3K",
    "Vitamin & Suplemen",
    "Respiratori / ISPA"
)

internal val TRIAGE_LEVEL_OPTIONS = listOf(
    "MERAH (Gawat Darurat)",
    "KUNING (Urgent)",
    "HIJAU (Stabil)"
)

internal val AMBULANCE_STATUS_OPTIONS = listOf(
    "SIAP_BERANGKAT",
    "DALAM_PERJALANAN",
    "MENUNGGU_IGD",
    "TIBA_DI_RS"
)

internal data class HospitalEmergencyContact(
    val name: String,
    val phone: String,
    val unitLabel: String
)

internal val MUKOMUKO_HOSPITAL_CONTACTS = listOf(
    HospitalEmergencyContact("IGD RSUD Mukomuko", "073771118", "RS Rujukan Utama Kabupaten"),
    HospitalEmergencyContact("PSC 119 Mukomuko", "119", "Ambulans & Kegawatdaruratan Medis"),
    HospitalEmergencyContact("Pusdalops BPBD 112", "112", "Posko Induk Tanggap Darurat"),
    HospitalEmergencyContact("RS Bhayangkara Bengkulu", "0736341492", "Rujukan Lanjutan Provinsi")
)

@Composable
internal fun healthHudFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = HealthHudColors.Cyan,
    unfocusedBorderColor = HealthHudColors.Border,
    focusedContainerColor = HealthHudColors.Card,
    unfocusedContainerColor = HealthHudColors.Card,
    focusedLabelColor = HealthHudColors.Cyan,
    unfocusedLabelColor = HealthHudColors.Slate
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PoskoMedicineFormDialog(
    initialStock: ShelterMedicineStockEntity?,
    poskoName: String,
    onDismiss: () -> Unit,
    onSave: (
        namaObat: String,
        kategori: String,
        stok: Int,
        satuan: String,
        stokKritisMin: Int,
        expiredAt: Long?
    ) -> Unit
) {
    val initialDaysLeft = remember(initialStock) {
        val exp = initialStock?.expiredAt
        if (exp == null) "180"
        else max(0L, (exp - System.currentTimeMillis()) / (24L * 60L * 60L * 1000L)).toString()
    }

    var namaObat by remember(initialStock) { mutableStateOf(initialStock?.namaObat.orEmpty()) }
    var kategori by remember(initialStock) { mutableStateOf(initialStock?.kategori?.ifBlank { MEDICINE_CATEGORY_OPTIONS.first() } ?: MEDICINE_CATEGORY_OPTIONS.first()) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var stokText by remember(initialStock) { mutableStateOf((initialStock?.stok ?: 20).toString()) }
    var satuan by remember(initialStock) { mutableStateOf(initialStock?.satuan?.ifBlank { "Box" } ?: "Box") }
    var stokMinText by remember(initialStock) { mutableStateOf((initialStock?.stokKritisMin ?: 10).toString()) }
    var expDaysText by remember(initialStock) { mutableStateOf(initialDaysLeft) }
    var noExpiry by remember(initialStock) { mutableStateOf(initialStock != null && initialStock.expiredAt == null) }

    val canSubmit = namaObat.trim().isNotEmpty() && satuan.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HealthHudColors.Surface,
        titleContentColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Medication, contentDescription = null, tint = HealthHudColors.Cyan)
                Text(
                    text = if (initialStock == null) "Tambah Stok Obat P3K" else "Perbarui Stok Obat",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Posko: $poskoName",
                    color = HealthHudColors.Cyan,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )

                OutlinedTextField(
                    value = namaObat,
                    onValueChange = { namaObat = it },
                    label = { Text("Nama Obat / Alkes P3K") },
                    placeholder = { Text("Mis. Paracetamol 500mg / Oralit") },
                    singleLine = true,
                    colors = healthHudFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_medicine_name")
                )

                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = !categoryExpanded }
                ) {
                    OutlinedTextField(
                        value = kategori,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Kategori Medis") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        colors = healthHudFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        MEDICINE_CATEGORY_OPTIONS.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(opt, fontSize = 13.sp) },
                                onClick = {
                                    kategori = opt
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stokText,
                        onValueChange = { stokText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Jumlah Stok") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = healthHudFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("input_medicine_qty")
                    )
                    OutlinedTextField(
                        value = satuan,
                        onValueChange = { satuan = it },
                        label = { Text("Satuan") },
                        placeholder = { Text("Box/Botol/Strip") },
                        singleLine = true,
                        colors = healthHudFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stokMinText,
                        onValueChange = { stokMinText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Batas Kritis Min") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = healthHudFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = if (noExpiry) "-" else expDaysText,
                        onValueChange = {
                            noExpiry = false
                            expDaysText = it.filter { ch -> ch.isDigit() }
                        },
                        enabled = !noExpiry,
                        label = { Text("Sisa Hari Expired") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = healthHudFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("3" to "Exp 3 Hari", "7" to "Exp 7 Hari", "30" to "Exp 30 Hari", "180" to "Exp 6 Bln").forEach { (days, label) ->
                        FilterChip(
                            selected = !noExpiry && expDaysText == days,
                            onClick = {
                                noExpiry = false
                                expDaysText = days
                            },
                            label = { Text(label, fontSize = 10.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HealthHudColors.Cyan.copy(alpha = 0.2f),
                                selectedLabelColor = HealthHudColors.Cyan,
                                containerColor = HealthHudColors.Card,
                                labelColor = Color.White
                            )
                        )
                    }
                    FilterChip(
                        selected = noExpiry,
                        onClick = { noExpiry = !noExpiry },
                        label = { Text("Tanpa Exp", fontSize = 10.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HealthHudColors.Amber.copy(alpha = 0.2f),
                            selectedLabelColor = HealthHudColors.Amber,
                            containerColor = HealthHudColors.Card,
                            labelColor = Color.White
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = stokText.toIntOrNull() ?: 0
                    val minQty = stokMinText.toIntOrNull() ?: 0
                    val expMillis = if (noExpiry) {
                        null
                    } else {
                        val days = expDaysText.toLongOrNull() ?: 90L
                        System.currentTimeMillis() + days * 24L * 60L * 60L * 1000L
                    }
                    onSave(namaObat.trim(), kategori, qty, satuan.trim(), minQty, expMillis)
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = HealthHudColors.Cyan, contentColor = HealthHudColors.Void),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_medicine_dialog")
            ) {
                Text("Simpan Obat", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal", color = HealthHudColors.Slate)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PoskoReferralFormDialog(
    poskoName: String,
    currentLat: Double?,
    currentLon: Double?,
    onRefreshGps: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        patientLabel: String,
        nikMasked: String,
        keluhan: String,
        triase: String,
        tujuanRs: String,
        statusAmbulans: String
    ) -> Unit
) {
    var patientLabel by remember { mutableStateOf("") }
    var rawNik by remember { mutableStateOf("") }
    var keluhan by remember { mutableStateOf("") }
    var triase by remember { mutableStateOf(TRIAGE_LEVEL_OPTIONS.first()) }
    var tujuanRs by remember { mutableStateOf("IGD RSUD Mukomuko") }
    var statusAmbulans by remember { mutableStateOf(AMBULANCE_STATUS_OPTIONS.first()) }

    val canSubmit = patientLabel.trim().isNotEmpty() && keluhan.trim().isNotEmpty() && tujuanRs.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HealthHudColors.Surface,
        titleContentColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.LocalHospital, contentDescription = null, tint = HealthHudColors.Red)
                Text("Buat Rujukan Medis IGD", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Posko Asal: $poskoName",
                    color = HealthHudColors.Cyan,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )

                OutlinedTextField(
                    value = patientLabel,
                    onValueChange = { patientLabel = it },
                    label = { Text("Inisial / Nama Pasien & Usia") },
                    placeholder = { Text("Mis. Tn. A (54 th) / An. B (4 th)") },
                    singleLine = true,
                    colors = healthHudFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_referral_patient")
                )

                OutlinedTextField(
                    value = rawNik,
                    onValueChange = { rawNik = it.take(20) },
                    label = { Text("NIK (Opsional • Otomatis Disamarkan)") },
                    placeholder = { Text("16 digit NIK akan di-masking") },
                    supportingText = {
                        if (rawNik.isNotBlank()) {
                            Text(
                                text = "Tersimpan sebagai: ${PoskoHealthManager.maskNikIfNeeded(rawNik)}",
                                color = HealthHudColors.Amber,
                                fontSize = 10.sp
                            )
                        }
                    },
                    singleLine = true,
                    colors = healthHudFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = keluhan,
                    onValueChange = { keluhan = it },
                    label = { Text("Keluhan & Kondisi Klinis") },
                    placeholder = { Text("Sesak napas berat, dehidrasi akut, demam tinggi...") },
                    minLines = 2,
                    colors = healthHudFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_referral_complaint")
                )

                Text("Tingkat Triase", color = HealthHudColors.Slate, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TRIAGE_LEVEL_OPTIONS.forEach { option ->
                        val tint = when {
                            option.startsWith("MERAH") -> HealthHudColors.Red
                            option.startsWith("KUNING") -> HealthHudColors.Amber
                            else -> HealthHudColors.Green
                        }
                        FilterChip(
                            selected = triase == option,
                            onClick = { triase = option },
                            label = { Text(option, fontSize = 10.5.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = tint.copy(alpha = 0.22f),
                                selectedLabelColor = tint,
                                containerColor = HealthHudColors.Card,
                                labelColor = Color.White
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = tujuanRs,
                    onValueChange = { tujuanRs = it },
                    label = { Text("Tujuan RS / IGD / Puskesmas") },
                    singleLine = true,
                    colors = healthHudFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("IGD RSUD Mukomuko", "Puskesmas Kota Mukomuko", "RS Bhayangkara").forEach { rs ->
                        FilterChip(
                            selected = tujuanRs == rs,
                            onClick = { tujuanRs = rs },
                            label = { Text(rs, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HealthHudColors.Cyan.copy(alpha = 0.2f),
                                selectedLabelColor = HealthHudColors.Cyan,
                                containerColor = HealthHudColors.Card,
                                labelColor = Color.White
                            )
                        )
                    }
                }

                Text("Status Ambulans", color = HealthHudColors.Slate, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AMBULANCE_STATUS_OPTIONS.forEach { st ->
                        FilterChip(
                            selected = statusAmbulans == st,
                            onClick = { statusAmbulans = st },
                            label = { Text(st.replace('_', ' '), fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = HealthHudColors.Orange.copy(alpha = 0.2f),
                                selectedLabelColor = HealthHudColors.Orange,
                                containerColor = HealthHudColors.Card,
                                labelColor = Color.White
                            )
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = HealthHudColors.Card,
                    border = BorderStroke(1.dp, HealthHudColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = HealthHudColors.Cyan, modifier = Modifier.size(16.dp))
                            val coordText = if (currentLat != null && currentLon != null) {
                                "${String.format(Locale.US, "%.5f", currentLat)}, ${String.format(Locale.US, "%.5f", currentLon)}"
                            } else {
                                "Gunakan koordinat katalog Posko"
                            }
                            Text(coordText, color = Color.White, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        }
                        OutlinedButton(
                            onClick = onRefreshGps,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            border = BorderStroke(1.dp, HealthHudColors.Cyan),
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = "Perbarui GPS", tint = HealthHudColors.Cyan, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("GPS", color = HealthHudColors.Cyan, fontSize = 10.5.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        patientLabel.trim(),
                        rawNik.trim(),
                        keluhan.trim(),
                        triase,
                        tujuanRs.trim(),
                        statusAmbulans
                    )
                },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = HealthHudColors.Red, contentColor = Color.White),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_referral_dialog")
            ) {
                Text("Simpan Rujukan", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal", color = HealthHudColors.Slate)
            }
        }
    )
}

@Composable
fun PoskoHospitalDialDialog(
    hospitalTarget: String,
    onDialNumber: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var customNumber by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HealthHudColors.Surface,
        titleContentColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Call, contentDescription = null, tint = HealthHudColors.Green)
                Text("Hubungi RS / IGD Tujuan", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Tujuan: $hospitalTarget",
                    color = HealthHudColors.Cyan,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                MUKOMUKO_HOSPITAL_CONTACTS.forEach { contact ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = HealthHudColors.Card,
                        border = BorderStroke(1.dp, HealthHudColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(contact.name, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                Text("${contact.phone} • ${contact.unitLabel}", color = HealthHudColors.Slate, fontSize = 10.5.sp)
                            }
                            Button(
                                onClick = { onDialNumber(contact.phone) },
                                colors = ButtonDefaults.buttonColors(containerColor = HealthHudColors.Green, contentColor = HealthHudColors.Void),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Call, contentDescription = "Telepon ${contact.name}", modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Telepon", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customNumber,
                    onValueChange = { customNumber = it.filter { ch -> ch.isDigit() || ch == '+' } },
                    label = { Text("Nomor Telepon IGD Lainnya") },
                    placeholder = { Text("Mis. 0812xxxxxxxx") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    colors = healthHudFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onDialNumber(customNumber.trim()) },
                enabled = customNumber.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = HealthHudColors.Cyan, contentColor = HealthHudColors.Void),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Panggil Nomor Manual", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Tutup", color = HealthHudColors.Slate)
            }
        }
    )
}
