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
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.data.local.HuntapProgressEntity
import com.example.data.local.R3pProgramEntity
import com.example.model.HuntapStage
import com.example.model.JitupasnaEvaluator
import com.example.model.JitupasnaSector
import com.example.model.MukomukoDistricts
import com.example.model.R3pFundingSource
import com.example.model.R3pProgramStatus

private val RhCardBg = Color(0xFF132033)
private val RhSubBg = Color(0xFF0F1929)
private val RhBorder = Color(0xFF334155)
private val RhTeal = Color(0xFF2DD4BF)
private val RhIndigo = Color(0xFF818CF8)
private val RhAmber = Color(0xFFFBBF24)
private val RhCyan = Color(0xFF38BDF8)
private val RhGreen = Color(0xFF22C55E)

@Composable
private fun rhFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = RhTeal,
    unfocusedBorderColor = RhBorder,
    focusedLabelColor = RhTeal,
    unfocusedLabelColor = Color(0xFF94A3B8),
    cursorColor = RhTeal,
    focusedContainerColor = RhSubBg,
    unfocusedContainerColor = RhSubBg
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun R3pProgramInputCard(
    canManage: Boolean,
    onSubmit: (
        sector: JitupasnaSector,
        activityTitle: String,
        fundingSource: R3pFundingSource,
        fiscalYear: Int,
        district: String,
        paguRupiah: Long,
        realizationRupiah: Long,
        physicalPercent: Int,
        picAgency: String,
        notes: String
    ) -> Unit
) {
    var sectorCode by rememberSaveable { mutableStateOf(JitupasnaSector.INFRASTRUKTUR.code) }
    var fundingCode by rememberSaveable { mutableStateOf(R3pFundingSource.APBN_HIBAH_RR.code) }
    var activityTitle by rememberSaveable { mutableStateOf("") }
    var yearText by rememberSaveable { mutableStateOf("2026") }
    var district by rememberSaveable { mutableStateOf(MukomukoDistricts.defaultDistrict.name) }
    var districtExpanded by remember { mutableStateOf(false) }
    var paguText by rememberSaveable { mutableStateOf("250000000") }
    var realizationText by rememberSaveable { mutableStateOf("0") }
    var progressText by rememberSaveable { mutableStateOf("0") }
    var picAgency by rememberSaveable { mutableStateOf("Dinas PUPR & BPBD") }
    var notes by rememberSaveable { mutableStateOf("") }

    Card(
        colors = CardDefaults.cardColors(containerColor = RhCardBg),
        border = BorderStroke(1.dp, RhTeal.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "TAMBAH PROGRAM R3P MULTI-PENDANAAN (PERBAN BNPB 5/2017)",
                color = RhTeal,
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
                        selected = sectorCode == sec.code,
                        onClick = { sectorCode = sec.code },
                        label = { Text(sec.shortLabel, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(),
                        border = HudFilterChipDefaults.border(selected = sectorCode == sec.code),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                R3pFundingSource.entries.forEach { src ->
                    FilterChip(
                        selected = fundingCode == src.code,
                        onClick = { fundingCode = src.code },
                        label = { Text(src.shortLabel, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(),
                        border = HudFilterChipDefaults.border(selected = fundingCode == src.code),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = activityTitle,
                onValueChange = { activityTitle = it },
                label = { Text("Nama Kegiatan / Paket R3P") },
                singleLine = true,
                colors = rhFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_r3p_activity_title")
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = yearText,
                    onValueChange = { raw -> yearText = raw.filter { it.isDigit() }.take(4) },
                    label = { Text("Tahun") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = rhFieldColors(),
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = picAgency,
                    onValueChange = { picAgency = it },
                    label = { Text("OPD / PIC") },
                    singleLine = true,
                    colors = rhFieldColors(),
                    modifier = Modifier.weight(1.4f)
                )
            }

            ExposedDropdownMenuBox(
                expanded = districtExpanded,
                onExpandedChange = { districtExpanded = !districtExpanded }
            ) {
                OutlinedTextField(
                    value = district,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kecamatan Sasaran") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtExpanded) },
                    colors = rhFieldColors(),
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
                    value = paguText,
                    onValueChange = { raw -> paguText = raw.filter { it.isDigit() }.take(13) },
                    label = { Text("Pagu Anggaran (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = rhFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_r3p_pagu")
                )
                OutlinedTextField(
                    value = realizationText,
                    onValueChange = { raw -> realizationText = raw.filter { it.isDigit() }.take(13) },
                    label = { Text("Realisasi Awal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = rhFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = progressText,
                    onValueChange = { raw -> progressText = raw.filter { it.isDigit() }.take(3) },
                    label = { Text("Fisik (%)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = rhFieldColors(),
                    modifier = Modifier.weight(0.7f)
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan R3P") },
                    singleLine = true,
                    colors = rhFieldColors(),
                    modifier = Modifier.weight(1.3f)
                )
            }

            Button(
                enabled = canManage,
                onClick = {
                    onSubmit(
                        JitupasnaSector.fromCode(sectorCode),
                        activityTitle,
                        R3pFundingSource.fromCode(fundingCode),
                        yearText.toIntOrNull() ?: 2026,
                        district,
                        paguText.toLongOrNull() ?: 0L,
                        realizationText.toLongOrNull() ?: 0L,
                        progressText.toIntOrNull() ?: 0,
                        picAgency,
                        notes
                    )
                    activityTitle = ""
                    notes = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = RhTeal, contentColor = Color(0xFF09111E)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_r3p_program")
            ) {
                Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Simpan Program R3P", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun HuntapSiteInputCard(
    canManage: Boolean,
    onSubmit: (
        siteName: String,
        district: String,
        originHazardZone: String,
        isSafeKrb: Boolean,
        targetUnits: Int,
        completedUnits: Int,
        stage: HuntapStage,
        hasWater: Boolean,
        hasPower: Boolean,
        hasRamp: Boolean,
        photoUri: String,
        notes: String
    ) -> Unit
) {
    var siteName by rememberSaveable { mutableStateOf("") }
    var district by rememberSaveable { mutableStateOf(MukomukoDistricts.defaultDistrict.name) }
    var districtExpanded by remember { mutableStateOf(false) }
    var originZone by rememberSaveable { mutableStateOf("Relokasi Zona Merah Tsunami/Banjir") }
    var isSafeKrb by rememberSaveable { mutableStateOf(true) }
    var targetUnitsText by rememberSaveable { mutableStateOf("24") }
    var completedUnitsText by rememberSaveable { mutableStateOf("0") }
    var stageCode by rememberSaveable { mutableStateOf(HuntapStage.LAHAN_CLEAR.code) }
    var hasWater by rememberSaveable { mutableStateOf(false) }
    var hasPower by rememberSaveable { mutableStateOf(false) }
    var hasRamp by rememberSaveable { mutableStateOf(true) }
    var photoUri by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            photoUri = uri.toString()
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = RhCardBg),
        border = BorderStroke(1.dp, RhCyan.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "TAMBAH TAPAK HUNTAP & RELOKASI KRB (PERBAN BNPB 6/2017)",
                color = RhCyan,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold
            )

            OutlinedTextField(
                value = siteName,
                onValueChange = { siteName = it },
                label = { Text("Nama Tapak / Kompleks Huntap") },
                singleLine = true,
                colors = rhFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_huntap_site_name")
            )

            ExposedDropdownMenuBox(
                expanded = districtExpanded,
                onExpandedChange = { districtExpanded = !districtExpanded }
            ) {
                OutlinedTextField(
                    value = district,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kecamatan Lokasi Huntap") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = districtExpanded) },
                    colors = rhFieldColors(),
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
                value = originZone,
                onValueChange = { originZone = it },
                label = { Text("Asal Wilayah Terdampak / KRB") },
                singleLine = true,
                colors = rhFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = targetUnitsText,
                    onValueChange = { raw -> targetUnitsText = raw.filter { it.isDigit() }.take(5) },
                    label = { Text("Target Unit") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = rhFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_huntap_target_units")
                )
                OutlinedTextField(
                    value = completedUnitsText,
                    onValueChange = { raw -> completedUnitsText = raw.filter { it.isDigit() }.take(5) },
                    label = { Text("Unit Selesai") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = rhFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HuntapStage.entries.forEach { st ->
                    FilterChip(
                        selected = stageCode == st.code,
                        onClick = { stageCode = st.code },
                        label = { Text(st.shortLabel, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(),
                        border = HudFilterChipDefaults.border(selected = stageCode == st.code),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isSafeKrb, onCheckedChange = { isSafeKrb = it })
                    Text("Bebas KRB RTRW", color = Color.White, fontSize = 11.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasWater, onCheckedChange = { hasWater = it })
                    Text("Air Bersih PSU", color = Color.White, fontSize = 11.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasPower, onCheckedChange = { hasPower = it })
                    Text("Listrik", color = Color.White, fontSize = 11.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = hasRamp, onCheckedChange = { hasRamp = it })
                    Text("Akses Ramah Disabilitas", color = Color.White, fontSize = 11.sp)
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Catatan Lahan / Serah Terima") },
                colors = rhFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    border = BorderStroke(1.dp, RhCyan),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = RhCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (photoUri.isBlank()) "Foto Tapak" else "Foto Terlampir",
                        fontSize = 11.sp,
                        color = RhCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    enabled = canManage,
                    onClick = {
                        onSubmit(
                            siteName,
                            district,
                            originZone,
                            isSafeKrb,
                            targetUnitsText.toIntOrNull() ?: 0,
                            completedUnitsText.toIntOrNull() ?: 0,
                            HuntapStage.fromCode(stageCode),
                            hasWater,
                            hasPower,
                            hasRamp,
                            photoUri,
                            notes
                        )
                        siteName = ""
                        notes = ""
                        photoUri = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RhCyan, contentColor = Color(0xFF09111E)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_save_huntap_site")
                ) {
                    Icon(Icons.Default.HomeWork, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan Huntap", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
internal fun R3pProgramItemCard(
    item: R3pProgramEntity,
    canValidate: Boolean,
    onAdvanceStatus: (R3pProgramStatus) -> Unit
) {
    val sector = JitupasnaSector.fromCode(item.sectorCode)
    val funding = R3pFundingSource.fromCode(item.fundingSourceCode)
    val status = R3pProgramStatus.fromCode(item.statusCode)
    val statusColor = when (status) {
        R3pProgramStatus.USULAN_R3P -> RhAmber
        R3pProgramStatus.TERVALIDASI_BAPPEDA -> RhCyan
        R3pProgramStatus.PELAKSANAAN -> RhIndigo
        R3pProgramStatus.SELESAI -> RhGreen
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = RhCardBg),
        border = BorderStroke(1.dp, RhBorder),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${sector.shortLabel.uppercase()} • ${funding.shortLabel} • TA ${item.fiscalYear}",
                    color = RhTeal,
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
            Text(text = item.activityTitle, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Kec. ${item.targetDistrict} • PIC: ${item.picAgency}",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp
            )
            Text(
                text = "Pagu: ${JitupasnaEvaluator.formatRupiah(item.budgetPaguRupiah)} • Realisasi: ${JitupasnaEvaluator.formatRupiah(item.realizationRupiah)}",
                color = RhAmber,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold
            )
            LinearProgressIndicator(
                progress = { (item.physicalProgressPercent / 100f).coerceIn(0f, 1f) },
                color = statusColor,
                trackColor = RhSubBg,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Fisik ${item.physicalProgressPercent}% • Pencatat: ${item.recordedByName} • Sync: ${item.syncStatus}",
                color = Color(0xFF94A3B8),
                fontSize = 10.sp
            )
            val nextStatus = when (status) {
                R3pProgramStatus.USULAN_R3P -> R3pProgramStatus.TERVALIDASI_BAPPEDA
                R3pProgramStatus.TERVALIDASI_BAPPEDA -> R3pProgramStatus.PELAKSANAAN
                R3pProgramStatus.PELAKSANAAN -> R3pProgramStatus.SELESAI
                R3pProgramStatus.SELESAI -> null
            }
            if (canValidate && nextStatus != null) {
                OutlinedButton(
                    onClick = { onAdvanceStatus(nextStatus) },
                    border = BorderStroke(1.dp, statusColor),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = if (nextStatus == R3pProgramStatus.SELESAI) Icons.Default.CheckCircle else Icons.Default.VerifiedUser,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = when (nextStatus) {
                            R3pProgramStatus.TERVALIDASI_BAPPEDA -> "Validasi Matriks R3P"
                            R3pProgramStatus.PELAKSANAAN -> "Mulai Pelaksanaan"
                            R3pProgramStatus.SELESAI -> "Tetapkan Selesai / BAST"
                            else -> nextStatus.shortLabel
                        },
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
internal fun HuntapSiteItemCard(
    item: HuntapProgressEntity,
    canManage: Boolean,
    onAdvanceStage: (HuntapStage) -> Unit
) {
    val stage = HuntapStage.fromCode(item.stageCode)
    val nextStage = HuntapStage.entries.getOrNull(stage.ordinal + 1)
    Card(
        colors = CardDefaults.cardColors(containerColor = RhCardBg),
        border = BorderStroke(1.dp, if (item.isRelocationSafeKrb) RhBorder else RhAmber),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${stage.shortLabel} • ${item.progressPercent}%",
                    color = RhCyan,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = (if (item.isRelocationSafeKrb) RhGreen else RhAmber).copy(alpha = 0.16f)
                ) {
                    Text(
                        text = if (item.isRelocationSafeKrb) "Bebas KRB RTRW" else "Verifikasi Tapak",
                        color = if (item.isRelocationSafeKrb) RhGreen else RhAmber,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(text = item.siteName, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Kec. ${item.district} • Asal: ${item.originHazardZone} • Unit: ${item.completedUnits}/${item.targetUnits}",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp
            )
            LinearProgressIndicator(
                progress = { (item.progressPercent / 100f).coerceIn(0f, 1f) },
                color = RhCyan,
                trackColor = RhSubBg,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "PSU: Air ${if (item.hasCleanWaterPsu) "✓" else "Belum"} • Listrik ${if (item.hasElectricityAccess) "✓" else "Belum"} • Ramp ${if (item.hasDisabilityRamp) "✓" else "Belum"}",
                color = Color(0xFF94A3B8),
                fontSize = 10.sp
            )
            if (canManage && nextStage != null) {
                OutlinedButton(
                    onClick = { onAdvanceStage(nextStage) },
                    border = BorderStroke(1.dp, RhCyan),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Lanjutkan ke ${nextStage.shortLabel}",
                        color = RhCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
