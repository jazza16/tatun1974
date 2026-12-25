package com.example.ui.components

import android.annotation.SuppressLint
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.TacticalMeshDirection
import com.example.data.local.TacticalMeshPacketEntity
import com.example.data.local.TacticalMeshRelayStatus
import com.example.data.mesh.TacticalMeshManager
import com.example.data.mesh.TacticalMeshStatusCode
import com.example.data.meshchat.MeshChatAuditLogger
import com.example.data.meshchat.MeshChatUnreadPrefs
import com.example.ui.meshchat.MeshChatPanel
import com.example.ui.sop.SopGate
import com.example.ui.sop.SopInfoIcon
import com.google.android.gms.location.LocationServices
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

/**
 * Panel Jetpack Compose bergaya Tactical Dark HUD untuk komunikasi P2P Offline Mesh TRC
 * (Google Nearby Connections + Room Store-and-Forward + Auto-Relay Firestore).
 */
@SuppressLint("MissingPermission")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TacticalMeshPanel(
    officerName: String,
    officerNip: String,
    officerRole: String,
    districtName: String,
    isCompactImeMode: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isAuthorized = remember(officerRole, context) {
        TacticalMeshManager.validateOfficerMeshAccess(context, officerRole)
    }

    val meshState by TacticalMeshManager.uiState.collectAsStateWithLifecycle()
    val packets by remember(context) {
        TacticalMeshManager.observePackets(context)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val pendingCount by remember(context) {
        TacticalMeshManager.observePendingRelayCount(context)
    }.collectAsStateWithLifecycle(initialValue = 0)

    val trcId = remember(officerNip, officerName) {
        val cleanNip = officerNip.trim().ifBlank { "REG" }
        val shortName = officerName.trim().split(" ").firstOrNull().orEmpty().ifBlank { "TRC" }
        "TRC-$shortName-${cleanNip.takeLast(4)}"
    }

    var currentLat by remember { mutableDoubleStateOf(-2.5833) }
    var currentLon by remember { mutableDoubleStateOf(101.1167) }
    var gpsFixLabel by remember { mutableStateOf("Koordinat Default Posko Mukomuko") }
    var customMessage by remember { mutableStateOf("") }
    var pendingEnableAfterPermission by remember { mutableStateOf(false) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val unreadChatCount by MeshChatUnreadPrefs.unreadCountFlow.collectAsStateWithLifecycle()

    LaunchedEffect(context) {
        MeshChatUnreadPrefs.load(context)
    }

    DisposableEffect(selectedTab) {
        MeshChatUnreadPrefs.isChatTabOpen = (selectedTab == 1)
        onDispose {
            MeshChatUnreadPrefs.isChatTabOpen = false
        }
    }

    fun refreshCurrentGps() {
        if (!TacticalMeshManager.hasAllMeshPermissions(context)) return
        runCatching {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            fused.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) {
                    currentLat = loc.latitude
                    currentLon = loc.longitude
                    gpsFixLabel = "GPS Live (±${loc.accuracy.toInt()} m)"
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allGranted = grants.values.all { it }
        if (allGranted) {
            refreshCurrentGps()
            if (pendingEnableAfterPermission) {
                pendingEnableAfterPermission = false
                TacticalMeshManager.enableEmergencyMesh(context, trcId, officerRole)
            }
        } else {
            pendingEnableAfterPermission = false
            Toast.makeText(
                context,
                "Izin Bluetooth, Lokasi, dan Wi-Fi Terdekat wajib diizinkan untuk Mesh Offline TRC.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Pantau konektivitas untuk Auto-Relay antrean Room saat online selama panel terbuka
    DisposableEffect(context, isAuthorized) {
        if (isAuthorized) {
            TacticalMeshManager.startAutoRelayGateway(context)
        }
        onDispose {
            if (!TacticalMeshManager.uiState.value.isMeshEnabled) {
                TacticalMeshManager.stopAutoRelayGateway(context)
            }
        }
    }

    LaunchedEffect(Unit) {
        refreshCurrentGps()
    }

    fun sendQuickAction(statusCode: String, defaultMessage: String) {
        if (!isAuthorized) {
            Toast.makeText(context, "Role Anda tidak memiliki akses Tactical Mesh TRC.", Toast.LENGTH_SHORT).show()
            return
        }
        val finalMsg = customMessage.trim().ifBlank { defaultMessage }
        scope.launch {
            val result = TacticalMeshManager.broadcastTacticalPacket(
                context = context,
                trcId = trcId,
                senderName = officerName,
                senderRole = officerRole,
                lat = currentLat,
                lon = currentLon,
                status = statusCode,
                pesan = finalMsg
            )
            result.onSuccess {
                customMessage = ""
                val relayNote = if (meshState.connectedNodeCount > 0) {
                    "Dikirim ke ${meshState.connectedNodeCount} node TRC & disimpan ke antrean"
                } else {
                    "Disimpan ke antrean offline Room (siap relay)"
                }
                Toast.makeText(context, relayNote, Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Gagal mengirim paket mesh", Toast.LENGTH_LONG).show()
            }
        }
    }

    SopGate(
        sopId = "SOP_MESH_TRC",
        officerNip = officerNip,
        officerName = officerName,
        officerRole = officerRole
    ) {
    Column(modifier = Modifier.fillMaxSize().background(HudVoid)) {
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = HudSurface,
            contentColor = HudCyan,
            indicator = { tabPositions ->
                if (selectedTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = HudCyan
                    )
                }
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Mesh HUD", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("tab_mesh_hud")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = {
                    val wasClosed = selectedTab != 1
                    selectedTab = 1
                    MeshChatUnreadPrefs.reset(context)
                    if (wasClosed) {
                        scope.launch {
                            MeshChatAuditLogger.logOpen(context, officerNip, officerName, officerRole)
                        }
                    }
                },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Chat", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        if (unreadChatCount > 0) {
                            Surface(
                                shape = CircleShape,
                                color = HudRed,
                                modifier = Modifier.testTag("badge_mesh_chat_unread")
                            ) {
                                Text(
                                    text = if (unreadChatCount > 99) "99+" else "$unreadChatCount",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("tab_mesh_chat")
            )
        }
        if (selectedTab == 1) {
            MeshChatPanel(
                officerNip = officerNip,
                officerName = officerName,
                officerRole = officerRole,
                applySystemInsets = false,
                isCompactImeMode = isCompactImeMode
            )
        } else {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HudVoid)
            .testTag("tactical_mesh_panel"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. HEADER & SWITCH "AKTIFKAN MESH DARURAT"
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = HudSurface),
                border = BorderStroke(
                    width = 1.2.dp,
                    color = if (meshState.isMeshEnabled) HudCyan else HudBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                    .background(
                                        if (meshState.isMeshEnabled) HudCyan.copy(alpha = 0.16f)
                                        else HudCard
                                    )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Hub,
                                    contentDescription = "Ikon Mesh Darurat TRC",
                                    tint = if (meshState.isMeshEnabled) HudCyan else HudSlate,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "TACTICAL OFFLINE MESH TRC",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = HudCyan
                                )
                                Text(
                                    text = "Node ID: $trcId • Kec. $districtName",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        SopInfoIcon(
                            sopId = "SOP_MESH_TRC",
                            officerNip = officerNip,
                            officerName = officerName,
                            officerRole = officerRole,
                            tint = HudCyan
                        )

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Aktifkan Mesh Darurat",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (meshState.isMeshEnabled) HudGreen else HudSlate
                            )
                            Switch(
                                checked = meshState.isMeshEnabled,
                                enabled = isAuthorized,
                                onCheckedChange = { shouldEnable ->
                                    if (!isAuthorized) return@Switch
                                    if (shouldEnable) {
                                        if (TacticalMeshManager.hasAllMeshPermissions(context)) {
                                            refreshCurrentGps()
                                            TacticalMeshManager.enableEmergencyMesh(context, trcId, officerRole)
                                        } else {
                                            pendingEnableAfterPermission = true
                                            permissionLauncher.launch(TacticalMeshManager.requiredPermissions())
                                        }
                                    } else {
                                        TacticalMeshManager.disableEmergencyMesh(context)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = HudVoid,
                                    checkedTrackColor = HudCyan,
                                    uncheckedThumbColor = HudSlate,
                                    uncheckedTrackColor = HudCard
                                ),
                                modifier = Modifier.testTag("switch_tactical_mesh_active")
                            )
                        }
                    }

                    if (!isAuthorized) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF450A0A),
                            border = BorderStroke(1.dp, HudRed),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = HudRed, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Terkunci: Hanya petugas dengan role TRC, Operator Pusdalops, atau Manajer yang berwenang mengaktifkan Mesh Darurat.",
                                    fontSize = 11.sp,
                                    color = Color(0xFFFCA5A5),
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "STATUS HUD: ${meshState.statusMessage}",
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (meshState.isMeshEnabled) HudGreen else HudAmber
                        )
                        meshState.lastError?.let { err ->
                            Text(
                                text = "PERINGATAN: $err",
                                fontSize = 10.5.sp,
                                color = Color(0xFFFCA5A5),
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }

        // 2. PANEL TELEMETRI HUD: NODE TERDETEKSI, ANTREAN PAKET & GATEWAY RELAY
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HudMetricCard(
                    label = "NODE TERDETEKSI",
                    value = "${meshState.detectedNodeCount}",
                    subtext = "Terhubung: ${meshState.connectedNodeCount}",
                    accent = HudCyan,
                    icon = Icons.Default.BluetoothConnected,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                HudMetricCard(
                    label = "ANTREAN PAKET",
                    value = "$pendingCount",
                    subtext = if (pendingCount == 0) "Semua tersinkron" else "PENDING_RELAY",
                    accent = if (pendingCount > 0) HudAmber else HudGreen,
                    icon = Icons.Default.CloudUpload,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                HudMetricCard(
                    label = "AUTO-RELAY",
                    value = if (meshState.isOnline) "ONLINE" else "OFFLINE",
                    subtext = if (meshState.isRelaying) "Mengunggah..." else "Gateway Siaga",
                    accent = if (meshState.isOnline) HudGreen else HudOrange,
                    icon = if (meshState.isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // 3. KOORDINAT GPS & KONTROL RELAY MANUAL
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = HudCard,
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.GpsFixed, contentDescription = null, tint = HudCyan, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = String.format(Locale.US, "%.5f, %.5f", currentLat, currentLon),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White
                            )
                            Text(
                                text = "$gpsFixLabel • Session Key Terenkripsi",
                                fontSize = 10.sp,
                                color = HudSlate
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (TacticalMeshManager.hasAllMeshPermissions(context)) {
                                    refreshCurrentGps()
                                } else {
                                    permissionLauncher.launch(TacticalMeshManager.requiredPermissions())
                                }
                            },
                            border = BorderStroke(1.dp, HudCyan),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_mesh_refresh_gps")
                        ) {
                            Icon(Icons.Default.MyLocation, contentDescription = "Perbarui GPS", tint = HudCyan, modifier = Modifier.size(16.dp))
                        }

                        if (pendingCount > 0 && meshState.isOnline && isAuthorized) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val synced = TacticalMeshManager.relayPendingPacketsToFirestore(context, officerRole)
                                        Toast.makeText(
                                            context,
                                            if (synced > 0) "$synced paket berhasil di-relay ke Firestore" else "Belum ada paket terkirim",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = HudGreen),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_mesh_manual_relay")
                            ) {
                                Icon(Icons.Default.Sync, contentDescription = null, tint = HudVoid, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Relay", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = HudVoid)
                            }
                        }
                    }
                }
            }
        }

        // 4. AKSI CEPAT TAKTIS & PESAN KOORDINAT
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = HudSurface),
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "AKSI CEPAT TAKTIS (P2P + STORE-AND-FORWARD)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = HudAmber
                    )

                    OutlinedTextField(
                        value = customMessage,
                        onValueChange = { customMessage = it },
                        label = { Text("Catatan / Pesan Taktis Lapangan (Opsional)") },
                        placeholder = { Text("Contoh: Akses jembatan putus, butuh perahu karet...") },
                        enabled = isAuthorized,
                        maxLines = 2,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = HudCyan,
                            unfocusedBorderColor = HudBorder,
                            focusedLabelColor = HudCyan,
                            unfocusedLabelColor = HudSlate,
                            cursorColor = HudCyan
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_mesh_tactical_message")
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TacticalQuickActionButton(
                            label = "Broadcast Koordinat",
                            icon = Icons.Default.MyLocation,
                            containerColor = Color(0xFF0369A1),
                            enabled = isAuthorized,
                            testTag = "btn_mesh_broadcast_coord",
                            modifier = Modifier.weight(1f, fill = false),
                            onClick = {
                                sendQuickAction(
                                    TacticalMeshStatusCode.KOORDINAT,
                                    "Posisi unit $trcId di Kec. $districtName."
                                )
                            }
                        )
                        TacticalQuickActionButton(
                            label = "Butuh Evakuasi",
                            icon = Icons.Default.Sos,
                            containerColor = Color(0xFFB91C1C),
                            enabled = isAuthorized,
                            testTag = "btn_mesh_evacuate",
                            modifier = Modifier.weight(1f, fill = false),
                            onClick = {
                                sendQuickAction(
                                    TacticalMeshStatusCode.BUTUH_EVAKUASI,
                                    "DARURAT: Unit $trcId membutuhkan bantuan evakuasi segera di titik koordinat ini!"
                                )
                            }
                        )
                        TacticalQuickActionButton(
                            label = "Jalur Putus",
                            icon = Icons.Default.ReportProblem,
                            containerColor = Color(0xFFC2410C),
                            enabled = isAuthorized,
                            testTag = "btn_mesh_road_blocked",
                            modifier = Modifier.weight(1f, fill = false),
                            onClick = {
                                sendQuickAction(
                                    TacticalMeshStatusCode.JALUR_PUTUS,
                                    "INFO RUTE: Jalur akses utama terputus / tertutup material bencana."
                                )
                            }
                        )
                        TacticalQuickActionButton(
                            label = "Aman",
                            icon = Icons.Default.CheckCircle,
                            containerColor = Color(0xFF15803D),
                            enabled = isAuthorized,
                            testTag = "btn_mesh_safe",
                            modifier = Modifier.weight(1f, fill = false),
                            onClick = {
                                sendQuickAction(
                                    TacticalMeshStatusCode.AMAN,
                                    "STATUS AMAN: Personil & lokasi titik pantau dalam kondisi terkendali."
                                )
                            }
                        )
                    }

                    if (customMessage.isNotBlank()) {
                        Button(
                            onClick = {
                                sendQuickAction(TacticalMeshStatusCode.PESAN_TAKTIS, customMessage.trim())
                            },
                            enabled = isAuthorized,
                            colors = ButtonDefaults.buttonColors(containerColor = HudCyan),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_mesh_send_custom")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = HudVoid, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Kirim Pesan Taktis ke Mesh",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = HudVoid
                            )
                        }
                    }
                }
            }
        }

        // 5. LOG PESAN MESH MASUK & KELUAR (DARK HUD STREAM)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LOG PAKET MESH (${packets.size})",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = HudCyan
                )
                Text(
                    text = "Store-and-Forward Room",
                    fontSize = 10.sp,
                    color = HudSlate
                )
            }
        }

        if (packets.isEmpty()) {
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
                        Text(
                            text = "Belum ada paket mesh tercatat",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Aktifkan Mesh Darurat untuk menemukan unit TRC terdekat atau tekan aksi cepat di atas agar tersimpan ke antrean offline.",
                            fontSize = 11.sp,
                            color = HudSlate,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        } else {
            items(packets, key = { it.packetId }) { packet ->
                TacticalMeshPacketHudCard(packet = packet)
            }
        }
    }
        }
    }
    }
}

@Composable
private fun HudMetricCard(
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HudCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
                Text(
                    text = label,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = Color.White
            )
            Text(
                text = subtext,
                fontSize = 9.sp,
                color = HudSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TacticalQuickActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    enabled: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = containerColor),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
private fun TacticalMeshPacketHudCard(packet: TacticalMeshPacketEntity) {
    val statusColor = when (packet.status) {
        TacticalMeshStatusCode.BUTUH_EVAKUASI -> HudRed
        TacticalMeshStatusCode.JALUR_PUTUS -> HudOrange
        TacticalMeshStatusCode.AMAN -> HudGreen
        else -> HudCyan
    }
    val isSent = packet.relayStatus == TacticalMeshRelayStatus.SENT
    val isIncoming = packet.direction == TacticalMeshDirection.INCOMING
    val timeLabel = remember(packet.timestamp) {
        val fmt = SimpleDateFormat("dd/MM HH:mm:ss", Locale("id", "ID"))
        fmt.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        "${fmt.format(Date(packet.timestamp))} WIB"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HudSurface,
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mesh_packet_${packet.packetId}")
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = packet.status,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isIncoming) HudCyan.copy(alpha = 0.16f) else HudCard
                    ) {
                        Text(
                            text = if (isIncoming) "MASUK" else "KELUAR",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isIncoming) HudCyan else HudSlate,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSent) HudGreen.copy(alpha = 0.18f) else HudAmber.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = if (isSent) "SENT" else "PENDING_RELAY",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = if (isSent) HudGreen else HudAmber,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = packet.pesan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                lineHeight = 16.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${packet.trcId} (${packet.senderName})",
                    fontSize = 10.sp,
                    color = HudSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = String.format(Locale.US, "%.4f, %.4f • %s", packet.lat, packet.lon, timeLabel),
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = HudCyan,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
