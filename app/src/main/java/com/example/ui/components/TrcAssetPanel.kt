package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerRoles
import com.example.data.local.TrcAssetDatabase
import com.example.data.local.TrcAssetEntity
import com.example.data.local.TrcAssetStatus
import com.example.data.local.TrcAssetSyncStatus
import com.example.data.repository.TrcAssetManager
import com.example.data.repository.TrcAssetReadinessSummary
import com.example.data.sync.TrcAssetSyncWorker
import com.google.android.gms.location.LocationServices
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.util.Locale

private val AssetHudVoid = Color(0xFF070B12)
private val AssetHudSurface = Color(0xFF0F172A)
private val AssetHudCard = Color(0xFF162033)
private val AssetHudBorder = Color(0xFF283548)
private val AssetHudCyan = Color(0xFF22D3EE)
private val AssetHudGreen = Color(0xFF22C55E)
private val AssetHudAmber = Color(0xFFFBBF24)
private val AssetHudOrange = Color(0xFFF97316)
private val AssetHudRed = Color(0xFFEF4444)
private val AssetHudSlate = Color(0xFF94A3B8)

private const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L

private fun hasAssetWriteAccess(context: Context, officerRole: String): Boolean {
    val auth = OfficerAuthManager(context.applicationContext)
    if (!auth.isOfficerLoggedIn()) return false
    val role = officerRole.trim().ifBlank { auth.getOfficerRole().trim() }
    return role.contains("Manajer", ignoreCase = true) ||
        role.contains("Operator", ignoreCase = true) ||
        role.contains("Logistik", ignoreCase = true) ||
        role.contains("TRC", ignoreCase = true) ||
        role.contains("Supervisor", ignoreCase = true) ||
        role.equals(OfficerRoles.SUPER_ADMIN, ignoreCase = true)
}

/**
 * Panel Jetpack Compose bergaya Tactical Dark HUD untuk modul
 * "Inventaris & Kesiapan Aset TRC" (offline-first Room + Auto-Sync Firestore).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrcAssetPanel(
    officerNip: String,
    officerName: String,
    officerRole: String,
    incidentId: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isOfficerSession = remember(context) {
        OfficerAuthManager(context.applicationContext).isOfficerLoggedIn()
    }
    if (!isOfficerSession) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AssetHudVoid)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Lock, contentDescription = "Akses Terbatas", tint = AssetHudRed, modifier = Modifier.size(36.dp))
                Text("Akses Inventaris Aset TRC Terbatas", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Hanya petugas BPBD terautentikasi yang dapat membuka modul ini.", color = AssetHudSlate, fontSize = 12.sp)
            }
        }
        return
    }

    val dao = remember(context) { TrcAssetDatabase.getInstance(context).trcAssetDao() }
    val firestore = remember { com.example.data.local.SipagarFirestore.get() }
    val manager = remember(dao, firestore) { TrcAssetManager(dao, firestore) }

    val assets by dao.getAllAssetsFlow().collectAsState(initial = emptyList())
    val summary by manager.getReadinessSummary().collectAsState(initial = TrcAssetReadinessSummary())

    val canModifyAssets = remember(context, officerRole) {
        hasAssetWriteAccess(context, officerRole)
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("ALL") }
    var selectedStatus by rememberSaveable { mutableStateOf("ALL") }

    var currentLat by remember { mutableStateOf<Double?>(null) }
    var currentLon by remember { mutableStateOf<Double?>(null) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingAsset by remember { mutableStateOf<TrcAssetEntity?>(null) }
    var checkoutTarget by remember { mutableStateOf<TrcAssetEntity?>(null) }
    var checkinTarget by remember { mutableStateOf<TrcAssetEntity?>(null) }
    var serviceTarget by remember { mutableStateOf<TrcAssetEntity?>(null) }
    var historyTarget by remember { mutableStateOf<TrcAssetEntity?>(null) }
    var qrTarget by remember { mutableStateOf<TrcAssetEntity?>(null) }
    var isManualSyncing by remember { mutableStateOf(false) }

    @SuppressLint("MissingPermission")
    fun fetchLatestGps() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!hasFine && !hasCoarse) return
        runCatching {
            LocationServices.getFusedLocationProviderClient(context).lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    currentLat = loc.latitude
                    currentLon = loc.longitude
                }
            }
        }
    }

    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            fetchLatestGps()
        } else {
            Toast.makeText(context, "Izin lokasi ditolak; aksi tetap tersimpan tanpa koordinat GPS.", Toast.LENGTH_SHORT).show()
        }
    }

    fun refreshOrAskGps() {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fetchLatestGps()
        } else {
            gpsPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    DisposableEffect(context, dao) {
        TrcAssetSyncWorker.observeConnectivityAndSync(context, dao)
        onDispose { }
    }

    LaunchedEffect(Unit) {
        fetchLatestGps()
    }

    val pendingSyncCount = remember(assets) {
        assets.count { it.syncStatus == TrcAssetSyncStatus.PENDING_RELAY }
    }

    val filteredAssets = remember(assets, searchQuery, selectedCategory, selectedStatus) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        assets.filter { asset ->
            val matchCat = selectedCategory == "ALL" || asset.category == selectedCategory
            val matchStatus = selectedStatus == "ALL" || asset.status == selectedStatus
            val matchQuery = q.isEmpty() ||
                asset.name.lowercase(Locale.getDefault()).contains(q) ||
                asset.assetId.lowercase(Locale.getDefault()).contains(q) ||
                asset.serialOrPlate.lowercase(Locale.getDefault()).contains(q) ||
                asset.brandType.lowercase(Locale.getDefault()).contains(q) ||
                asset.storageLocation.lowercase(Locale.getDefault()).contains(q)
            matchCat && matchStatus && matchQuery
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AssetHudVoid)
            .testTag("trc_asset_panel")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. HEADER TACTICAL HUD
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = AssetHudSurface),
                    border = BorderStroke(1.2.dp, AssetHudCyan.copy(alpha = 0.65f)),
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
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(AssetHudCyan.copy(alpha = 0.16f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Inventory2,
                                        contentDescription = "Ikon Inventaris Aset TRC",
                                        tint = AssetHudCyan,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "INVENTARIS & KESIAPAN ASET TRC",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace,
                                        color = AssetHudCyan
                                    )
                                    Text(
                                        text = "Perka BNPB • Siap Operasi 24 Jam",
                                        fontSize = 10.5.sp,
                                        color = Color(0xFFCBD5E1)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (isManualSyncing) return@IconButton
                                    isManualSyncing = true
                                    scope.launch {
                                        val ok = TrcAssetSyncWorker.syncPendingToFirestore(dao, firestore)
                                        isManualSyncing = false
                                        Toast.makeText(
                                            context,
                                            if (ok) "Sinkronisasi Cloud Firestore selesai." else "Offline/gagal; antrean tetap aman di Room.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Sinkronkan Aset ke Cloud",
                                    tint = if (pendingSyncCount > 0) AssetHudAmber else AssetHudGreen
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
                                color = if (pendingSyncCount > 0) AssetHudAmber.copy(alpha = 0.14f) else AssetHudGreen.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, if (pendingSyncCount > 0) AssetHudAmber else AssetHudGreen)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (pendingSyncCount > 0) Icons.Default.CloudUpload else Icons.Default.CloudDone,
                                        contentDescription = "Status Sinkronisasi Aset",
                                        tint = if (pendingSyncCount > 0) AssetHudAmber else AssetHudGreen,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (pendingSyncCount > 0) "$pendingSyncCount Antrean PENDING_RELAY" else "Cloud Tersinkron",
                                        color = if (pendingSyncCount > 0) AssetHudAmber else AssetHudGreen,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (canModifyAssets) AssetHudCyan.copy(alpha = 0.14f) else AssetHudRed.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, if (canModifyAssets) AssetHudCyan else AssetHudRed)
                            ) {
                                Text(
                                    text = if (canModifyAssets) "RBAC: Tulis/Operasional ($officerRole)" else "RBAC: Baca Saja ($officerRole)",
                                    color = if (canModifyAssets) AssetHudCyan else AssetHudRed,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. KARTU RINGKASAN KESIAPAN (5 METRIK)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssetSummaryMetricCard(
                            title = "Total Aset",
                            value = "${summary.totalAssets}",
                            accent = AssetHudCyan,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        AssetSummaryMetricCard(
                            title = "Siap Pakai",
                            value = "${summary.readyCount}",
                            accent = AssetHudGreen,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        AssetSummaryMetricCard(
                            title = "Ditugaskan",
                            value = "${summary.inUseCount}",
                            accent = AssetHudAmber,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssetSummaryMetricCard(
                            title = "Servis / Rusak",
                            value = "${summary.maintenanceOrDamagedCount}",
                            accent = AssetHudRed,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        AssetSummaryMetricCard(
                            title = "Servis ≤ 7 Hari",
                            value = "${summary.serviceDueWithin7DaysCount}",
                            accent = AssetHudOrange,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }

            // 3. FILTER & PENCARIAN
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = AssetHudSurface),
                    border = BorderStroke(1.dp, AssetHudBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Cari nama alat, assetId, no seri, lokasi...", fontSize = 12.sp, color = AssetHudSlate) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Cari Aset", tint = AssetHudCyan) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = AssetHudCyan,
                                unfocusedBorderColor = AssetHudBorder,
                                focusedContainerColor = AssetHudCard,
                                unfocusedContainerColor = AssetHudCard
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("trc_asset_search_input")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedCategory == "ALL",
                                onClick = { selectedCategory = "ALL" },
                                label = { Text("Semua Kategori", fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AssetHudCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = AssetHudCyan,
                                    containerColor = AssetHudCard,
                                    labelColor = Color.White
                                )
                            )
                            ASSET_CATEGORY_OPTIONS.forEach { opt ->
                                FilterChip(
                                    selected = selectedCategory == opt.code,
                                    onClick = { selectedCategory = opt.code },
                                    label = { Text(opt.label, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AssetHudCyan.copy(alpha = 0.2f),
                                        selectedLabelColor = AssetHudCyan,
                                        containerColor = AssetHudCard,
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }

                        val statusFilters = listOf(
                            "ALL" to "Semua",
                            TrcAssetStatus.READY to "Siap",
                            TrcAssetStatus.IN_USE to "Ditugaskan",
                            TrcAssetStatus.MAINTENANCE to "Servis",
                            TrcAssetStatus.DAMAGED to "Rusak"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            statusFilters.forEach { (code, label) ->
                                val statusTint = when (code) {
                                    TrcAssetStatus.READY -> AssetHudGreen
                                    TrcAssetStatus.IN_USE -> AssetHudAmber
                                    TrcAssetStatus.MAINTENANCE -> AssetHudOrange
                                    TrcAssetStatus.DAMAGED -> AssetHudRed
                                    else -> AssetHudCyan
                                }
                                FilterChip(
                                    selected = selectedStatus == code,
                                    onClick = { selectedStatus = code },
                                    label = { Text(label, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = statusTint.copy(alpha = 0.22f),
                                        selectedLabelColor = statusTint,
                                        containerColor = AssetHudCard,
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 4. DAFTAR ASET TRC
            if (filteredAssets.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = AssetHudSurface),
                        border = BorderStroke(1.dp, AssetHudBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = "Kosong", tint = AssetHudSlate, modifier = Modifier.size(32.dp))
                            Text(
                                text = if (assets.isEmpty()) "Belum ada aset peralatan TRC terdaftar." else "Tidak ada aset yang cocok dengan filter.",
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (canModifyAssets && assets.isEmpty()) {
                                Text(
                                    text = "Tekan tombol + Tambah Aset untuk mencatat perahu karet, genset, pompa air, chainsaw, kendaraan, atau alat komunikasi.",
                                    color = AssetHudSlate,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            } else {
                items(filteredAssets, key = { it.assetId }) { asset ->
                    TrcAssetItemCard(
                        asset = asset,
                        canModifyAssets = canModifyAssets,
                        onEdit = { editingAsset = asset },
                        onCheckout = {
                            refreshOrAskGps()
                            checkoutTarget = asset
                        },
                        onCheckin = {
                            refreshOrAskGps()
                            checkinTarget = asset
                        },
                        onScheduleService = { serviceTarget = asset },
                        onHistory = { historyTarget = asset },
                        onQrLabel = { qrTarget = asset }
                    )
                }
            }
        }

        if (canModifyAssets) {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = AssetHudCyan,
                contentColor = AssetHudVoid,
                icon = { Icon(Icons.Default.Add, contentDescription = "Tambah Aset Baru") },
                text = { Text("Tambah Aset", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp)
                    .testTag("fab_add_trc_asset")
            )
        }
    }

    // DIALOG TAMBAH / EDIT ASET
    if (showCreateDialog || editingAsset != null) {
        val currentEdit = editingAsset
        TrcAssetFormDialog(
            initialAsset = currentEdit,
            onDismiss = {
                showCreateDialog = false
                editingAsset = null
            },
            onSave = { name, category, brandType, serialOrPlate, yearAcquired, storageLocation, notes ->
                scope.launch {
                    val saved = if (currentEdit != null) {
                        manager.upsertAsset(
                            currentEdit.copy(
                                name = name,
                                category = category,
                                brandType = brandType,
                                serialOrPlate = serialOrPlate,
                                yearAcquired = yearAcquired,
                                storageLocation = storageLocation,
                                notes = notes
                            )
                        )
                    } else {
                        manager.upsertAsset(
                            assetId = manager.generateAssetId(category),
                            name = name,
                            category = category,
                            brandType = brandType,
                            serialOrPlate = serialOrPlate,
                            yearAcquired = yearAcquired,
                            storageLocation = storageLocation,
                            notes = notes
                        )
                    }
                    TrcAssetSyncWorker.enqueueWhenConnected(context)
                    showCreateDialog = false
                    editingAsset = null
                    Toast.makeText(context, "Aset ${saved.assetId} disimpan (PENDING_RELAY).", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    // DIALOG CHECKOUT / TUGASKAN
    checkoutTarget?.let { target ->
        TrcAssetCheckoutDialog(
            asset = target,
            defaultIncidentId = incidentId,
            currentLat = currentLat,
            currentLon = currentLon,
            onRefreshGps = ::refreshOrAskGps,
            onDismiss = { checkoutTarget = null },
            onConfirm = { incId, condBefore, notes ->
                scope.launch {
                    val res = manager.checkoutAsset(
                        assetId = target.assetId,
                        incidentId = incId,
                        officerNip = officerNip,
                        officerName = officerName,
                        conditionBefore = condBefore,
                        lat = currentLat,
                        lon = currentLon,
                        notes = notes
                    )
                    res.onSuccess {
                        TrcAssetSyncWorker.enqueueWhenConnected(context)
                        checkoutTarget = null
                        Toast.makeText(context, "${target.name} ditugaskan (IN_USE).", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Gagal checkout aset", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    // DIALOG CHECKIN / KEMBALIKAN
    checkinTarget?.let { target ->
        TrcAssetCheckinDialog(
            asset = target,
            currentLat = currentLat,
            currentLon = currentLon,
            onRefreshGps = ::refreshOrAskGps,
            onDismiss = { checkinTarget = null },
            onConfirm = { condAfter, notes ->
                scope.launch {
                    val res = manager.checkinAsset(
                        assetId = target.assetId,
                        officerNip = officerNip,
                        officerName = officerName,
                        conditionAfter = condAfter,
                        notes = notes,
                        lat = currentLat,
                        lon = currentLon
                    )
                    res.onSuccess { updated ->
                        TrcAssetSyncWorker.enqueueWhenConnected(context)
                        checkinTarget = null
                        Toast.makeText(context, "${target.name} dikembalikan (${updated.status}).", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Gagal checkin aset", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    // DIALOG JADWALKAN SERVIS
    serviceTarget?.let { target ->
        TrcAssetScheduleServiceDialog(
            asset = target,
            onDismiss = { serviceTarget = null },
            onConfirm = { nextDate, vendor, cost, notes ->
                scope.launch {
                    val res = manager.scheduleService(
                        assetId = target.assetId,
                        nextServiceDate = nextDate,
                        vendor = vendor,
                        cost = cost,
                        notes = notes,
                        officerNip = officerNip,
                        officerName = officerName
                    )
                    res.onSuccess {
                        TrcAssetSyncWorker.enqueueWhenConnected(context)
                        serviceTarget = null
                        Toast.makeText(context, "Jadwal servis ${target.name} disimpan.", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Gagal menjadwalkan servis", Toast.LENGTH_LONG).show()
                    }
                }
            }
        )
    }

    // DIALOG RIWAYAT LOG
    historyTarget?.let { target ->
        TrcAssetHistoryDialog(
            asset = target,
            dao = dao,
            onDismiss = { historyTarget = null }
        )
    }

    // DIALOG QR LABEL
    qrTarget?.let { target ->
        TrcAssetQrLabelDialog(
            asset = target,
            payload = manager.generateQrPayload(target.assetId),
            onDismiss = { qrTarget = null }
        )
    }
}

@Composable
private fun AssetSummaryMetricCard(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = AssetHudSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = AssetHudSlate,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                color = accent,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrcAssetItemCard(
    asset: TrcAssetEntity,
    canModifyAssets: Boolean,
    onEdit: () -> Unit,
    onCheckout: () -> Unit,
    onCheckin: () -> Unit,
    onScheduleService: () -> Unit,
    onHistory: () -> Unit,
    onQrLabel: () -> Unit
) {
    val (statusLabel, statusColor) = when (asset.status) {
        TrcAssetStatus.READY -> "SIAP PAKAI" to AssetHudGreen
        TrcAssetStatus.IN_USE -> "DITUGASKAN" to AssetHudAmber
        TrcAssetStatus.MAINTENANCE -> "SERVIS" to AssetHudOrange
        TrcAssetStatus.DAMAGED -> "RUSAK" to AssetHudRed
        else -> asset.status to AssetHudSlate
    }

    val isServiceDueSoon = remember(asset.nextServiceDate) {
        val next = asset.nextServiceDate
        next != null && next <= System.currentTimeMillis() + SEVEN_DAYS_MS
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = AssetHudSurface),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("trc_asset_card_${asset.assetId}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = asset.name,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${asset.assetId} • ${assetCategoryLabel(asset.category)}",
                        color = AssetHudCyan,
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${asset.brandType} • Seri/Plat: ${asset.serialOrPlate}",
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp
                    )
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusColor.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, statusColor)
                    ) {
                        Text(
                            text = statusLabel,
                            color = statusColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = if (asset.syncStatus == TrcAssetSyncStatus.SENT_CLOUD) "CLOUD" else "PENDING_RELAY",
                        color = if (asset.syncStatus == TrcAssetSyncStatus.SENT_CLOUD) AssetHudGreen else AssetHudAmber,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.LocationOn, contentDescription = "Lokasi Penyimpanan", tint = AssetHudSlate, modifier = Modifier.size(14.dp))
                Text(
                    text = "Lokasi: ${asset.storageLocation}",
                    color = AssetHudSlate,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                if (canModifyAssets) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Aset ${asset.name}", tint = AssetHudSlate, modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (!asset.assignedIncidentId.isNullOrBlank() || !asset.assignedToNip.isNullOrBlank()) {
                Text(
                    text = "Penugasan: Insiden ${asset.assignedIncidentId ?: "-"} • NIP ${asset.assignedToNip ?: "-"}",
                    color = AssetHudAmber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (asset.nextServiceDate != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (isServiceDueSoon) Icons.Default.Warning else Icons.Default.Build,
                        contentDescription = "Jadwal Servis Berikutnya",
                        tint = if (isServiceDueSoon) AssetHudOrange else AssetHudSlate,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Servis Berikutnya: ${formatAssetDateOnly(asset.nextServiceDate)}" +
                            if (isServiceDueSoon) " (Segera <= 7 Hari)" else "",
                        color = if (isServiceDueSoon) AssetHudOrange else AssetHudSlate,
                        fontSize = 11.sp,
                        fontWeight = if (isServiceDueSoon) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (canModifyAssets && asset.status == TrcAssetStatus.READY) {
                    Button(
                        onClick = onCheckout,
                        colors = ButtonDefaults.buttonColors(containerColor = AssetHudAmber, contentColor = AssetHudVoid),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_asset_checkout_${asset.assetId}")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tugaskan", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    OutlinedButton(
                        onClick = onScheduleService,
                        border = BorderStroke(1.dp, AssetHudOrange),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_asset_service_${asset.assetId}")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, tint = AssetHudOrange, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Servis", color = AssetHudOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (canModifyAssets && asset.status == TrcAssetStatus.IN_USE) {
                    Button(
                        onClick = onCheckin,
                        colors = ButtonDefaults.buttonColors(containerColor = AssetHudGreen, contentColor = AssetHudVoid),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_asset_checkin_${asset.assetId}")
                    ) {
                        Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Kembalikan", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                    }
                } else if (canModifyAssets) {
                    OutlinedButton(
                        onClick = onCheckin,
                        border = BorderStroke(1.dp, AssetHudGreen),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_asset_checkin_${asset.assetId}")
                    ) {
                        Icon(Icons.Default.Replay, contentDescription = null, tint = AssetHudGreen, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Update Status", color = AssetHudGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onScheduleService,
                        border = BorderStroke(1.dp, AssetHudOrange),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_asset_service_${asset.assetId}")
                    ) {
                        Icon(Icons.Default.Build, contentDescription = null, tint = AssetHudOrange, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Servis", color = AssetHudOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = onHistory,
                    border = BorderStroke(1.dp, AssetHudBorder),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_asset_history_${asset.assetId}")
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = AssetHudSlate, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Riwayat", color = Color.White, fontSize = 11.sp)
                }

                OutlinedButton(
                    onClick = onQrLabel,
                    border = BorderStroke(1.dp, AssetHudCyan.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_asset_qr_${asset.assetId}")
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = AssetHudCyan, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("QR Label", color = AssetHudCyan, fontSize = 11.sp)
                }
            }
        }
    }
}
