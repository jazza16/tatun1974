package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DonationEntity
import com.example.data.local.DonationSyncStatus
import com.example.data.local.DonationType
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.DonationManager
import com.example.data.sync.DonationSyncManager
import kotlinx.coroutines.launch

private val DonHudVoid = Color(0xFF070B12)
private val DonHudSurface = Color(0xFF0F172A)
private val DonHudCard = Color(0xFF162033)
private val DonHudBorder = Color(0xFF283548)
private val DonHudCyan = Color(0xFF22D3EE)
private val DonHudGreen = Color(0xFF22C55E)
private val DonHudAmber = Color(0xFFFBBF24)
private val DonHudRed = Color(0xFFEF4444)
private val DonHudSlate = Color(0xFF94A3B8)

/**
 * Panel Tactical Dark HUD untuk modul "10. Donasi & CSR".
 * Offline-first Room (`PENDING_RELAY`) + Sync Cloud Firestore (`donations` via `SetOptions.merge()`)
 * + Generator Nomor Tanda Terima & Cetak/Share PDF resmi BPBD Mukomuko + Filter Insiden + RBAC ketat.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DonationPanel(
    officerName: String,
    officerNip: String,
    officerRole: String,
    defaultIncidentId: String = "ics_active_mukomuko",
    defaultIncidentName: String = ""
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val authManager = remember(context) { OfficerAuthManager(context.applicationContext) }
    val isOfficerSession = remember(context) { authManager.isOfficerLoggedIn() }

    val effectiveRole = remember(officerRole, authManager) {
        officerRole.trim().ifBlank { authManager.getOfficerRole().trim() }
    }
    val effectiveNip = remember(officerNip, authManager) {
        officerNip.trim().ifBlank { authManager.getOfficerBadgeId().trim() }.ifBlank { "BPBD-MMK" }
    }
    val effectiveName = remember(officerName, authManager) {
        officerName.trim().ifBlank { authManager.getOfficerName().trim() }.ifBlank { "Petugas BPBD" }
    }
    val hasRbacAccess = remember(effectiveRole, isOfficerSession) {
        isOfficerSession && DonationManager.hasDonationRbacAccess(effectiveRole)
    }

    if (!hasRbacAccess) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DonHudVoid)
                .padding(24.dp)
                .testTag("donation_panel_locked"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = DonHudSurface,
                border = BorderStroke(1.2.dp, DonHudRed.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Akses Donasi & CSR Dibatasi",
                        tint = DonHudRed,
                        modifier = Modifier.size(38.dp)
                    )
                    Text(
                        text = "Akses Modul Donasi & CSR Dibatasi (RBAC)",
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "Khusus petugas resmi terautentikasi dengan role Manajer, Operator, Logistik, TRC, atau Koord. Administrasi.",
                        color = DonHudSlate,
                        fontSize = 12.sp
                    )
                }
            }
        }
        return
    }

    val manager = remember(context) { DonationManager.getInstance(context) }
    val allDonations by manager.observeAllDonations().collectAsStateWithLifecycle(initialValue = emptyList())
    val distinctIncidents by manager.observeDistinctIncidentIds().collectAsStateWithLifecycle(initialValue = emptyList())

    DisposableEffect(context) {
        DonationSyncManager.observeConnectivityAndSync(context)
        onDispose {
            DonationSyncManager.unregisterConnectivityObserver(context)
        }
    }

    var selectedIncidentFilter by rememberSaveable { mutableStateOf("SEMUA") }
    var showAddForm by rememberSaveable { mutableStateOf(false) }
    var isSyncing by remember { mutableStateOf(false) }

    // Form input states
    var donorNameInput by rememberSaveable { mutableStateOf("") }
    var donorOrgInput by rememberSaveable { mutableStateOf("") }
    var typeInput by rememberSaveable { mutableStateOf(DonationType.UANG) }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var unitInput by rememberSaveable { mutableStateOf("IDR") }
    var targetIncidentInput by rememberSaveable {
        mutableStateOf(defaultIncidentId.ifBlank { "ics_active_mukomuko" })
    }
    var notesInput by rememberSaveable { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    val availableIncidentOptions = remember(distinctIncidents, defaultIncidentId) {
        linkedSetOf<String>().apply {
            add("SEMUA")
            if (defaultIncidentId.isNotBlank()) add(defaultIncidentId)
            addAll(distinctIncidents)
        }.toList()
    }

    val filteredDonations = remember(allDonations, selectedIncidentFilter) {
        if (selectedIncidentFilter == "SEMUA") {
            allDonations
        } else {
            allDonations.filter { it.targetIncidentId.equals(selectedIncidentFilter, ignoreCase = true) }
        }
    }

    val summary = remember(allDonations, selectedIncidentFilter) {
        DonationManager.summarizeByIncident(allDonations, selectedIncidentFilter)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DonHudVoid)
            .testTag("donation_panel"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // HEADER + PRIMARY ACTIONS
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = DonHudSurface),
                border = BorderStroke(1.2.dp, DonHudCyan),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(DonHudCyan.copy(alpha = 0.16f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = "Donasi dan CSR",
                                tint = DonHudCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "10. DONASI & CSR • TANDA TERIMA",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                color = DonHudCyan
                            )
                            Text(
                                text = "Petugas: $effectiveName ($effectiveRole • NIP $effectiveNip)",
                                fontSize = 11.sp,
                                color = DonHudSlate,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (defaultIncidentName.isNotBlank()) {
                                Text(
                                    text = "Insiden Aktif: $defaultIncidentName",
                                    fontSize = 10.sp,
                                    color = DonHudAmber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showAddForm = !showAddForm },
                            colors = ButtonDefaults.buttonColors(containerColor = DonHudCyan),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_add_donation")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Tambah Donasi",
                                tint = DonHudVoid,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (showAddForm) "Tutup Form" else "Tambah Donasi",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = DonHudVoid
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (isSyncing) return@OutlinedButton
                                isSyncing = true
                                scope.launch {
                                    val report = DonationSyncManager.syncPendingToFirestore(context)
                                    isSyncing = false
                                    Toast.makeText(context, report.message, Toast.LENGTH_LONG).show()
                                }
                            },
                            border = BorderStroke(1.dp, if (summary.pendingRelayCount > 0) DonHudAmber else DonHudGreen),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_sync_donations")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = "Sinkronisasi Cloud Donasi",
                                tint = if (summary.pendingRelayCount > 0) DonHudAmber else DonHudGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSyncing) {
                                    "Menyinkronkan..."
                                } else {
                                    "Sinkron Cloud (${summary.pendingRelayCount})"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (summary.pendingRelayCount > 0) DonHudAmber else DonHudGreen
                            )
                        }
                    }
                }
            }
        }

        // COLLAPSIBLE ADD FORM
        item {
            AnimatedVisibility(visible = showAddForm) {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = DonHudCard),
                    border = BorderStroke(1.2.dp, DonHudAmber.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_add_donation_form")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "FORM REGISTRASI DONASI & CSR",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            color = DonHudAmber
                        )

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = DonHudSurface,
                            border = BorderStroke(1.dp, DonHudCyan.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("donation_session_officer_lock_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Petugas Sesi Login Terkunci",
                                    tint = DonHudCyan,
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
                                        text = "Hanya Petugas di sesi login yang Mencatat Donasi (opsi ASN lain tidak tersedia).",
                                        fontSize = 10.sp,
                                        color = DonHudCyan
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = donorNameInput,
                            onValueChange = {
                                donorNameInput = it
                                formError = null
                            },
                            label = { Text("Nama Donatur *") },
                            placeholder = { Text("Contoh: Budi Santoso / Perwakilan PT") },
                            singleLine = true,
                            colors = donationFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_donor_name")
                        )

                        OutlinedTextField(
                            value = donorOrgInput,
                            onValueChange = { donorOrgInput = it },
                            label = { Text("Organisasi / Perusahaan CSR") },
                            placeholder = { Text("Contoh: PT Agro Mukomuko / Perseorangan") },
                            singleLine = true,
                            colors = donationFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_donor_org")
                        )

                        Text(
                            text = "Kategori Bantuan",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DonHudSlate
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DonationType.ALL.forEach { option ->
                                val selected = typeInput == option
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        typeInput = option
                                        unitInput = when (option) {
                                            DonationType.UANG -> "IDR"
                                            DonationType.BARANG -> "Paket"
                                            DonationType.JASA -> "Unit/Hari"
                                            else -> unitInput
                                        }
                                    },
                                    label = { Text(option, fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = DonHudSurface,
                                        selectedContainerColor = DonHudCyan.copy(alpha = 0.22f),
                                        labelColor = DonHudSlate,
                                        selectedLabelColor = DonHudCyan
                                    ),
                                    border = BorderStroke(1.dp, if (selected) DonHudCyan else DonHudBorder),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("chip_donation_type_$option")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = amountInput,
                                onValueChange = {
                                    amountInput = it
                                    formError = null
                                },
                                label = { Text(if (typeInput == DonationType.UANG) "Nominal *" else "Jumlah *") },
                                placeholder = { Text(if (typeInput == DonationType.UANG) "5000000" else "50") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                colors = donationFieldColors(),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("input_amount_or_qty")
                            )
                            OutlinedTextField(
                                value = unitInput,
                                onValueChange = { unitInput = it },
                                label = { Text("Satuan *") },
                                placeholder = { Text("IDR / Paket / Kg") },
                                singleLine = true,
                                colors = donationFieldColors(),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .testTag("input_unit")
                            )
                        }

                        OutlinedTextField(
                            value = targetIncidentInput,
                            onValueChange = {
                                targetIncidentInput = it
                                formError = null
                            },
                            label = { Text("ID Insiden Target *") },
                            placeholder = { Text("Contoh: ics_active_mukomuko") },
                            singleLine = true,
                            colors = donationFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_target_incident")
                        )

                        OutlinedTextField(
                            value = notesInput,
                            onValueChange = { notesInput = it },
                            label = { Text("Catatan / Keterangan (Opsional)") },
                            placeholder = { Text("Contoh: Beras 50 karung diserahkan ke Posko Utama") },
                            minLines = 2,
                            maxLines = 3,
                            colors = donationFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_donation_notes")
                        )

                        formError?.let { err ->
                            Text(
                                text = err,
                                fontSize = 11.5.sp,
                                color = DonHudRed,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    showAddForm = false
                                    formError = null
                                },
                                border = BorderStroke(1.dp, DonHudBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Batal", color = DonHudSlate, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    val normalizedAmount = amountInput
                                        .trim()
                                        .replace(",", ".")
                                        .toDoubleOrNull()
                                    if (normalizedAmount == null || normalizedAmount <= 0.0) {
                                        formError = "Masukkan nominal/jumlah angka yang valid (> 0)."
                                        return@Button
                                    }
                                    scope.launch {
                                        val res = manager.registerDonation(
                                            donorName = donorNameInput,
                                            donorOrg = donorOrgInput,
                                            type = typeInput,
                                            amountOrQty = normalizedAmount,
                                            unit = unitInput,
                                            receivedByNip = effectiveNip,
                                            receivedByRole = effectiveRole,
                                            targetIncidentId = targetIncidentInput,
                                            notes = notesInput
                                        )
                                        res.onSuccess { saved ->
                                            selectedIncidentFilter = "SEMUA"
                                            donorNameInput = ""
                                            donorOrgInput = ""
                                            amountInput = ""
                                            notesInput = ""
                                            formError = null
                                            showAddForm = false
                                            Toast.makeText(
                                                context,
                                                "Donasi tersimpan (${saved.receiptNo}) dengan status PENDING_RELAY.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                            DonationSyncManager.syncPendingToFirestore(context)
                                        }.onFailure { err ->
                                            formError = err.message ?: "Gagal menyimpan donasi."
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DonHudGreen),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_submit_donation")
                            ) {
                                Text(
                                    text = "Simpan & Terbitkan Kwitansi",
                                    color = DonHudVoid,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // INCIDENT SUMMARY CARDS (2x2 GRID — CLEAN LAYOUT, NO SQUEEZED TEXT)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DonationSummaryMetricCard(
                        label = "TOTAL ENTRI (${summary.incidentId})",
                        value = "${summary.totalDonations} Donasi",
                        subtext = "${summary.distinctOrgCount} Donatur/Mitra",
                        accent = DonHudCyan,
                        modifier = Modifier.weight(1f)
                    )
                    DonationSummaryMetricCard(
                        label = "DANA TUNAI (UANG)",
                        value = DonationManager.formatCurrencyOrQty(
                            DonationType.UANG,
                            summary.totalCashIdr,
                            "IDR"
                        ),
                        subtext = "Akumulasi IDR",
                        accent = DonHudGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val goodsText = if (summary.totalGoodsQty % 1.0 == 0.0) {
                        "${summary.totalGoodsQty.toLong()} Brg"
                    } else {
                        String.format("%.1f Brg", summary.totalGoodsQty)
                    }
                    val serviceText = if (summary.totalServiceQty % 1.0 == 0.0) {
                        "${summary.totalServiceQty.toLong()} Jasa"
                    } else {
                        String.format("%.1f Jasa", summary.totalServiceQty)
                    }
                    DonationSummaryMetricCard(
                        label = "LOGISTIK & JASA",
                        value = "$goodsText • $serviceText",
                        subtext = "${summary.unitBreakdown.size} variasi satuan",
                        accent = DonHudAmber,
                        modifier = Modifier.weight(1f)
                    )
                    DonationSummaryMetricCard(
                        label = "STATUS SINKRON",
                        value = "${summary.sentCloudCount} Cloud",
                        subtext = "${summary.pendingRelayCount} Pending Relay",
                        accent = if (summary.pendingRelayCount > 0) DonHudAmber else DonHudGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // INCIDENT FILTER CHIPS
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = "Filter Insiden",
                        tint = DonHudCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "FILTER INSIDEN (${availableIncidentOptions.size - 1} Terdaftar)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = DonHudSlate
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableIncidentOptions.forEach { incidentOption ->
                        val selected = selectedIncidentFilter == incidentOption
                        FilterChip(
                            selected = selected,
                            onClick = { selectedIncidentFilter = incidentOption },
                            label = {
                                Text(
                                    text = if (incidentOption == "SEMUA") "Semua Insiden" else incidentOption,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = DonHudCard,
                                selectedContainerColor = DonHudCyan.copy(alpha = 0.22f),
                                labelColor = DonHudSlate,
                                selectedLabelColor = DonHudCyan
                            ),
                            border = BorderStroke(1.dp, if (selected) DonHudCyan else DonHudBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("chip_filter_incident_$incidentOption")
                        )
                    }
                }
            }
        }

        // LIST HEADER
        item {
            Text(
                text = "DAFTAR DONASI & TANDA TERIMA (${filteredDonations.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = DonHudSlate
            )
        }

        if (filteredDonations.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DonHudSurface,
                    border = BorderStroke(1.dp, DonHudBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("donation_empty_state")
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Belum Ada Donasi",
                            tint = DonHudSlate,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "Belum ada donasi untuk filter ini",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Tekan 'Tambah Donasi' untuk mencatat bantuan dana/barang/jasa dan menerbitkan kwitansi PDF.",
                            fontSize = 11.5.sp,
                            color = DonHudSlate
                        )
                    }
                }
            }
        } else {
            items(filteredDonations, key = { it.donationId }) { item ->
                DonationEntityCard(
                    item = item,
                    officerName = effectiveName,
                    onPrintOrShareReceipt = {
                        val pdfResult = DonationManager.generateReceiptPdfFile(
                            context = context,
                            donation = item,
                            officerName = effectiveName
                        )
                        pdfResult.onSuccess { pdfFile ->
                            runCatching {
                                val intent = DonationManager.createShareReceiptIntent(
                                    context = context,
                                    pdfFile = pdfFile,
                                    donation = item,
                                    officerName = effectiveName
                                )
                                context.startActivity(intent)
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    "PDF Tanda Terima disimpan: ${pdfFile.name}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }.onFailure { err ->
                            Toast.makeText(
                                context,
                                "Gagal membuat PDF tanda terima: ${err.message}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun DonationSummaryMetricCard(
    label: String,
    value: String,
    subtext: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = DonHudCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                fontSize = 10.sp,
                color = DonHudSlate,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DonationEntityCard(
    item: DonationEntity,
    officerName: String,
    onPrintOrShareReceipt: () -> Unit
) {
    val isSynced = item.syncStatus == DonationSyncStatus.SENT_CLOUD
    val syncColor = if (isSynced) DonHudGreen else DonHudAmber

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = DonHudSurface,
        border = BorderStroke(1.dp, DonHudCyan.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_donation_${item.donationId}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = DonHudCyan.copy(alpha = 0.16f),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = item.receiptNo,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = DonHudCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = syncColor.copy(alpha = 0.15f),
                    border = BorderStroke(0.8.dp, syncColor.copy(alpha = 0.6f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = if (isSynced) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                            contentDescription = item.syncStatus,
                            tint = syncColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = item.syncStatus,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace,
                            color = syncColor,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Text(
                text = "${item.donorName} • ${item.donorOrg}",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = DonationManager.formatCurrencyOrQty(item.type, item.amountOrQty, item.unit),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = DonHudGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = DonHudCard
                ) {
                    Text(
                        text = item.type,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = DonHudAmber,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = "Insiden: ${item.targetIncidentId} • Diterima: ${DonationManager.formatWibDateTime(item.receivedAt)}",
                fontSize = 11.sp,
                color = DonHudSlate
            )
            Text(
                text = "Penerima NIP: ${item.receivedByNip}${if (officerName.isNotBlank()) " ($officerName)" else ""}",
                fontSize = 11.sp,
                color = DonHudSlate
            )

            if (item.notes.isNotBlank()) {
                Text(
                    text = "Catatan: ${item.notes}",
                    fontSize = 11.sp,
                    color = Color(0xFFCBD5E1)
                )
            }

            HorizontalDivider(color = DonHudBorder)

            Button(
                onClick = onPrintOrShareReceipt,
                colors = ButtonDefaults.buttonColors(containerColor = DonHudCyan),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_print_receipt_${item.donationId}")
            ) {
                Icon(
                    imageVector = Icons.Default.PictureAsPdf,
                    contentDescription = "Cetak Tanda Terima PDF",
                    tint = DonHudVoid,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Cetak Kwitansi & TTE (PDF/Share)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = DonHudVoid
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = null,
                    tint = DonHudVoid,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun donationFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedLabelColor = DonHudCyan,
    unfocusedLabelColor = DonHudSlate,
    focusedBorderColor = DonHudCyan,
    unfocusedBorderColor = DonHudBorder,
    cursorColor = DonHudCyan
)
