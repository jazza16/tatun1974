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
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.DonationRecordEntity
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.DonationManager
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

@Composable
fun DonationManagementPanel(
    officerName: String,
    officerNip: String,
    officerRole: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authManager = remember(context) { OfficerAuthManager(context.applicationContext) }
    val effectiveName = remember(officerName, authManager) {
        authManager.getOfficerName().trim().ifBlank { officerName.trim() }.ifBlank { "Petugas Sesi Login BPBD" }
    }
    val effectiveNip = remember(officerNip, authManager) {
        authManager.getOfficerBadgeId().trim().ifBlank { officerNip.trim() }.ifBlank { "BPBD-MMK" }
    }
    val dao = remember(context) { AppDatabase.getDatabase(context).donationDao() }
    val list by dao.observeAllDonations().collectAsStateWithLifecycle(initialValue = emptyList())

    var selectedFilter by remember { mutableStateOf("SEMUA") }
    var showDialog by remember { mutableStateOf(false) }

    var donorNameInput by remember { mutableStateOf("") }
    var donorCategoryInput by remember { mutableStateOf("CSR_PERUSAHAAN") }
    var itemCategoryInput by remember { mutableStateOf("UANG_TUNAI") }
    var qtyAmountInput by remember { mutableStateOf("Rp 25.000.000") }
    var descInput by remember { mutableStateOf("") }

    val filteredList = remember(list, selectedFilter) {
        if (selectedFilter == "SEMUA") list else list.filter { it.donorCategory == selectedFilter }
    }

    val totalDonations = list.size
    val totalCsr = list.count { it.donorCategory == "CSR_PERUSAHAAN" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(HudVoid)
            .testTag("donation_management_panel"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // HEADER
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = HudSurface),
                border = BorderStroke(1.2.dp, HudCyan),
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(HudCyan.copy(alpha = 0.16f))
                            ) {
                                Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = HudCyan, modifier = Modifier.size(20.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "MANAJEMEN DONASI CSR",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = HudCyan,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Pihak Ketiga • e-Sertifikat",
                                    fontSize = 9.5.sp,
                                    color = HudSlate,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = { showDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = HudCyan),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_add_donation")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = HudVoid, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Catat Donasi", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = HudVoid)
                        }
                    }
                }
            }
        }

        // SUMMARY METRICS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DonationHudMetricCard(
                    label = "TOTAL DONATUR",
                    value = "$totalDonations",
                    subtext = "Entri Tercatat",
                    accent = HudCyan,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                DonationHudMetricCard(
                    label = "CSR PERUSAHAAN",
                    value = "$totalCsr",
                    subtext = "Mitra Swasta",
                    accent = HudGreen,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                DonationHudMetricCard(
                    label = "STATUS AUDIT",
                    value = "VERIFIED",
                    subtext = "Transparan BPBD",
                    accent = HudAmber,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }

        // FILTER CHIPS
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DonationFilterChip(label = "Semua", selected = selectedFilter == "SEMUA") { selectedFilter = "SEMUA" }
                DonationFilterChip(label = "CSR", selected = selectedFilter == "CSR_PERUSAHAAN") { selectedFilter = "CSR_PERUSAHAAN" }
                DonationFilterChip(label = "Publik", selected = selectedFilter == "DONATUR_PUBLIK") { selectedFilter = "DONATUR_PUBLIK" }
                DonationFilterChip(label = "NGO", selected = selectedFilter == "LEMBAGA_NGO") { selectedFilter = "LEMBAGA_NGO" }
            }
        }

        // LIST
        item {
            Text(
                text = "DAFTAR BANTUAN & TANDA TERIMA (${filteredList.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = HudSlate
            )
        }

        if (filteredList.isEmpty()) {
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
                        Text("Belum ada data donasi tercatat", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Tekan tombol 'Catat Donasi' untuk memasukkan bantuan CSR / donatur.", fontSize = 11.sp, color = HudSlate)
                    }
                }
            }
        } else {
            items(filteredList, key = { it.donationId }) { item ->
                DonationItemCard(
                    item = item,
                    sessionOfficerName = effectiveName,
                    sessionOfficerNip = effectiveNip
                )
            }
        }
    }

    if (showDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = HudSurface,
            title = {
                Text(
                    text = "Catat Bantuan / Donasi Pihak Ketiga",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = HudCyan
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = HudCard,
                        border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("donation_mgmt_session_officer_lock")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Sesi Petugas Terkunci",
                                tint = HudCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Petugas Penerima & TTE: $effectiveName (NIP. $effectiveNip)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Hanya Petugas di sesi login yang Mencatat Donasi (opsi nama ASN lain tidak tersedia).",
                                    fontSize = 10.sp,
                                    color = HudCyan
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = donorNameInput,
                        onValueChange = { donorNameInput = it },
                        label = { Text("Nama Donatur / Instansi / PT") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                    OutlinedTextField(
                        value = qtyAmountInput,
                        onValueChange = { qtyAmountInput = it },
                        label = { Text("Jumlah / Nilai Bantuan (Contoh: Rp 10 Juta / 50 Dos)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it },
                        label = { Text("Keterangan Tambahan (Opsional)") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = HudCyan, unfocusedBorderColor = HudBorder)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = donorNameInput.trim().ifBlank { "Dermawan Publik" }
                        val qty = qtyAmountInput.trim().ifBlank { "Rp 5.000.000" }
                        val id = "DON-${System.currentTimeMillis()}"
                        val recNo = "REC-2026-${(100..999).random()}"
                        val entity = DonationRecordEntity(
                            donationId = id,
                            donorName = name,
                            donorCategory = donorCategoryInput,
                            itemCategory = itemCategoryInput,
                            quantityOrAmount = qty,
                            description = descInput.trim().ifBlank { null },
                            receiptNumber = recNo,
                            officerNip = effectiveNip,
                            officerName = effectiveName
                        )
                        scope.launch {
                            dao.upsertDonation(entity)
                            showDialog = false
                            donorNameInput = ""
                            descInput = ""
                            Toast.makeText(context, "Donasi & Kwitansi TTE ($effectiveName) berhasil diterbitkan", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HudCyan)
                ) {
                    Text("Terbitkan Tanda Terima", color = HudVoid, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDialog = false }) {
                    Text("Batal", color = HudSlate)
                }
            }
        )
    }
}

@Composable
private fun DonationHudMetricCard(
    label: String,
    value: String,
    subtext: String,
    accent: Color,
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
            Text(
                text = label,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
private fun DonationFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
        colors = HudFilterChipDefaults.colors(accent = HudCyan),
        border = HudFilterChipDefaults.border(selected = selected, accent = HudCyan),
        modifier = Modifier.heightIn(min = 48.dp)
    )
}

@Composable
private fun DonationItemCard(
    item: DonationRecordEntity,
    sessionOfficerName: String,
    sessionOfficerNip: String
) {
    val context = LocalContext.current
    val resolvedName = item.officerName.trim().ifBlank { sessionOfficerName }
    val resolvedNip = item.officerNip.trim().ifBlank { sessionOfficerNip }
    val timeLabel = remember(item.timestamp) {
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("id", "ID"))
        fmt.timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        fmt.format(Date(item.timestamp))
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = HudSurface,
        border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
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
                Text(
                    text = item.donorName,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = HudCyan.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = item.receiptNumber,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = HudCyan,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "Kategori: ${item.donorCategory} • Jenis: ${item.itemCategory}",
                fontSize = 11.sp,
                color = HudSlate
            )

            Text(
                text = "Bantuan: ${item.quantityOrAmount}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = HudGreen
            )

            item.description?.let { desc ->
                if (desc.isNotBlank()) {
                    Text(
                        text = "Catatan: $desc",
                        fontSize = 10.5.sp,
                        color = Color(0xFFCBD5E1)
                    )
                }
            }

            Text(
                text = "Pencatat & TTE Sesi Login: $resolvedName (NIP. $resolvedNip) • $timeLabel",
                fontSize = 9.5.sp,
                color = HudSlate
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        val pdfRes = DonationManager.generateRecordReceiptPdfFile(
                            context = context,
                            record = item,
                            sessionOfficerName = resolvedName,
                            sessionOfficerNip = resolvedNip
                        )
                        pdfRes.onSuccess { pdfFile ->
                            runCatching {
                                val intent = DonationManager.createShareRecordReceiptIntent(
                                    context = context,
                                    pdfFile = pdfFile,
                                    record = item,
                                    sessionOfficerName = resolvedName,
                                    sessionOfficerNip = resolvedNip
                                )
                                context.startActivity(intent)
                            }.onFailure {
                                Toast.makeText(context, "Kwitansi PDF & TTE disimpan: ${pdfFile.name}", Toast.LENGTH_LONG).show()
                            }
                        }.onFailure { err ->
                            Toast.makeText(context, "Gagal mencetak kwitansi PDF: ${err.message}", Toast.LENGTH_LONG).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HudCyan),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_print_donation_mgmt_receipt_${item.donationId}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = "Cetak Kwitansi Tanda Terima & TTE PDF",
                        tint = HudVoid,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Cetak Kwitansi & TTE",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = HudVoid
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        tint = HudVoid,
                        modifier = Modifier.size(14.dp)
                    )
                }

                OutlinedButton(
                    onClick = {
                        val receiptText = "KWITANSI TANDA TERIMA RESMI BPBD KAB. MUKOMUKO\nNo: ${item.receiptNumber}\nDonatur: ${item.donorName}\nBantuan: ${item.quantityOrAmount}\nWaktu: $timeLabel\nTTE Petugas Sesi Login: $resolvedName (NIP. $resolvedNip)"
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        val clip = android.content.ClipData.newPlainText("Tanda Terima Donasi", receiptText)
                        clipboard?.setPrimaryClip(clip)
                        Toast.makeText(context, "Tanda terima digital disalin ke clipboard", Toast.LENGTH_SHORT).show()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Salin", fontSize = 11.sp, color = HudCyan)
                }
            }
        }
    }
}
