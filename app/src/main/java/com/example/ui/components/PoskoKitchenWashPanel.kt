package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.DapurUmumLogEntity
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.WashPoskoDailyEntity
import com.example.data.repository.DapurUmumRingkasan
import com.example.data.repository.PoskoKitchenWashManager
import com.example.data.repository.PoskoKitchenWashSyncManager
import com.example.data.repository.PoskoLogisticsRepository
import com.example.data.repository.WashPoskoRingkasan
import com.example.ui.sop.SopGate
import com.example.ui.sop.SopInfoIcon
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class PoskoRingkas(
    val poskoId: String,
    val namaPosko: String,
    val totalPengungsi: Int = 0,
    val balita: Int = 0,
    val ibuMenyusui: Int = 0,
    val lansia: Int = 0
)

private object KitchenWashHudColors {
    val Void = Color(0xFF070B12)
    val Surface = Color(0xFF0F172A)
    val Card = Color(0xFF162033)
    val Border = Color(0xFF283548)
    val Cyan = Color(0xFF22D3EE)
    val Green = Color(0xFF22C55E)
    val Amber = Color(0xFFFBBF24)
    val Red = Color(0xFFEF4444)
    val Slate = Color(0xFF94A3B8)
}

private sealed interface KitchenWashHistoryItem {
    val id: String
    val timestamp: Long
    val syncStatus: String
    val petugasName: String
    val petugasNip: String

    data class Dapur(val entity: DapurUmumLogEntity) : KitchenWashHistoryItem {
        override val id: String get() = "dapur_${entity.logId}"
        override val timestamp: Long get() = entity.timestamp
        override val syncStatus: String get() = entity.syncStatus
        override val petugasName: String get() = entity.petugasName
        override val petugasNip: String get() = entity.petugasNip
    }

    data class Wash(val entity: WashPoskoDailyEntity) : KitchenWashHistoryItem {
        override val id: String get() = "wash_${entity.washId}"
        override val timestamp: Long get() = entity.timestamp
        override val syncStatus: String get() = entity.syncStatus
        override val petugasName: String get() = entity.petugasName
        override val petugasNip: String get() = entity.petugasNip
    }
}

private fun hasKitchenWashWritePermission(officerRole: String): Boolean {
    val role = officerRole.trim()
    if (role.isBlank()) return false
    val blocked = listOf("Warga", "Tamu", "Masyarakat", "Relawan")
    if (blocked.any { role.contains(it, ignoreCase = true) }) return false
    val allowed = listOf(
        "Manajer", "Pusdalops", "Kalak", "Kepala Pelaksana", "Pengawas",
        "Supervisor", "Kabid", "Sekretaris", "Operator", "Logistik",
        "TRC", "Posko", "Koord"
    )
    return allowed.any { role.contains(it, ignoreCase = true) }
}

@Composable
fun PoskoKitchenWashPanel(
    officerNip: String,
    officerName: String,
    officerRole: String,
    daftarPosko: List<Pair<String, String>> = emptyList(),
    modifier: Modifier = Modifier
) {
    PoskoKitchenWashPanelContent(
        officerNip = officerNip,
        officerName = officerName,
        officerRole = officerRole,
        daftarPoskoPairs = daftarPosko,
        daftarPoskoMeta = emptyList(),
        modifier = modifier
    )
}

@JvmName("PoskoKitchenWashPanelRingkas")
@Composable
fun PoskoKitchenWashPanel(
    officerNip: String,
    officerName: String,
    officerRole: String,
    daftarPosko: List<PoskoRingkas>,
    modifier: Modifier = Modifier
) {
    PoskoKitchenWashPanelContent(
        officerNip = officerNip,
        officerName = officerName,
        officerRole = officerRole,
        daftarPoskoPairs = daftarPosko.map { it.poskoId to it.namaPosko },
        daftarPoskoMeta = daftarPosko,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun PoskoKitchenWashPanelContent(
    officerNip: String,
    officerName: String,
    officerRole: String,
    daftarPoskoPairs: List<Pair<String, String>>,
    daftarPoskoMeta: List<PoskoRingkas>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appCtx = context.applicationContext ?: context
    val scope = rememberCoroutineScope()
    val dao = remember(appCtx) { AppDatabase.getInstance(appCtx).poskoKitchenWashDao() }
    val manager = remember(dao) { PoskoKitchenWashManager(dao) }
    val syncManager = remember(appCtx, dao) {
        val fs = FirestoreHelper.getFirestoreOrThrow(appCtx).getOrNull()
        if (fs != null) PoskoKitchenWashSyncManager(dao, fs, appCtx) else null
    }

    val authManager = remember(appCtx) { OfficerAuthManager(appCtx) }
    val effectiveNip = remember(officerNip, authManager) {
        officerNip.trim().ifBlank { authManager.getOfficerBadgeId().trim() }.ifBlank { "BPBD-MM" }
    }
    val effectiveName = remember(officerName, authManager) {
        officerName.trim().ifBlank { authManager.getOfficerName().trim() }.ifBlank { "Petugas Posko" }
    }
    val effectiveRole = remember(officerRole, authManager) {
        officerRole.trim().ifBlank { authManager.getOfficerRole().trim() }
    }
    val canSave = remember(effectiveRole) { hasKitchenWashWritePermission(effectiveRole) }

    val ssotUnits by remember(appCtx) {
        PoskoLogisticsRepository.getInstance(appCtx).poskoUnits
    }.collectAsStateWithLifecycle()

    val resolvedPoskoList = remember(daftarPoskoPairs, daftarPoskoMeta, ssotUnits) {
        val metaMap = daftarPoskoMeta.associateBy { it.poskoId }
        val ssotMap = ssotUnits.associateBy { it.poskoId }
        val baseList = if (daftarPoskoPairs.isNotEmpty()) {
            daftarPoskoPairs.map { (id, name) ->
                val meta = metaMap[id]
                val unit = ssotMap[id]
                PoskoRingkas(
                    poskoId = id,
                    namaPosko = name,
                    totalPengungsi = meta?.totalPengungsi ?: unit?.totalJiwa ?: 0,
                    balita = meta?.balita ?: unit?.balita ?: 0,
                    ibuMenyusui = meta?.ibuMenyusui ?: unit?.ibuHamil ?: 0,
                    lansia = meta?.lansia ?: unit?.lansia ?: 0
                )
            }
        } else if (ssotUnits.isNotEmpty()) {
            ssotUnits.map { unit ->
                PoskoRingkas(
                    poskoId = unit.poskoId,
                    namaPosko = unit.poskoName,
                    totalPengungsi = unit.totalJiwa,
                    balita = unit.balita,
                    ibuMenyusui = unit.ibuHamil,
                    lansia = unit.lansia
                )
            }
        } else {
            listOf(
                PoskoRingkas(
                    poskoId = "POSKO_INDUK_BPBD_MM",
                    namaPosko = "Posko Induk BPBD Kab. Mukomuko (Siaga)",
                    totalPengungsi = 0
                )
            )
        }
        baseList
    }

    var selectedPoskoId by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(resolvedPoskoList) {
        if (resolvedPoskoList.isNotEmpty() && resolvedPoskoList.none { it.poskoId == selectedPoskoId }) {
            selectedPoskoId = resolvedPoskoList.first().poskoId
        } else if (resolvedPoskoList.isEmpty()) {
            selectedPoskoId = ""
        }
    }
    val selectedPosko = remember(resolvedPoskoList, selectedPoskoId) {
        resolvedPoskoList.firstOrNull { it.poskoId == selectedPoskoId }
    }
    val activePoskoId = selectedPosko?.poskoId ?: ""

    DisposableEffect(appCtx, syncManager) {
        syncManager?.observeConnectivityAndSync(appCtx, scope)
        onDispose {
            syncManager?.unregisterConnectivityObserver(appCtx)
        }
    }

    val washSummary by manager.getRingkasanWashFlow(activePoskoId).collectAsStateWithLifecycle(
        initialValue = WashPoskoRingkasan(activePoskoId, null, "BELUM_ADA_DATA", 0.0, 0.0, 0, 0, 0, 0, 0)
    )
    val dapurSummary by manager.getRingkasanDapurFlow(
        poskoId = activePoskoId,
        jumlahBalita = selectedPosko?.balita ?: 0,
        jumlahIbuMenyusui = selectedPosko?.ibuMenyusui ?: 0,
        jumlahLansia = selectedPosko?.lansia ?: 0
    ).collectAsStateWithLifecycle(
        initialValue = DapurUmumRingkasan(activePoskoId, null, 0, 0, 0, 0, 0, emptyList(), 0, 0)
    )
    val dapurLogs by dao.getDapurByPoskoFlow(activePoskoId).collectAsStateWithLifecycle(initialValue = emptyList())
    val washLogs by dao.getWashByPoskoFlow(activePoskoId).collectAsStateWithLifecycle(initialValue = emptyList())
    val combinedHistory = remember(dapurLogs, washLogs) {
        (dapurLogs.map { KitchenWashHistoryItem.Dapur(it) } + washLogs.map { KitchenWashHistoryItem.Wash(it) })
            .sortedByDescending { it.timestamp }
    }

    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0=Dapur, 1=WASH, 2=Riwayat
    var poskoExpanded by remember { mutableStateOf(false) }
    var kondisiMckExpanded by remember { mutableStateOf(false) }

    // Form Harian Dapur
    var porsiPagi by rememberSaveable { mutableIntStateOf(0) }
    var porsiSiang by rememberSaveable { mutableIntStateOf(0) }
    var porsiMalam by rememberSaveable { mutableIntStateOf(0) }
    var porsiBayiMpasi by rememberSaveable { mutableIntStateOf(0) }
    var porsiIbuMenyusui by rememberSaveable { mutableIntStateOf(0) }
    var porsiLansia by rememberSaveable { mutableIntStateOf(0) }
    var bahanBakuInput by rememberSaveable { mutableStateOf("") }
    var bahanKurangInput by rememberSaveable { mutableStateOf("") }
    var dapurCatatanInput by rememberSaveable { mutableStateOf("") }

    // Form Harian WASH
    var totalPengungsiWashInput by rememberSaveable { mutableStateOf("0") }
    LaunchedEffect(selectedPosko?.poskoId, selectedPosko?.totalPengungsi) {
        totalPengungsiWashInput = (selectedPosko?.totalPengungsi ?: 0).toString()
    }
    var jumlahJambanInput by rememberSaveable { mutableStateOf("2") }
    var jambanBerfungsiInput by rememberSaveable { mutableStateOf("2") }
    var airBersihInput by rememberSaveable { mutableStateOf("1500") }
    var bilikPerempuanInput by rememberSaveable { mutableStateOf("1") }
    var bilikAnakInput by rememberSaveable { mutableStateOf("1") }
    var sampahTerpisah by rememberSaveable { mutableStateOf(true) }
    var limbahMedis by rememberSaveable { mutableStateOf(false) }
    var kondisiMck by rememberSaveable { mutableStateOf("BAIK") }
    var washCatatanInput by rememberSaveable { mutableStateOf("") }

    val totalPendingSync = washSummary.pendingSyncCount + dapurSummary.pendingSyncCount
    val washStatusColor = when (washSummary.statusWash) {
        "AMAN" -> KitchenWashHudColors.Green
        "WASPADA" -> KitchenWashHudColors.Amber
        "KRITIS" -> KitchenWashHudColors.Red
        else -> KitchenWashHudColors.Slate
    }

    SopGate(
        sopId = "SOP_DAPUR_WASH",
        officerNip = effectiveNip,
        officerName = effectiveName,
        officerRole = effectiveRole
    ) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(KitchenWashHudColors.Void)
            .testTag("posko_kitchen_wash_panel"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. HEADER TACTICAL HUD
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = KitchenWashHudColors.Surface),
                border = BorderStroke(1.2.dp, KitchenWashHudColors.Cyan.copy(alpha = 0.65f)),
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
                                    .background(KitchenWashHudColors.Cyan.copy(alpha = 0.16f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Restaurant,
                                    contentDescription = "Ikon Dapur Umum & WASH Posko",
                                    tint = KitchenWashHudColors.Cyan,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "DAPUR UMUM & WASH POSKO",
                                    color = KitchenWashHudColors.Cyan,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "Standar Sphere • Perka BNPB",
                                    color = Color(0xFFCBD5E1),
                                    fontSize = 11.sp
                                )
                            }
                        }

                        SopInfoIcon(
                            sopId = "SOP_DAPUR_WASH",
                            officerNip = effectiveNip,
                            officerName = effectiveName,
                            officerRole = effectiveRole,
                            tint = KitchenWashHudColors.Cyan
                        )
                        IconButton(
                            onClick = {
                                scope.launch {
                                    val ok = syncManager?.syncAllNow() ?: false
                                    Toast.makeText(
                                        context,
                                        if (ok) "Sinkronisasi Dapur & WASH selesai." else "Tersimpan lokal; menunggu koneksi cloud.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.testTag("btn_sync_kitchen_wash")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Sinkronkan Data Dapur & WASH",
                                tint = if (totalPendingSync > 0) KitchenWashHudColors.Amber else KitchenWashHudColors.Green
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusChip(
                            label = if (totalPendingSync > 0) "PENDING_RELAY ($totalPendingSync)" else "CLOUD_SYNC_READY",
                            color = if (totalPendingSync > 0) KitchenWashHudColors.Amber else KitchenWashHudColors.Green
                        )
                        OutlinedButton(
                            onClick = {
                                shareKitchenWashSummary(
                                    context = context,
                                    posko = selectedPosko,
                                    wash = washSummary,
                                    dapur = dapurSummary,
                                    officerName = effectiveName,
                                    officerNip = effectiveNip
                                )
                            },
                            border = BorderStroke(1.dp, KitchenWashHudColors.Cyan),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = KitchenWashHudColors.Cyan),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_share_kitchen_wash")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = "Ekspor Ringkasan", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ekspor / Share", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (!canSave) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = "Mode Baca Saja", tint = KitchenWashHudColors.Amber, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Mode Baca Saja ($effectiveRole) • Simpan dikunci sesuai RBAC",
                                color = KitchenWashHudColors.Amber,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }
        }

        // 2. DROPDOWN POSKO & KELOMPOK RENTAN (READ-ONLY)
        item {
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = KitchenWashHudColors.Card),
                border = BorderStroke(1.dp, KitchenWashHudColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = poskoExpanded,
                        onExpandedChange = {
                            if (resolvedPoskoList.isNotEmpty()) poskoExpanded = !poskoExpanded
                        }
                    ) {
                        OutlinedTextField(
                            value = selectedPosko?.namaPosko ?: "Pilih Posko",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Posko Pengungsian", color = KitchenWashHudColors.Slate, fontSize = 11.sp) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = poskoExpanded) },
                            colors = hudTextFieldColors(),
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("dropdown_posko_kitchen_wash")
                        )
                        ExposedDropdownMenu(
                            expanded = poskoExpanded,
                            onDismissRequest = { poskoExpanded = false },
                            modifier = Modifier.background(KitchenWashHudColors.Surface)
                        ) {
                            resolvedPoskoList.forEach { item ->
                                DropdownMenuItem(
                                    text = { Text("${item.namaPosko} (${item.totalPengungsi} jiwa)", color = Color.White, fontSize = 13.sp) },
                                    onClick = {
                                        selectedPoskoId = item.poskoId
                                        poskoExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusChip("Pengungsi: ${selectedPosko?.totalPengungsi ?: 0}", KitchenWashHudColors.Cyan, monospace = true)
                        StatusChip("Balita: ${selectedPosko?.balita ?: 0}", KitchenWashHudColors.Slate, monospace = true)
                        StatusChip("Busui: ${selectedPosko?.ibuMenyusui ?: 0}", KitchenWashHudColors.Slate, monospace = true)
                        StatusChip("Lansia: ${selectedPosko?.lansia ?: 0}", KitchenWashHudColors.Slate, monospace = true)
                    }
                }
            }
        }

        // 3. KARTU RINGKASAN WASH & DAPUR
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = KitchenWashHudColors.Card),
                    border = BorderStroke(1.dp, washStatusColor.copy(alpha = 0.65f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.WaterDrop, contentDescription = "Status WASH", tint = washStatusColor, modifier = Modifier.size(16.dp))
                            Text("RINGKASAN WASH", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        StatusChip(washSummary.statusWash, washStatusColor)
                        Text(
                            text = "${String.format(Locale.US, "%.1f", washSummary.rasioJamban)} org/jamban",
                            color = Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.1f", washSummary.literPerJiwa)} L/jiwa/hari",
                            color = Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        if (washSummary.bilikAmanPerempuan == 0 || washSummary.bilikAmanAnak == 0) {
                            StatusChip("PERLU_BILIK_AMAN", KitchenWashHudColors.Red)
                        }
                    }
                }

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = KitchenWashHudColors.Card),
                    border = BorderStroke(1.dp, KitchenWashHudColors.Cyan.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Restaurant, contentDescription = "Ringkasan Dapur", tint = KitchenWashHudColors.Cyan, modifier = Modifier.size(16.dp))
                            Text("RINGKASAN DAPUR", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = "${dapurSummary.totalPorsiHarian} porsi",
                            color = KitchenWashHudColors.Cyan,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text("MPASI: ${dapurSummary.totalBayiMpasi}", color = Color(0xFFE2E8F0), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text("Busui: ${dapurSummary.totalIbuMenyusui}", color = Color(0xFFE2E8F0), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        Text("Lansia: ${dapurSummary.totalLansia}", color = Color(0xFFE2E8F0), fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        // PERINGATAN DAPUR (CARD KUNING)
        if (dapurSummary.peringatan.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = KitchenWashHudColors.Amber.copy(alpha = 0.14f)),
                    border = BorderStroke(1.dp, KitchenWashHudColors.Amber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Warning, contentDescription = "Peringatan Dapur", tint = KitchenWashHudColors.Amber, modifier = Modifier.size(16.dp))
                            Text("PERINGATAN DAPUR UMUM", color = KitchenWashHudColors.Amber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        dapurSummary.peringatan.forEach { warn ->
                            Text("• $warn", color = Color.White, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // 4. SUB-TAB / CHIPS
        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                listOf("Harian Dapur", "Harian WASH", "Riwayat (${combinedHistory.size})").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        label = { Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(accent = KitchenWashHudColors.Cyan),
                        border = HudFilterChipDefaults.border(selected = activeTab == idx, accent = KitchenWashHudColors.Cyan),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("chip_kitchen_wash_tab_$idx")
                    )
                }
            }
        }

        // 5. FORM / RIWAYAT BERDASARKAN SUB-TAB AKTIF
        when (activeTab) {
            0 -> item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = KitchenWashHudColors.Card),
                    border = BorderStroke(1.dp, KitchenWashHudColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "FORM HARIAN DAPUR • ${formatWibDate(System.currentTimeMillis())}",
                            color = KitchenWashHudColors.Cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        PortionCounterRow("Porsi Pagi", porsiPagi) { porsiPagi = it }
                        PortionCounterRow("Porsi Siang", porsiSiang) { porsiSiang = it }
                        PortionCounterRow("Porsi Malam", porsiMalam) { porsiMalam = it }
                        PortionCounterRow("Porsi Bayi / MPASI", porsiBayiMpasi) { porsiBayiMpasi = it }
                        PortionCounterRow("Porsi Ibu Menyusui", porsiIbuMenyusui) { porsiIbuMenyusui = it }
                        PortionCounterRow("Porsi Lansia", porsiLansia) { porsiLansia = it }

                        OutlinedTextField(
                            value = bahanBakuInput,
                            onValueChange = { bahanBakuInput = it },
                            label = { Text("Bahan Baku Harian (opsional)", fontSize = 12.sp) },
                            colors = hudTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bahanKurangInput,
                            onValueChange = { bahanKurangInput = it },
                            label = { Text("Kebutuhan Bahan Kurang (opsional)", fontSize = 12.sp) },
                            colors = hudTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = dapurCatatanInput,
                            onValueChange = { dapurCatatanInput = it },
                            label = { Text("Catatan (opsional)", fontSize = 12.sp) },
                            colors = hudTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                if (activePoskoId.isBlank()) {
                                    Toast.makeText(context, "Pilih posko terlebih dahulu.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                val totalMenuPorsi = porsiPagi + porsiSiang + porsiMalam +
                                    porsiBayiMpasi + porsiIbuMenyusui + porsiLansia
                                if (totalMenuPorsi <= 0 &&
                                    bahanBakuInput.isBlank() &&
                                    bahanKurangInput.isBlank() &&
                                    dapurCatatanInput.isBlank()
                                ) {
                                    Toast.makeText(
                                        context,
                                        "Isi minimal 1 porsi atau catatan kebutuhan dapur.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                scope.launch {
                                    manager.simpanDapur(
                                        DapurUmumLogEntity(
                                            logId = "",
                                            poskoId = activePoskoId,
                                            tanggal = System.currentTimeMillis(),
                                            porsiPagi = porsiPagi,
                                            porsiSiang = porsiSiang,
                                            porsiMalam = porsiMalam,
                                            porsiBayiMpasi = porsiBayiMpasi,
                                            porsiIbuMenyusui = porsiIbuMenyusui,
                                            porsiLansia = porsiLansia,
                                            bahanBakuHarian = bahanBakuInput.trim().ifBlank { null },
                                            kebutuhanBahanKurang = bahanKurangInput.trim().ifBlank { null },
                                            petugasNip = effectiveNip,
                                            petugasName = effectiveName,
                                            catatan = dapurCatatanInput.trim().ifBlank { null }
                                        )
                                    )
                                    val synced = syncManager?.syncAllNow() ?: false
                                    Toast.makeText(
                                        context,
                                        if (synced) "Log Dapur Umum tersimpan & tersinkron ke cloud." else "Log Dapur Umum tersimpan lokal (menunggu sync cloud).",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            enabled = canSave && activePoskoId.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = KitchenWashHudColors.Cyan, contentColor = Color.Black),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_save_dapur")
                        ) {
                            Text("Simpan Log Dapur Umum", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            1 -> item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = KitchenWashHudColors.Card),
                    border = BorderStroke(1.dp, KitchenWashHudColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "FORM HARIAN WASH • ${formatWibDate(System.currentTimeMillis())}",
                            color = KitchenWashHudColors.Cyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        val poskoAutoPengungsi = selectedPosko?.totalPengungsi ?: 0
                        HudNumericField(
                            label = if (poskoAutoPengungsi > 0) "Total Pengungsi (Auto Posko, bisa disesuaikan)" else "Total Pengungsi di Posko",
                            value = totalPengungsiWashInput,
                            onValueChange = { totalPengungsiWashInput = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            HudNumericField("Jumlah Jamban", jumlahJambanInput, { jumlahJambanInput = it }, Modifier.weight(1f))
                            HudNumericField("Jamban Berfungsi", jambanBerfungsiInput, { jambanBerfungsiInput = it }, Modifier.weight(1f))
                        }
                        HudNumericField("Air Bersih (Liter/hari)", airBersihInput, { airBersihInput = it }, Modifier.fillMaxWidth(), allowDecimal = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            HudNumericField("Bilik Aman Perempuan", bilikPerempuanInput, { bilikPerempuanInput = it }, Modifier.weight(1f))
                            HudNumericField("Bilik Aman Anak", bilikAnakInput, { bilikAnakInput = it }, Modifier.weight(1f))
                        }

                        HudCheckboxRow("Tempat Sampah Terpisah", sampahTerpisah) { sampahTerpisah = it }
                        HudCheckboxRow("Pengelolaan Limbah Medis", limbahMedis) { limbahMedis = it }

                        ExposedDropdownMenuBox(
                            expanded = kondisiMckExpanded,
                            onExpandedChange = { kondisiMckExpanded = !kondisiMckExpanded }
                        ) {
                            OutlinedTextField(
                                value = kondisiMck,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Kondisi MCK", fontSize = 11.sp) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = kondisiMckExpanded) },
                                colors = hudTextFieldColors(),
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth()
                                    .testTag("dropdown_kondisi_mck")
                            )
                            ExposedDropdownMenu(
                                expanded = kondisiMckExpanded,
                                onDismissRequest = { kondisiMckExpanded = false },
                                modifier = Modifier.background(KitchenWashHudColors.Surface)
                            ) {
                                listOf("BAIK", "PERLU_PERBAIKAN", "RUSAK").forEach { opt ->
                                    DropdownMenuItem(
                                        text = { Text(opt, color = Color.White, fontSize = 13.sp) },
                                        onClick = {
                                            kondisiMck = opt
                                            kondisiMckExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = washCatatanInput,
                            onValueChange = { washCatatanInput = it },
                            label = { Text("Catatan WASH (opsional)", fontSize = 12.sp) },
                            colors = hudTextFieldColors(),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                if (activePoskoId.isBlank()) {
                                    Toast.makeText(context, "Pilih posko terlebih dahulu.", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                val totalJamban = jumlahJambanInput.toIntOrNull() ?: 0
                                val berfungsi = jambanBerfungsiInput.toIntOrNull() ?: 0
                                if (berfungsi > totalJamban) {
                                    Toast.makeText(
                                        context,
                                        "Jamban berfungsi tidak boleh melebihi jumlah jamban total.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@Button
                                }
                                val pengungsiCount = (totalPengungsiWashInput.toIntOrNull()
                                    ?: selectedPosko?.totalPengungsi
                                    ?: 0).coerceAtLeast(0)
                                val airBersihVal = airBersihInput.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                scope.launch {
                                    manager.simpanWash(
                                        WashPoskoDailyEntity(
                                            washId = "",
                                            poskoId = activePoskoId,
                                            tanggal = System.currentTimeMillis(),
                                            totalPengungsi = pengungsiCount,
                                            jumlahJamban = totalJamban,
                                            jambanBerfungsi = berfungsi,
                                            airBersihLiterPerHari = airBersihVal,
                                            bilikAmanPerempuan = bilikPerempuanInput.toIntOrNull() ?: 0,
                                            bilikAmanAnak = bilikAnakInput.toIntOrNull() ?: 0,
                                            tempatSampahTerpisah = sampahTerpisah,
                                            pengelolaanLimbahMedis = limbahMedis,
                                            kondisiMck = kondisiMck,
                                            petugasNip = effectiveNip,
                                            petugasName = effectiveName,
                                            catatan = washCatatanInput.trim().ifBlank { null }
                                        )
                                    )
                                    val synced = syncManager?.syncAllNow() ?: false
                                    Toast.makeText(
                                        context,
                                        if (synced) "Log WASH Posko tersimpan & tersinkron ke cloud." else "Log WASH Posko tersimpan lokal (menunggu sync cloud).",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            enabled = canSave && activePoskoId.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = KitchenWashHudColors.Green, contentColor = Color.Black),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_save_wash")
                        ) {
                            Text("Simpan Log Harian WASH", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            else -> {
                if (combinedHistory.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = KitchenWashHudColors.Card),
                            border = BorderStroke(1.dp, KitchenWashHudColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Belum ada riwayat log Dapur Umum maupun WASH untuk posko ini.",
                                color = KitchenWashHudColors.Slate,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(combinedHistory, key = { it.id }) { item ->
                        HistoryLogCard(item = item, manager = manager)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun PortionCounterRow(label: String, value: Int, onChange: (Int) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = { onChange((value - 10).coerceAtLeast(0)) },
                shape = RoundedCornerShape(8.dp),
                color = KitchenWashHudColors.Surface,
                border = BorderStroke(1.dp, KitchenWashHudColors.Border),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                ) {
                    Text("-10", color = KitchenWashHudColors.Amber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            IconButton(
                onClick = { if (value > 0) onChange(value - 1) }
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Kurangi $label", tint = KitchenWashHudColors.Amber, modifier = Modifier.size(18.dp))
            }
            OutlinedTextField(
                value = value.toString(),
                onValueChange = { raw ->
                    val cleaned = raw.filter { it.isDigit() }
                    onChange(cleaned.toIntOrNull()?.coerceAtMost(99999) ?: 0)
                },
                singleLine = true,
                textStyle = TextStyle(
                    color = KitchenWashHudColors.Cyan,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = hudTextFieldColors(),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onChange((value + 1).coerceAtMost(99999)) }
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah $label", tint = KitchenWashHudColors.Green, modifier = Modifier.size(18.dp))
            }
            Surface(
                onClick = { onChange((value + 10).coerceAtMost(99999)) },
                shape = RoundedCornerShape(8.dp),
                color = KitchenWashHudColors.Surface,
                border = BorderStroke(1.dp, KitchenWashHudColors.Border),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                ) {
                    Text("+10", color = KitchenWashHudColors.Green, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun HudNumericField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowDecimal: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            onValueChange(raw.filter { it.isDigit() || (allowDecimal && it == '.') })
        },
        label = { Text(label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        textStyle = TextStyle(fontFamily = FontFamily.Monospace, color = Color.White),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        singleLine = true,
        colors = hudTextFieldColors(),
        modifier = modifier
    )
}

@Composable
private fun HudCheckboxRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = KitchenWashHudColors.Cyan)
        )
        Text(label, color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun StatusChip(label: String, color: Color, monospace: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun HistoryLogCard(item: KitchenWashHistoryItem, manager: PoskoKitchenWashManager) {
    val isSynced = item.syncStatus == "SENT_CLOUD"
    val syncColor = if (isSynced) KitchenWashHudColors.Green else KitchenWashHudColors.Amber
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = KitchenWashHudColors.Card),
        border = BorderStroke(1.dp, KitchenWashHudColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    when (item) {
                        is KitchenWashHistoryItem.Dapur -> StatusChip("DAPUR UMUM", KitchenWashHudColors.Cyan)
                        is KitchenWashHistoryItem.Wash -> {
                            val st = manager.hitungStatusWash(item.entity)
                            val stCol = when (st) {
                                "AMAN" -> KitchenWashHudColors.Green
                                "WASPADA" -> KitchenWashHudColors.Amber
                                else -> KitchenWashHudColors.Red
                            }
                            StatusChip("WASH • $st", stCol)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = if (isSynced) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                        contentDescription = item.syncStatus,
                        tint = syncColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = item.syncStatus,
                        color = syncColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            when (item) {
                is KitchenWashHistoryItem.Dapur -> {
                    val d = item.entity
                    Text(
                        text = "Total ${manager.hitungTotalPorsi(d)} porsi (P:${d.porsiPagi} S:${d.porsiSiang} M:${d.porsiMalam}) • MPASI:${d.porsiBayiMpasi} Busui:${d.porsiIbuMenyusui} Lansia:${d.porsiLansia}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                is KitchenWashHistoryItem.Wash -> {
                    val w = item.entity
                    val rasio = w.totalPengungsi.toDouble() / w.jambanBerfungsi.coerceAtLeast(1)
                    Text(
                        text = "Rasio ${String.format(Locale.US, "%.1f", rasio)} org/jamban (${w.jambanBerfungsi}/${w.jumlahJamban}) • Air ${w.airBersihLiterPerHari} L • MCK: ${w.kondisiMck ?: "-"}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Text(
                text = "${formatWibDateTime(item.timestamp)} • ${item.petugasName} (${item.petugasNip})",
                color = KitchenWashHudColors.Slate,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun hudTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = KitchenWashHudColors.Cyan,
    unfocusedBorderColor = KitchenWashHudColors.Border,
    focusedLabelColor = KitchenWashHudColors.Cyan,
    unfocusedLabelColor = KitchenWashHudColors.Slate
)

private fun formatWibDate(ms: Long): String = try {
    SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")).apply {
        timeZone = TimeZone.getTimeZone("Asia/Jakarta")
    }.format(Date(ms))
} catch (_: Exception) { "-" }

private fun formatWibDateTime(ms: Long): String = try {
    SimpleDateFormat("dd MMM yyyy HH:mm 'WIB'", Locale("id", "ID")).apply {
        timeZone = TimeZone.getTimeZone("Asia/Jakarta")
    }.format(Date(ms))
} catch (_: Exception) { "-" }

private fun shareKitchenWashSummary(
    context: Context,
    posko: PoskoRingkas?,
    wash: WashPoskoRingkasan,
    dapur: DapurUmumRingkasan,
    officerName: String,
    officerNip: String
) {
    val summaryText = buildString {
        appendLine("LAPORAN HARIAN DAPUR UMUM & WASH POSKO — SIPAGAR KITA")
        appendLine("Posko: ${posko?.namaPosko ?: "-"} (${posko?.poskoId ?: "-"})")
        appendLine("Pengungsi: ${posko?.totalPengungsi ?: 0} jiwa (Balita: ${posko?.balita ?: 0}, Busui: ${posko?.ibuMenyusui ?: 0}, Lansia: ${posko?.lansia ?: 0})")
        appendLine("--- WASH POSKO ---")
        appendLine("Status: ${wash.statusWash}")
        appendLine("Rasio Jamban: ${String.format(Locale.US, "%.1f", wash.rasioJamban)} org/jamban (${wash.jambanBerfungsi}/${wash.jumlahJamban})")
        appendLine("Air Bersih: ${String.format(Locale.US, "%.1f", wash.literPerJiwa)} L/jiwa/hari")
        appendLine("Bilik Aman: Perempuan=${wash.bilikAmanPerempuan}, Anak=${wash.bilikAmanAnak}")
        appendLine("--- DAPUR UMUM ---")
        appendLine("Total Porsi Hari Ini: ${dapur.totalPorsiHarian} porsi")
        appendLine("Rentan: MPASI=${dapur.totalBayiMpasi}, Busui=${dapur.totalIbuMenyusui}, Lansia=${dapur.totalLansia}")
        if (dapur.peringatan.isNotEmpty()) {
            appendLine("Peringatan: ${dapur.peringatan.joinToString("; ")}")
        }
        appendLine("Petugas: $officerName (NIP: $officerNip)")
    }
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Ringkasan Dapur Umum & WASH Posko")
            putExtra(Intent.EXTRA_TEXT, summaryText)
        }
        context.startActivity(Intent.createChooser(intent, "Kirim Ringkasan ke Pusdalops"))
    }.onFailure {
        Toast.makeText(context, "Gagal membuka aplikasi berbagi.", Toast.LENGTH_SHORT).show()
    }
}
