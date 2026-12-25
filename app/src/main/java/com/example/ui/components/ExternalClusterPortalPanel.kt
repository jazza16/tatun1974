package com.example.ui.components

import android.content.Intent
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ExternalBkoLogEntity
import com.example.data.local.ExternalClusterAccountEntity
import com.example.data.local.ExternalClusterTaskEntity
import com.example.data.repository.ExternalClusterPortalManager
import com.example.model.BkoDeploymentStatus
import com.example.model.ExternalAccountApprovalStatus
import com.example.model.ExternalClusterEvaluator
import com.example.model.ExternalClusterLegalBasisCatalog
import com.example.model.ExternalClusterRole
import com.example.model.ExternalTaskStatus
import kotlinx.coroutines.launch

private val ExtVoid = Color(0xFF070B12)
private val ExtSurface = Color(0xFF0F172A)
private val ExtCard = Color(0xFF162033)
private val ExtBorder = Color(0xFF283548)
private val ExtCyan = Color(0xFF22D3EE)
private val ExtGreen = Color(0xFF22C55E)
private val ExtAmber = Color(0xFFFBBF24)
private val ExtRed = Color(0xFFEF4444)
private val ExtSlate = Color(0xFF94A3B8)

@Composable
fun ExternalClusterPortalPanel(
    officerName: String,
    officerNip: String,
    officerRole: String,
    incidentId: String = "ACTIVE_INCIDENT"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) { ExternalClusterPortalManager.createDefault(context) }

    val accounts by manager.observeAccounts().collectAsStateWithLifecycle(initialValue = emptyList())
    val tasks by manager.observeTasks().collectAsStateWithLifecycle(initialValue = emptyList())
    val bkoLogs by manager.observeBkoLogs().collectAsStateWithLifecycle(initialValue = emptyList())

    var subTab by remember { mutableIntStateOf(0) } // 0=Disposisi, 1=BKO/SPMT, 2=Akun & Hukum
    var showTaskForm by remember { mutableStateOf(false) }
    var showBkoForm by remember { mutableStateOf(false) }
    var showAccountForm by remember { mutableStateOf(false) }

    LaunchedEffect(manager) {
        manager.ensureSeededDefaults()
    }

    val approvedAccounts = accounts.count { it.approvalStatus == ExternalAccountApprovalStatus.APPROVED.code }
    val activeTasks = tasks.count { it.statusCode != ExternalTaskStatus.COMPLETED.code }
    val completedTasks = tasks.count { it.statusCode == ExternalTaskStatus.COMPLETED.code }
    val activeBkoPersonnel = bkoLogs
        .filter { it.statusCode == BkoDeploymentStatus.ACTIVE_BKO.code }
        .sumOf { it.personnelCount }
    val canApprove = remember(officerRole) { ExternalClusterEvaluator.canApproveExternalAccount(officerRole) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ExtVoid)
            .testTag("panel_external_cluster_portal"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // HEADER
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = ExtSurface),
                border = BorderStroke(1.2.dp, ExtCyan),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ExtCyan.copy(alpha = 0.16f))
                        ) {
                            Icon(Icons.Default.Groups, contentDescription = "Portal Klaster Eksternal", tint = ExtCyan)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AKUN EKSTERNAL KLASTER NASIONAL",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                color = ExtCyan
                            )
                            Text(
                                text = "OPD • TNI/Polri • Basarnas • PMI • Disposisi 2-Arah & BKO/SPMT",
                                fontSize = 9.5.sp,
                                color = ExtSlate,
                                maxLines = 2
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                    ) {
                        ExtMetricBox("AKUN AKTIF", "$approvedAccounts", ExtGreen, Modifier.weight(1f).fillMaxHeight())
                        ExtMetricBox("DISPOSISI", "$activeTasks/$completedTasks", ExtAmber, Modifier.weight(1f).fillMaxHeight())
                        ExtMetricBox("BKO AKTIF", "$activeBkoPersonnel Jiwa", ExtCyan, Modifier.weight(1f).fillMaxHeight())
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    manager.pullFromOpdCoordinations(incidentId, officerName, officerNip, officerRole, context)
                                        .onSuccess { count ->
                                            Toast.makeText(context, "Berhasil tarik $count tugas OPD (Tab 9).", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure { err ->
                                            Toast.makeText(context, err.message ?: "Gagal impor OPD", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            border = BorderStroke(1.dp, ExtCyan),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_pull_opd_to_external")
                        ) {
                            Icon(Icons.Default.CloudSync, contentDescription = null, tint = ExtCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tarik Tab 9", fontSize = 10.sp, color = Color.White, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val text = ExternalClusterEvaluator.buildNonPiiShareSummary(
                                    approvedAccounts, activeTasks, completedTasks, activeBkoPersonnel
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(intent, "Bagikan Ringkasan Klaster Eksternal"))
                            },
                            border = BorderStroke(1.dp, ExtGreen),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_share_external_summary")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = ExtGreen, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share Non-PII", fontSize = 10.sp, color = Color.White, maxLines = 1)
                        }
                    }
                }
            }
        }

        // SUB-TABS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Disposisi 2-Arah", "BKO / SPMT", "Akun & Hukum").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = subTab == idx,
                        onClick = { subTab = idx },
                        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = HudFilterChipDefaults.colors(accent = ExtCyan),
                        border = HudFilterChipDefaults.border(selected = subTab == idx, accent = ExtCyan),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tab_external_sub_$idx")
                    )
                }
            }
        }

        when (subTab) {
            0 -> {
                item {
                    Button(
                        onClick = { showTaskForm = !showTaskForm },
                        colors = ButtonDefaults.buttonColors(containerColor = ExtCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_toggle_external_task_form")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ExtVoid)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tambah Disposisi Tugas Klaster", color = ExtVoid, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                }
                if (showTaskForm) {
                    item {
                        ExternalTaskFormCard(
                            onSave = { title, agency, scopeName, bkoCount, spmt, isSim ->
                                scope.launch {
                                    manager.createTask(
                                        incidentId = incidentId,
                                        title = title,
                                        description = "Disposisi 2-arah terpadu SKPDB (non-PII).",
                                        clusterScope = scopeName,
                                        assignedAgency = agency,
                                        priority = "TINGGI",
                                        bkoPersonnelCount = bkoCount,
                                        spmtNumber = spmt,
                                        isSimulation = isSim,
                                        officerName = officerName,
                                        officerNip = officerNip,
                                        officerRole = officerRole,
                                        context = context
                                    ).onSuccess {
                                        showTaskForm = false
                                        Toast.makeText(context, "Disposisi disimpan (Room + Sync).", Toast.LENGTH_SHORT).show()
                                    }.onFailure {
                                        Toast.makeText(context, it.message ?: "Gagal simpan", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
                items(tasks, key = { it.taskId }) { task ->
                    ExternalTaskCard(
                        task = task,
                        onUpdateStatus = { nextStatus ->
                            scope.launch {
                                manager.updateTaskStatus(
                                    taskId = task.taskId,
                                    targetStatus = nextStatus,
                                    progressNote = "Diperbarui menjadi ${nextStatus.label} oleh $officerRole",
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Status tugas diperbarui: ${nextStatus.label}", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(context, it.message ?: "Gagal update", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
            }

            1 -> {
                item {
                    Button(
                        onClick = { showBkoForm = !showBkoForm },
                        colors = ButtonDefaults.buttonColors(containerColor = ExtGreen),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_toggle_bko_form")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ExtVoid)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lapor BKO / SPMT Personel Baru", color = ExtVoid, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                }
                if (showBkoForm) {
                    item {
                        ExternalBkoFormCard(
                            onSave = { agency, role, spmt, count, commander, sector, isSim ->
                                scope.launch {
                                    manager.recordBkoLog(
                                        incidentId = incidentId,
                                        agencyName = agency,
                                        role = role,
                                        spmtNumber = spmt,
                                        personnelCount = count,
                                        commanderRawName = commander,
                                        deploymentSector = sector,
                                        isSimulation = isSim,
                                        officerName = officerName,
                                        officerNip = officerNip,
                                        officerRole = officerRole,
                                        context = context
                                    ).onSuccess {
                                        showBkoForm = false
                                        Toast.makeText(context, "Laporan BKO/SPMT tersimpan.", Toast.LENGTH_SHORT).show()
                                    }.onFailure {
                                        Toast.makeText(context, it.message ?: "Gagal simpan", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
                items(bkoLogs, key = { it.bkoId }) { log ->
                    ExternalBkoCard(log)
                }
            }

            2 -> {
                item {
                    Button(
                        onClick = { showAccountForm = !showAccountForm },
                        colors = ButtonDefaults.buttonColors(containerColor = ExtAmber),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_toggle_external_account_form")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ExtVoid)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ajukan Akun Penghubung Eksternal", color = ExtVoid, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                }
                if (showAccountForm) {
                    item {
                        ExternalAccountFormCard(
                            onSave = { agency, role, liaison, badge, phone, isSim ->
                                scope.launch {
                                    manager.registerExternalAccount(
                                        agencyName = agency,
                                        role = role,
                                        liaisonName = liaison,
                                        liaisonBadgeRaw = badge,
                                        phoneRaw = phone,
                                        isSimulation = isSim,
                                        officerRole = officerRole,
                                        context = context
                                    ).onSuccess {
                                        showAccountForm = false
                                        Toast.makeText(context, "Pengajuan akun menunggu approval Manajer/Kalaksa.", Toast.LENGTH_SHORT).show()
                                    }.onFailure {
                                        Toast.makeText(context, it.message ?: "Gagal ajukan", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
                items(accounts, key = { it.accountId }) { acc ->
                    ExternalAccountCard(
                        account = acc,
                        canApprove = canApprove,
                        onSetApproval = { target ->
                            scope.launch {
                                manager.updateAccountApproval(
                                    accountId = acc.accountId,
                                    targetStatus = target,
                                    skApprovalRef = "SK-LO/${System.currentTimeMillis().toString().takeLast(5)}",
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole,
                                    context = context
                                ).onSuccess {
                                    Toast.makeText(context, "Status akun: ${target.label}", Toast.LENGTH_SHORT).show()
                                }.onFailure {
                                    Toast.makeText(context, it.message ?: "Gagal approval", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    )
                }
                item {
                    Text(
                        text = "DASAR HUKUM & BATASAN AKSES (UU PDP)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = ExtCyan
                    )
                }
                items(ExternalClusterLegalBasisCatalog.ALL_REGULATIONS, key = { it.id }) { reg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ExtCard,
                        border = BorderStroke(1.dp, ExtBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${reg.regulationNumber} — ${reg.title}", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(reg.keyProvision, fontSize = 9.5.sp, color = ExtSlate, lineHeight = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtMetricBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ExtCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(label, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = accent, maxLines = 1)
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, color = Color.White, maxLines = 1)
        }
    }
}

@Composable
private fun ExternalTaskCard(task: ExternalClusterTaskEntity, onUpdateStatus: (ExternalTaskStatus) -> Unit) {
    val status = ExternalTaskStatus.fromCode(task.statusCode)
    val accent = when (status) {
        ExternalTaskStatus.COMPLETED -> ExtGreen
        ExternalTaskStatus.BLOCKED -> ExtRed
        ExternalTaskStatus.IN_PROGRESS -> ExtAmber
        ExternalTaskStatus.ASSIGNED -> ExtCyan
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ExtSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(task.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Surface(shape = RoundedCornerShape(6.dp), color = accent.copy(alpha = 0.2f)) {
                    Text(status.label, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, color = accent, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), softWrap = false)
                }
            }
            Text("${task.assignedAgency} • ${task.clusterScope} • BKO: ${task.bkoPersonnelCount} jiwa" + if (task.isSimulation) " • SIMULASI" else "", fontSize = 9.5.sp, color = ExtCyan)
            if (task.progressNote.isNotBlank()) {
                Text(task.progressNote, fontSize = 10.sp, color = Color(0xFFCBD5E1))
            }
            if (status != ExternalTaskStatus.COMPLETED) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (status != ExternalTaskStatus.IN_PROGRESS) {
                        OutlinedButton(
                            onClick = { onUpdateStatus(ExternalTaskStatus.IN_PROGRESS) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Proses", fontSize = 10.sp, color = ExtAmber) }
                    }
                    Button(
                        onClick = { onUpdateStatus(ExternalTaskStatus.COMPLETED) },
                        colors = ButtonDefaults.buttonColors(containerColor = ExtGreen),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ExtVoid, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Selesai", fontSize = 10.sp, color = ExtVoid, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExternalBkoCard(log: ExternalBkoLogEntity) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ExtSurface,
        border = BorderStroke(1.dp, ExtGreen.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(log.agencyName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                Text("${log.personnelCount} jiwa", fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, color = ExtGreen)
            }
            Text("SPMT: ${log.spmtNumber} • Sektor: ${log.deploymentSector}", fontSize = 10.sp, color = ExtCyan)
            Text("Komandan (masked): ${log.commanderNameMasked} • Status: ${log.statusCode} • ${log.startDateIso}", fontSize = 9.5.sp, color = ExtSlate)
        }
    }
}

@Composable
private fun ExternalAccountCard(
    account: ExternalClusterAccountEntity,
    canApprove: Boolean,
    onSetApproval: (ExternalAccountApprovalStatus) -> Unit
) {
    val st = ExternalAccountApprovalStatus.fromCode(account.approvalStatus)
    val accent = when (st) {
        ExternalAccountApprovalStatus.APPROVED -> ExtGreen
        ExternalAccountApprovalStatus.REVOKED -> ExtRed
        ExternalAccountApprovalStatus.PENDING -> ExtAmber
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ExtSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(account.agencyName, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(6.dp), color = accent.copy(alpha = 0.2f)) {
                    Text(st.label, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
            }
            Text("Peran: ${account.externalRoleCode} • Klaster: ${account.clusterScope}", fontSize = 9.5.sp, color = ExtCyan)
            Text("LO: ${account.liaisonName} • ID: ${account.liaisonBadgeMasked} • Telp: ${account.phoneMasked}", fontSize = 9.5.sp, color = ExtSlate)
            if (canApprove) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (st != ExternalAccountApprovalStatus.APPROVED) {
                        Button(
                            onClick = { onSetApproval(ExternalAccountApprovalStatus.APPROVED) },
                            colors = ButtonDefaults.buttonColors(containerColor = ExtGreen),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Setujui", color = ExtVoid, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (st != ExternalAccountApprovalStatus.REVOKED) {
                        OutlinedButton(
                            onClick = { onSetApproval(ExternalAccountApprovalStatus.REVOKED) },
                            border = BorderStroke(1.dp, ExtRed),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text("Cabut", color = ExtRed, fontSize = 10.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExternalTaskFormCard(onSave: (String, String, String, Int, String, Boolean) -> Unit) {
    var title by remember { mutableStateOf("") }
    var agency by remember { mutableStateOf("Basarnas") }
    var scopeName by remember { mutableStateOf("SAR_BASARNAS") }
    var bkoCount by remember { mutableStateOf("4") }
    var spmt by remember { mutableStateOf("") }
    var isSim by remember { mutableStateOf(false) }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ExtCyan,
        unfocusedBorderColor = ExtBorder,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = ExtCyan,
        unfocusedLabelColor = Color(0xFFCBD5E1)
    )

    Surface(shape = RoundedCornerShape(12.dp), color = ExtCard, border = BorderStroke(1.dp, ExtCyan), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Tugas Disposisi") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = agency, onValueChange = { agency = it }, label = { Text("Instansi Tujuan") }, singleLine = true, colors = colors, modifier = Modifier.weight(1f))
                OutlinedTextField(value = bkoCount, onValueChange = { bkoCount = it }, label = { Text("Jml BKO") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = colors, modifier = Modifier.weight(0.5f))
            }
            OutlinedTextField(value = spmt, onValueChange = { spmt = it }, label = { Text("No. SPMT (opsional)") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isSim,
                    onClick = { isSim = false },
                    label = { Text("DATA NYATA", fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                    colors = HudFilterChipDefaults.colors(accent = ExtCyan),
                    border = HudFilterChipDefaults.border(selected = !isSim, accent = ExtCyan),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = isSim,
                    onClick = { isSim = true },
                    label = { Text("SIMULASI", fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                    colors = HudFilterChipDefaults.colors(accent = ExtAmber),
                    border = HudFilterChipDefaults.border(selected = isSim, accent = ExtAmber),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            Button(
                onClick = { onSave(title, agency, scopeName, bkoCount.toIntOrNull() ?: 0, spmt, isSim) },
                colors = ButtonDefaults.buttonColors(containerColor = ExtCyan),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Simpan Disposisi", color = ExtVoid, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ExternalBkoFormCard(onSave: (String, ExternalClusterRole, String, Int, String, String, Boolean) -> Unit) {
    var agency by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(ExternalClusterRole.EKSTERNAL_TNI_POLRI) }
    var spmt by remember { mutableStateOf("") }
    var count by remember { mutableStateOf("8") }
    var commander by remember { mutableStateOf("") }
    var sector by remember { mutableStateOf("Posko Utama") }
    var isSim by remember { mutableStateOf(false) }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ExtGreen,
        unfocusedBorderColor = ExtBorder,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = ExtGreen,
        unfocusedLabelColor = Color(0xFFCBD5E1)
    )

    Surface(shape = RoundedCornerShape(12.dp), color = ExtCard, border = BorderStroke(1.dp, ExtGreen), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = agency, onValueChange = { agency = it }, label = { Text("Satuan / Instansi BKO") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ExternalClusterRole.entries.forEach { r ->
                    FilterChip(
                        selected = role == r,
                        onClick = { role = r },
                        label = { Text(r.code.removePrefix("EKSTERNAL_"), fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(accent = ExtGreen),
                        border = HudFilterChipDefaults.border(selected = role == r, accent = ExtGreen),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = spmt, onValueChange = { spmt = it }, label = { Text("Nomor SPMT") }, singleLine = true, colors = colors, modifier = Modifier.weight(1f))
                OutlinedTextField(value = count, onValueChange = { count = it }, label = { Text("Personel") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = colors, modifier = Modifier.weight(0.55f))
            }
            OutlinedTextField(value = commander, onValueChange = { commander = it }, label = { Text("Nama Danton / LO (otomatis masked)") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = sector, onValueChange = { sector = it }, label = { Text("Sektor Penugasan") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = { onSave(agency, role, spmt, count.toIntOrNull() ?: 1, commander, sector, isSim) },
                colors = ButtonDefaults.buttonColors(containerColor = ExtGreen),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Simpan BKO / SPMT", color = ExtVoid, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ExternalAccountFormCard(onSave: (String, ExternalClusterRole, String, String, String, Boolean) -> Unit) {
    var agency by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(ExternalClusterRole.EKSTERNAL_OPD) }
    var liaison by remember { mutableStateOf("") }
    var badge by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var isSim by remember { mutableStateOf(false) }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ExtAmber,
        unfocusedBorderColor = ExtBorder,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = ExtAmber,
        unfocusedLabelColor = Color(0xFFCBD5E1)
    )

    Surface(shape = RoundedCornerShape(12.dp), color = ExtCard, border = BorderStroke(1.dp, ExtAmber), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = agency, onValueChange = { agency = it }, label = { Text("Nama Instansi Eksternal") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ExternalClusterRole.entries.forEach { r ->
                    FilterChip(
                        selected = role == r,
                        onClick = { role = r },
                        label = { Text(r.code.removePrefix("EKSTERNAL_"), fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                        colors = HudFilterChipDefaults.colors(accent = ExtAmber),
                        border = HudFilterChipDefaults.border(selected = role == r, accent = ExtAmber),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            OutlinedTextField(value = liaison, onValueChange = { liaison = it }, label = { Text("Nama Liaison Officer (LO)") }, singleLine = true, colors = colors, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = badge, onValueChange = { badge = it }, label = { Text("NRP/NIP (masked)") }, singleLine = true, colors = colors, modifier = Modifier.weight(1f))
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Telp (masked)") }, singleLine = true, colors = colors, modifier = Modifier.weight(1f))
            }
            Button(
                onClick = { onSave(agency, role, liaison, badge, phone, isSim) },
                colors = ButtonDefaults.buttonColors(containerColor = ExtAmber),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) { Text("Ajukan Akun (Approval Wajib)", color = ExtVoid, fontWeight = FontWeight.Bold) }
        }
    }
}
