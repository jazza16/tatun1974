package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.ForwardToInbox
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.TacticalMeshRelayPacketEntity
import com.example.data.repository.TacticalMeshRelay
import com.example.model.MeshNodeType
import com.example.model.MeshPacketPriority
import com.example.model.MeshRelayEnvelope
import com.example.model.MeshRelayLegalBasisCatalog
import com.example.model.TacticalMeshRelayEngine
import kotlinx.coroutines.launch

private val MeshVoid = Color(0xFF070B12)
private val MeshSurface = Color(0xFF0F172A)
private val MeshCard = Color(0xFF162033)
private val MeshBorder = Color(0xFF283548)
private val MeshOrange = Color(0xFFF97316)
private val MeshCyan = Color(0xFF22D3EE)
private val MeshGreen = Color(0xFF22C55E)
private val MeshRed = Color(0xFFEF4444)
private val MeshAmber = Color(0xFFFBBF24)
private val MeshSlate = Color(0xFF94A3B8)

@Composable
fun TacticalMeshRelayPanel(
    officerName: String,
    officerNip: String,
    officerRole: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val relay = remember(context) { TacticalMeshRelay.createDefault(context) }
    val frozenMeshPackets by remember(context) {
        AppDatabase.getInstance(context).tacticalMeshPacketDao().observeAllPackets()
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val packets by relay.observePackets().collectAsStateWithLifecycle(initialValue = emptyList())

    var subTab by remember { mutableIntStateOf(0) } // 0=Multi-Hop, 1=Soket Drone, 2=Hukum
    var showForm by remember { mutableStateOf(false) }
    var droneJsonInput by remember {
        val sample = TacticalMeshRelayEngine.buildDroneSocketPayloadJson(
            MeshRelayEnvelope(
                packetId = "DRONE-PKT-${System.currentTimeMillis().toString().takeLast(4)}",
                originNodeId = "DRONE-01",
                originNodeType = MeshNodeType.DRONE_RELAY,
                viaNodeId = "DRONE-01",
                hopCount = 1,
                ttl = 4,
                seenBy = listOf("TRC-04", "DRONE-01"),
                priority = MeshPacketPriority.SOS_CRITICAL,
                payloadType = "AERIAL_RELAY",
                summaryText = "SIMULASI: Sinyal SOS tertangkap dari bantaran Air Dikit.",
                lat = -2.6320,
                lon = 101.2150,
                batteryPct = 71,
                rssiDbm = -62,
                timestamp = System.currentTimeMillis()
            )
        )
        mutableStateOf(sample)
    }

    LaunchedEffect(relay) {
        relay.ensureSeededDefaults()
    }

    val sosCount = packets.count { it.priorityCode == MeshPacketPriority.SOS_CRITICAL.code }
    val pendingRelayCount = packets.count { it.syncStatus != TacticalMeshRelay.STATUS_SENT_CLOUD }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MeshVoid)
            .testTag("panel_tactical_mesh_relay"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MeshSurface),
                border = BorderStroke(1.2.dp, MeshOrange),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MeshOrange.copy(alpha = 0.16f))
                        ) {
                            Icon(Icons.Default.Hub, contentDescription = "Multi-Hop Mesh Relay", tint = MeshOrange)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MULTI-HOP MESH & SOKET DRONE RELAY",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                color = MeshOrange
                            )
                            Text(
                                text = "Wrapper additive (Frozen Mesh Tab 5 aman) • Dedupe • TTL • Prioritas SOS",
                                fontSize = 9.5.sp,
                                color = MeshSlate
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                    ) {
                        MeshStatChip("SOS RELAY", "$sosCount", MeshRed, Modifier.weight(1f).fillMaxHeight())
                        MeshStatChip("PENDING", "$pendingRelayCount", MeshAmber, Modifier.weight(1f).fillMaxHeight())
                        MeshStatChip("MESH INTI", "${frozenMeshPackets.size}", MeshCyan, Modifier.weight(1f).fillMaxHeight())
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MeshAmber.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MeshAmber.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "STATUS SOKET DRONE: STANDBY • MENUNGGU HARDWARE DRONE (uji payload JSON berlabel SIMULASI).",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = MeshAmber,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Relay Multi-Hop", "Soket Drone JSON", "Hukum & Catatan").forEachIndexed { idx, title ->
                    FilterChip(
                        selected = subTab == idx,
                        onClick = { subTab = idx },
                        label = { Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = HudFilterChipDefaults.colors(accent = MeshOrange),
                        border = HudFilterChipDefaults.border(selected = subTab == idx, accent = MeshOrange),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("tab_mesh_relay_sub_$idx")
                    )
                }
            }
        }

        when (subTab) {
            0 -> {
                item {
                    Button(
                        onClick = { showForm = !showForm },
                        colors = ButtonDefaults.buttonColors(containerColor = MeshOrange),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_toggle_mesh_relay_form")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buat Paket Relay Multi-Hop", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
                if (showForm) {
                    item {
                        MeshRelayCreateForm(
                            onSubmit = { origin, nodeType, prio, summary, isSim ->
                                scope.launch {
                                    relay.enqueuePacket(
                                        originNodeId = origin,
                                        originNodeType = nodeType,
                                        priority = prio,
                                        payloadType = if (prio == MeshPacketPriority.SOS_CRITICAL) "SOS_BEACON" else "TACTICAL_MSG",
                                        summaryText = summary,
                                        ttl = TacticalMeshRelayEngine.DEFAULT_TTL,
                                        lat = -2.5833,
                                        lon = 101.1167,
                                        batteryPct = 85,
                                        rssiDbm = -70,
                                        isSimulation = isSim,
                                        officerName = officerName,
                                        officerNip = officerNip,
                                        officerRole = officerRole,
                                        context = context
                                    ).onSuccess {
                                        showForm = false
                                        Toast.makeText(context, "Paket relay masuk antrean Room.", Toast.LENGTH_SHORT).show()
                                    }.onFailure {
                                        Toast.makeText(context, it.message ?: "Gagal kirim", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
                items(packets, key = { it.packetId }) { pkt ->
                    MeshRelayPacketCard(
                        pkt = pkt,
                        onForwardHop = {
                            scope.launch {
                                val nextNode = "TRC-H${pkt.hopCount + 2}"
                                relay.forwardPacketHop(
                                    packetId = pkt.packetId,
                                    relayNodeId = nextNode,
                                    relayNodeType = if (pkt.hopCount >= 1) MeshNodeType.DRONE_RELAY else MeshNodeType.TRC_HP,
                                    officerRole = officerRole,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Diteruskan ke $nextNode (HOP ${it.hopCount}/${it.ttl}).", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(context, it.message ?: "Tidak dapat diteruskan", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
            }

            1 -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MeshSurface,
                        border = BorderStroke(1.dp, MeshCyan.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Router, contentDescription = null, tint = MeshCyan, modifier = Modifier.size(18.dp))
                                Text("UJI KONTRAK JSON SOKET DRONE RELAY", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, color = MeshCyan)
                            }
                            OutlinedTextField(
                                value = droneJsonInput,
                                onValueChange = { droneJsonInput = it },
                                label = { Text("Payload JSON SIPAGAR-MESH-RELAY/1.0") },
                                minLines = 5,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MeshCyan,
                                    unfocusedBorderColor = MeshBorder,
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        relay.ingestDroneSocketJson(droneJsonInput, officerName, officerNip, officerRole, context)
                                            .onSuccess {
                                                Toast.makeText(context, "Ingest paket drone ${it.packetId} berhasil (SIMULASI).", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure {
                                                Toast.makeText(context, it.message ?: "Gagal ingest JSON", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MeshCyan),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_ingest_drone_json")
                            ) {
                                Text("Ingest & Dedupe Payload Drone", color = MeshVoid, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }

            2 -> {
                items(MeshRelayLegalBasisCatalog.ALL_REGULATIONS, key = { it.id }) { reg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MeshCard,
                        border = BorderStroke(1.dp, MeshBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${reg.regulationNumber} — ${reg.title}", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(reg.keyProvision, fontSize = 9.5.sp, color = MeshSlate, lineHeight = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MeshStatChip(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(10.dp), color = MeshCard, border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)), modifier = modifier) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(label, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = accent, maxLines = 1)
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, color = Color.White, maxLines = 1)
        }
    }
}

@Composable
private fun MeshRelayPacketCard(pkt: TacticalMeshRelayPacketEntity, onForwardHop: () -> Unit) {
    val prio = MeshPacketPriority.fromCode(pkt.priorityCode)
    val accent = when (prio) {
        MeshPacketPriority.SOS_CRITICAL -> MeshRed
        MeshPacketPriority.URGENT -> MeshAmber
        MeshPacketPriority.NORMAL -> MeshCyan
    }
    val hopBadge = TacticalMeshRelayEngine.formatHopBadge(pkt.hopCount, pkt.ttl, pkt.originNodeId, pkt.viaNodeId)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MeshSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(6.dp), color = accent.copy(alpha = 0.22f)) {
                    Text(prio.label, fontSize = 8.5.sp, fontWeight = FontWeight.Black, color = accent, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
                Text(if (pkt.isSimulation) "SIMULASI • ${pkt.syncStatus}" else pkt.syncStatus, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = MeshSlate)
            }
            Text(hopBadge, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, color = MeshCyan)
            Text(pkt.summaryText, fontSize = 11.sp, color = Color.White)
            Text("SeenBy: ${pkt.seenByCsv} • RSSI: ${pkt.rssiDbm} dBm • Bat: ${pkt.batteryPct}%", fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, color = MeshSlate)
            if (pkt.hopCount < pkt.ttl) {
                OutlinedButton(
                    onClick = onForwardHop,
                    border = BorderStroke(1.dp, MeshGreen),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.ForwardToInbox, contentDescription = null, tint = MeshGreen, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simulasi Teruskan +1 Hop", fontSize = 10.sp, color = MeshGreen, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun MeshRelayCreateForm(onSubmit: (String, MeshNodeType, MeshPacketPriority, String, Boolean) -> Unit) {
    var origin by remember { mutableStateOf("TRC-05") }
    var nodeType by remember { mutableStateOf(MeshNodeType.TRC_HP) }
    var prio by remember { mutableStateOf(MeshPacketPriority.URGENT) }
    var summary by remember { mutableStateOf("") }
    var isSim by remember { mutableStateOf(true) }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MeshOrange,
        unfocusedBorderColor = MeshBorder,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = MeshOrange,
        unfocusedLabelColor = Color(0xFFCBD5E1)
    )

    Surface(shape = RoundedCornerShape(12.dp), color = MeshCard, border = BorderStroke(1.dp, MeshOrange), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = origin, onValueChange = { origin = it }, label = { Text("Node Asal (mis. TRC-05)") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MeshNodeType.entries.forEach { t ->
                    FilterChip(
                        selected = nodeType == t,
                        onClick = { nodeType = t },
                        label = { Text(t.code, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(accent = MeshOrange),
                        border = HudFilterChipDefaults.border(selected = nodeType == t, accent = MeshOrange),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MeshPacketPriority.entries.forEach { p ->
                    FilterChip(
                        selected = prio == p,
                        onClick = { prio = p },
                        label = { Text(p.label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(accent = MeshOrange),
                        border = HudFilterChipDefaults.border(selected = prio == p, accent = MeshOrange),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Ringkasan Taktis Non-PII") }, colors = colors, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = { onSubmit(origin, nodeType, prio, summary, isSim) },
                colors = ButtonDefaults.buttonColors(containerColor = MeshOrange),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Kirim ke Antrean Relay", color = Color.White, fontWeight = FontWeight.Bold) }
        }
    }
}
