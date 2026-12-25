package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.core.content.ContextCompat
import com.example.data.local.AppDatabase
import com.example.data.local.MukomukoVolunteerPoskoCatalog
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerRoles
import com.example.data.local.PatientReferralEntity
import com.example.data.local.PoskoHealthSyncStatus
import com.example.data.local.ShelterMedicineStockEntity
import com.example.data.repository.PoskoHealthManager
import com.example.data.repository.PoskoKlbEvaluationResult
import com.example.data.repository.PoskoKlbStatus
import com.example.data.repository.PoskoLogisticsRepository
import com.example.data.sync.PoskoHealthSyncManager
import com.example.ui.sop.SopGate
import com.example.ui.sop.SopInfoIcon
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PoskoHealthSelectorItem(
    val poskoId: String,
    val poskoName: String,
    val defaultRefugees: Int = 0,
    val latitude: Double? = null,
    val longitude: Double? = null
)

private fun hasPoskoHealthWriteAccess(context: Context, officerRole: String): Boolean {
    val auth = OfficerAuthManager(context.applicationContext)
    if (!auth.isOfficerLoggedIn()) return false
    val role = officerRole.trim().ifBlank { auth.getOfficerRole().trim() }
    return role.contains("Manajer", ignoreCase = true) ||
        role.contains("Operator", ignoreCase = true) ||
        role.contains("Logistik", ignoreCase = true) ||
        role.contains("TRC", ignoreCase = true) ||
        role.contains("Koord", ignoreCase = true) ||
        role.contains("Administrasi", ignoreCase = true) ||
        role.equals(OfficerRoles.SUPER_ADMIN, ignoreCase = true)
}

/**
 * Panel Tactical/Dark HUD untuk modul "Surveilans Kesehatan & Psikososial Posko".
 * Offline-first Room + Auto-Relay Cloud Firestore + RBAC Petugas BPBD.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PoskoHealthPanel(
    officerNip: String,
    officerName: String,
    officerRole: String,
    initialPoskoId: String = "",
    poskoOptions: List<PoskoHealthSelectorItem> = emptyList()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val authManager = remember(context) { OfficerAuthManager(context.applicationContext) }
    val isOfficerSession = remember(context) { authManager.isOfficerLoggedIn() }
    if (!isOfficerSession) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HealthHudColors.Void)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Lock, contentDescription = "Akses Terbatas", tint = HealthHudColors.Red, modifier = Modifier.size(36.dp))
                Text("Akses Surveilans Kesehatan Posko Terbatas", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Login sebagai petugas BPBD untuk membuka modul surveilans posko.", color = HealthHudColors.Slate, fontSize = 12.sp)
            }
        }
        return
    }

    val effectiveRole = remember(officerRole, authManager) {
        officerRole.trim().ifBlank { authManager.getOfficerRole().trim() }.ifBlank { "Petugas" }
    }
    val effectiveNip = remember(officerNip, authManager) {
        officerNip.trim().ifBlank { authManager.getOfficerBadgeId().trim() }.ifBlank { "BPBD-MM" }
    }
    val effectiveName = remember(officerName, authManager) {
        officerName.trim().ifBlank { authManager.getOfficerName().trim() }.ifBlank { "Petugas Posko" }
    }
    val canWrite = remember(context, effectiveRole) {
        hasPoskoHealthWriteAccess(context, effectiveRole)
    }

    val dao = remember(context) { AppDatabase.getDatabase(context).poskoHealthDao() }
    val manager = remember(context) { PoskoHealthManager.getInstance(context) }

    val poskoRepo = remember(context) { PoskoLogisticsRepository.getInstance(context) }
    val poskoUnits by poskoRepo.poskoUnits.collectAsStateWithLifecycle()

    val resolvedPoskoList = remember(poskoOptions, poskoUnits) {
        if (poskoOptions.isNotEmpty()) {
            poskoOptions
        } else if (poskoUnits.isNotEmpty()) {
            poskoUnits.map { unit ->
                val catalogMatch = MukomukoVolunteerPoskoCatalog.POSKO_LIST.firstOrNull {
                    it.districtName.equals(unit.district, ignoreCase = true) ||
                        unit.poskoName.contains(it.districtName, ignoreCase = true)
                }
                PoskoHealthSelectorItem(
                    poskoId = unit.poskoId,
                    poskoName = "${unit.poskoName} (${unit.district})",
                    defaultRefugees = unit.totalJiwa,
                    latitude = catalogMatch?.latitude,
                    longitude = catalogMatch?.longitude
                )
            }
        } else {
            MukomukoVolunteerPoskoCatalog.POSKO_LIST.mapIndexed { idx, pt ->
                PoskoHealthSelectorItem(
                    poskoId = "POSKO-${String.format(Locale.US, "%02d", idx + 1)}",
                    poskoName = "${pt.poskoName} (${pt.districtName})",
                    defaultRefugees = pt.evacueeCount,
                    latitude = pt.latitude,
                    longitude = pt.longitude
                )
            }
        }
    }

    var selectedPoskoId by rememberSaveable {
        mutableStateOf(
            initialPoskoId.trim().ifBlank {
                resolvedPoskoList.firstOrNull()?.poskoId ?: "posko_mm_01"
            }
        )
    }

    val selectedPoskoUnit = remember(poskoUnits, selectedPoskoId) {
        poskoUnits.firstOrNull { it.poskoId == selectedPoskoId || it.poskoCode == selectedPoskoId }
    }

    val selectedPoskoItem = remember(resolvedPoskoList, selectedPoskoId, selectedPoskoUnit) {
        resolvedPoskoList.firstOrNull { it.poskoId == selectedPoskoId || it.poskoId == selectedPoskoUnit?.poskoId }
            ?: (selectedPoskoUnit?.let {
                PoskoHealthSelectorItem(
                    poskoId = it.poskoId,
                    poskoName = "${it.poskoName} (${it.district})",
                    defaultRefugees = it.totalJiwa
                )
            })
            ?: resolvedPoskoList.firstOrNull()
            ?: PoskoHealthSelectorItem(selectedPoskoId, selectedPoskoId)
    }

    val selectedPoskoRefugees = selectedPoskoUnit?.totalJiwa ?: selectedPoskoItem.defaultRefugees
    var poskoDropdownExpanded by remember { mutableStateOf(false) }

    val todayIso = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    val dailyReports by manager.observeHealthDaily(selectedPoskoId).collectAsState(initial = emptyList())
    val medicineStocks by manager.observeMedicineStock(selectedPoskoId).collectAsState(initial = emptyList())
    val patientReferrals by manager.observePatientReferrals(selectedPoskoId).collectAsState(initial = emptyList())
    val psychosocialLogs by manager.observePsychosocialLogs(selectedPoskoId).collectAsState(initial = emptyList())

    var klbEvaluation by remember {
        mutableStateOf(
            PoskoKlbEvaluationResult(
                status = PoskoKlbStatus.NORMAL,
                poskoId = selectedPoskoId,
                tanggal = todayIso,
                totalKasus24Jam = 0,
                totalPengungsi = selectedPoskoRefugees,
                persentaseKasus = 0.0,
                alasan = "Belum ada laporan 24 jam terakhir"
            )
        )
    }
    var criticalMedicineCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(selectedPoskoId, dailyReports, todayIso, selectedPoskoRefugees) {
        klbEvaluation = manager.evaluasiDetailKlb(selectedPoskoId, todayIso, selectedPoskoRefugees)
    }
    LaunchedEffect(selectedPoskoId, medicineStocks) {
        criticalMedicineCount = manager.cekStokKritis(selectedPoskoId).size
    }

    var currentLat by remember { mutableStateOf<Double?>(null) }
    var currentLon by remember { mutableStateOf<Double?>(null) }

    @SuppressLint("MissingPermission")
    fun fetchDeviceGps() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return
        runCatching {
            LocationServices.getFusedLocationProviderClient(context).lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    currentLat = loc.latitude
                    currentLon = loc.longitude
                }
            }
        }
    }

    val gpsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) fetchDeviceGps()
    }

    fun refreshOrAskGps() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) fetchDeviceGps() else gpsLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    DisposableEffect(context, dao) {
        PoskoHealthSyncManager.observeConnectivityAndSync(context, dao)
        onDispose {
            PoskoHealthSyncManager.unregisterConnectivityObserver(context)
        }
    }
    LaunchedEffect(Unit) { fetchDeviceGps() }

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) }
    var isSyncing by remember { mutableStateOf(false) }
    var showMedicineDialog by remember { mutableStateOf(false) }
    var editingMedicine by remember { mutableStateOf<ShelterMedicineStockEntity?>(null) }
    var showReferralDialog by remember { mutableStateOf(false) }
    var dialTargetHospital by remember { mutableStateOf<String?>(null) }

    val pendingRelayCount = remember(dailyReports, medicineStocks, patientReferrals, psychosocialLogs) {
        dailyReports.count { it.syncStatus == PoskoHealthSyncStatus.PENDING_RELAY } +
            medicineStocks.count { it.syncStatus == PoskoHealthSyncStatus.PENDING_RELAY } +
            patientReferrals.count { it.syncStatus == PoskoHealthSyncStatus.PENDING_RELAY } +
            psychosocialLogs.count { it.syncStatus == PoskoHealthSyncStatus.PENDING_RELAY }
    }

    val displayPengungsi = selectedPoskoRefugees
    val displayKasusAktif = remember(dailyReports) {
        val latest = dailyReports.firstOrNull()
        if (latest == null) 0 else latest.kasusDiare + latest.kasusDemam + latest.kasusIspa + latest.kasusLain
    }

    val (klbLabel, klbColor) = remember(klbEvaluation) {
        when {
            klbEvaluation.status == PoskoKlbStatus.WASPADA_KLB &&
                (klbEvaluation.totalKasus24Jam >= 6 || klbEvaluation.persentaseKasus > 10.0) ->
                "MERAH • KLB" to HealthHudColors.Red
            klbEvaluation.status == PoskoKlbStatus.WASPADA_KLB ->
                "WASPADA" to HealthHudColors.Amber
            else ->
                "HIJAU • AMAN" to HealthHudColors.Green
        }
    }

    val effectiveLat = currentLat ?: selectedPoskoItem.latitude
    val effectiveLon = currentLon ?: selectedPoskoItem.longitude

    SopGate(
        sopId = "SOP_KESEHATAN_KLB",
        officerNip = effectiveNip,
        officerName = effectiveName,
        officerRole = effectiveRole
    ) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HealthHudColors.Void)
            .testTag("posko_health_panel"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. HEADER SURVEILANS KESEHATAN & PSIKOSOSIAL POSKO
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = HealthHudColors.Surface),
                border = BorderStroke(1.2.dp, HealthHudColors.Cyan.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(HealthHudColors.Cyan.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HealthAndSafety,
                                    contentDescription = "Ikon Surveilans Kesehatan Posko",
                                    tint = HealthHudColors.Cyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "SURVEILANS KESEHATAN & PSIKOSOSIAL POSKO",
                                    color = HealthHudColors.Cyan,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "BPBD Mukomuko • Deteksi Dini KLB, P3K & Dukungan Psikososial",
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 10.sp
                                )
                            }
                        }

                        SopInfoIcon(
                            sopId = "SOP_KESEHATAN_KLB",
                            officerNip = effectiveNip,
                            officerName = effectiveName,
                            officerRole = effectiveRole,
                            tint = HealthHudColors.Cyan
                        )
                        IconButton(
                            onClick = {
                                if (isSyncing) return@IconButton
                                isSyncing = true
                                scope.launch {
                                    val ok = PoskoHealthSyncManager.syncPendingToFirestore(context)
                                    isSyncing = false
                                    Toast.makeText(
                                        context,
                                        if (ok) "Sinkronisasi Kesehatan Posko selesai." else "Offline; antrean tetap aman di Room.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_sync_posko_health")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Sinkronkan Data Kesehatan ke Cloud",
                                tint = if (pendingRelayCount > 0) HealthHudColors.Amber else HealthHudColors.Green
                            )
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = (if (pendingRelayCount > 0) HealthHudColors.Amber else HealthHudColors.Green).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, if (pendingRelayCount > 0) HealthHudColors.Amber else HealthHudColors.Green)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (pendingRelayCount > 0) Icons.Default.CloudUpload else Icons.Default.CloudDone,
                                    contentDescription = null,
                                    tint = if (pendingRelayCount > 0) HealthHudColors.Amber else HealthHudColors.Green,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (pendingRelayCount > 0) "$pendingRelayCount Antrean PENDING_RELAY" else "Cloud Tersinkron",
                                    color = if (pendingRelayCount > 0) HealthHudColors.Amber else HealthHudColors.Green,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = (if (canWrite) HealthHudColors.Cyan else HealthHudColors.Red).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, if (canWrite) HealthHudColors.Cyan else HealthHudColors.Red)
                        ) {
                            Text(
                                text = if (canWrite) "RBAC: Akses Tulis ($effectiveRole)" else "RBAC: Baca Saja ($effectiveRole)",
                                color = if (canWrite) HealthHudColors.Cyan else HealthHudColors.Red,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = poskoDropdownExpanded,
                        onExpandedChange = { poskoDropdownExpanded = !poskoDropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedPoskoItem.poskoName,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Posko Pengungsian Terpilih") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = poskoDropdownExpanded) },
                            colors = healthHudFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .testTag("selector_posko_health")
                        )
                        ExposedDropdownMenu(
                            expanded = poskoDropdownExpanded,
                            onDismissRequest = { poskoDropdownExpanded = false }
                        ) {
                            resolvedPoskoList.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text(item.poskoName, fontSize = 12.5.sp) },
                                    onClick = {
                                        selectedPoskoId = item.poskoId
                                        poskoDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. KARTU RINGKASAN (4 METRIK)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PoskoHealthMetricCard(
                        title = "Total Pengungsi",
                        value = "$displayPengungsi",
                        subtitle = "Jiwa terdata",
                        accent = HealthHudColors.Cyan,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("card_health_total_pengungsi")
                    )
                    PoskoHealthMetricCard(
                        title = "Kasus Aktif",
                        value = "$displayKasusAktif",
                        subtitle = "Diare/Demam/ISPA/Lain",
                        accent = if (displayKasusAktif > 0) HealthHudColors.Orange else HealthHudColors.Green,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("card_health_active_cases")
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PoskoHealthMetricCard(
                        title = "Status KLB",
                        value = klbLabel,
                        subtitle = "${klbEvaluation.totalKasus24Jam} kasus / 24 jam",
                        accent = klbColor,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("card_health_klb_status")
                    )
                    PoskoHealthMetricCard(
                        title = "Obat Kritis",
                        value = "$criticalMedicineCount",
                        subtitle = if (criticalMedicineCount > 0) "Stok min / Exp ≤ 7h" else "Stok & Exp aman",
                        accent = if (criticalMedicineCount > 0) HealthHudColors.Red else HealthHudColors.Green,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("card_health_critical_medicine")
                    )
                }
            }
        }

        // 3. SUB-TAB / CHIP NAVIGASI (HARIAN, STOK OBAT P3K, RUJUKAN IGD, PSIKOSOSIAL)
        item {
            val subTabs = listOf(
                Triple(0, "Harian", Icons.Default.MonitorHeart),
                Triple(1, "Stok Obat P3K", Icons.Default.Medication),
                Triple(2, "Rujukan IGD", Icons.Default.LocalHospital),
                Triple(3, "Psikososial", Icons.Default.Psychology)
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                subTabs.forEach { (idx, title, icon) ->
                    FilterChip(
                        selected = activeSubTab == idx,
                        onClick = { activeSubTab = idx },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(title, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HealthHudColors.Cyan.copy(alpha = 0.22f),
                            selectedLabelColor = HealthHudColors.Cyan,
                            selectedLeadingIconColor = HealthHudColors.Cyan,
                            containerColor = HealthHudColors.Surface,
                            labelColor = Color.White,
                            iconColor = HealthHudColors.Slate
                        ),
                        modifier = Modifier.testTag("chip_posko_health_tab_$idx")
                    )
                }
            }
        }

        // 4. KONTEN SUB-TAB AKTIF
        item {
            when (activeSubTab) {
                0 -> PoskoHealthDailyTabContent(
                    poskoId = selectedPoskoId,
                    poskoName = selectedPoskoItem.poskoName,
                    defaultRefugees = selectedPoskoRefugees,
                    canWrite = canWrite,
                    dailyReports = dailyReports,
                    onSubmitDaily = { total, balita, bumil, lansia, disabilitas, diare, demam, ispa, lain, keluhan, catatan ->
                        scope.launch {
                            manager.simpanLaporanHarian(
                                poskoId = selectedPoskoId,
                                tanggal = todayIso,
                                totalPengungsi = total,
                                balita = balita,
                                ibuHamil = bumil,
                                lansia = lansia,
                                disabilitas = disabilitas,
                                kasusDiare = diare,
                                kasusDemam = demam,
                                kasusIspa = ispa,
                                kasusLain = lain,
                                keluhanUtama = keluhan,
                                catatan = catatan,
                                petugasNip = effectiveNip,
                                petugasName = effectiveName
                            )
                            Toast.makeText(context, "Laporan surveilans harian disimpan (PENDING_RELAY).", Toast.LENGTH_SHORT).show()
                            PoskoHealthSyncManager.syncPendingToFirestore(context)
                        }
                    }
                )

                1 -> PoskoHealthMedicineTabContent(
                    canWrite = canWrite,
                    medicines = medicineStocks,
                    onAddMedicineClick = {
                        editingMedicine = null
                        showMedicineDialog = true
                    },
                    onEditMedicine = { stock ->
                        editingMedicine = stock
                        showMedicineDialog = true
                    },
                    onAdjustStock = { stock, delta ->
                        scope.launch {
                            manager.simpanStokObat(
                                poskoId = stock.poskoId,
                                namaObat = stock.namaObat,
                                kategori = stock.kategori,
                                stok = (stock.stok + delta).coerceAtLeast(0),
                                satuan = stock.satuan,
                                expiredAt = stock.expiredAt,
                                stokKritisMin = stock.stokKritisMin,
                                medicineId = stock.medicineId
                            )
                            PoskoHealthSyncManager.syncPendingToFirestore(context)
                        }
                    }
                )

                2 -> PoskoHealthReferralTabContent(
                    canWrite = canWrite,
                    referrals = patientReferrals,
                    onNewReferralClick = {
                        refreshOrAskGps()
                        showReferralDialog = true
                    },
                    onCallHospitalClick = { ref: PatientReferralEntity ->
                        dialTargetHospital = ref.tujuanRs
                    },
                    onSharePoskoLocationClick = { ref: PatientReferralEntity ->
                        val payload = manager.buildEmergencyReferralSharePayload(
                            referral = ref,
                            poskoName = selectedPoskoItem.poskoName,
                            latitude = effectiveLat,
                            longitude = effectiveLon
                        )
                        val waIntent = manager.buildWhatsAppShareIntent(payload)
                        val startedWa = runCatching { context.startActivity(waIntent) }.isSuccess
                        if (!startedWa) {
                            val fallbackIntent = Intent.createChooser(
                                Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, payload)
                                },
                                "Kirim Lokasi Posko & Rujukan"
                            ).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(fallbackIntent) }.onFailure {
                                Toast.makeText(context, "Tidak ada aplikasi pesan yang tersedia.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )

                else -> PoskoHealthPsychosocialTabContent(
                    poskoId = selectedPoskoId,
                    defaultFacilitator = effectiveName,
                    canWrite = canWrite,
                    logs = psychosocialLogs,
                    onSubmitPsychosocial = { sasaran, metode, peserta, fasilitator, catatan, butuhRujukan ->
                        scope.launch {
                            manager.simpanLogPsikososial(
                                poskoId = selectedPoskoId,
                                kelompokSasaran = sasaran,
                                metode = metode,
                                jumlahPeserta = peserta,
                                fasilitator = fasilitator,
                                catatan = catatan,
                                butuhRujukanPsikolog = butuhRujukan
                            )
                            Toast.makeText(context, "Log dukungan psikososial disimpan.", Toast.LENGTH_SHORT).show()
                            PoskoHealthSyncManager.syncPendingToFirestore(context)
                        }
                    }
                )
            }
        }
    }

    if (showMedicineDialog) {
        PoskoMedicineFormDialog(
            initialStock = editingMedicine,
            poskoName = selectedPoskoItem.poskoName,
            onDismiss = {
                showMedicineDialog = false
                editingMedicine = null
            },
            onSave = { nama, kategori, stok, satuan, minStok, expMillis ->
                scope.launch {
                    manager.simpanStokObat(
                        poskoId = selectedPoskoId,
                        namaObat = nama,
                        kategori = kategori,
                        stok = stok,
                        satuan = satuan,
                        expiredAt = expMillis,
                        stokKritisMin = minStok,
                        medicineId = editingMedicine?.medicineId.orEmpty()
                    )
                    showMedicineDialog = false
                    editingMedicine = null
                    Toast.makeText(context, "Stok obat $nama disimpan.", Toast.LENGTH_SHORT).show()
                    PoskoHealthSyncManager.syncPendingToFirestore(context)
                }
            }
        )
    }

    if (showReferralDialog) {
        PoskoReferralFormDialog(
            poskoName = selectedPoskoItem.poskoName,
            currentLat = effectiveLat,
            currentLon = effectiveLon,
            onRefreshGps = ::refreshOrAskGps,
            onDismiss = { showReferralDialog = false },
            onSave = { label, nik, keluhan, triase, tujuanRs, statusAmbulans ->
                scope.launch {
                    manager.buatRujukanIgd(
                        poskoId = selectedPoskoId,
                        poskoName = selectedPoskoItem.poskoName,
                        patientLabel = label,
                        nikMasked = nik,
                        keluhan = keluhan,
                        triase = triase,
                        tujuanRs = tujuanRs,
                        statusAmbulans = statusAmbulans,
                        petugasNip = effectiveNip,
                        latitude = effectiveLat,
                        longitude = effectiveLon
                    )
                    showReferralDialog = false
                    Toast.makeText(context, "Rujukan IGD untuk $label disimpan.", Toast.LENGTH_SHORT).show()
                    PoskoHealthSyncManager.syncPendingToFirestore(context)
                }
            }
        )
    }

    dialTargetHospital?.let { rsName ->
        PoskoHospitalDialDialog(
            hospitalTarget = rsName,
            onDialNumber = { phone ->
                dialTargetHospital = null
                val intent = manager.buildHospitalPhoneDialIntent(phone)
                runCatching { context.startActivity(intent) }.onFailure {
                    Toast.makeText(context, "Gagal membuka aplikasi telepon.", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { dialTargetHospital = null }
        )
    }
    }
}

@Composable
private fun PoskoHealthMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HealthHudColors.Surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = HealthHudColors.Slate,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                color = accent,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = Color(0xFFCBD5E1),
                fontSize = 9.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
