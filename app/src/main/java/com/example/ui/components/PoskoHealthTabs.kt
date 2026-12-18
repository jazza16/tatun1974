package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShareLocation
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PatientReferralEntity
import com.example.data.local.PoskoHealthSyncStatus
import com.example.data.local.PsychosocialLogEntity
import com.example.data.local.ShelterHealthDailyEntity
import com.example.data.local.ShelterMedicineStockEntity
import com.example.data.repository.PoskoHealthManager
import com.example.data.repository.PoskoKlbStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PoskoHealthDailyTabContent(
    poskoId: String,
    poskoName: String,
    defaultRefugees: Int,
    canWrite: Boolean,
    dailyReports: List<ShelterHealthDailyEntity>,
    onSubmitDaily: (
        totalPengungsi: Int,
        balita: Int,
        ibuHamil: Int,
        lansia: Int,
        disabilitas: Int,
        kasusDiare: Int,
        kasusDemam: Int,
        kasusIspa: Int,
        kasusLain: Int,
        keluhanUtama: String,
        catatan: String
    ) -> Unit
) {
    var totalPengungsi by rememberSaveable(poskoId) { mutableIntStateOf(defaultRefugees.coerceAtLeast(0)) }
    var balita by rememberSaveable(poskoId) { mutableIntStateOf(0) }
    var ibuHamil by rememberSaveable(poskoId) { mutableIntStateOf(0) }
    var lansia by rememberSaveable(poskoId) { mutableIntStateOf(0) }
    var disabilitas by rememberSaveable(poskoId) { mutableIntStateOf(0) }
    var kasusDiare by rememberSaveable(poskoId) { mutableIntStateOf(0) }
    var kasusDemam by rememberSaveable(poskoId) { mutableIntStateOf(0) }
    var kasusIspa by rememberSaveable(poskoId) { mutableIntStateOf(0) }
    var kasusLain by rememberSaveable(poskoId) { mutableIntStateOf(0) }
    var keluhanUtama by rememberSaveable(poskoId) { mutableStateOf("") }
    var catatan by rememberSaveable(poskoId) { mutableStateOf("") }

    val klbCases = kasusDiare + kasusDemam + kasusIspa
    val previewKlbStatus = remember(klbCases, totalPengungsi) {
        PoskoHealthManager.evaluateKlbStatus(klbCases, totalPengungsi)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (canWrite) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = HealthHudColors.Surface),
                border = BorderStroke(1.dp, HealthHudColors.Cyan.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "INPUT CEPAT SURVEILANS HARIAN",
                            color = HealthHudColors.Cyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val isWaspada = previewKlbStatus == PoskoKlbStatus.WASPADA_KLB
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = (if (isWaspada) HealthHudColors.Red else HealthHudColors.Green).copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, if (isWaspada) HealthHudColors.Red else HealthHudColors.Green)
                        ) {
                            Text(
                                text = if (isWaspada) "PREDIKSI: WASPADA KLB" else "PREDIKSI: NORMAL",
                                color = if (isWaspada) HealthHudColors.Red else HealthHudColors.Green,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text("Posko Aktif: $poskoName", color = HealthHudColors.Slate, fontSize = 11.sp)

                    PoskoHudCounterRow(
                        label = "Total Pengungsi",
                        value = totalPengungsi,
                        accent = HealthHudColors.Cyan,
                        stepBig = 10,
                        tagPrefix = "counter_total_pengungsi",
                        onValueChange = { totalPengungsi = it }
                    )

                    Text("Kelompok Rentan", color = HealthHudColors.Amber, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PoskoHudCompactCounter("Balita", balita, HealthHudColors.Amber, Modifier.weight(1f)) { balita = it }
                        PoskoHudCompactCounter("Ibu Hamil", ibuHamil, HealthHudColors.Amber, Modifier.weight(1f)) { ibuHamil = it }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PoskoHudCompactCounter("Lansia", lansia, HealthHudColors.Amber, Modifier.weight(1f)) { lansia = it }
                        PoskoHudCompactCounter("Disabilitas", disabilitas, HealthHudColors.Amber, Modifier.weight(1f)) { disabilitas = it }
                    }

                    HorizontalDivider(color = HealthHudColors.Border)
                    Text("Surveilans Kasus Penyakit (24 Jam)", color = HealthHudColors.Orange, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PoskoHudCompactCounter("Diare", kasusDiare, HealthHudColors.Red, Modifier.weight(1f)) { kasusDiare = it }
                        PoskoHudCompactCounter("Demam", kasusDemam, HealthHudColors.Orange, Modifier.weight(1f)) { kasusDemam = it }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PoskoHudCompactCounter("ISPA", kasusIspa, HealthHudColors.Amber, Modifier.weight(1f)) { kasusIspa = it }
                        PoskoHudCompactCounter("Kasus Lain", kasusLain, HealthHudColors.Cyan, Modifier.weight(1f)) { kasusLain = it }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("ISPA / Batuk", "Diare Akut", "Demam Tinggi", "Hipertensi", "Luka Ringan").forEach { chip ->
                            FilterChip(
                                selected = keluhanUtama.equals(chip, ignoreCase = true),
                                onClick = { keluhanUtama = chip },
                                label = { Text(chip, fontSize = 10.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = HealthHudColors.Cyan.copy(alpha = 0.2f),
                                    selectedLabelColor = HealthHudColors.Cyan,
                                    containerColor = HealthHudColors.Card,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = keluhanUtama,
                        onValueChange = { keluhanUtama = it },
                        label = { Text("Keluhan Utama Terbanyak") },
                        placeholder = { Text("Mis. Batuk pilek pada balita & demam") },
                        singleLine = true,
                        colors = healthHudFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_daily_main_complaint")
                    )

                    OutlinedTextField(
                        value = catatan,
                        onValueChange = { catatan = it },
                        label = { Text("Catatan Medis / Kebutuhan Sanitasi") },
                        singleLine = true,
                        colors = healthHudFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSubmitDaily(
                                totalPengungsi,
                                balita,
                                ibuHamil,
                                lansia,
                                disabilitas,
                                kasusDiare,
                                kasusDemam,
                                kasusIspa,
                                kasusLain,
                                keluhanUtama,
                                catatan
                            )
                            kasusDiare = 0
                            kasusDemam = 0
                            kasusIspa = 0
                            kasusLain = 0
                            keluhanUtama = ""
                            catatan = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HealthHudColors.Cyan, contentColor = HealthHudColors.Void),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_submit_daily_health")
                    ) {
                        Text("Simpan Laporan Harian (PENDING_RELAY)", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }
            }
        }

        Text(
            text = "RIWAYAT SURVEILANS HARIAN (${dailyReports.size})",
            color = HealthHudColors.Slate,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace
        )

        if (dailyReports.isEmpty()) {
            PoskoHealthEmptyCard("Belum ada laporan surveilans harian untuk posko ini.")
        } else {
            dailyReports.forEach { report ->
                val caseSum = report.kasusDiare + report.kasusDemam + report.kasusIspa
                val klb = PoskoHealthManager.evaluateKlbStatus(caseSum, report.totalPengungsi)
                val isWaspada = klb == PoskoKlbStatus.WASPADA_KLB
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HealthHudColors.Surface),
                    border = BorderStroke(1.dp, (if (isWaspada) HealthHudColors.Red else HealthHudColors.Border)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${report.tanggal} • ${report.totalPengungsi} Pengungsi",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            PoskoSyncBadge(report.syncStatus)
                        }
                        Text(
                            text = "Diare: ${report.kasusDiare} • Demam: ${report.kasusDemam} • ISPA: ${report.kasusIspa} • Lain: ${report.kasusLain}",
                            color = if (isWaspada) HealthHudColors.Amber else HealthHudColors.Cyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Rentan -> Balita: ${report.balita}, Bumil: ${report.ibuHamil}, Lansia: ${report.lansia}, Disabilitas: ${report.disabilitas}",
                            color = HealthHudColors.Slate,
                            fontSize = 10.5.sp
                        )
                        if (!report.keluhanUtama.isNullOrBlank()) {
                            Text("Keluhan Utama: ${report.keluhanUtama}", color = Color.White, fontSize = 11.sp)
                        }
                        Text(
                            text = "Petugas: ${report.petugasName} (${report.petugasNip}) • ${formatHealthTimestamp(report.timestamp)}",
                            color = HealthHudColors.Slate,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PoskoHealthMedicineTabContent(
    canWrite: Boolean,
    medicines: List<ShelterMedicineStockEntity>,
    onAddMedicineClick: () -> Unit,
    onEditMedicine: (ShelterMedicineStockEntity) -> Unit,
    onAdjustStock: (ShelterMedicineStockEntity, Int) -> Unit
) {
    var showCriticalOnly by rememberSaveable { mutableStateOf(false) }
    val now = System.currentTimeMillis()

    val displayed = remember(medicines, showCriticalOnly) {
        if (!showCriticalOnly) medicines
        else medicines.filter { med ->
            val exp = med.expiredAt
            med.stok < med.stokKritisMin || (exp != null && exp <= now + SEVEN_DAYS_MILLIS)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = !showCriticalOnly,
                    onClick = { showCriticalOnly = false },
                    label = { Text("Semua (${medicines.size})", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = HealthHudColors.Cyan.copy(alpha = 0.2f),
                        selectedLabelColor = HealthHudColors.Cyan,
                        containerColor = HealthHudColors.Card,
                        labelColor = Color.White
                    )
                )
                FilterChip(
                    selected = showCriticalOnly,
                    onClick = { showCriticalOnly = true },
                    label = { Text("Kritis / Exp", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = HealthHudColors.Red.copy(alpha = 0.22f),
                        selectedLabelColor = HealthHudColors.Red,
                        containerColor = HealthHudColors.Card,
                        labelColor = Color.White
                    )
                )
            }

            if (canWrite) {
                Button(
                    onClick = onAddMedicineClick,
                    colors = ButtonDefaults.buttonColors(containerColor = HealthHudColors.Cyan, contentColor = HealthHudColors.Void),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_add_posko_medicine")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah Obat P3K", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah Obat", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        if (displayed.isEmpty()) {
            PoskoHealthEmptyCard(
                if (medicines.isEmpty()) "Belum ada data stok obat P3K untuk posko ini."
                else "Tidak ada obat berstatus kritis atau mendekati kedaluwarsa."
            )
        } else {
            displayed.forEach { med ->
                val exp = med.expiredAt
                val isExpired = exp != null && exp <= now
                val isExpiringSoon = exp != null && !isExpired && exp <= now + SEVEN_DAYS_MILLIS
                val isLowStock = med.stok < med.stokKritisMin
                val borderTint = when {
                    isExpired || isLowStock -> HealthHudColors.Red
                    isExpiringSoon -> HealthHudColors.Orange
                    else -> HealthHudColors.Border
                }

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HealthHudColors.Surface),
                    border = BorderStroke(1.dp, borderTint),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("medicine_card_${med.medicineId}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Default.Medication, contentDescription = null, tint = HealthHudColors.Cyan, modifier = Modifier.size(16.dp))
                                    Text(med.namaObat, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                }
                                Text("${med.kategori} • Min: ${med.stokKritisMin} ${med.satuan}", color = HealthHudColors.Slate, fontSize = 11.sp)
                                Text(
                                    text = if (exp != null) "Exp: ${formatHealthDateOnly(exp)}" else "Exp: Tidak kedaluwarsa",
                                    color = if (isExpired || isExpiringSoon) HealthHudColors.Orange else HealthHudColors.Slate,
                                    fontSize = 10.5.sp
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${med.stok} ${med.satuan}",
                                    color = if (isLowStock) HealthHudColors.Red else HealthHudColors.Green,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                                PoskoSyncBadge(med.syncStatus)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isExpired) PoskoStatusPill("KADALUWARSA", HealthHudColors.Red)
                                if (isExpiringSoon) PoskoStatusPill("EXP ≤ 7 HARI", HealthHudColors.Orange)
                                if (isLowStock) PoskoStatusPill("STOK KRITIS", HealthHudColors.Red)
                                if (!isExpired && !isExpiringSoon && !isLowStock) PoskoStatusPill("STOK AMAN", HealthHudColors.Green)
                            }

                            if (canWrite) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onAdjustStock(med, -1) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Kurangi stok ${med.namaObat}", tint = HealthHudColors.Amber)
                                    }
                                    IconButton(
                                        onClick = { onAdjustStock(med, +1) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Tambah stok ${med.namaObat}", tint = HealthHudColors.Green)
                                    }
                                    IconButton(
                                        onClick = { onEditMedicine(med) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit ${med.namaObat}", tint = HealthHudColors.Cyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PoskoHealthReferralTabContent(
    canWrite: Boolean,
    referrals: List<PatientReferralEntity>,
    onNewReferralClick: () -> Unit,
    onCallHospitalClick: (PatientReferralEntity) -> Unit,
    onSharePoskoLocationClick: (PatientReferralEntity) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (canWrite) {
            Button(
                onClick = onNewReferralClick,
                colors = ButtonDefaults.buttonColors(containerColor = HealthHudColors.Red, contentColor = Color.White),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_create_igd_referral")
            ) {
                Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("+ Buat Rujukan Pasien IGD", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            }
        }

        if (referrals.isEmpty()) {
            PoskoHealthEmptyCard("Belum ada daftar rujukan pasien IGD untuk posko ini.")
        } else {
            referrals.forEach { ref ->
                val triageTint = when {
                    ref.triase.contains("MERAH", ignoreCase = true) -> HealthHudColors.Red
                    ref.triase.contains("KUNING", ignoreCase = true) -> HealthHudColors.Amber
                    else -> HealthHudColors.Green
                }
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HealthHudColors.Surface),
                    border = BorderStroke(1.dp, triageTint.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("referral_card_${ref.referralId}")
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(ref.patientLabel, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                                if (ref.nikMasked.isNotBlank()) {
                                    Text("NIK: ${ref.nikMasked}", color = HealthHudColors.Cyan, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                                }
                                Text("Tujuan: ${ref.tujuanRs}", color = HealthHudColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                PoskoStatusPill(ref.triase, triageTint)
                                PoskoSyncBadge(ref.syncStatus)
                            }
                        }

                        Text("Keluhan: ${ref.keluhan}", color = Color(0xFFE2E8F0), fontSize = 11.5.sp)
                        Text(
                            text = "Ambulans: ${ref.statusAmbulans.replace('_', ' ')} • Petugas NIP: ${ref.petugasNip} • ${formatHealthTimestamp(ref.timestamp)}",
                            color = HealthHudColors.Slate,
                            fontSize = 10.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onCallHospitalClick(ref) },
                                border = BorderStroke(1.dp, HealthHudColors.Green),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_call_rs_${ref.referralId}")
                            ) {
                                Icon(Icons.Default.Call, contentDescription = null, tint = HealthHudColors.Green, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Hubungi RS/IGD", color = HealthHudColors.Green, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }

                            Button(
                                onClick = { onSharePoskoLocationClick(ref) },
                                colors = ButtonDefaults.buttonColors(containerColor = HealthHudColors.Cyan, contentColor = HealthHudColors.Void),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_share_loc_${ref.referralId}")
                            ) {
                                Icon(Icons.Default.ShareLocation, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kirim Lokasi Posko", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PoskoHealthPsychosocialTabContent(
    poskoId: String,
    defaultFacilitator: String,
    canWrite: Boolean,
    logs: List<PsychosocialLogEntity>,
    onSubmitPsychosocial: (
        kelompokSasaran: String,
        metode: String,
        jumlahPeserta: Int,
        fasilitator: String,
        catatan: String,
        butuhRujukanPsikolog: Boolean
    ) -> Unit
) {
    val targetGroups = listOf("Anak-Anak", "Ibu & Balita", "Lansia", "Disabilitas", "Umum / Dewasa")
    val methods = listOf("Trauma Healing", "Konseling Kelompok", "Bermain Terapeutik", "Konseling Individu")

    var kelompokSasaran by rememberSaveable(poskoId) { mutableStateOf(targetGroups.first()) }
    var metode by rememberSaveable(poskoId) { mutableStateOf(methods.first()) }
    var jumlahPeserta by rememberSaveable(poskoId) { mutableIntStateOf(12) }
    var fasilitator by rememberSaveable(poskoId) { mutableStateOf(defaultFacilitator.ifBlank { "Tim Psikososial BPBD" }) }
    var catatan by rememberSaveable(poskoId) { mutableStateOf("") }
    var butuhRujukan by rememberSaveable(poskoId) { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (canWrite) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = HealthHudColors.Surface),
                border = BorderStroke(1.dp, HealthHudColors.Cyan.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Psychology, contentDescription = null, tint = HealthHudColors.Cyan, modifier = Modifier.size(18.dp))
                        Text(
                            text = "CATAT SESI DUKUNGAN PSIKOSOSIAL",
                            color = HealthHudColors.Cyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    Text("Kelompok Sasaran", color = HealthHudColors.Slate, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        targetGroups.forEach { group ->
                            FilterChip(
                                selected = kelompokSasaran == group,
                                onClick = { kelompokSasaran = group },
                                label = { Text(group, fontSize = 10.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = HealthHudColors.Cyan.copy(alpha = 0.2f),
                                    selectedLabelColor = HealthHudColors.Cyan,
                                    containerColor = HealthHudColors.Card,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }

                    Text("Metode Intervensi", color = HealthHudColors.Slate, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        methods.forEach { m ->
                            FilterChip(
                                selected = metode == m,
                                onClick = { metode = m },
                                label = { Text(m, fontSize = 10.5.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = HealthHudColors.Amber.copy(alpha = 0.2f),
                                    selectedLabelColor = HealthHudColors.Amber,
                                    containerColor = HealthHudColors.Card,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }

                    PoskoHudCounterRow(
                        label = "Jumlah Peserta",
                        value = jumlahPeserta,
                        accent = HealthHudColors.Green,
                        stepBig = 5,
                        tagPrefix = "counter_psychosocial_participants",
                        onValueChange = { jumlahPeserta = it }
                    )

                    OutlinedTextField(
                        value = fasilitator,
                        onValueChange = { fasilitator = it },
                        label = { Text("Fasilitator / Pendamping") },
                        singleLine = true,
                        colors = healthHudFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = catatan,
                        onValueChange = { catatan = it },
                        label = { Text("Catatan Observasi & Respon Peserta") },
                        singleLine = true,
                        colors = healthHudFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Butuh Rujukan Psikolog Lanjutan", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Tandai jika ditemukan trauma berat", color = HealthHudColors.Slate, fontSize = 10.sp)
                        }
                        Switch(
                            checked = butuhRujukan,
                            onCheckedChange = { butuhRujukan = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = HealthHudColors.Red)
                        )
                    }

                    Button(
                        onClick = {
                            onSubmitPsychosocial(
                                kelompokSasaran,
                                metode,
                                jumlahPeserta,
                                fasilitator.trim().ifBlank { "Petugas Posko" },
                                catatan,
                                butuhRujukan
                            )
                            catatan = ""
                            butuhRujukan = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HealthHudColors.Cyan, contentColor = HealthHudColors.Void),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_submit_psychosocial")
                    ) {
                        Text("Simpan Log Psikososial", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }
            }
        }

        Text(
            text = "RIWAYAT LOG PSIKOSOSIAL (${logs.size})",
            color = HealthHudColors.Slate,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace
        )

        if (logs.isEmpty()) {
            PoskoHealthEmptyCard("Belum ada catatan kegiatan dukungan psikososial untuk posko ini.")
        } else {
            logs.forEach { log ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HealthHudColors.Surface),
                    border = BorderStroke(1.dp, if (log.butuhRujukanPsikolog) HealthHudColors.Orange else HealthHudColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${log.kelompokSasaran} • ${log.metode}",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            PoskoSyncBadge(log.syncStatus)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            PoskoStatusPill("${log.jumlahPeserta} Peserta", HealthHudColors.Green)
                            if (log.butuhRujukanPsikolog) {
                                PoskoStatusPill("PERLU RUJUKAN PSIKOLOG", HealthHudColors.Orange)
                            }
                        }
                        if (!log.catatan.isNullOrBlank()) {
                            Text(log.catatan, color = Color(0xFFE2E8F0), fontSize = 11.sp)
                        }
                        Text(
                            text = "Fasilitator: ${log.fasilitator} • ${formatHealthTimestamp(log.timestamp)}",
                            color = HealthHudColors.Slate,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PoskoHudCounterRow(
    label: String,
    value: Int,
    accent: Color,
    stepBig: Int,
    tagPrefix: String,
    onValueChange: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = HealthHudColors.Card,
        border = BorderStroke(1.dp, HealthHudColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(
                    onClick = { onValueChange((value - stepBig).coerceAtLeast(0)) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, HealthHudColors.Border),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("-$stepBig", color = HealthHudColors.Slate, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(
                    onClick = { onValueChange((value - 1).coerceAtLeast(0)) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("${tagPrefix}_dec")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Kurangi $label", tint = HealthHudColors.Amber)
                }
                Text(
                    text = "$value",
                    color = accent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.width(44.dp)
                )
                IconButton(
                    onClick = { onValueChange(value + 1) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("${tagPrefix}_inc")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah $label", tint = HealthHudColors.Green)
                }
                OutlinedButton(
                    onClick = { onValueChange(value + stepBig) },
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    border = BorderStroke(1.dp, HealthHudColors.Border),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("+$stepBig", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PoskoHudCompactCounter(
    label: String,
    value: Int,
    accent: Color,
    modifier: Modifier = Modifier,
    onValueChange: (Int) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = HealthHudColors.Card,
        border = BorderStroke(1.dp, HealthHudColors.Border),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(label, color = HealthHudColors.Slate, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("$value", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { onValueChange((value - 1).coerceAtLeast(0)) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Kurangi $label", tint = HealthHudColors.Slate, modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { onValueChange(value + 1) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah $label", tint = accent, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
internal fun PoskoStatusPill(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
internal fun PoskoSyncBadge(syncStatus: String) {
    val synced = syncStatus == PoskoHealthSyncStatus.SENT_CLOUD
    val color = if (synced) HealthHudColors.Green else HealthHudColors.Amber
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(
            imageVector = if (synced) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = if (synced) "Tersinkron ke Cloud" else "Menunggu Relay Cloud",
            tint = color,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = if (synced) "CLOUD" else "PENDING_RELAY",
            color = color,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun PoskoHealthEmptyCard(message: String) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = HealthHudColors.Surface),
        border = BorderStroke(1.dp, HealthHudColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            color = HealthHudColors.Slate,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        )
    }
}

private fun formatHealthTimestamp(millis: Long): String {
    return SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id-ID")).format(Date(millis))
}

private fun formatHealthDateOnly(millis: Long): String {
    return SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")).format(Date(millis))
}
