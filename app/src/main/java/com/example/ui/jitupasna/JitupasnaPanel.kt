package com.example.ui.jitupasna

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.jitupasna.DalaHousingBaseline
import com.example.data.jitupasna.GrandTotal
import com.example.data.jitupasna.JitupasnaDamageEntity
import com.example.data.jitupasna.JitupasnaExporter
import com.example.data.jitupasna.JitupasnaLossEntity
import com.example.data.jitupasna.JitupasnaManager
import com.example.data.jitupasna.JitupasnaSektor
import com.example.data.jitupasna.SectorSummary
import com.example.data.local.AppDatabase
import com.example.data.repository.IncidentSummaryRepository
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HudBg = Color(0xFF0B1220)
private val HudCard = Color(0xFF111C2E)
private val HudCardAlt = Color(0xFF16243B)
private val HudBorder = Color(0xFF1F324D)
private val HudCyan = Color(0xFF22D3EE)
private val HudOrange = Color(0xFFFB923C)
private val HudYellow = Color(0xFFFACC15)
private val HudGreen = Color(0xFF22C55E)
private val HudRed = Color(0xFFEF4444)
private val HudTextPrimary = Color(0xFFF1F5F9)
private val HudTextSecondary = Color(0xFF94A3B8)

private val SECTOR_LABELS = linkedMapOf(
    JitupasnaSektor.PERMUKIMAN to "Permukiman",
    JitupasnaSektor.INFRASTRUKTUR to "Infrastruktur",
    JitupasnaSektor.EKONOMI_PRODUKTIF to "Ekonomi Produktif",
    JitupasnaSektor.SOSIAL to "Sosial",
    JitupasnaSektor.LINTAS_SEKTOR to "Lintas Sektor"
)

private val DAMAGE_UNITS = listOf("unit", "m", "m2", "ha", "unit kendaraan", "km", "titik", "paket", "ls")

private val LOSS_TYPES = listOf(
    "Gagal Panen",
    "Nelayan Tidak Melaut",
    "UMKM Berhenti",
    "Biaya Layanan Publik",
    "Lainnya"
)

fun formatRupiahId(amount: Long): String {
    val isNegative = amount < 0L
    val absValue = if (isNegative) -amount else amount
    val symbols = DecimalFormatSymbols(Locale.forLanguageTag("id-ID")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    val number = DecimalFormat("#,##0", symbols).format(absValue)
    return if (isNegative) "-Rp $number" else "Rp $number"
}

private fun formatThousandsDigits(rawDigits: String): String {
    val clean = rawDigits.filter { it.isDigit() }.trimStart('0').ifEmpty {
        return if (rawDigits.any { it == '0' }) "0" else ""
    }
    val parsed = clean.toLongOrNull() ?: return clean
    val symbols = DecimalFormatSymbols(Locale.forLanguageTag("id-ID")).apply {
        groupingSeparator = '.'
    }
    return DecimalFormat("#,##0", symbols).format(parsed)
}

private fun parseRupiahDigits(formatted: String): Long =
    formatted.filter { it.isDigit() }.toLongOrNull() ?: 0L

private fun formatTimestampId(epochMs: Long): String =
    SimpleDateFormat("dd MMM yyyy • HH:mm", Locale.forLanguageTag("id-ID")).format(Date(epochMs))

private fun isCitizenOrGuestRole(role: String): Boolean {
    val r = role.trim().lowercase(Locale.ROOT)
    return r.isBlank() || r.contains("warga") || r.contains("tamu") ||
        r.contains("guest") || r.contains("masyarakat") || r.contains("publik")
}

private fun canEditJitupasna(role: String): Boolean {
    val r = role.trim().lowercase(Locale.ROOT)
    return r.contains("manajer") || r.contains("manager") || r.contains("operator") ||
        r.contains("koord") || r.contains("administrasi") || r.contains("logistik") ||
        r.contains("dala") || r.contains("superadmin")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun JitupasnaPanel(
    officerNip: String,
    officerName: String,
    officerRole: String,
    incidentId: String,
    modifier: Modifier = Modifier,
    incidentName: String = incidentId,
    incidentLocation: String = "Kabupaten Mukomuko",
    skNumber: String = "",
    tteVerifyInfo: String = ""
) {
    if (isCitizenOrGuestRole(officerRole)) {
        JitupasnaAccessDeniedCard(modifier = modifier)
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canEdit = remember(officerRole) { canEditJitupasna(officerRole) }

    val dao = remember(context) { AppDatabase.getDatabase(context).jitupasnaFiveSectorDao() }
    val manager = remember(dao, context) {
        val firestore = com.example.data.local.SipagarFirestore.get()
        JitupasnaManager(
            dao = dao,
            firestore = firestore,
            dalaHousingProvider = { _ ->
                val summary = IncidentSummaryRepository.getInstance(context).observeSummary().first()
                DalaHousingBaseline(
                    refId = "SSOT_${summary.primaryDistrict.replace(Regex("[^A-Za-z0-9]"), "_")}",
                    lokasi = summary.primaryDistrict,
                    rusakBerat = summary.houseHeavyDamaged,
                    rusakSedang = summary.houseModerateDamaged,
                    rusakRingan = summary.houseLightDamaged,
                    petugasNip = officerNip,
                    petugasName = officerName.ifBlank { "Petugas DALA" }
                )
            }
        )
    }
    val syncManager = remember(manager, context) { manager.createSyncManager(context) }

    DisposableEffect(syncManager, context) {
        syncManager.observeConnectivityAndSync(context, scope)
        onDispose { syncManager.unregisterConnectivityObserver(context) }
    }

    val grandTotal by remember(manager, incidentId) { manager.getGrandTotalFlow(incidentId) }
        .collectAsStateWithLifecycle(
            initialValue = GrandTotal(0L, 0L, 0L, emptyMap())
        )
    val isComplete by remember(manager, incidentId) { manager.isJitupasnaComplete(incidentId) }
        .collectAsStateWithLifecycle(initialValue = false)
    val damageList by remember(dao, incidentId) { dao.getDamageByIncidentFlow(incidentId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val lossList by remember(dao, incidentId) { dao.getLossByIncidentFlow(incidentId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedSector by remember { mutableStateOf<String?>(null) }
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0=Damage, 1=Loss, 2=Ringkasan BNPB

    var editingDamage by remember { mutableStateOf<JitupasnaDamageEntity?>(null) }
    var showDamageDialog by remember { mutableStateOf(false) }
    var deletingDamage by remember { mutableStateOf<JitupasnaDamageEntity?>(null) }

    var editingLoss by remember { mutableStateOf<JitupasnaLossEntity?>(null) }
    var showLossDialog by remember { mutableStateOf(false) }
    var deletingLoss by remember { mutableStateOf<JitupasnaLossEntity?>(null) }

    val scrollState = rememberScrollState()
    val filteredDamage = remember(damageList, selectedSector) {
        if (selectedSector == null) damageList else damageList.filter { it.sektor == selectedSector }
    }
    val filteredLoss = remember(lossList, selectedSector) {
        if (selectedSector == null) lossList else lossList.filter { it.sektor == selectedSector }
    }
    val filledSectorCount = remember(grandTotal) {
        grandTotal.perSektor.values.count { it.jumlahItemDamage > 0 || it.jumlahItemLoss > 0 }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(HudBg)
            .verticalScroll(scrollState)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. HEADER
        JitupasnaHeader(isComplete = isComplete, canEdit = canEdit, officerRole = officerRole)

        // 2. GRAND TOTAL CARD
        JitupasnaGrandTotalCard(grandTotal = grandTotal, filledSectorCount = filledSectorCount)

        // 3. GRID 5 SEKTOR (2 kolom)
        Text(
            text = "RINGKASAN PER SEKTOR",
            color = HudTextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        val sectors = JitupasnaManager.ALL_SECTORS
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            sectors.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { sektorKey ->
                        val summary = grandTotal.perSektor[sektorKey] ?: SectorSummary(sektorKey, 0L, 0L, 0, 0)
                        SectorSummaryCard(
                            label = SECTOR_LABELS[sektorKey] ?: sektorKey,
                            summary = summary,
                            isSelected = selectedSector == sektorKey,
                            onClick = {
                                selectedSector = if (selectedSector == sektorKey) null else sektorKey
                                if (selectedSubTab == 2) selectedSubTab = 0
                                scope.launch { scrollState.animateScrollTo((scrollState.maxValue * 0.45f).toInt()) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("sector_card_${sektorKey.lowercase(Locale.ROOT)}")
                        )
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // 4. HORIZONTAL SECTOR FILTER CHIPS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val chipItems = listOf(null to "Semua") + sectors.map { it to (SECTOR_LABELS[it] ?: it) }
            chipItems.forEach { (key, label) ->
                val active = selectedSector == key
                FilterChip(
                    selected = active,
                    onClick = { selectedSector = key },
                    label = {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = HudCard,
                        labelColor = HudTextSecondary,
                        selectedContainerColor = HudCyan.copy(alpha = 0.2f),
                        selectedLabelColor = HudCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = active,
                        borderColor = HudBorder,
                        selectedBorderColor = HudCyan
                    ),
                    modifier = Modifier.testTag("sector_chip_${key ?: "all"}")
                )
            }
        }

        // 5. SUB-TAB: Damage | Loss | Ringkasan BNPB
        val tabs = listOf("Damage (${filteredDamage.size})", "Loss (${filteredLoss.size})", "Ringkasan BNPB")
        TabRow(
            selectedTabIndex = selectedSubTab,
            containerColor = HudCard,
            contentColor = HudCyan,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedSubTab]),
                    color = if (selectedSubTab == 0) HudOrange else HudCyan
                )
            },
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, HudBorder, RoundedCornerShape(10.dp))
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedSubTab == idx,
                    onClick = { selectedSubTab = idx },
                    text = {
                        Text(
                            text = title,
                            fontSize = 12.sp,
                            fontWeight = if (selectedSubTab == idx) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                selectedSubTab == idx && idx == 0 -> HudOrange
                                selectedSubTab == idx -> HudCyan
                                else -> HudTextSecondary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("jitupasna_tab_$idx")
                )
            }
        }

        // 6 / 7 / 8 TAB CONTENT
        when (selectedSubTab) {
            0 -> {
                if (canEdit) {
                    Button(
                        onClick = {
                            editingDamage = null
                            showDamageDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HudGreen,
                            contentColor = Color(0xFF04210F)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("add_damage_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Tambah Damage", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Damage", fontWeight = FontWeight.Bold)
                    }
                }
                if (filteredDamage.isEmpty()) {
                    EmptyJitupasnaCard("Belum ada data kerusakan (Damage) pada filter sektor ini.")
                } else {
                    filteredDamage.forEach { item ->
                        DamageItemCard(
                            item = item,
                            canEdit = canEdit,
                            onEdit = {
                                editingDamage = item
                                showDamageDialog = true
                            },
                            onDeleteRequest = { deletingDamage = item }
                        )
                    }
                }
            }

            1 -> {
                if (canEdit) {
                    Button(
                        onClick = {
                            editingLoss = null
                            showLossDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HudCyan,
                            contentColor = Color(0xFF05202A)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("add_loss_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Tambah Loss", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tambah Loss", fontWeight = FontWeight.Bold)
                    }
                }
                if (filteredLoss.isEmpty()) {
                    EmptyJitupasnaCard("Belum ada data kerugian (Loss) pada filter sektor ini.")
                } else {
                    filteredLoss.forEach { item ->
                        LossItemCard(
                            item = item,
                            canEdit = canEdit,
                            onEdit = {
                                editingLoss = item
                                showLossDialog = true
                            },
                            onDeleteRequest = { deletingLoss = item }
                        )
                    }
                }
            }

            else -> {
                BnpbSummaryTabContent(
                    grandTotal = grandTotal,
                    incidentId = incidentId,
                    canEdit = canEdit,
                    onPullFromDala = {
                        scope.launch {
                            try {
                                val count = manager.tarikDariDala(incidentId)
                                val msg = if (count > 0) {
                                    "$count item kerusakan rumah DALA disinkronkan ke Permukiman."
                                } else {
                                    "Tidak ada baseline kerusakan rumah DALA yang bernilai > 0."
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                launch(Dispatchers.IO) { syncManager.syncPendingToFirestore() }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Toast.makeText(context, "Gagal menarik data DALA: ${e.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onExportPdf = {
                        scope.launch {
                            try {
                                val file = JitupasnaExporter.exportPdf(
                                    context = context,
                                    incidentId = incidentId,
                                    incidentName = incidentName,
                                    location = incidentLocation,
                                    skNumber = skNumber,
                                    officerName = officerName.ifBlank { "Petugas Pusdalops-PB" },
                                    tteVerifyInfo = tteVerifyInfo
                                )
                                JitupasnaExporter.recordAuditLog(
                                    context = context,
                                    nip = officerNip,
                                    name = officerName,
                                    role = officerRole,
                                    action = "JITUPASNA_EXPORT",
                                    detail = "nip=$officerNip; format=PDF; incidentId=$incidentId"
                                )
                                shareExportedFile(context, file, "application/pdf", "Ekspor PDF JITUPASNA")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Toast.makeText(context, "Gagal membuat PDF JITUPASNA: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onExportCsv = {
                        scope.launch {
                            try {
                                val file = JitupasnaExporter.exportExcel(
                                    context = context,
                                    incidentId = incidentId,
                                    incidentName = incidentName,
                                    location = incidentLocation,
                                    skNumber = skNumber,
                                    officerName = officerName.ifBlank { "Petugas Pusdalops-PB" }
                                )
                                JitupasnaExporter.recordAuditLog(
                                    context = context,
                                    nip = officerNip,
                                    name = officerName,
                                    role = officerRole,
                                    action = "JITUPASNA_EXPORT",
                                    detail = "nip=$officerNip; format=EXCEL; incidentId=$incidentId"
                                )
                                shareExportedFile(context, file, "text/csv", "Ekspor Excel/CSV JITUPASNA")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Toast.makeText(context, "Gagal membuat Excel/CSV JITUPASNA: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }

    // 9. FORM DIALOG DAMAGE
    if (showDamageDialog) {
        DamageFormDialog(
            initial = editingDamage,
            defaultSector = selectedSector ?: JitupasnaSektor.PERMUKIMAN,
            incidentId = incidentId,
            officerNip = officerNip,
            officerName = officerName,
            onDismiss = { showDamageDialog = false },
            onSave = { entity ->
                scope.launch {
                    try {
                        val saved = manager.simpanDamage(entity)
                        JitupasnaExporter.recordAuditLog(
                            context = context,
                            nip = officerNip,
                            name = officerName,
                            role = officerRole,
                            action = "JITUPASNA_DAMAGE_ADD",
                            detail = "nip=$officerNip; damageId=${saved.damageId}; sektor=${saved.sektor}; nilaiKerusakan=${saved.nilaiKerusakan}",
                            timestamp = saved.timestamp
                        )
                        showDamageDialog = false
                        launch(Dispatchers.IO) { syncManager.syncPendingToFirestore() }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Gagal menyimpan damage", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    // 10. FORM DIALOG LOSS
    if (showLossDialog) {
        LossFormDialog(
            initial = editingLoss,
            defaultSector = selectedSector ?: JitupasnaSektor.EKONOMI_PRODUKTIF,
            incidentId = incidentId,
            officerNip = officerNip,
            officerName = officerName,
            onDismiss = { showLossDialog = false },
            onSave = { entity ->
                scope.launch {
                    try {
                        val saved = manager.simpanLoss(entity)
                        JitupasnaExporter.recordAuditLog(
                            context = context,
                            nip = officerNip,
                            name = officerName,
                            role = officerRole,
                            action = "JITUPASNA_LOSS_ADD",
                            detail = "nip=$officerNip; lossId=${saved.lossId}; sektor=${saved.sektor}; nilaiKerugianTotal=${saved.nilaiKerugianTotal}",
                            timestamp = saved.timestamp
                        )
                        showLossDialog = false
                        launch(Dispatchers.IO) { syncManager.syncPendingToFirestore() }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Toast.makeText(context, e.message ?: "Gagal menyimpan loss", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    // Konfirmasi hapus Damage
    deletingDamage?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingDamage = null },
            containerColor = HudCard,
            title = { Text("Hapus Data Damage?", color = HudTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Item \"${target.subSektor}\" di ${target.lokasi} (${formatRupiahId(target.nilaiKerusakan)}) akan dihapus dari penyimpanan lokal.",
                    color = HudTextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            manager.hapusDamage(target.damageId)
                            deletingDamage = null
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_damage")
                ) { Text("Hapus", color = HudRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingDamage = null }) { Text("Batal", color = HudTextSecondary) }
            }
        )
    }

    // Konfirmasi hapus Loss
    deletingLoss?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingLoss = null },
            containerColor = HudCard,
            title = { Text("Hapus Data Loss?", color = HudTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Item \"${target.jenisKerugian}\" (${target.subjekTerdampak}) senilai ${formatRupiahId(target.nilaiKerugianTotal)} akan dihapus.",
                    color = HudTextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            manager.hapusLoss(target.lossId)
                            deletingLoss = null
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_loss")
                ) { Text("Hapus", color = HudRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deletingLoss = null }) { Text("Batal", color = HudTextSecondary) }
            }
        )
    }
}

@Composable
private fun JitupasnaAccessDeniedCard(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(HudBg)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = HudCard),
            border = BorderStroke(1.dp, HudYellow.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Lock, contentDescription = "Akses Dibatasi", tint = HudYellow, modifier = Modifier.size(36.dp))
                Text("Akses Dibatasi", color = HudYellow, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "Modul JITUPASNA 5 Sektor hanya dapat diakses oleh petugas resmi BPBD.",
                    color = HudTextSecondary,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun JitupasnaHeader(isComplete: Boolean, canEdit: Boolean, officerRole: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "JITUPASNA — KAJI KEBUTUHAN PASCA BENCANA",
            color = HudCyan,
            fontSize = 16.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.4.sp
        )
        Text(
            text = "Perka BNPB No. 15/2011 • 5 Sektor • Damage vs Loss",
            color = HudTextSecondary,
            fontSize = 12.sp
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val badgeColor = if (isComplete) HudGreen else HudYellow
            Surface(
                color = badgeColor.copy(alpha = 0.16f),
                shape = RoundedCornerShape(99.dp),
                border = BorderStroke(1.dp, badgeColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isComplete) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = if (isComplete) "Lengkap" else "Belum Lengkap",
                        tint = badgeColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isComplete) "LENGKAP" else "BELUM LENGKAP",
                        color = badgeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (!canEdit) {
                Surface(
                    color = HudCardAlt,
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Text(
                        text = "MODE BACA • ${officerRole.uppercase(Locale.ROOT)}",
                        color = HudTextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun JitupasnaGrandTotalCard(grandTotal: GrandTotal, filledSectorCount: Int) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("grand_total_card")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("GRAND TOTAL JITUPASNA", color = HudTextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Surface(
                    color = HudYellow.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(99.dp),
                    border = BorderStroke(1.dp, HudYellow.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "$filledSectorCount Sektor Terisi / 5",
                        color = HudYellow,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = formatRupiahId(grandTotal.grandTotal),
                color = HudTextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
            HorizontalDivider(color = HudBorder)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Total Damage", color = HudTextSecondary, fontSize = 11.sp)
                    Text(
                        text = formatRupiahId(grandTotal.totalDamageAllSectors),
                        color = HudOrange,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Total Loss", color = HudTextSecondary, fontSize = 11.sp)
                    Text(
                        text = formatRupiahId(grandTotal.totalLossAllSectors),
                        color = HudCyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SectorSummaryCard(
    label: String,
    summary: SectorSummary,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = if (isSelected) HudCardAlt else HudCard),
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) HudCyan else HudBorder),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = HudTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("D: ${formatRupiahId(summary.totalDamage)}", color = HudOrange, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("L: ${formatRupiahId(summary.totalLoss)}", color = HudCyan, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${summary.jumlahItemDamage} Damage • ${summary.jumlahItemLoss} Loss", color = HudTextSecondary, fontSize = 10.sp)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DamageItemCard(
    item: JitupasnaDamageEntity,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, HudOrange.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (canEdit) {
                    Modifier.combinedClickable(onClick = onEdit, onLongClick = onDeleteRequest)
                } else Modifier
            )
            .testTag("damage_item_${item.damageId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (!item.fotoUri.isNullOrBlank()) {
                AsyncImage(
                    model = item.fotoUri,
                    contentDescription = "Foto ${item.subSektor}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, HudBorder, RoundedCornerShape(8.dp))
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(item.subSektor, color = HudTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    SyncStatusBadge(item.syncStatus)
                }
                Text(
                    "${SECTOR_LABELS[item.sektor] ?: item.sektor} • ${item.lokasi}",
                    color = HudTextSecondary,
                    fontSize = 11.sp
                )
                Text(
                    "Volume: ${item.volume} ${item.satuan}",
                    color = HudTextSecondary,
                    fontSize = 11.sp
                )
                Text(
                    formatRupiahId(item.nilaiKerusakan),
                    color = HudOrange,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Text(
                    "${item.petugasName} • ${formatTimestampId(item.timestamp)}",
                    color = HudTextSecondary.copy(alpha = 0.8f),
                    fontSize = 10.sp
                )
            }
            if (canEdit) {
                Column {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_damage_${item.damageId}")) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Damage", tint = HudCyan, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDeleteRequest, modifier = Modifier.testTag("delete_damage_${item.damageId}")) {
                        Icon(Icons.Default.Delete, contentDescription = "Hapus Damage", tint = HudRed, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LossItemCard(
    item: JitupasnaLossEntity,
    canEdit: Boolean,
    onEdit: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (canEdit) {
                    Modifier.combinedClickable(onClick = onEdit, onLongClick = onDeleteRequest)
                } else Modifier
            )
            .testTag("loss_item_${item.lossId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(item.jenisKerugian, color = HudTextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    SyncStatusBadge(item.syncStatus)
                }
                Text(
                    "${SECTOR_LABELS[item.sektor] ?: item.sektor} • ${item.subjekTerdampak}",
                    color = HudTextSecondary,
                    fontSize = 11.sp
                )
                Text(
                    "${item.jumlahTerdampak} terdampak × ${item.durasiHari} hari • ${item.lokasi}",
                    color = HudTextSecondary,
                    fontSize = 11.sp
                )
                Text(
                    formatRupiahId(item.nilaiKerugianTotal),
                    color = HudCyan,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Text(
                    "${item.petugasName} • ${formatTimestampId(item.timestamp)}",
                    color = HudTextSecondary.copy(alpha = 0.8f),
                    fontSize = 10.sp
                )
            }
            if (canEdit) {
                Column {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_loss_${item.lossId}")) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Loss", tint = HudCyan, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDeleteRequest, modifier = Modifier.testTag("delete_loss_${item.lossId}")) {
                        Icon(Icons.Default.Delete, contentDescription = "Hapus Loss", tint = HudRed, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncStatusBadge(status: String) {
    val sent = status == JitupasnaManager.SYNC_SENT_CLOUD
    val color = if (sent) HudGreen else HudYellow
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(4.dp)
    ) {
        Text(
            text = if (sent) "CLOUD" else "LOKAL",
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun EmptyJitupasnaCard(message: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, HudBorder),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            color = HudTextSecondary,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        )
    }
}

@Composable
private fun BnpbSummaryTabContent(
    grandTotal: GrandTotal,
    incidentId: String,
    canEdit: Boolean,
    onPullFromDala: () -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = HudCard),
            border = BorderStroke(1.dp, HudBorder),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("TABEL RINGKASAN BNPB (ID: $incidentId)", color = HudCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                HorizontalDivider(color = HudBorder)
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text("Sektor", color = HudTextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.25f))
                    Text("Damage", color = HudOrange, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    Text("Loss", color = HudCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                    Text("Total", color = HudTextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
                }
                HorizontalDivider(color = HudBorder)
                JitupasnaManager.ALL_SECTORS.forEach { key ->
                    val s = grandTotal.perSektor[key] ?: SectorSummary(key, 0L, 0L, 0, 0)
                    val rowTotal = s.totalDamage + s.totalLoss
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(SECTOR_LABELS[key] ?: key, color = HudTextPrimary, fontSize = 10.sp, modifier = Modifier.weight(1.25f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(formatRupiahId(s.totalDamage).removePrefix("Rp "), color = HudOrange, fontSize = 9.5.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(formatRupiahId(s.totalLoss).removePrefix("Rp "), color = HudCyan, fontSize = 9.5.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(formatRupiahId(rowTotal).removePrefix("Rp "), color = HudTextPrimary, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f), maxLines = 1)
                    }
                }
                HorizontalDivider(color = HudCyan.copy(alpha = 0.5f))
                Row(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    Text("TOTAL", color = HudYellow, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1.25f))
                    Text(formatRupiahId(grandTotal.totalDamageAllSectors).removePrefix("Rp "), color = HudOrange, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(formatRupiahId(grandTotal.totalLossAllSectors).removePrefix("Rp "), color = HudCyan, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(formatRupiahId(grandTotal.grandTotal).removePrefix("Rp "), color = HudYellow, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f), maxLines = 1)
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onExportPdf,
                colors = ButtonDefaults.buttonColors(containerColor = HudOrange, contentColor = Color(0xFF281202)),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_pdf_button")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = "Ekspor PDF", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Ekspor PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onExportCsv,
                colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = Color(0xFF041D26)),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_csv_button")
            ) {
                Icon(Icons.Default.TableChart, contentDescription = "Ekspor Excel/CSV", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Excel / CSV", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (canEdit) {
            OutlinedButton(
                onClick = onPullFromDala,
                border = BorderStroke(1.dp, HudYellow),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = HudYellow),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pull_dala_button")
            ) {
                Icon(Icons.Default.Sync, contentDescription = "Tarik Data dari DALA", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Tarik Data dari DALA (Permukiman)", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DamageFormDialog(
    initial: JitupasnaDamageEntity?,
    defaultSector: String,
    incidentId: String,
    officerNip: String,
    officerName: String,
    onDismiss: () -> Unit,
    onSave: (JitupasnaDamageEntity) -> Unit
) {
    val context = LocalContext.current
    var sektor by remember { mutableStateOf(initial?.sektor ?: defaultSector) }
    var sektorExpanded by remember { mutableStateOf(false) }
    var subSektor by remember { mutableStateOf(initial?.subSektor ?: "") }
    var lokasi by remember { mutableStateOf(initial?.lokasi ?: "") }
    var latitude by remember { mutableStateOf(initial?.latitude) }
    var longitude by remember { mutableStateOf(initial?.longitude) }
    var volumeText by remember { mutableStateOf(initial?.volume?.toString() ?: "") }
    var satuan by remember { mutableStateOf(initial?.satuan ?: DAMAGE_UNITS.first()) }
    var satuanExpanded by remember { mutableStateOf(false) }
    var nilaiField by remember {
        val formatted = if (initial != null) formatThousandsDigits(initial.nilaiKerusakan.toString()) else ""
        mutableStateOf(TextFieldValue(formatted, TextRange(formatted.length)))
    }
    var fotoUri by remember { mutableStateOf(initial?.fotoUri) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var catatan by remember { mutableStateOf(initial?.catatan ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) fotoUri = uri.toString() }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success -> if (success && pendingCameraUri != null) fotoUri = pendingCameraUri.toString() }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val uri = createTempPhotoUri(context)
            if (uri != null) {
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            }
        } else {
            Toast.makeText(context, "Izin kamera diperlukan untuk memotret bukti kerusakan.", Toast.LENGTH_SHORT).show()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchCurrentLocation(context) { lat, lon ->
                latitude = lat
                longitude = lon
            }
        } else {
            Toast.makeText(context, "Izin lokasi ditolak.", Toast.LENGTH_SHORT).show()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = HudCard),
            border = BorderStroke(1.dp, HudOrange.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .verticalScroll(rememberScrollState())
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (initial == null) "Tambah Damage JITUPASNA" else "Edit Damage JITUPASNA",
                    color = HudOrange,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                // Sektor dropdown
                ExposedDropdownMenuBox(expanded = sektorExpanded, onExpandedChange = { sektorExpanded = it }) {
                    OutlinedTextField(
                        value = SECTOR_LABELS[sektor] ?: sektor,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Sektor *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(sektorExpanded) },
                        colors = hudTextFieldColors(),
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = sektorExpanded,
                        onDismissRequest = { sektorExpanded = false },
                        containerColor = HudCardAlt
                    ) {
                        JitupasnaManager.ALL_SECTORS.forEach { key ->
                            DropdownMenuItem(
                                text = { Text(SECTOR_LABELS[key] ?: key, color = HudTextPrimary) },
                                onClick = { sektor = key; sektorExpanded = false }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = subSektor,
                    onValueChange = { subSektor = it },
                    label = { Text("Sub Sektor * (mis. RUMAH, JEMBATAN)") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("damage_subsektor_input")
                )

                OutlinedTextField(
                    value = lokasi,
                    onValueChange = { lokasi = it },
                    label = { Text("Lokasi (Desa/Kecamatan) *") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("damage_lokasi_input")
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (hasFine || hasCoarse) {
                                fetchCurrentLocation(context) { lat, lon ->
                                    latitude = lat
                                    longitude = lon
                                }
                            } else {
                                locationPermissionLauncher.launch(
                                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                                )
                            }
                        },
                        border = BorderStroke(1.dp, HudCyan),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HudCyan),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("damage_gps_button")
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = "Ambil Lokasi", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ambil Lokasi", fontSize = 12.sp)
                    }
                    val latLonLabel = if (latitude != null && longitude != null) {
                        String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
                    } else "GPS belum diambil"
                    Text(latLonLabel, color = HudTextSecondary, fontSize = 11.sp)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = volumeText,
                        onValueChange = { volumeText = it.replace(',', '.') },
                        label = { Text("Volume *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.weight(1f).testTag("damage_volume_input")
                    )
                    ExposedDropdownMenuBox(
                        expanded = satuanExpanded,
                        onExpandedChange = { satuanExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = satuan,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Satuan") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(satuanExpanded) },
                            colors = hudTextFieldColors(),
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = satuanExpanded,
                            onDismissRequest = { satuanExpanded = false },
                            containerColor = HudCardAlt
                        ) {
                            DAMAGE_UNITS.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(u, color = HudTextPrimary) },
                                    onClick = { satuan = u; satuanExpanded = false }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = nilaiField,
                    onValueChange = { next ->
                        val formatted = formatThousandsDigits(next.text)
                        nilaiField = TextFieldValue(formatted, TextRange(formatted.length))
                    },
                    label = { Text("Nilai Kerusakan (Rp) *") },
                    prefix = { Text("Rp ", color = HudOrange) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("damage_nilai_input")
                )

                // Foto picker (zero-permission Photo Picker + Camera)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = {
                            galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        border = BorderStroke(1.dp, HudBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HudTextPrimary),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "Pilih Galeri", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Galeri", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                val uri = createTempPhotoUri(context)
                                if (uri != null) {
                                    pendingCameraUri = uri
                                    cameraLauncher.launch(uri)
                                }
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        border = BorderStroke(1.dp, HudBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HudTextPrimary),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = "Ambil Foto", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kamera", fontSize = 12.sp)
                    }
                }
                if (!fotoUri.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AsyncImage(
                            model = fotoUri,
                            contentDescription = "Pratinjau foto kerusakan",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp))
                        )
                        Text("Foto terlampir", color = HudGreen, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { fotoUri = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus foto", tint = HudRed)
                        }
                    }
                }

                OutlinedTextField(
                    value = catatan,
                    onValueChange = { catatan = it },
                    label = { Text("Catatan") },
                    minLines = 2,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                errorMsg?.let { Text(it, color = HudRed, fontSize = 12.sp) }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Batal", color = HudTextSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val vol = volumeText.toDoubleOrNull()
                            val nilai = parseRupiahDigits(nilaiField.text)
                            when {
                                subSektor.isBlank() -> errorMsg = "Sub sektor wajib diisi."
                                lokasi.isBlank() -> errorMsg = "Lokasi wajib diisi."
                                vol == null || !vol.isFinite() || vol <= 0.0 -> errorMsg = "Volume harus angka > 0."
                                nilaiField.text.isBlank() || nilai < 0L -> errorMsg = "Nilai kerusakan wajib diisi (>= 0)."
                                else -> onSave(
                                    JitupasnaDamageEntity(
                                        damageId = initial?.damageId ?: "",
                                        incidentId = incidentId,
                                        sektor = sektor,
                                        subSektor = subSektor.trim().uppercase(Locale.ROOT),
                                        lokasi = lokasi.trim(),
                                        latitude = latitude,
                                        longitude = longitude,
                                        volume = vol,
                                        satuan = satuan,
                                        nilaiKerusakan = nilai,
                                        sumberData = initial?.sumberData ?: "VERIFIKASI_LAPANGAN",
                                        dalaRefId = initial?.dalaRefId,
                                        fotoUri = fotoUri,
                                        catatan = catatan.trim().ifBlank { null },
                                        petugasNip = officerNip,
                                        petugasName = officerName,
                                        timestamp = System.currentTimeMillis(),
                                        syncStatus = JitupasnaManager.SYNC_PENDING_RELAY
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HudGreen, contentColor = Color(0xFF04210F)),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("save_damage_button")
                    ) { Text("Simpan", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LossFormDialog(
    initial: JitupasnaLossEntity?,
    defaultSector: String,
    incidentId: String,
    officerNip: String,
    officerName: String,
    onDismiss: () -> Unit,
    onSave: (JitupasnaLossEntity) -> Unit
) {
    var sektor by remember { mutableStateOf(initial?.sektor ?: defaultSector) }
    var sektorExpanded by remember { mutableStateOf(false) }
    var jenisKerugian by remember { mutableStateOf(initial?.jenisKerugian ?: LOSS_TYPES.first()) }
    var jenisExpanded by remember { mutableStateOf(false) }
    var subjek by remember { mutableStateOf(initial?.subjekTerdampak ?: "") }
    var jumlahText by remember { mutableStateOf(initial?.jumlahTerdampak?.toString() ?: "") }
    var durasiText by remember { mutableStateOf(initial?.durasiHari?.toString() ?: "") }
    var perHariField by remember {
        val f = if (initial != null) formatThousandsDigits(initial.nilaiKerugianPerHari.toString()) else ""
        mutableStateOf(TextFieldValue(f, TextRange(f.length)))
    }
    var overrideTotal by remember { mutableStateOf(false) }
    var manualTotalField by remember {
        val f = if (initial != null) formatThousandsDigits(initial.nilaiKerugianTotal.toString()) else ""
        mutableStateOf(TextFieldValue(f, TextRange(f.length)))
    }
    var lokasi by remember { mutableStateOf(initial?.lokasi ?: "") }
    var catatan by remember { mutableStateOf(initial?.catatan ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val jumlahVal = jumlahText.toIntOrNull() ?: 0
    val durasiVal = durasiText.toIntOrNull() ?: 0
    val perHariVal = parseRupiahDigits(perHariField.text)
    val autoTotal = jumlahVal.toLong() * durasiVal.toLong() * perHariVal

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = HudCard),
            border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.6f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .verticalScroll(rememberScrollState())
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (initial == null) "Tambah Loss JITUPASNA" else "Edit Loss JITUPASNA",
                    color = HudCyan,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )

                ExposedDropdownMenuBox(expanded = sektorExpanded, onExpandedChange = { sektorExpanded = it }) {
                    OutlinedTextField(
                        value = SECTOR_LABELS[sektor] ?: sektor,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Sektor *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(sektorExpanded) },
                        colors = hudTextFieldColors(),
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = sektorExpanded,
                        onDismissRequest = { sektorExpanded = false },
                        containerColor = HudCardAlt
                    ) {
                        JitupasnaManager.ALL_SECTORS.forEach { key ->
                            DropdownMenuItem(
                                text = { Text(SECTOR_LABELS[key] ?: key, color = HudTextPrimary) },
                                onClick = { sektor = key; sektorExpanded = false }
                            )
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = jenisExpanded, onExpandedChange = { jenisExpanded = it }) {
                    OutlinedTextField(
                        value = jenisKerugian,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Jenis Kerugian *") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(jenisExpanded) },
                        colors = hudTextFieldColors(),
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = jenisExpanded,
                        onDismissRequest = { jenisExpanded = false },
                        containerColor = HudCardAlt
                    ) {
                        LOSS_TYPES.forEach { j ->
                            DropdownMenuItem(
                                text = { Text(j, color = HudTextPrimary) },
                                onClick = { jenisKerugian = j; jenisExpanded = false }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = subjek,
                    onValueChange = { subjek = it },
                    label = { Text("Subjek Terdampak * (petani, nelayan, UMKM)") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("loss_subjek_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = jumlahText,
                        onValueChange = { jumlahText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Jumlah *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.weight(1f).testTag("loss_jumlah_input")
                    )
                    OutlinedTextField(
                        value = durasiText,
                        onValueChange = { durasiText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Durasi (hari) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.weight(1f).testTag("loss_durasi_input")
                    )
                }

                OutlinedTextField(
                    value = perHariField,
                    onValueChange = { next ->
                        val f = formatThousandsDigits(next.text)
                        perHariField = TextFieldValue(f, TextRange(f.length))
                    },
                    label = { Text("Nilai Kerugian per Hari (Rp) *") },
                    prefix = { Text("Rp ", color = HudCyan) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("loss_perhari_input")
                )

                val displayTotal = if (overrideTotal) manualTotalField else {
                    val f = if (autoTotal > 0L) formatThousandsDigits(autoTotal.toString()) else "0"
                    TextFieldValue(f, TextRange(f.length))
                }
                OutlinedTextField(
                    value = displayTotal,
                    onValueChange = { next ->
                        overrideTotal = true
                        val f = formatThousandsDigits(next.text)
                        manualTotalField = TextFieldValue(f, TextRange(f.length))
                    },
                    label = { Text(if (overrideTotal) "Nilai Total (Rp) — Manual" else "Nilai Total (Rp) — Otomatis") },
                    prefix = { Text("Rp ", color = HudYellow) },
                    trailingIcon = {
                        if (overrideTotal) {
                            TextButton(onClick = { overrideTotal = false }) {
                                Text("Auto", color = HudCyan, fontSize = 11.sp)
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("loss_total_input")
                )

                OutlinedTextField(
                    value = lokasi,
                    onValueChange = { lokasi = it },
                    label = { Text("Lokasi *") },
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("loss_lokasi_input")
                )

                OutlinedTextField(
                    value = catatan,
                    onValueChange = { catatan = it },
                    label = { Text("Catatan") },
                    minLines = 2,
                    colors = hudTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                errorMsg?.let { Text(it, color = HudRed, fontSize = 12.sp) }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Batal", color = HudTextSecondary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val totalToSave = if (overrideTotal) parseRupiahDigits(manualTotalField.text) else autoTotal
                            when {
                                subjek.isBlank() -> errorMsg = "Subjek terdampak wajib diisi."
                                lokasi.isBlank() -> errorMsg = "Lokasi wajib diisi."
                                jumlahVal <= 0 -> errorMsg = "Jumlah terdampak harus > 0."
                                durasiVal <= 0 -> errorMsg = "Durasi hari harus > 0."
                                perHariVal < 0L -> errorMsg = "Nilai kerugian per hari tidak boleh negatif."
                                else -> onSave(
                                    JitupasnaLossEntity(
                                        lossId = initial?.lossId ?: "",
                                        incidentId = incidentId,
                                        sektor = sektor,
                                        jenisKerugian = jenisKerugian,
                                        subjekTerdampak = subjek.trim(),
                                        jumlahTerdampak = jumlahVal,
                                        durasiHari = durasiVal,
                                        nilaiKerugianPerHari = perHariVal,
                                        nilaiKerugianTotal = totalToSave,
                                        lokasi = lokasi.trim(),
                                        catatan = catatan.trim().ifBlank { null },
                                        petugasNip = officerNip,
                                        petugasName = officerName,
                                        timestamp = System.currentTimeMillis(),
                                        syncStatus = JitupasnaManager.SYNC_PENDING_RELAY
                                    )
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = HudCyan, contentColor = Color(0xFF041D26)),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("save_loss_button")
                    ) { Text("Simpan", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun hudTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = HudTextPrimary,
    unfocusedTextColor = HudTextPrimary,
    focusedBorderColor = HudCyan,
    unfocusedBorderColor = HudBorder,
    focusedLabelColor = HudCyan,
    unfocusedLabelColor = HudTextSecondary,
    cursorColor = HudCyan,
    focusedContainerColor = HudBg,
    unfocusedContainerColor = HudBg
)

private fun createTempPhotoUri(context: Context): Uri? = runCatching {
    val dir = File(context.cacheDir, "exported_reports").apply { mkdirs() }
    val file = File(dir, "jitupasna_dmg_${System.currentTimeMillis()}.jpg")
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}.getOrNull()

@SuppressLint("MissingPermission")
private fun fetchCurrentLocation(context: Context, onResult: (Double, Double) -> Unit) {
    val client = LocationServices.getFusedLocationProviderClient(context)
    client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
        .addOnSuccessListener { loc ->
            if (loc != null) onResult(loc.latitude, loc.longitude)
            else Toast.makeText(context, "Lokasi GPS belum tersedia.", Toast.LENGTH_SHORT).show()
        }
        .addOnFailureListener {
            Toast.makeText(context, "Gagal membaca GPS: ${it.message}", Toast.LENGTH_SHORT).show()
        }
}

private fun shareExportedFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
    runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }.onFailure {
        Toast.makeText(context, "Berkas tersimpan: ${file.name}", Toast.LENGTH_LONG).show()
    }
}
