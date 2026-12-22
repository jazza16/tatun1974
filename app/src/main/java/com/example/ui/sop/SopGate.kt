package com.example.ui.sop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.OfficerAuthManager
import com.example.data.sop.SopAuditLogger
import com.example.data.sop.SopProvider
import com.example.data.sop.SopStep
import kotlinx.coroutines.launch

private val GateHudBg = Color(0xFF09111E)
private val GateHudCard = Color(0xFF111C2E)
private val GateHudOrange = Color(0xFFF97316)
private val GateHudAmber = Color(0xFFFBBF24)

/**
 * Wrapper Composable untuk mewajibkan persetujuan (ACK) SOP berbasis versi per NIP petugas.
 *
 * - Jika `sop == null` atau `sop.wajibAck == false`: langsung merender [content].
 * - Jika `sop.wajibAck == true` dan belum di-ACK pada versi terbaru:
 *   tampilkan [SopGateDialog] (tidak bisa ditutup dengan tombol back atau klik luar)
 *   berisi ringkasan 3 langkah pertama, nomor versi monospace, tombol **"Buka SOP"**,
 *   dan tombol sekunder **"Batal"**.
 * - Jika pengguna memilih "Batal", [content] tidak dirender dan layar menampilkan kartu
 *   aman dengan tombol **"Buka SOP"** untuk mencoba lagi.
 * - Setelah ACK di [SopBottomSheet], [content] langsung dirender.
 * - Seluruh operasi audit dibungkus `runCatching` agar kegagalan log tidak pernah crash.
 */
@Composable
fun SopGate(
    sopId: String,
    officerNip: String,
    modifier: Modifier = Modifier,
    officerName: String = "",
    officerRole: String = "",
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sop = remember(sopId) { SopProvider.get(sopId) }
    val resolvedNip = remember(officerNip, context) {
        officerNip.trim().ifBlank {
            runCatching { OfficerAuthManager(context).getOfficerBadgeId() }.getOrDefault("PETUGAS")
        }
    }

    var isAcked by remember(sopId, resolvedNip, sop?.versi) {
        mutableStateOf(
            if (sop == null || !sop.wajibAck) {
                true
            } else {
                runCatching {
                    SopAuditLogger.resetAckOnVersionChange(context, resolvedNip, sop.id, sop.versi)
                    SopAuditLogger.isAcked(context, resolvedNip, sop.id, sop.versi)
                }.getOrDefault(false)
            }
        )
    }
    var showDialog by remember(sopId, resolvedNip, sop?.versi) { mutableStateOf(!isAcked) }
    var showSheet by remember { mutableStateOf(false) }

    if (sop == null || !sop.wajibAck || isAcked) {
        content()
        return
    }

    // Catat logOpen dengan konteks "GATE" setiap kali dialog penghalang tampil
    LaunchedEffect(showDialog, sop.id, sop.versi, resolvedNip) {
        if (showDialog && !showSheet) {
            scope.launch {
                runCatching {
                    SopAuditLogger.logOpen(
                        context = context,
                        nip = resolvedNip,
                        sopId = sop.id,
                        versi = sop.versi,
                        konteks = "GATE"
                    )
                }
            }
        }
    }

    // Layar aman saat dialog ditutup via "Batal" (konten modul tetap tertahan)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(GateHudBg)
            .padding(16.dp)
            .testTag("sop_gate_locked_${sopId.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = GateHudCard),
            border = BorderStroke(1.dp, GateHudAmber.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Persetujuan SOP diperlukan",
                    tint = GateHudAmber,
                    modifier = Modifier.size(30.dp)
                )
                Text(
                    text = "Baca SOP Terlebih Dahulu",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.5.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Modul ${sop.modul} wajib memahami SOP sebelum digunakan.",
                    color = Color(0xFFCBD5E1),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = GateHudOrange.copy(alpha = 0.16f),
                    border = BorderStroke(0.8.dp, GateHudOrange.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "${sop.id} • ${sop.versi}",
                        color = GateHudAmber,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Button(
                    onClick = { showSheet = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GateHudOrange,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_sop_gate_retry_${sopId.lowercase()}")
                ) {
                    Text("Buka SOP", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }

    if (showDialog && !showSheet) {
        SopGateDialog(
            sopId = sop.id,
            modul = sop.modul,
            versi = sop.versi,
            previewSteps = sop.langkah.take(3),
            onOpenSop = {
                showDialog = false
                showSheet = true
            },
            onCancel = {
                showDialog = false
            }
        )
    }

    if (showSheet) {
        SopBottomSheet(
            sopId = sopId,
            onDismiss = {
                showSheet = false
                if (!isAcked) showDialog = true
            },
            showAck = true,
            onAck = {
                // SopBottomSheet sudah memanggil SopAuditLogger.logAck(...);
                // pastikan flag lokal markAcked juga tersimpan aman sebelum membuka konten.
                runCatching {
                    SopAuditLogger.markAcked(context, resolvedNip, sop.id, sop.versi)
                }
                showSheet = false
                showDialog = false
                isAcked = true
            },
            officerNip = resolvedNip,
            officerName = officerName,
            officerRole = officerRole,
            konteks = "GATE"
        )
    }
}

@Composable
private fun SopGateDialog(
    sopId: String,
    modul: String,
    versi: String,
    previewSteps: List<SopStep>,
    onOpenSop: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { /* Tidak bisa ditutup lewat back / klik luar */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        containerColor = GateHudCard,
        shape = RoundedCornerShape(14.dp),
        icon = {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Baca SOP Terlebih Dahulu",
                tint = GateHudAmber,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Baca SOP Terlebih Dahulu",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.5.sp,
                    textAlign = TextAlign.Center
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = GateHudOrange.copy(alpha = 0.16f),
                    border = BorderStroke(0.8.dp, GateHudOrange.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = versi,
                        color = GateHudAmber,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Modul $modul wajib memahami SOP sebelum digunakan.",
                    color = Color(0xFFE2E8F0),
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
                if (previewSteps.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = GateHudBg,
                        border = BorderStroke(1.dp, Color(0xFF243247)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "RINGKASAN LANGKAH AWAL",
                                color = GateHudAmber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            previewSteps.forEach { step ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Text(
                                        text = "${step.nomor}.",
                                        color = GateHudOrange,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = step.judul,
                                        color = Color(0xFFCBD5E1),
                                        fontSize = 11.2.sp,
                                        lineHeight = 14.5.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenSop,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GateHudOrange,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_sop_dialog_open_${sopId.lowercase()}")
            ) {
                Text("Buka SOP", fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onCancel,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_sop_dialog_cancel_${sopId.lowercase()}")
            ) {
                Text("Batal", color = Color(0xFF94A3B8), fontSize = 12.sp)
            }
        }
    )
}
