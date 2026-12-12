package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.IcsOfficerOption
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.IncidentCommandRepository
import com.example.model.ArchiveClassification
import com.example.model.OfficialDocumentNumbering
import com.example.util.SkpdbActivationPdfExporter

private val SkpdbNavy = Color(0xFF0F172A)
private val SkpdbCardBg = Color(0xFF1E293B)
private val SkpdbBorder = Color(0xFF334155)
private val SkpdbEmerald = Color(0xFF16A34A)
private val SkpdbCyan = Color(0xFF38BDF8)
private val SkpdbAmber = Color(0xFFFBBF24)
private val SkpdbCrimson = Color(0xFFBE123C)

/**
 * Panel Khusus Skema SKPDB (Perka BNPB No. 3 Tahun 2016):
 * - Penetapan Pos Komando Utama & Pos Lapangan
 * - Penunjukan Wakil Komandan & 3 Staf Komando (Keselamatan, Humas, Penghubung/LO Lintas Sektor)
 * - Indikator & penandaan otomatis personil berstatus IC/SKPDB dari Direktori Personil
 * - Penerbitan, unduh, & cetak PDF SK Aktivasi SKPDB terstandarisasi Permendagri No. 1/2023 & 83/2022 (`300.2.6`)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkpdbPoskoAndCommandStaffCard(
    commandRecord: IncidentCommandRecord,
    officersDirectory: List<IcsOfficerOption>,
    icsRepo: IncidentCommandRepository,
    officerName: String,
    officerNip: String,
    officerRole: String,
    canEditIcAndSk: Boolean
) {
    val context = LocalContext.current

    var poskoUtamaName by rememberSaveable(commandRecord.poskoUtamaName) {
        mutableStateOf(commandRecord.poskoUtamaName)
    }
    var poskoUtamaLocation by rememberSaveable(commandRecord.poskoUtamaLocation) {
        mutableStateOf(commandRecord.poskoUtamaLocation)
    }
    var poskoLapanganSummary by rememberSaveable(commandRecord.poskoLapanganSummary) {
        mutableStateOf(commandRecord.poskoLapanganSummary)
    }
    var deputyCommander by rememberSaveable(commandRecord.deputyCommander) {
        mutableStateOf(commandRecord.deputyCommander)
    }
    var staffSafety by rememberSaveable(commandRecord.commandStaffSafety) {
        mutableStateOf(commandRecord.commandStaffSafety)
    }
    var staffHumas by rememberSaveable(commandRecord.commandStaffHumas) {
        mutableStateOf(commandRecord.commandStaffHumas)
    }
    var staffLiaison by rememberSaveable(commandRecord.commandStaffLiaison) {
        mutableStateOf(commandRecord.commandStaffLiaison)
    }
    var skSkpdbNumber by rememberSaveable(commandRecord.skSkpdbNumber) {
        mutableStateOf(commandRecord.skSkpdbNumber)
    }
    var skpdbActivatedAt by rememberSaveable(commandRecord.skpdbActivatedAt) {
        mutableStateOf(commandRecord.skpdbActivatedAt)
    }
    var durationDays by rememberSaveable(commandRecord.skSkpdbActiveDurationDays) {
        mutableIntStateOf(commandRecord.skSkpdbActiveDurationDays)
    }

    val flaggedIcOfficers = remember(officersDirectory) {
        officersDirectory.filter { it.isIcAssigned }
    }
    val flaggedSkpdbOfficers = remember(officersDirectory) {
        officersDirectory.filter { it.isSkpdbAssigned }
    }

    val previewRecord = remember(
        commandRecord,
        poskoUtamaName,
        poskoUtamaLocation,
        poskoLapanganSummary,
        deputyCommander,
        staffSafety,
        staffHumas,
        staffLiaison,
        skSkpdbNumber,
        skpdbActivatedAt,
        durationDays
    ) {
        commandRecord.copy(
            poskoUtamaName = poskoUtamaName.trim(),
            poskoUtamaLocation = poskoUtamaLocation.trim(),
            poskoLapanganSummary = poskoLapanganSummary.trim(),
            deputyCommander = deputyCommander.trim(),
            commandStaffSafety = staffSafety.trim(),
            commandStaffHumas = staffHumas.trim(),
            commandStaffLiaison = staffLiaison.trim(),
            skSkpdbNumber = skSkpdbNumber.trim(),
            skpdbActivatedAt = skpdbActivatedAt.trim(),
            skSkpdbActiveDurationDays = durationDays
        )
    }

    val previewValidation = remember(previewRecord, officersDirectory) {
        previewRecord.validateMandatorySkpdbRules(officersDirectory)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SkpdbCardBg),
        border = BorderStroke(1.5.dp, SkpdbEmerald.copy(alpha = 0.78f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_skpdb_posko_command_staff")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Apartment,
                        contentDescription = null,
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "2B. POSKO UTAMA & STAF KOMANDO SKPDB",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF4ADE80),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SkpdbEmerald.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, Color(0xFF4ADE80))
                ) {
                    Text(
                        text = "PERKA 3/2016",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF86EFAC),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.5.dp)
                    )
                }
            }

            // Ringkasan Personil Berstatus Penugasan Khusus IC & SKPDB dari Direktori
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SkpdbNavy,
                border = BorderStroke(1.dp, SkpdbBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_skpdb_flagged_roster_summary")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PERSONIL TERDATA KHUSUS TANGGAP DARURAT:",
                            fontSize = 9.8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SkpdbCyan,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "IC: ${flaggedIcOfficers.size} • SKPDB: ${flaggedSkpdbOfficers.size}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF86EFAC)
                        )
                    }
                    if (flaggedIcOfficers.isEmpty() && flaggedSkpdbOfficers.isEmpty()) {
                        Text(
                            text = "Belum ada ASN ditandai khusus sebagai 'IC' atau 'SKPDB' di Direktori Personil. Bila ditandai di Kelola Personil, namanya otomatis diprioritaskan paling atas dengan badge khusus pada seluruh dropdown SKPDB.",
                            fontSize = 10.sp,
                            color = Color(0xFF94A3B8),
                            lineHeight = 14.sp
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            flaggedIcOfficers.forEach { opt ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SkpdbCrimson.copy(alpha = 0.28f),
                                    border = BorderStroke(1.dp, Color(0xFFFDA4AF))
                                ) {
                                    Text(
                                        text = "🚨 IC: ${opt.fullName}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFECDD3),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            flaggedSkpdbOfficers.forEach { opt ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SkpdbEmerald.copy(alpha = 0.25f),
                                    border = BorderStroke(1.dp, Color(0xFF4ADE80))
                                ) {
                                    Text(
                                        text = "🛡️ SKPDB: ${opt.fullName}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFBBF7D0),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Indikator Kepatuhan Aturan Mutlak SKPDB (Perka BNPB No. 3/2016)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (previewValidation.isCompliant) Color(0xFF052E16) else Color(0xFF450A0A),
                border = BorderStroke(
                    1.2.dp,
                    if (previewValidation.isCompliant) Color(0xFF4ADE80) else Color(0xFFF87171)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("banner_skpdb_mandatory_compliance")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (previewValidation.isCompliant) {
                            "✓ ATURAN MUTLAK SKPDB TERPENUHI (PERKA BNPB 3/2016)"
                        } else {
                            "⛔ ATURAN MUTLAK SKPDB BELUM LENGKAP (${previewValidation.violations.size} SYARAT)"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (previewValidation.isCompliant) Color(0xFF86EFAC) else Color(0xFFFCA5A5)
                    )
                    if (!previewValidation.isCompliant) {
                        previewValidation.violations.take(4).forEach { reason ->
                            Text(
                                text = "• $reason",
                                fontSize = 9.8.sp,
                                color = Color(0xFFFECACA),
                                lineHeight = 13.5.sp
                            )
                        }
                    } else if (previewValidation.hasEmergencyRoleAdvisory) {
                        Text(
                            text = "Catatan Komando: Belum ada ASN ditandai 'IC' atau 'SKPDB' di Direktori Personil. Tetapkan di Kelola Personil bila diperlukan rotasi khusus darurat.",
                            fontSize = 9.8.sp,
                            color = SkpdbAmber,
                            lineHeight = 13.5.sp
                        )
                    } else {
                        Text(
                            text = "Seluruh syarat legalitas IC, Nomor SK, Posko Utama, Staf Komando & 4 Seksi Komando sah untuk aktivasi Tanggap Darurat & penerbitan SK PDF.",
                            fontSize = 9.8.sp,
                            color = Color(0xFFBBF7D0),
                            lineHeight = 13.5.sp
                        )
                    }
                }
            }

            // Penetapan Pos Komando Utama & Pos Lapangan
            OutlinedTextField(
                value = poskoUtamaName,
                onValueChange = { poskoUtamaName = it },
                label = { Text("Nama Pos Komando Utama (Posko Utama SKPDB)") },
                minLines = 1,
                maxLines = 2,
                colors = icsInputColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_skpdb_posko_utama_name")
            )

            OutlinedTextField(
                value = poskoUtamaLocation,
                onValueChange = { poskoUtamaLocation = it },
                label = { Text("Alamat / Lokasi Posko Utama") },
                minLines = 1,
                maxLines = 2,
                colors = icsInputColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_skpdb_posko_utama_location")
            )

            OutlinedTextField(
                value = poskoLapanganSummary,
                onValueChange = { poskoLapanganSummary = it },
                label = { Text("Pos Lapangan & Sektor Kecamatan Terdampak") },
                minLines = 1,
                maxLines = 2,
                colors = icsInputColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_skpdb_posko_lapangan")
            )

            HorizontalDivider(color = SkpdbBorder, thickness = 0.8.dp)

            Text(
                text = "WAKIL KOMANDAN & STAF KOMANDO SKPDB (UNSUR PIMPINAN):",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = SkpdbAmber
            )

            IcsOfficerDropdownField(
                label = "Wakil Komandan (Wadan SKPDB)",
                selectedOfficer = deputyCommander,
                officers = officersDirectory,
                testTag = "dropdown_skpdb_deputy_commander",
                onSelectOfficer = { deputyCommander = it }
            )

            IcsOfficerDropdownField(
                label = "Perwira Keselamatan & Keamanan (Safety Officer)",
                selectedOfficer = staffSafety,
                officers = officersDirectory,
                testTag = "dropdown_skpdb_staff_safety",
                onSelectOfficer = { staffSafety = it }
            )

            IcsOfficerDropdownField(
                label = "Staf Humas & Informasi Publik (PIO)",
                selectedOfficer = staffHumas,
                officers = officersDirectory,
                testTag = "dropdown_skpdb_staff_humas",
                onSelectOfficer = { staffHumas = it }
            )

            IcsOfficerDropdownField(
                label = "Perwira Penghubung / LO Lintas Sektor (TNI/Polri/Basarnas/OPD)",
                selectedOfficer = staffLiaison,
                officers = officersDirectory,
                testTag = "dropdown_skpdb_staff_liaison",
                onSelectOfficer = { staffLiaison = it }
            )

            HorizontalDivider(color = SkpdbBorder, thickness = 0.8.dp)

            // Format & Nomor SK Aktivasi SKPDB
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LEGALITAS SK AKTIVASI SKPDB (KLASIFIKASI 300.2.6):",
                    fontSize = 10.2.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SkpdbCyan,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        if (canEditIcAndSk) {
                            skSkpdbNumber = OfficialDocumentNumbering.formatOfficialNumber(
                                classificationCode = ArchiveClassification.OPERASI_DARURAT.code,
                                sequenceOrTag = "001-SKPDB",
                                unitCode = OfficialDocumentNumbering.UNIT_CODE_BUPATI_MMK
                            )
                        }
                    },
                    enabled = canEditIcAndSk,
                    border = BorderStroke(1.dp, if (canEditIcAndSk) SkpdbCyan.copy(alpha = 0.65f) else SkpdbBorder),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 34.dp)
                        .testTag("btn_skpdb_auto_number")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (canEditIcAndSk) SkpdbCyan else Color(0xFF64748B),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Nomor Baku",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (canEditIcAndSk) SkpdbCyan else Color(0xFF64748B)
                    )
                }
            }

            OutlinedTextField(
                value = skSkpdbNumber,
                onValueChange = { if (canEditIcAndSk) skSkpdbNumber = it },
                enabled = canEditIcAndSk,
                label = { Text("Nomor SK Aktivasi SKPDB (Permendagri 1/2023 & 83/2022)") },
                singleLine = true,
                colors = icsInputColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_skpdb_sk_number")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = skpdbActivatedAt,
                    onValueChange = { if (canEditIcAndSk) skpdbActivatedAt = it },
                    enabled = canEditIcAndSk,
                    label = { Text("Tanggal Aktivasi") },
                    singleLine = true,
                    colors = icsInputColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_skpdb_activated_at")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1.2f)
                ) {
                    listOf(7, 14, 30).forEach { days ->
                        FilterChip(
                            selected = durationDays == days,
                            onClick = { if (canEditIcAndSk) durationDays = days },
                            enabled = canEditIcAndSk,
                            label = {
                                Text(
                                    text = "${days}H",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SkpdbNavy,
                                labelColor = Color(0xFFCBD5E1),
                                selectedContainerColor = SkpdbEmerald,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 38.dp)
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val res = icsRepo.updateSkpdbPoskoAndCommandStaff(
                        poskoUtamaName = poskoUtamaName,
                        poskoUtamaLocation = poskoUtamaLocation,
                        poskoLapanganSummary = poskoLapanganSummary,
                        deputyCommander = deputyCommander,
                        commandStaffSafety = staffSafety,
                        commandStaffHumas = staffHumas,
                        commandStaffLiaison = staffLiaison,
                        skSkpdbNumber = skSkpdbNumber,
                        skpdbActivatedAt = skpdbActivatedAt,
                        skSkpdbActiveDurationDays = durationDays,
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole
                    )
                    res.onSuccess {
                        Toast.makeText(
                            context,
                            "Posko Utama, Staf Komando, & SK Aktivasi SKPDB tersimpan ke Cloud Firestore!",
                            Toast.LENGTH_SHORT
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.message ?: "Gagal menyimpan konfigurasi SKPDB.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SkpdbEmerald),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .testTag("btn_skpdb_save_posko_staff")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (canEditIcAndSk) {
                        "SIMPAN POSKO, STAF KOMANDO & SK SKPDB"
                    } else {
                        "SIMPAN POSKO & STAF KOMANDO SKPDB"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Tombol Cetak / Unduh SK Aktivasi SKPDB (Kop Garuda Pancasila Bupati Mukomuko — Perbup No. 16/2024)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        runCatching {
                            SkpdbActivationPdfExporter.generateAndShareSkpdbPdf(
                                context = context,
                                record = previewRecord,
                                officersDirectory = officersDirectory,
                                launchShareIntent = true
                            )
                        }.onFailure { err ->
                            Toast.makeText(
                                context,
                                err.message ?: "Gagal menerbitkan PDF SK Aktivasi SKPDB.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (previewValidation.isCompliant) Color(0xFF1D4ED8) else Color(0xFF475569)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .heightIn(min = 46.dp)
                        .testTag("btn_skpdb_export_pdf")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SK AKTIVASI SKPDB (PDF)",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = {
                        SkpdbActivationPdfExporter.printSkpdbPdf(
                            context = context,
                            record = previewRecord,
                            officersDirectory = officersDirectory
                        )
                    },
                    border = BorderStroke(
                        1.2.dp,
                        if (previewValidation.isCompliant) SkpdbCyan else SkpdbBorder
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(0.65f)
                        .heightIn(min = 46.dp)
                        .testTag("btn_skpdb_print_pdf")
                ) {
                    Icon(
                        imageVector = Icons.Default.Print,
                        contentDescription = "Cetak SK Aktivasi SKPDB",
                        tint = if (previewValidation.isCompliant) SkpdbCyan else Color(0xFF94A3B8),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Cetak",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (previewValidation.isCompliant) SkpdbCyan else Color(0xFF94A3B8),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Opsi Upload SK Aktivasi SKPDB Resmi dari Sekretariat Daerah (Setda) — PDF atau Foto/Scan
            SkpdbSetdaUploadSection(
                commandRecord = commandRecord,
                skSkpdbNumber = skSkpdbNumber,
                icsRepo = icsRepo,
                officerName = officerName,
                officerNip = officerNip,
                officerRole = officerRole,
                canEditIcAndSk = canEditIcAndSk
            )
        }
    }
}
