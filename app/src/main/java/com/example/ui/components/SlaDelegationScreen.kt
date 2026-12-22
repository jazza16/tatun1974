package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.local.AppDatabase
import com.example.data.local.Personnel
import com.example.data.local.SlaDelegationMandateEntity
import com.example.data.local.SlaDelegationStatus
import com.example.data.local.SlaDelegationSyncStatus
import com.example.data.repository.SlaDelegationManager
import com.example.data.repository.SlaDelegationResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import com.example.ui.sop.SopGate
import com.example.ui.sop.SopInfoIcon
import java.util.Locale

private val SlaHudVoid = Color(0xFF070B12)
private val SlaHudSurface = Color(0xFF0F172A)
private val SlaHudCard = Color(0xFF162033)
private val SlaHudBorder = Color(0xFF283548)
private val SlaHudOrange = Color(0xFFF97316)
private val SlaHudAmber = Color(0xFFFBBF24)
private val SlaHudCyan = Color(0xFF22D3EE)
private val SlaHudGreen = Color(0xFF22C55E)
private val SlaHudRed = Color(0xFFEF4444)
private val SlaHudTextPrimary = Color(0xFFF8FAFC)
private val SlaHudTextSecondary = Color(0xFFCBD5E1)

/**
 * Tactical Dark HUD screen for SLA Delegation Mandate.
 * - Kalaksa: full control (set standby, activate mandate, revoke mandate, view history).
 * - Active Delegate: read-only view of own active mandate and relevant history.
 */
@Composable
fun SlaDelegationScreen(
    actingNip: String,
    actingName: String,
    actingRole: String,
    isDemoOrSandbox: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) { SlaDelegationManager(context) }
    val personnelDao = remember(context) { AppDatabase.getInstance(context).personnelDao() }
    val isKalaksa = remember(actingRole) { SlaDelegationManager.isKalaksaRole(actingRole) }

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        manager.expireOldMandates(System.currentTimeMillis())
        manager.notifyDelegateIfActiveOnDevice(actingNip)
        while (true) {
            delay(1_000L)
            val tick = System.currentTimeMillis()
            nowMs = tick
        }
    }

    val standby by manager.observeStandby().collectAsStateWithLifecycle(initialValue = null)
    val activeMandate by manager.observeActiveMandate(nowMs)
        .collectAsStateWithLifecycle(initialValue = null)
    val history by manager.observeMandateHistory(20)
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allPersonnel by personnelDao.getAllPersonnel()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    val visibleHistory = remember(history, isKalaksa, actingNip) {
        if (isKalaksa) history
        else history.filter { it.delegateNip.equals(actingNip.trim(), ignoreCase = true) }
    }
    val visibleActiveMandate = remember(activeMandate, isKalaksa, actingNip) {
        val m = activeMandate ?: return@remember null
        if (isKalaksa || m.delegateNip.equals(actingNip.trim(), ignoreCase = true)) m else null
    }

    var showStandbyDialog by remember { mutableStateOf(false) }
    var showActivateDialog by remember { mutableStateOf(false) }
    var showRevokeDialog by remember { mutableStateOf(false) }

    SopGate(
        sopId = "SOP_SLA_KALAKSA",
        officerNip = actingNip,
        officerName = actingName,
        officerRole = actingRole
    ) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SlaHudVoid, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header HUD
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = SlaHudSurface),
            border = BorderStroke(1.dp, (if (isKalaksa) SlaHudOrange else SlaHudCyan).copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AdminPanelSettings,
                    contentDescription = "Mandat Delegasi SLA",
                    tint = if (isKalaksa) SlaHudOrange else SlaHudCyan,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MANDAT DELEGASI SLA",
                        color = SlaHudTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = if (isKalaksa) {
                            "Mode Otoritas Kalaksa • Offline-first (PENDING_RELAY)"
                        } else {
                            "Mode Baca-Saja (Delegate Aktif) • Wewenang: SLA_REASON"
                        },
                        color = SlaHudTextSecondary,
                        fontSize = 10.5.sp
                    )
                }
                SopInfoIcon(
                    sopId = "SOP_SLA_KALAKSA",
                    officerNip = actingNip,
                    officerName = actingName,
                    officerRole = actingRole,
                    tint = if (isKalaksa) SlaHudOrange else SlaHudCyan
                )
            }
        }

        // Standby Delegate Card (visible to Kalaksa, or summary to delegate)
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = SlaHudCard),
            border = BorderStroke(1.dp, SlaHudBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_sla_standby_delegate")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PEJABAT STANDBY",
                        color = SlaHudAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    standby?.let {
                        SyncStatusPill(syncStatus = it.syncStatus)
                    }
                }
                val currentStandby = standby
                if (currentStandby == null) {
                    Text(
                        text = "Belum ada pejabat standby yang ditetapkan oleh Kalaksa.",
                        color = SlaHudTextSecondary,
                        fontSize = 12.sp
                    )
                } else {
                    Text(
                        text = currentStandby.delegateName,
                        color = SlaHudTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "NIP. ${currentStandby.delegateNip} • ${currentStandby.delegateRole}",
                        color = SlaHudTextSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                if (isKalaksa) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showStandbyDialog = true },
                            border = BorderStroke(1.dp, SlaHudCyan),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_edit_sla_standby")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Ubah Pejabat Standby",
                                tint = SlaHudCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Ubah Standby",
                                color = SlaHudTextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = { showActivateDialog = true },
                            enabled = standby != null && visibleActiveMandate == null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SlaHudOrange,
                                disabledContainerColor = Color(0xFF334155)
                            ),
                            modifier = Modifier
                                .weight(1.25f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_activate_sla_mandate")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Aktifkan Mandat",
                                tint = SlaHudTextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = standby?.let {
                                    "Aktifkan ke ${it.delegateName.substringBefore(' ').take(10)}"
                                } ?: "Aktifkan Mandat",
                                color = SlaHudTextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Active Mandate Card
        visibleActiveMandate?.let { mandate ->
            val remainingMs = (mandate.expiresAt - nowMs).coerceAtLeast(0L)
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2B180B)),
                border = BorderStroke(1.5.dp, SlaHudOrange),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_sla_active_mandate")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MANDAT AKTIF • ${mandate.mandateId}",
                            color = SlaHudAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        SyncStatusPill(syncStatus = mandate.syncStatus)
                    }
                    Text(
                        text = "Penerima Mandat: ${mandate.delegateName} (NIP. ${mandate.delegateNip})",
                        color = SlaHudTextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Pemberi Mandat: ${mandate.delegatorName} • Cakupan: ${mandate.scope}",
                        color = SlaHudTextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Alasan: ${mandate.reason}",
                        color = SlaHudTextPrimary,
                        fontSize = 11.5.sp
                    )
                    Surface(
                        color = SlaHudVoid.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, SlaHudAmber.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sisa Waktu Mandat",
                                color = SlaHudTextSecondary,
                                fontSize = 11.sp
                            )
                            Text(
                                text = formatCountdown(remainingMs),
                                color = SlaHudAmber,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Text(
                        text = "Berlaku s.d. ${formatDateTime(mandate.expiresAt)}",
                        color = SlaHudTextSecondary,
                        fontSize = 10.5.sp
                    )
                    if (isKalaksa) {
                        Button(
                            onClick = { showRevokeDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = SlaHudRed),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_revoke_sla_mandate")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = "Cabut Mandat",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Cabut Mandat Sekarang",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }

        // Mandate History (Last 20)
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = SlaHudSurface),
            border = BorderStroke(1.dp, SlaHudBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = "Riwayat Mandat",
                        tint = SlaHudCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "RIWAYAT MANDAT (20 TERAKHIR)",
                        color = SlaHudTextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                if (visibleHistory.isEmpty()) {
                    Text(
                        text = "Belum ada riwayat mandat delegasi SLA.",
                        color = SlaHudTextSecondary,
                        fontSize = 11.5.sp
                    )
                } else {
                    visibleHistory.forEach { item ->
                        MandateHistoryRow(item)
                    }
                }
            }
        }
    }

    if (showStandbyDialog && isKalaksa) {
        StandbyPickerDialog(
            personnel = allPersonnel.filter { !it.nip.equals(actingNip.trim(), ignoreCase = true) },
            currentStandbyNip = standby?.delegateNip.orEmpty(),
            onDismiss = { showStandbyDialog = false },
            onSave = { name, nip, role ->
                scope.launch {
                    when (val res = manager.setStandby(
                        actorNip = actingNip,
                        actorName = actingName,
                        actorRole = actingRole,
                        delegateNip = nip,
                        delegateName = name,
                        delegateRole = role,
                        isDemoOrSandbox = isDemoOrSandbox
                    )) {
                        is SlaDelegationResult.Success -> {
                            val syncMsg = if (res.relayedToCloud) "tersinkron" else "PENDING_RELAY"
                            Toast.makeText(context, "Standby ditetapkan ($syncMsg).", Toast.LENGTH_SHORT).show()
                            showStandbyDialog = false
                        }
                        is SlaDelegationResult.Error -> {
                            Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        )
    }

    val standbyForDialog = standby
    if (showActivateDialog && isKalaksa && standbyForDialog != null) {
        ActivateMandateDialog(
            standbyName = standbyForDialog.delegateName,
            standbyNip = standbyForDialog.delegateNip,
            onDismiss = { showActivateDialog = false },
            onConfirm = { hours, reason, confirmText ->
                scope.launch {
                    when (val res = manager.activateMandate(
                        actorNip = actingNip,
                        actorName = actingName,
                        actorRole = actingRole,
                        durationHours = hours,
                        reason = reason,
                        confirmationText = confirmText,
                        isDemoOrSandbox = isDemoOrSandbox
                    )) {
                        is SlaDelegationResult.Success -> {
                            val syncMsg = if (res.relayedToCloud) "tersinkron" else "PENDING_RELAY"
                            Toast.makeText(
                                context,
                                "Mandat ${res.data.mandateId} aktif ($syncMsg).",
                                Toast.LENGTH_LONG
                            ).show()
                            showActivateDialog = false
                        }
                        is SlaDelegationResult.Error -> {
                            Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        )
    }

    if (showRevokeDialog && isKalaksa && visibleActiveMandate != null) {
        RevokeMandateDialog(
            mandateId = visibleActiveMandate.mandateId,
            onDismiss = { showRevokeDialog = false },
            onConfirm = { revokeReason ->
                scope.launch {
                    when (val res = manager.revokeMandate(
                        actorNip = actingNip,
                        actorName = actingName,
                        actorRole = actingRole,
                        mandateId = visibleActiveMandate.mandateId,
                        revokeReason = revokeReason,
                        isDemoOrSandbox = isDemoOrSandbox
                    )) {
                        is SlaDelegationResult.Success -> {
                            Toast.makeText(context, "Mandat berhasil dicabut.", Toast.LENGTH_SHORT).show()
                            showRevokeDialog = false
                        }
                        is SlaDelegationResult.Error -> {
                            Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                        }
                    }
                }
            }
        )
    }
    }
}

@Composable
private fun SyncStatusPill(syncStatus: String) {
    val isSynced = syncStatus == SlaDelegationSyncStatus.SYNCED
    val color = if (isSynced) SlaHudGreen else SlaHudAmber
    Surface(
        color = color.copy(alpha = 0.18f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.7f))
    ) {
        Text(
            text = if (isSynced) "TER-SYNC" else "PENDING_RELAY",
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun MandateHistoryRow(item: SlaDelegationMandateEntity) {
    val statusColor = when (item.status) {
        SlaDelegationStatus.ACTIVE -> SlaHudGreen
        SlaDelegationStatus.REVOKED -> SlaHudRed
        else -> SlaHudAmber
    }
    Surface(
        color = SlaHudCard,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SlaHudBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.mandateId,
                    color = SlaHudTextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Surface(
                    color = statusColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = item.status,
                        color = statusColor,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "${item.delegateName} (NIP. ${item.delegateNip}) • ${item.durationHours} jam",
                color = SlaHudTextSecondary,
                fontSize = 11.sp
            )
            Text(
                text = "Alasan: ${item.reason}",
                color = SlaHudTextPrimary,
                fontSize = 11.sp
            )
            val tailNote = when (item.status) {
                SlaDelegationStatus.REVOKED ->
                    "Dicabut: ${item.revokedAt?.let(::formatDateTime) ?: "-"} • ${item.revokeReason.orEmpty()}"
                SlaDelegationStatus.EXPIRED ->
                    "Kedaluwarsa: ${formatDateTime(item.expiresAt)}"
                else ->
                    "Aktif s.d.: ${formatDateTime(item.expiresAt)}"
            }
            Text(
                text = tailNote,
                color = SlaHudTextSecondary,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun StandbyPickerDialog(
    personnel: List<Personnel>,
    currentStandbyNip: String,
    onDismiss: () -> Unit,
    onSave: (name: String, nip: String, role: String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var manualName by remember { mutableStateOf("") }
    var manualNip by remember { mutableStateOf(currentStandbyNip) }
    var manualRole by remember { mutableStateOf("Manajer Pusdalops") }

    val filtered = remember(personnel, query) {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) personnel
        else personnel.filter {
            it.name.lowercase(Locale.ROOT).contains(q) ||
                it.nip.lowercase(Locale.ROOT).contains(q) ||
                it.role.lowercase(Locale.ROOT).contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlaHudSurface,
        title = {
            Text(
                text = "Tetapkan Pejabat Standby",
                color = SlaHudTextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Cari Nama / NIP Personel", color = SlaHudTextSecondary) },
                    singleLine = true,
                    colors = hudFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 180.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered.take(20), key = { it.id }) { p ->
                            Surface(
                                color = if (p.nip == manualNip) SlaHudCyan.copy(alpha = 0.2f) else SlaHudCard,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (p.nip == manualNip) SlaHudCyan else SlaHudBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        manualName = p.name
                                        manualNip = p.nip
                                        manualRole = p.role
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.name, color = SlaHudTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text("NIP. ${p.nip} • ${p.role}", color = SlaHudTextSecondary, fontSize = 10.5.sp)
                                    }
                                    if (p.nip == manualNip) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SlaHudCyan, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = manualName,
                    onValueChange = { manualName = it },
                    label = { Text("Nama Pejabat", color = SlaHudTextSecondary) },
                    singleLine = true,
                    colors = hudFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = manualNip,
                    onValueChange = { manualNip = it },
                    label = { Text("NIP Pejabat", color = SlaHudTextSecondary) },
                    singleLine = true,
                    colors = hudFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = manualRole,
                    onValueChange = { manualRole = it },
                    label = { Text("Jabatan", color = SlaHudTextSecondary) },
                    singleLine = true,
                    colors = hudFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = manualName.isNotBlank() && manualNip.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = SlaHudCyan),
                onClick = { onSave(manualName, manualNip, manualRole) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Simpan Standby", color = SlaHudVoid, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal", color = SlaHudTextPrimary)
            }
        }
    )
}

@Composable
private fun ActivateMandateDialog(
    standbyName: String,
    standbyNip: String,
    onDismiss: () -> Unit,
    onConfirm: (durationHours: Int, reason: String, confirmationText: String) -> Unit
) {
    var selectedPreset by remember { mutableIntStateOf(12) } // 6, 12, 24, or -1 for custom
    var customHoursText by remember { mutableStateOf("8") }
    var reason by remember { mutableStateOf("") }
    var confirmationText by remember { mutableStateOf("") }

    val resolvedHours = if (selectedPreset == -1) {
        customHoursText.toIntOrNull() ?: 0
    } else {
        selectedPreset
    }
    val canSubmit = resolvedHours in 1..168 &&
        reason.trim().length >= 10 &&
        confirmationText.trim().equals(SlaDelegationManager.CONFIRMATION_PHRASE, ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlaHudSurface,
        title = {
            Text(
                text = "Aktifkan Mandat Delegasi SLA",
                color = SlaHudAmber,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Delegasi ke: $standbyName (NIP. $standbyNip)",
                    color = SlaHudTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(6 to "6 Jam", 12 to "12 Jam", 24 to "24 Jam", -1 to "Kustom").forEach { (valH, label) ->
                        FilterChip(
                            selected = selectedPreset == valH,
                            onClick = { selectedPreset = valH },
                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = HudFilterChipDefaults.colors(accent = SlaHudOrange),
                            border = HudFilterChipDefaults.border(selected = selectedPreset == valH, accent = SlaHudOrange),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                if (selectedPreset == -1) {
                    OutlinedTextField(
                        value = customHoursText,
                        onValueChange = { customHoursText = it.filter(Char::isDigit).take(3) },
                        label = { Text("Durasi Kustom (1–168 jam)", color = SlaHudTextSecondary) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = hudFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Alasan Mandat (min. 10 karakter)", color = SlaHudTextSecondary) },
                    minLines = 2,
                    colors = hudFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmationText,
                    onValueChange = { confirmationText = it },
                    label = {
                        Text(
                            "Ketik \"${SlaDelegationManager.CONFIRMATION_PHRASE}\"",
                            color = SlaHudAmber
                        )
                    },
                    singleLine = true,
                    colors = hudFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(containerColor = SlaHudOrange),
                onClick = { onConfirm(resolvedHours, reason, confirmationText) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_activate_mandate")
            ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Aktifkan", color = Color.White, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal", color = SlaHudTextPrimary)
            }
        }
    )
}

@Composable
private fun RevokeMandateDialog(
    mandateId: String,
    onDismiss: () -> Unit,
    onConfirm: (revokeReason: String) -> Unit
) {
    var revokeReason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlaHudSurface,
        title = {
            Text(
                text = "Cabut Mandat $mandateId?",
                color = SlaHudRed,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Akses tanggapan SLA delegate akan segera dihentikan.",
                    color = SlaHudTextSecondary,
                    fontSize = 12.sp
                )
                OutlinedTextField(
                    value = revokeReason,
                    onValueChange = { revokeReason = it },
                    label = { Text("Alasan Pencabutan (opsional)", color = SlaHudTextSecondary) },
                    minLines = 2,
                    colors = hudFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(containerColor = SlaHudRed),
                onClick = { onConfirm(revokeReason) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_revoke_mandate")
            ) {
                Text("Cabut Mandat", color = Color.White, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Batal", color = SlaHudTextPrimary)
            }
        }
    )
}

@Composable
private fun hudFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = SlaHudTextPrimary,
    unfocusedTextColor = SlaHudTextPrimary,
    focusedBorderColor = SlaHudCyan,
    unfocusedBorderColor = SlaHudBorder,
    cursorColor = SlaHudCyan
)

private fun formatCountdown(remainingMs: Long): String {
    val totalSec = remainingMs / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

private fun formatDateTime(epochMs: Long): String =
    SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        .format(Date(epochMs))
