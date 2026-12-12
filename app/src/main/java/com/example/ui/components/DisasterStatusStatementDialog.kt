package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.TrcRapidAssessmentState
import com.example.util.DisasterStatusIncidentRow
import com.example.util.DisasterStatusStatementDraft
import com.example.util.DisasterStatusStatementPdfExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Dialog penyusunan & ekspor PDF resmi:
 * **Surat Pernyataan Penetapan Status Keadaan Darurat Bencana — Pemerintah Kabupaten Mukomuko**.
 * Otomatis mengisi rincian kejadian dari Kaji Cepat TRC dan status komando ICS,
 * dengan penandatangan Bupati Mukomuko (CHOIRUL HUDA, kapital tanpa gelar & tanpa NIP).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DisasterStatusStatementDialog(
    commandRecord: IncidentCommandRecord,
    assessment: TrcRapidAssessmentState,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val initialDraft = remember(commandRecord, assessment) {
        DisasterStatusStatementDraft.fromSources(
            commandRecord = commandRecord,
            assessment = assessment
        )
    }

    var letterNumber by remember { mutableStateOf(initialDraft.letterNumber) }
    var headOfRegionName by remember { mutableStateOf(initialDraft.headOfRegionName) }
    var headOfRegionTitle by remember { mutableStateOf(initialDraft.headOfRegionTitle) }
    var statusType by remember { mutableStateOf(initialDraft.statusType) }
    var startDateIso by remember { mutableStateOf(initialDraft.startDateIso) }
    var durationDays by remember { mutableIntStateOf(initialDraft.durationDays) }
    var placeName by remember { mutableStateOf(initialDraft.placeName) }
    var issuedDateText by remember { mutableStateOf(initialDraft.issuedDateText) }
    var incidentRows by remember { mutableStateOf(initialDraft.incidentRows) }
    var showMateraiPlaceholder by remember { mutableStateOf(initialDraft.showMateraiPlaceholder) }
    var showTextPreview by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }

    val activeDraft = remember(
        letterNumber,
        headOfRegionName,
        headOfRegionTitle,
        statusType,
        startDateIso,
        durationDays,
        placeName,
        issuedDateText,
        incidentRows,
        showMateraiPlaceholder
    ) {
        DisasterStatusStatementDraft(
            regionName = DisasterStatusStatementDraft.DEFAULT_REGION_NAME,
            letterNumber = letterNumber.ifBlank { DisasterStatusStatementDraft.defaultOfficialStatementNumber() },
            headOfRegionName = headOfRegionName.ifBlank { IncidentCommandRecord.DEFAULT_BUPATI_IC_NAME },
            headOfRegionTitle = headOfRegionTitle.ifBlank { DisasterStatusStatementDraft.DEFAULT_HEAD_TITLE },
            incidentRows = incidentRows,
            statusType = statusType,
            startDateIso = startDateIso,
            durationDays = durationDays.coerceIn(1, 365),
            placeName = placeName.ifBlank { DisasterStatusStatementDraft.DEFAULT_PLACE_NAME },
            issuedDateText = issuedDateText.ifBlank {
                DisasterStatusStatementDraft.formatIndonesianDate(DisasterStatusStatementDraft.currentIsoDateWib())
            },
            showMateraiPlaceholder = showMateraiPlaceholder
        )
    }

    if (showStartDatePicker) {
        val initialMillis = remember(startDateIso) { parseStatementIsoMillis(startDateIso) }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            startDateIso = formatStatementMillisToIso(millis)
                        }
                        showStartDatePicker = false
                    }
                ) {
                    Text("PILIH TANGGAL", fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color(0xFF38BDF8),
        unfocusedBorderColor = Color(0xFF334155),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color(0xFFE2E8F0),
        focusedLabelColor = Color(0xFF38BDF8),
        unfocusedLabelColor = Color(0xFF94A3B8),
        cursorColor = Color(0xFF38BDF8)
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 600.dp)
                .testTag("dialog_disaster_status_statement")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header Dialog
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_garuda_pancasila),
                            contentDescription = "Lambang Negara Garuda Pancasila Kop Bupati Mukomuko",
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Surat Pernyataan Status Bencana",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Kop Bupati Mukomuko (Garuda Pancasila) • Kaji Cepat TRC",
                                fontSize = 10.5.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_close_status_statement_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup dialog surat pernyataan",
                            tint = Color(0xFFCBD5E1)
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                // Body Form Scrollable
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Nomor Surat + Nomor Baku
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = letterNumber,
                            onValueChange = { letterNumber = it },
                            label = { Text("Nomor Surat Pernyataan") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_statement_letter_number")
                        )
                        OutlinedButton(
                            onClick = {
                                letterNumber = DisasterStatusStatementDraft.defaultOfficialStatementNumber()
                            },
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("btn_statement_auto_number")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Baku", fontSize = 11.sp, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                        }
                    }

                    // Identitas Penanda Tangan (Kepala Daerah)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = headOfRegionName,
                            onValueChange = { headOfRegionName = it },
                            label = { Text("Nama Kepala Daerah") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_statement_signer_name")
                        )
                        OutlinedTextField(
                            value = headOfRegionTitle,
                            onValueChange = { headOfRegionTitle = it },
                            label = { Text("Jabatan") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_statement_signer_title")
                        )
                    }

                    // Pilihan Status Penetapan
                    Text(
                        text = "Status Penetapan Keadaan Bencana:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFCBD5E1)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DisasterStatusStatementDraft.VALID_STATEMENT_STATUSES.forEach { option ->
                            val selected = statusType == option
                            FilterChip(
                                selected = selected,
                                onClick = { statusType = option },
                                label = {
                                    Text(
                                        text = option,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0xFF1E293B),
                                    labelColor = Color(0xFFCBD5E1),
                                    selectedContainerColor = Color(0xFFDC2626),
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.heightIn(min = 42.dp)
                            )
                        }
                    }

                    // Periode Berlaku (Tanggal Mulai & Jumlah Hari)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                .clickable { showStartDatePicker = true }
                        ) {
                            OutlinedTextField(
                                value = startDateIso,
                                onValueChange = { startDateIso = it },
                                label = { Text("Tanggal Mulai (YYYY-MM-DD)") },
                                singleLine = true,
                                trailingIcon = {
                                    IconButton(
                                        onClick = { showStartDatePicker = true },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarMonth,
                                            contentDescription = "Pilih tanggal mulai",
                                            tint = Color(0xFF38BDF8)
                                        )
                                    }
                                },
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_statement_start_date")
                            )
                        }
                        OutlinedTextField(
                            value = durationDays.toString(),
                            onValueChange = { raw ->
                                val num = raw.filter { it.isDigit() }.take(3).toIntOrNull() ?: 1
                                durationDays = num.coerceIn(1, 365)
                            },
                            label = { Text("Durasi (Hari)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(0.7f)
                                .testTag("input_statement_duration_days")
                        )
                    }

                    Text(
                        text = "Berlaku: ${activeDraft.startDateText} s.d. ${activeDraft.endDateText} (${activeDraft.durationDays} hari)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF86EFAC)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = placeName,
                            onValueChange = { placeName = it },
                            label = { Text("Tempat Penetapan") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(0.9f)
                        )
                        OutlinedTextField(
                            value = issuedDateText,
                            onValueChange = { issuedDateText = it },
                            label = { Text("Tanggal Surat") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.weight(1.1f)
                        )
                    }

                    HorizontalDivider(color = Color(0xFF1E293B))

                    // Rincian Kejadian (Tabel Kaji Cepat TRC)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Rincian Kejadian (Hasil Kaji Cepat TRC)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFBBF24)
                        )
                        TextButton(
                            onClick = {
                                incidentRows = incidentRows + DisasterStatusIncidentRow(
                                    waktuKejadian = DisasterStatusStatementDraft.currentTimeLabelWib(),
                                    lokasi = "Kec. ${assessment.district}",
                                    jenisBencana = assessment.disasterType,
                                    dampakSingkat = ""
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = 42.dp)
                                .testTag("btn_statement_add_row")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tambah Baris", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    incidentRows.forEachIndexed { idx, row ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF1E293B),
                            border = BorderStroke(1.dp, Color(0xFF334155)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Kejadian #${idx + 1}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF38BDF8)
                                    )
                                    if (incidentRows.size > 1) {
                                        IconButton(
                                            onClick = {
                                                incidentRows = incidentRows.filterIndexed { i, _ -> i != idx }
                                            },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Hapus baris kejadian",
                                                tint = Color(0xFFFCA5A5),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = row.waktuKejadian,
                                    onValueChange = { v ->
                                        incidentRows = incidentRows.mapIndexed { i, item ->
                                            if (i == idx) item.copy(waktuKejadian = v) else item
                                        }
                                    },
                                    label = { Text("Waktu Kejadian") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = row.lokasi,
                                    onValueChange = { v ->
                                        incidentRows = incidentRows.mapIndexed { i, item ->
                                            if (i == idx) item.copy(lokasi = v) else item
                                        }
                                    },
                                    label = { Text("Lokasi (Kecamatan/Desa)") },
                                    minLines = 1,
                                    maxLines = 2,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = row.jenisBencana,
                                    onValueChange = { v ->
                                        incidentRows = incidentRows.mapIndexed { i, item ->
                                            if (i == idx) item.copy(jenisBencana = v) else item
                                        }
                                    },
                                    label = { Text("Jenis Bencana") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = row.dampakSingkat,
                                    onValueChange = { v ->
                                        incidentRows = incidentRows.mapIndexed { i, item ->
                                            if (i == idx) item.copy(dampakSingkat = v) else item
                                        }
                                    },
                                    label = { Text("Dampak Singkat (Korban/Kerusakan)") },
                                    minLines = 2,
                                    maxLines = 4,
                                    colors = fieldColors,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Toggle penanda (Materai / TTD / Stempel Basah)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Tampilkan Panduan (Materai / TTD / Stempel Basah)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFE2E8F0)
                            )
                            Text(
                                text = "Nonaktifkan bila hendak mencetak surat bersih siap tanda tangan basah.",
                                fontSize = 10.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                        Switch(
                            checked = showMateraiPlaceholder,
                            onCheckedChange = { showMateraiPlaceholder = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF16A34A)
                            )
                        )
                    }

                    // Pratinjau Teks Surat
                    OutlinedButton(
                        onClick = { showTextPreview = !showTextPreview },
                        border = BorderStroke(1.dp, Color(0xFF475569)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                    ) {
                        Text(
                            text = if (showTextPreview) "Sembunyikan Pratinjau Teks Surat" else "Lihat Pratinjau Naskah Lengkap",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFCBD5E1)
                        )
                    }

                    if (showTextPreview) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF090E17),
                            border = BorderStroke(1.dp, Color(0xFF334155)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = activeDraft.buildPlainTextDraft(),
                                fontSize = 10.5.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color(0xFFE2E8F0),
                                lineHeight = 15.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                // Footer Action Buttons
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText(
                                        "Surat Pernyataan Status Bencana",
                                        activeDraft.buildPlainTextDraft()
                                    )
                                )
                                Toast.makeText(
                                    context,
                                    "Draf Surat Pernyataan disalin ke clipboard!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            border = BorderStroke(1.dp, Color(0xFF94A3B8)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_statement_copy_text")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFFE2E8F0))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Salin Teks", fontSize = 11.5.sp, color = Color(0xFFE2E8F0), fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = {
                                DisasterStatusStatementPdfExporter.printStatementPdf(
                                    context = context,
                                    draft = activeDraft
                                )
                            },
                            border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_statement_print_pdf")
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFF38BDF8))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cetak PDF", fontSize = 11.5.sp, color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = {
                            runCatching {
                                DisasterStatusStatementPdfExporter.generateAndShareStatementPdf(
                                    context = context,
                                    draft = activeDraft,
                                    launchShareIntent = true
                                )
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Gagal menerbitkan PDF Surat Pernyataan.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_statement_export_pdf")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "UNDUH / BAGIKAN PDF SURAT PERNYATAAN",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun parseStatementIsoMillis(rawIso: String): Long {
    val clean = rawIso.trim()
    if (clean.isBlank()) return System.currentTimeMillis()
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
            isLenient = false
        }.parse(clean)?.time
    }.getOrNull() ?: System.currentTimeMillis()
}

private fun formatStatementMillisToIso(millis: Long): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(millis))
}
