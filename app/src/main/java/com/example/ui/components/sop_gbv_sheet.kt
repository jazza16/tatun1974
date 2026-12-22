package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.sop.SopContent
import com.example.data.sop.SopGbvData

private val SopBgDark = Color(0xFF0F172A)
private val SopCardDark = Color(0xFF1E293B)
private val SopPurple = Color(0xFFA855F7)
private val SopRed = Color(0xFFEF4444)
private val SopRedBg = Color(0xFF3B1219)
private val SopGreen = Color(0xFF22C55E)
private val SopGreenBg = Color(0xFF0F291E)
private val SopAmber = Color(0xFFF59E0B)

/**
 * Bottom sheet modal SOP TPKS/GBV offline-first.
 * Menampilkan judul, subtitle, acuan hukum, stepper 7 langkah, LARANGAN KERAS (merah),
 * KEWAJIBAN PETUGAS (hijau), serta tombol persetujuan saat onboarding pertama.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SopGbvSheet(
    modifier: Modifier = Modifier,
    content: SopContent = SopGbvData.content,
    isOnboarding: Boolean = false,
    isQuickMode: Boolean = false,
    onAcknowledge: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SopBgDark,
        contentColor = Color.White,
        modifier = modifier.testTag("sheet_sop_gbv")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SopPurple.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, SopPurple.copy(alpha = 0.6f)),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.HealthAndSafety,
                            contentDescription = "SOP TPKS dan GBV",
                            tint = SopPurple,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isQuickMode) "SOP Cepat — TPKS / GBV" else content.judul,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = content.subtitle,
                        fontSize = 11.sp,
                        color = Color(0xFFCBD5E1),
                        lineHeight = 14.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SopPurple.copy(alpha = 0.18f),
                        border = BorderStroke(0.8.dp, SopPurple.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "Versi ${content.versi} • Tersedia Offline",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE9D5FF),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup SOP", tint = Color(0xFF94A3B8))
                }
            }

            // Acuan Hukum (sembunyikan di mode ringkas bila tidak diperlukan, tetap tampil jika lengkap)
            if (!isQuickMode) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SopCardDark,
                    border = BorderStroke(1.dp, SopAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Gavel, contentDescription = null, tint = SopAmber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ACUAN HUKUM", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = SopAmber)
                        }
                        content.acuan.forEach { ref ->
                            Text("• $ref", fontSize = 10.8.sp, color = Color(0xFFE2E8F0), lineHeight = 14.sp)
                        }
                    }
                }
            }

            // Stepper 7 Langkah
            Text(
                text = "LANGKAH PENANGANAN (1–${content.langkah.size})",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF38BDF8)
            )
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                content.langkah.forEachIndexed { idx, step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.width(30.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(26.dp)
                                    .background(SopPurple, CircleShape)
                            ) {
                                Text(
                                    text = "${step.nomor}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                            if (idx < content.langkah.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(if (isQuickMode) 28.dp else 44.dp)
                                        .background(SopPurple.copy(alpha = 0.45f))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SopCardDark,
                            border = BorderStroke(1.dp, Color(0xFF334155)),
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = step.judul,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                val visiblePoints = if (isQuickMode) step.poin.take(1) else step.poin
                                visiblePoints.forEach { point ->
                                    Text(
                                        text = "• $point",
                                        fontSize = 10.8.sp,
                                        color = Color(0xFFCBD5E1),
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section LARANGAN KERAS (Merah)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SopRedBg,
                border = BorderStroke(1.2.dp, SopRed),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("section_sop_gbv_larangan")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Block, contentDescription = "Larangan Keras", tint = SopRed, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LARANGAN KERAS",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFCA5A5)
                        )
                    }
                    content.larangan.forEach { rule ->
                        Text("✕ $rule", fontSize = 11.sp, color = Color(0xFFFEE2E2), lineHeight = 15.sp)
                    }
                }
            }

            // Section KEWAJIBAN PETUGAS (Hijau)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SopGreenBg,
                border = BorderStroke(1.2.dp, SopGreen),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("section_sop_gbv_kewajiban")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = "Kewajiban Petugas", tint = SopGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "KEWAJIBAN PETUGAS",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF86EFAC)
                        )
                    }
                    content.kewajiban.forEach { duty ->
                        Text("✓ $duty", fontSize = 11.sp, color = Color(0xFFDCFCE7), lineHeight = 15.sp)
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF334155))

            // Tombol onboarding pertama kali
            if (isOnboarding) {
                Button(
                    onClick = { onAcknowledge?.invoke() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF15803D),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_sop_gbv_acknowledge")
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Saya Sudah Membaca & Memahami",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            } else {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SopPurple,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_sop_gbv_close")
                ) {
                    Text("Tutup SOP", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Dialog onboarding pertama saat petugas membuka Kanal Aman GBV/TPKS sebelum flag ack tersimpan.
 */
@Composable
fun SopGbvOnboardingDialog(
    onOpenSop: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SopCardDark,
        icon = {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Baca SOP Sebelum Melanjutkan",
                tint = SopAmber,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = "Baca SOP Sebelum Melanjutkan",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 15.sp
            )
        },
        text = {
            Text(
                text = "Sebagai langkah pelindungan penyintas sesuai UU TPKS No. 12/2022 Pasal 68 & UU PDP, petugas wajib membaca SOP 7 Langkah sebelum mengakses atau mencatat laporan Kanal Aman GBV/TPKS.",
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onOpenSop,
                colors = ButtonDefaults.buttonColors(containerColor = SopPurple, contentColor = Color.White),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_dialog_buka_sop_gbv")
            ) {
                Text("Buka SOP", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Nanti", color = Color(0xFF94A3B8))
            }
        }
    )
}

/**
 * Banner peringatan otomatis untuk kasus GBV/TPKS berstatus KRITIS atau berisiko tinggi (anak/TPKS aktif).
 */
@Composable
fun SopGbvCriticalBanner(
    onOpenSop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SopRedBg,
        border = BorderStroke(1.2.dp, SopRed),
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_sop_gbv_kritis")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Tindak Segera Kasus Kritis",
                tint = SopRed,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "TINDAK SEGERA — Ikuti SOP 7 Langkah",
                color = Color(0xFFFEE2E2),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onOpenSop,
                colors = ButtonDefaults.buttonColors(containerColor = SopRed, contentColor = Color.White),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_banner_buka_sop_gbv")
            ) {
                Text("Buka SOP", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
