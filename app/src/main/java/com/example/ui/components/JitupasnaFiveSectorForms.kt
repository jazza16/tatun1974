package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.JitupasnaDamageEntity
import com.example.data.local.JitupasnaLossEntity
import com.example.model.JitupasnaDamageLevel
import com.example.model.JitupasnaEvaluator
import com.example.model.JitupasnaSector
import com.example.model.JitupasnaVerificationStatus
import com.example.model.MukomukoDistricts

private val FormCardBg = Color(0xFF132033)
private val FormSubBg = Color(0xFF0F1929)
private val FormBorder = Color(0xFF334155)
private val FormIndigo = Color(0xFF818CF8)
private val FormCyan = Color(0xFF38BDF8)
private val FormAmber = Color(0xFFFBBF24)
private val FormRose = Color(0xFFF43F5E)
private val FormGreen = Color(0xFF22C55E)

@Composable
private fun jtpFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = FormIndigo,
    unfocusedBorderColor = FormBorder,
    focusedLabelColor = FormIndigo,
    unfocusedLabelColor = Color(0xFF94A3B8),
    cursorColor = FormIndigo,
    focusedContainerColor = FormSubBg,
    unfocusedContainerColor = FormSubBg
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun JitupasnaDamageInputCard(
    canManage: Boolean,
    initialSector: JitupasnaSector,
    onSubmit: (
        sector: JitupasnaSector,
        subSector: String,
        level: JitupasnaDamageLevel,
        district: String,
        locationDetail: String,
        volume: Double,
        unitLabel: String,
        unitCost: Long,
        recoveryNeed: Long,
        photoUri: String,
        notes: String
    ) -> Unit
) {
    var selectedSectorCode by rememberSaveable(initialSector.code) { mutableStateOf(initialSector.code) }
    val selectedSector = JitupasnaSector.fromCode(selectedSectorCode)
    var subSector by rememberSaveable { mutableStateOf(selectedSector.defaultSubSectors.first()) }
    var levelCode by rememberSaveable { mutableStateOf(JitupasnaDamageLevel.RUSAK_BERAT.code) }
    var district by rememberSaveable { mutableStateOf(MukomukoDistricts.defaultDistrict.name) }
    var districtExpanded by remember { mutableStateOf(false) }
    var locationDetail by rememberSaveable { mutableStateOf("") }
    var volumeText by rememberSaveable { mutableStateOf("1") }
    var unitLabel by rememberSaveable { mutableStateOf("Unit") }
    var unitCostText by rememberSaveable { mutableStateOf("25000000") }
    var recoveryNeedText by rememberSaveable { mutableStateOf("") }
    var photoUri by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoUri = uri.toString()
        }
    }

    val previewVolume = volumeText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val previewCost = unitCostText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val previewTotal = kotlin.math.round(previewVolume * previewCost).toLong().coerceAtLeast(0L)

    Card(
        colors = CardDefaults.cardColors(containerColor = FormCardBg),
        border = BorderStroke(1.dp, FormRose.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "INPUT KERUSAKAN FISIK (DAMAGE) • PERKA BNPB 15/2011",
                color = FormRose,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                JitupasnaSector.entries.forEach { sec ->
                    val active = selectedSector == sec
                    FilterChip(
                        selected = active,
                        onClick = {
                            selectedSectorCode = sec.code
                            subSector = sec.defaultSubSectors.first()
                        },
                        label = { Text(sec.shortLabel, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FormIndigo.copy(alpha = 0.28f),
                            selectedLabelColor = Color.White,
                            containerColor = FormSubBg,
                            labelColor = Color(0xFF94A3B8)
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                selectedSector.defaultSubSectors.forEach { preset ->
                    FilterChip(
                        selected = subSector == preset,
                        onClick = { subSector = preset },
                        label = { Text(preset, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(),
                        border = HudFilterChipDefaults.border(selected = subSector == preset),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = subSector,
                onValueChange = { subSector = it },
                label = { Text("Sub-Sektor / Objek Aset Rusak") },
                singleLine = true,
                colors = jtpFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_jitupasna_damage_subsector")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                JitupasnaDamageLevel.entries.forEach { lvl ->
                    FilterChip(
                        selected = levelCode == lvl.code,
                        onClick = { levelCode = lvl.code },
                        label = { Text(lvl.shortLabel, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(),
                        border = HudFilterChipDefaults.border(selected = levelCode == lvl.code),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            ExposedDropdownMenuBox(
                expanded = districtExpanded,
                onExpandedChange = { districtExpanded = !districtExpanded }
            ) {
                OutlinedTextField(
                    value = district,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kecamatan Terdampak") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtExpanded) },
                    colors = jtpFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = districtExpanded,
                    onDismissRequest = { districtExpanded = false }
                ) {
                    MukomukoDistricts.list.forEach { d ->
                        DropdownMenuItem(
                            text = { Text(d.name) },
                            onClick = {
                                district = d.name
                                districtExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = locationDetail,
                onValueChange = { locationDetail = it },
                label = { Text("Desa / Jalan / Lokasi Spesifik") },
                singleLine = true,
                colors = jtpFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_jitupasna_damage_location")
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = volumeText,
                    onValueChange = { volumeText = it },
                    label = { Text("Volume") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = jtpFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_jitupasna_damage_volume")
                )
                OutlinedTextField(
                    value = unitLabel,
                    onValueChange = { unitLabel = it },
                    label = { Text("Satuan (Unit/m/Ha)") },
                    singleLine = true,
                    colors = jtpFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_jitupasna_damage_unit")
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = unitCostText,
                    onValueChange = { raw -> unitCostText = raw.filter { it.isDigit() }.take(12) },
                    label = { Text("Harga Satuan (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = jtpFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_jitupasna_damage_cost")
                )
                OutlinedTextField(
                    value = recoveryNeedText,
                    onValueChange = { raw -> recoveryNeedText = raw.filter { it.isDigit() }.take(13) },
                    label = { Text("Kebutuhan Pemulihan (Rp)") },
                    placeholder = { Text("Otomatis = Nilai Damage") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = jtpFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = FormSubBg,
                border = BorderStroke(1.dp, FormBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Estimasi Nilai Kerusakan (Damage): ${JitupasnaEvaluator.formatRupiah(previewTotal)}",
                    color = FormAmber,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(10.dp)
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan Teknis / Rujukan OPD") },
                colors = jtpFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    border = BorderStroke(1.dp, FormCyan),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = FormCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (photoUri.isBlank()) "Foto Aset (Opsional)" else "Foto Terlampir",
                        fontSize = 11.sp,
                        color = FormCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    enabled = canManage,
                    onClick = {
                        val recNeed = recoveryNeedText.filter { it.isDigit() }.toLongOrNull() ?: previewTotal
                        onSubmit(
                            selectedSector,
                            subSector,
                            JitupasnaDamageLevel.fromCode(levelCode),
                            district,
                            locationDetail,
                            previewVolume,
                            unitLabel,
                            previewCost,
                            recNeed,
                            photoUri,
                            notes
                        )
                        locationDetail = ""
                        notes = ""
                        photoUri = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FormRose),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_save_jitupasna_damage")
                ) {
                    Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan Damage", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun JitupasnaLossInputCard(
    canManage: Boolean,
    initialSector: JitupasnaSector,
    onSubmit: (
        sector: JitupasnaSector,
        lossType: String,
        district: String,
        affectedUnits: Int,
        durationDays: Int,
        dailyLoss: Long,
        overrideTotal: Long?,
        notes: String
    ) -> Unit
) {
    var selectedSectorCode by rememberSaveable(initialSector.code) { mutableStateOf(initialSector.code) }
    val selectedSector = JitupasnaSector.fromCode(selectedSectorCode)
    var lossType by rememberSaveable { mutableStateOf("") }
    var district by rememberSaveable { mutableStateOf(MukomukoDistricts.defaultDistrict.name) }
    var districtExpanded by remember { mutableStateOf(false) }
    var affectedText by rememberSaveable { mutableStateOf("10") }
    var durationText by rememberSaveable { mutableStateOf("14") }
    var dailyLossText by rememberSaveable { mutableStateOf("150000") }
    var overrideTotalText by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }

    val units = affectedText.filter { it.isDigit() }.toIntOrNull() ?: 0
    val days = durationText.filter { it.isDigit() }.toIntOrNull() ?: 0
    val daily = dailyLossText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val overrideVal = overrideTotalText.filter { it.isDigit() }.toLongOrNull()
    val previewLoss = overrideVal?.takeIf { it > 0L } ?: (units.toLong() * days.toLong() * daily)

    Card(
        colors = CardDefaults.cardColors(containerColor = FormCardBg),
        border = BorderStroke(1.dp, FormAmber.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "INPUT KERUGIAN EKONOMI (LOSS) • ARUS PENDAPATAN HILANG",
                color = FormAmber,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                JitupasnaSector.entries.forEach { sec ->
                    FilterChip(
                        selected = selectedSector == sec,
                        onClick = { selectedSectorCode = sec.code },
                        label = { Text(sec.shortLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(),
                        border = HudFilterChipDefaults.border(selected = selectedSector == sec),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = lossType,
                onValueChange = { lossType = it },
                label = { Text("Jenis Kerugian / Biaya Darurat / Gagal Panen") },
                placeholder = { Text("Mis. Gagal panen sawah, sewa posko, nelayan berhenti melaut") },
                singleLine = true,
                colors = jtpFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_jitupasna_loss_type")
            )

            ExposedDropdownMenuBox(
                expanded = districtExpanded,
                onExpandedChange = { districtExpanded = !districtExpanded }
            ) {
                OutlinedTextField(
                    value = district,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kecamatan Terdampak") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtExpanded) },
                    colors = jtpFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = districtExpanded,
                    onDismissRequest = { districtExpanded = false }
                ) {
                    MukomukoDistricts.list.forEach { d ->
                        DropdownMenuItem(
                            text = { Text(d.name) },
                            onClick = {
                                district = d.name
                                districtExpanded = false
                            }
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = affectedText,
                    onValueChange = { raw -> affectedText = raw.filter { it.isDigit() }.take(6) },
                    label = { Text("Unit/KK/Ha") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = jtpFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_jitupasna_loss_units")
                )
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { raw -> durationText = raw.filter { it.isDigit() }.take(4) },
                    label = { Text("Durasi (Hari)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = jtpFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_jitupasna_loss_days")
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = dailyLossText,
                    onValueChange = { raw -> dailyLossText = raw.filter { it.isDigit() }.take(11) },
                    label = { Text("Kerugian/Unit/Hari (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = jtpFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_jitupasna_loss_daily")
                )
                OutlinedTextField(
                    value = overrideTotalText,
                    onValueChange = { raw -> overrideTotalText = raw.filter { it.isDigit() }.take(13) },
                    label = { Text("Total Manual (Opsional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = jtpFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = FormSubBg,
                border = BorderStroke(1.dp, FormBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Estimasi Total Kerugian Ekonomi (Loss): ${JitupasnaEvaluator.formatRupiah(previewLoss)}",
                    color = FormAmber,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(10.dp)
                )
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Dasar Perhitungan & Keterangan") },
                colors = jtpFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                enabled = canManage,
                onClick = {
                    onSubmit(
                        selectedSector,
                        lossType,
                        district,
                        units,
                        days,
                        daily,
                        overrideVal,
                        notes
                    )
                    lossType = ""
                    overrideTotalText = ""
                    notes = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = FormAmber, contentColor = Color(0xFF09111E)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_jitupasna_loss")
            ) {
                Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Simpan Kerugian (Loss)", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
internal fun JitupasnaDamageItemCard(
    item: JitupasnaDamageEntity,
    canVerify: Boolean,
    onAdvanceStatus: (JitupasnaVerificationStatus) -> Unit
) {
    val sector = JitupasnaSector.fromCode(item.sectorCode)
    val level = JitupasnaDamageLevel.fromCode(item.damageLevelCode)
    val status = JitupasnaVerificationStatus.fromCode(item.statusCode)
    val statusColor = when (status) {
        JitupasnaVerificationStatus.TERDATA -> FormAmber
        JitupasnaVerificationStatus.TERVERIFIKASI_DALA -> FormCyan
        JitupasnaVerificationStatus.MASUK_R3P -> FormGreen
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = FormCardBg),
        border = BorderStroke(1.dp, FormBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${sector.shortLabel.uppercase()} • ${level.shortLabel}",
                    color = FormIndigo,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = status.shortLabel,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(text = item.subSector, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Kec. ${item.district} • ${item.locationDetail}",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp
            )
            Text(
                text = "Kerusakan: ${JitupasnaEvaluator.formatRupiah(item.damageValueRupiah)} (${item.volume} ${item.unitLabel})",
                color = FormRose,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Kebutuhan Pemulihan: ${JitupasnaEvaluator.formatRupiah(item.recoveryNeedRupiah)} • Sync: ${item.syncStatus}",
                color = Color(0xFF94A3B8),
                fontSize = 10.5.sp
            )
            Text(
                text = "Pencatat: ${item.recordedByName} (NIP: ${item.recordedByNip.ifBlank { "-" }})" +
                    if (item.verifiedByName.isNotBlank()) " • Verif: ${item.verifiedByName}" else "",
                color = Color(0xFF94A3B8),
                fontSize = 10.sp
            )
            if (canVerify && status != JitupasnaVerificationStatus.MASUK_R3P) {
                val nextStatus = if (status == JitupasnaVerificationStatus.TERDATA) {
                    JitupasnaVerificationStatus.TERVERIFIKASI_DALA
                } else {
                    JitupasnaVerificationStatus.MASUK_R3P
                }
                OutlinedButton(
                    onClick = { onAdvanceStatus(nextStatus) },
                    border = BorderStroke(1.dp, statusColor),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = if (nextStatus == JitupasnaVerificationStatus.TERVERIFIKASI_DALA) Icons.Default.VerifiedUser else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (nextStatus == JitupasnaVerificationStatus.TERVERIFIKASI_DALA) "Verifikasi DALA" else "Tetapkan Masuk R3P",
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun JitupasnaLossItemCard(
    item: JitupasnaLossEntity,
    canVerify: Boolean,
    onAdvanceStatus: (JitupasnaVerificationStatus) -> Unit
) {
    val sector = JitupasnaSector.fromCode(item.sectorCode)
    val status = JitupasnaVerificationStatus.fromCode(item.statusCode)
    val statusColor = when (status) {
        JitupasnaVerificationStatus.TERDATA -> FormAmber
        JitupasnaVerificationStatus.TERVERIFIKASI_DALA -> FormCyan
        JitupasnaVerificationStatus.MASUK_R3P -> FormGreen
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = FormCardBg),
        border = BorderStroke(1.dp, FormBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${sector.shortLabel.uppercase()} • LOSS EKONOMI",
                    color = FormAmber,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = status.shortLabel,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(text = item.lossType, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Kec. ${item.district} • ${item.affectedUnitsOrHouseholds} unit/KK × ${item.durationDays} hari",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp
            )
            Text(
                text = "Kerugian: ${JitupasnaEvaluator.formatRupiah(item.lossValueRupiah)} (${JitupasnaEvaluator.formatRupiah(item.dailyLossRupiah)}/hari)",
                color = FormAmber,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Pencatat: ${item.recordedByName} (NIP: ${item.recordedByNip.ifBlank { "-" }}) • Sync: ${item.syncStatus}",
                color = Color(0xFF94A3B8),
                fontSize = 10.sp
            )
            if (canVerify && status != JitupasnaVerificationStatus.MASUK_R3P) {
                val nextStatus = if (status == JitupasnaVerificationStatus.TERDATA) {
                    JitupasnaVerificationStatus.TERVERIFIKASI_DALA
                } else {
                    JitupasnaVerificationStatus.MASUK_R3P
                }
                OutlinedButton(
                    onClick = { onAdvanceStatus(nextStatus) },
                    border = BorderStroke(1.dp, statusColor),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = if (nextStatus == JitupasnaVerificationStatus.TERVERIFIKASI_DALA) "Verifikasi DALA" else "Tetapkan Masuk R3P",
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
