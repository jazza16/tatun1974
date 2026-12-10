package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CitizenDisasterReport
import com.example.security.CitizenHoaxBlockManager

/**
 * Dialog Konfirmasi Penandaan Laporan Sebagai HOAX terintegrasi dengan
 * Metode Pembuktian Terbalik (Cross-Check ke Kades, Lurah, Camat / Perangkat Wilayah).
 *
 * Fitur:
 * 1. Tombol bantu kirim ringkasan Cross-Check ke Kades/Lurah/Camat tanpa membuka identitas pelapor.
 * 2. Pencatatan wajib unsur perangkat wilayah & saluran konfirmasi (Telepon/WA Dinas/HT/Cek Lapangan)
 *    serta pernyataan telah melakukan pembuktian terbalik.
 * 3. Pilihan cepat & input wajib alasan penandaan HOAX (min. 5 karakter).
 * 4. Opsi Switch pemblokiran perangkat / nomor pelapor.
 * 5. Ringkasan jejak audit NIP petugas penindak.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HoaxReportConfirmationDialog(
    report: CitizenDisasterReport,
    officerName: String,
    officerNip: String,
    officerRole: String,
    isProcessing: Boolean = false,
    onDismiss: () -> Unit,
    onConfirmHoax: (
        reason: String,
        blockReporter: Boolean,
        reverseVerification: CitizenHoaxBlockManager.ReverseVerificationProof
    ) -> Unit
) {
    val context = LocalContext.current

    val authorityOptions = remember {
        listOf(
            "Kepala Desa (Kades)",
            "Lurah",
            "Camat",
            "Perangkat Desa/Kelurahan",
            "TRC / Babinsa / Bhabinkamtibmas"
        )
    }

    val channelOptions = remember {
        listOf(
            "Telepon Resmi",
            "WhatsApp Dinas",
            "Radio / HT",
            "Cek Lapangan"
        )
    }

    val presetReasons = remember {
        listOf(
            "Dikonfirmasi Kades/Lurah/Camat: tidak ada kejadian di lokasi",
            "Kondisi wilayah aman/nihil sesuai laporan perangkat wilayah",
            "Foto tidak sesuai lokasi / rekayasa",
            "Laporan iseng / spam berulang"
        )
    }

    var selectedAuthority by remember(report.id) { mutableStateOf(authorityOptions.first()) }
    var selectedChannel by remember(report.id) { mutableStateOf(channelOptions.first()) }
    var authorityContactName by remember(report.id) { mutableStateOf("") }
    var hasConfirmedReverseCheck by remember(report.id) { mutableStateOf(false) }
    var hoaxReason by remember(report.id) { mutableStateOf("") }
    var blockReporterDevice by remember(report.id) { mutableStateOf(true) }

    val trimmedReason = hoaxReason.trim()
    val canConfirm = !isProcessing &&
        hasConfirmedReverseCheck &&
        selectedAuthority.isNotBlank() &&
        selectedChannel.isNotBlank() &&
        trimmedReason.length >= 5

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.Block,
                contentDescription = "Tandai Sebagai HOAX",
                tint = Color(0xFFDC2626),
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "Tandai Laporan Sebagai HOAX?",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "ID Laporan: #${report.id.takeLast(8)} • ${report.disasterType}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF991B1B)
                        )
                        Text(
                            text = "Lokasi: ${report.village}, Kec. ${report.district} • Pelapor: ${report.reporterName}",
                            fontSize = 10.5.sp,
                            color = Color(0xFF7F1D1D)
                        )
                    }
                }

                // BAGIAN 1: METODE PEMBUKTIAN TERBALIK (CROSS-CHECK PERANGKAT WILAYAH)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FactCheck,
                                contentDescription = "Metode Pembuktian Terbalik",
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Pembuktian Terbalik (Cross-Check Wilayah)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF92400E)
                            )
                        }
                        Text(
                            text = "Sesuai SOP BPBD, konfirmasi kebenaran kejadian kepada Kades, Lurah, atau Camat setempat agar keputusan HOAX objektif & akuntabel (identitas pelapor tidak dibagikan).",
                            fontSize = 10.sp,
                            color = Color(0xFF78350F),
                            lineHeight = 13.5.sp
                        )

                        OutlinedButton(
                            onClick = {
                                val message = CitizenHoaxBlockManager.buildPrivacySafeCrossCheckMessage(report)
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(
                                        Intent.EXTRA_SUBJECT,
                                        "Cross-Check Pembuktian Terbalik BPBD #${report.id.takeLast(8)}"
                                    )
                                    putExtra(Intent.EXTRA_TEXT, message)
                                }
                                runCatching {
                                    context.startActivity(
                                        Intent.createChooser(
                                            sendIntent,
                                            "Kirim Cross-Check ke Kades / Lurah / Camat"
                                        )
                                    )
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        "Tidak dapat membuka menu berbagi di perangkat ini.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            enabled = !isProcessing,
                            border = BorderStroke(1.dp, Color(0xFFD97706)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_share_reverse_crosscheck")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Kirim Ringkasan Cross-Check",
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Kirim Cross-Check ke Kades/Lurah/Camat",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E)
                            )
                        }

                        Text(
                            text = "Unsur Perangkat Wilayah yang Dikonfirmasi (wajib):",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF78350F)
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            authorityOptions.forEachIndexed { idx, authority ->
                                FilterChip(
                                    selected = selectedAuthority == authority,
                                    onClick = { selectedAuthority = authority },
                                    enabled = !isProcessing,
                                    label = { Text(text = authority, fontSize = 10.sp) },
                                    modifier = Modifier.testTag("chip_hoax_authority_$idx")
                                )
                            }
                        }

                        Text(
                            text = "Saluran Komunikasi Cross-Check:",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF78350F)
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            channelOptions.forEachIndexed { idx, channel ->
                                FilterChip(
                                    selected = selectedChannel == channel,
                                    onClick = { selectedChannel = channel },
                                    enabled = !isProcessing,
                                    label = { Text(text = channel, fontSize = 10.sp) },
                                    modifier = Modifier.testTag("chip_hoax_channel_$idx")
                                )
                            }
                        }

                        OutlinedTextField(
                            value = authorityContactName,
                            onValueChange = { if (it.length <= 100) authorityContactName = it },
                            label = { Text("Nama Pejabat / Perangkat Wilayah (Opsional)", fontSize = 10.5.sp) },
                            placeholder = {
                                Text(
                                    text = "Cth: Kades ${report.village} / Camat ${report.district}",
                                    fontSize = 10.5.sp
                                )
                            },
                            singleLine = true,
                            enabled = !isProcessing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_hoax_authority_name")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isProcessing) {
                                    hasConfirmedReverseCheck = !hasConfirmedReverseCheck
                                }
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = hasConfirmedReverseCheck,
                                onCheckedChange = { hasConfirmedReverseCheck = it },
                                enabled = !isProcessing,
                                modifier = Modifier.testTag("checkbox_confirm_reverse_crosscheck")
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Saya menyatakan telah melaksanakan Pembuktian Terbalik (Cross-Check) kepada $selectedAuthority dan kejadian dipastikan tidak benar / nihil.",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF78350F),
                                lineHeight = 13.5.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // BAGIAN 2: ALASAN VERIFIKASI HOAX
                Text(
                    text = "Pilih cepat atau tuliskan hasil verifikasi HOAX (wajib):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presetReasons.forEachIndexed { idx, preset ->
                        FilterChip(
                            selected = hoaxReason.equals(preset, ignoreCase = true),
                            onClick = { hoaxReason = preset },
                            enabled = !isProcessing,
                            label = {
                                Text(
                                    text = preset,
                                    fontSize = 10.5.sp
                                )
                            },
                            modifier = Modifier.testTag("chip_hoax_reason_$idx")
                        )
                    }
                }

                OutlinedTextField(
                    value = hoaxReason,
                    onValueChange = { if (it.length <= 420) hoaxReason = it },
                    label = { Text("Hasil Pembuktian Terbalik / Alasan HOAX *") },
                    placeholder = {
                        Text(
                            text = "Tuliskan hasil konfirmasi Kades/Lurah/Camat atau bukti lapangan (min. 5 karakter)...",
                            fontSize = 11.sp
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    enabled = !isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_hoax_reason")
                )

                // BAGIAN 3: OPSI PEMBLOKIRAN PERANGKAT / PELAPOR
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Blokir Perangkat / Pelapor Ini",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (blockReporterDevice) {
                                    "Aktif: Perangkat & nomor pelapor diblokir dari pengiriman laporan warga berikutnya."
                                } else {
                                    "Nonaktif: Hanya menandai laporan ini sebagai HOAX (mis. warga salah kirim/keliru lokasi tanpa kesengajaan)."
                                },
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 13.5.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = blockReporterDevice,
                            onCheckedChange = { blockReporterDevice = it },
                            enabled = !isProcessing,
                            modifier = Modifier.testTag("switch_block_hoax_reporter")
                        )
                    }
                }

                // BAGIAN 4: JEJAK AUDIT NIP PETUGAS
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "Jejak Audit NIP Petugas",
                            tint = Color(0xFF1D4ED8),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Jejak Audit NIP & Pembuktian Terbalik Tercatat Otomatis",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1E3A8A)
                            )
                            Text(
                                text = "${officerName.ifBlank { "Petugas Pusdalops" }} ($officerRole) • NIP: ${officerNip.ifBlank { "-" }}",
                                fontSize = 10.sp,
                                color = Color(0xFF1E40AF)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmHoax(
                        trimmedReason,
                        blockReporterDevice,
                        CitizenHoaxBlockManager.ReverseVerificationProof(
                            authorityType = selectedAuthority,
                            authorityName = authorityContactName.trim(),
                            channel = selectedChannel,
                            confirmedNoIncident = hasConfirmedReverseCheck
                        )
                    )
                },
                enabled = canConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier.testTag("btn_confirm_mark_hoax")
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (isProcessing) "Memproses..." else "Konfirmasi HOAX",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isProcessing,
                modifier = Modifier.testTag("btn_cancel_mark_hoax")
            ) {
                Text("Batal", fontSize = 11.sp)
            }
        }
    )
}
