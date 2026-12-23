package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.api.EOfficeUploadedFile
import com.example.data.api.FirebaseStorageEOfficeUploader
import com.example.model.ArchiveClassification
import com.example.model.EOfficeMailRecord
import com.example.model.EOfficeMailStatus
import com.example.model.EOfficeMailType
import com.example.model.EOfficeOfficerOption
import com.example.model.OfficialDocumentNumbering
import com.example.model.SignatureRequestRecord
import com.example.util.QrCodeGenerator
import com.example.util.TrcAssignmentPdfGenerator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddIncomingMailDialog(
    isUploading: Boolean,
    isSubmitting: Boolean,
    uploadedFile: EOfficeUploadedFile?,
    onPickAttachment: (Uri) -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (nomorSurat: String, tanggal: String, pengirim: String, perihal: String) -> Unit
) {
    var nomorSurat by remember { mutableStateOf("") }
    var tanggal by remember { mutableStateOf(EOfficeMailRecord.todayIsoDate()) }
    var pengirim by remember { mutableStateOf("") }
    var perihal by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onPickAttachment) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onPickAttachment) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Tambah Surat Masuk", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFEF3C7),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Status default: Baru • Scan PDF/Foto dikompresi otomatis (maks. 5 MB) untuk hemat kuota arsip",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF92400E),
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                OutlinedTextField(
                    value = nomorSurat,
                    onValueChange = { nomorSurat = it },
                    label = { Text("Nomor Surat *", fontSize = 12.sp) },
                    placeholder = { Text("Cth: 005/112/SETDA/2026", fontSize = 11.5.sp) },
                    singleLine = true,
                    keyboardOptions = formDoneKeyboardOptions(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_incoming_nomor")
                )

                OutlinedTextField(
                    value = tanggal,
                    onValueChange = { tanggal = it },
                    label = { Text("Tanggal Surat *", fontSize = 12.sp) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Default.CalendarToday, contentDescription = "Pilih Tanggal")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_incoming_tanggal")
                )

                OutlinedTextField(
                    value = pengirim,
                    onValueChange = { pengirim = it },
                    label = { Text("Asal / Pengirim *", fontSize = 12.sp) },
                    placeholder = { Text("Cth: BNPB / Sekretariat Daerah Kab. Mukomuko", fontSize = 11.5.sp) },
                    singleLine = true,
                    keyboardOptions = formDoneKeyboardOptions(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_incoming_pengirim")
                )

                OutlinedTextField(
                    value = perihal,
                    onValueChange = { perihal = it },
                    label = { Text("Perihal *", fontSize = 12.sp) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_incoming_perihal")
                )

                EOfficeAttachmentPickerSection(
                    title = "Upload Scan PDF atau Foto Surat *",
                    isUploading = isUploading,
                    uploadedFile = uploadedFile,
                    onPickPdfOrFile = { openDocLauncher.launch(arrayOf("application/pdf", "image/*")) },
                    onPickPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(nomorSurat, tanggal, pengirim, perihal) },
                enabled = !isUploading && !isSubmitting &&
                    nomorSurat.isNotBlank() && pengirim.isNotBlank() &&
                    perihal.isNotBlank() && uploadedFile != null,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_submit_incoming_mail")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Simpan Surat Masuk", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isSubmitting && !isUploading) {
                Text("Batal", fontSize = 12.sp)
            }
        }
    )

    if (showDatePicker) {
        val dateState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { millis ->
                            tanggal = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddOutgoingMailDialog(
    suggestedAutoNumber: String,
    canRequestTte: Boolean = false,
    isUploading: Boolean,
    isSubmitting: Boolean,
    uploadedFile: EOfficeUploadedFile?,
    onPickAttachment: (Uri) -> Unit,
    onGenerateDraftPdf: (
        nomorSurat: String,
        tanggal: String,
        tujuan: String,
        perihal: String,
        ringkasanIsi: String,
        pejabatNama: String,
        pejabatJabatan: String,
        pejabatNip: String
    ) -> Unit,
    onDismiss: () -> Unit,
    onSuggestAutoNumber: (ArchiveClassification, String) -> String = { cls, dateIso ->
        OfficialDocumentNumbering.buildOutgoingMailNumber(
            existingCount = 0,
            classification = cls,
            nowMillis = OfficialDocumentNumbering.parseIsoDateOrFallback(dateIso)
        )
    },
    onSubmit: (
        nomorSurat: String,
        isAuto: Boolean,
        tanggal: String,
        tujuan: String,
        perihal: String,
        status: String,
        pejabatNama: String,
        pejabatJabatan: String,
        pejabatNip: String,
        ringkasanIsi: String,
        autoSubmitTte: Boolean,
        selectedOfficer: EOfficeOfficerOption?
    ) -> Unit
) {
    val context = LocalContext.current
    val (defaultKalaksaName, defaultKalaksaNip) = remember(context) {
        TrcAssignmentPdfGenerator.resolveKalaksaIdentity(context)
    }

    val eOfficeRepo = remember { com.example.data.repository.EOfficeRepository.getInstance(context) }
    val officerOptions by eOfficeRepo.officers.collectAsStateWithLifecycle()
    val authorizedSignatories = remember(officerOptions, defaultKalaksaName, defaultKalaksaNip) {
        val filtered = officerOptions.filter { com.example.security.UserRole.canSignTte(it.role) }
        if (filtered.isNotEmpty()) {
            filtered
        } else {
            listOf(
                EOfficeOfficerOption(
                    id = "SIG_KALAKSA",
                    nip = defaultKalaksaNip.ifBlank { "197906072006041011" },
                    fullName = defaultKalaksaName.ifBlank { "RURI IRWANDI, ST, MT" },
                    role = "Pengawas",
                    unit = "Kepala Pelaksana BPBD Kab. Mukomuko"
                ),
                EOfficeOfficerOption(
                    id = "SIG_MANAJER",
                    nip = "197401282006041006",
                    fullName = "HITATUN ARAZAK",
                    role = "Manajer Pusdalops-PB",
                    unit = "Pusdalops-PB BPBD Kab. Mukomuko"
                ),
                EOfficeOfficerOption(
                    id = "SIG_KOORD",
                    nip = "197903122006041007",
                    fullName = "AAN FITRADINATA, SE",
                    role = "Koord. Administrasi",
                    unit = "Sekretariat BPBD Kab. Mukomuko"
                )
            )
        }
    }

    var useAutoNumber by remember { mutableStateOf(true) }
    var selectedClassification by remember { mutableStateOf(ArchiveClassification.KEBENCANAAN_UMUM) }
    var isManualClassificationPinned by remember { mutableStateOf(false) }
    var tanggal by remember { mutableStateOf(EOfficeMailRecord.todayIsoDate()) }
    var nomorSurat by remember(suggestedAutoNumber) { mutableStateOf(suggestedAutoNumber) }
    var tujuan by remember { mutableStateOf("") }
    var perihal by remember { mutableStateOf("") }
    var ringkasanIsi by remember { mutableStateOf("") }
    var pejabatNama by remember { mutableStateOf(defaultKalaksaName) }
    var pejabatJabatan by remember { mutableStateOf("Kepala Pelaksana BPBD Kabupaten Mukomuko") }
    var pejabatNip by remember { mutableStateOf(defaultKalaksaNip) }
    var selectedOfficerOption by remember(authorizedSignatories) {
        mutableStateOf(authorizedSignatories.firstOrNull())
    }
    var signatoryDropdownExpanded by remember { mutableStateOf(false) }
    var autoSubmitTte by remember(canRequestTte) { mutableStateOf(canRequestTte) }
    var selectedStatus by remember { mutableStateOf(EOfficeMailStatus.BARU) }
    var showDatePicker by remember { mutableStateOf(false) }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onPickAttachment) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onPickAttachment) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Tambah Surat Keluar", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canRequestTte) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFECFDF5),
                        border = BorderStroke(1.dp, Color(0xFF10B981)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Draw,
                                contentDescription = null,
                                tint = Color(0xFF047857),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Alur 1-Klik: Draf PDF dibuat otomatis & pengajuan TTE langsung terkirim ke Kotak Masuk Pejabat saat Anda menekan tombol Simpan & Ajukan TTE.",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF065F46),
                                lineHeight = 14.sp
                            )
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Tertib Administrasi Pusdalops: Pengajuan QR TTE hanya dapat dilakukan oleh akun Operator. Anda tetap dapat membuat & menyimpan Draf Surat Keluar.",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF78350F),
                                lineHeight = 14.sp
                            )
                        }
                    }
                }

                Text("Mode Penomoran Surat (Permendagri 1/2023 & 83/2022):", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = useAutoNumber,
                        onClick = {
                            useAutoNumber = true
                            nomorSurat = onSuggestAutoNumber(selectedClassification, tanggal)
                        },
                        label = { Text("Nomor Otomatis", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                    )
                    FilterChip(
                        selected = !useAutoNumber,
                        onClick = {
                            useAutoNumber = false
                            if (nomorSurat == suggestedAutoNumber || nomorSurat == onSuggestAutoNumber(selectedClassification, tanggal)) {
                                nomorSurat = ""
                            }
                        },
                        label = { Text("Input Manual", fontSize = 11.sp, maxLines = 1, softWrap = false) }
                    )
                }

                if (useAutoNumber) {
                    Text(
                        text = "Klasifikasi Arsip Resmi (otomatis menyesuaikan Perihal):",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF475569)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ArchiveClassification.OUTGOING_MAIL_OPTIONS.forEach { cls ->
                            FilterChip(
                                selected = selectedClassification == cls,
                                onClick = {
                                    isManualClassificationPinned = true
                                    selectedClassification = cls
                                    nomorSurat = onSuggestAutoNumber(cls, tanggal)
                                },
                                label = {
                                    Text(cls.shortLabel, fontSize = 10.5.sp, maxLines = 1, softWrap = false)
                                }
                            )
                        }
                    }
                    Text(
                        text = "${selectedClassification.code}: ${selectedClassification.description}",
                        fontSize = 10.sp,
                        color = Color(0xFF0369A1),
                        lineHeight = 13.sp
                    )
                }

                OutlinedTextField(
                    value = nomorSurat,
                    onValueChange = { if (!useAutoNumber) nomorSurat = it },
                    readOnly = useAutoNumber,
                    label = { Text("Nomor Surat *", fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = formDoneKeyboardOptions(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_outgoing_nomor")
                )

                OutlinedTextField(
                    value = tanggal,
                    onValueChange = { newDate ->
                        tanggal = newDate
                        if (useAutoNumber) {
                            nomorSurat = onSuggestAutoNumber(selectedClassification, newDate)
                        }
                    },
                    label = { Text("Tanggal Surat *", fontSize = 12.sp) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Default.CalendarToday, contentDescription = "Pilih Tanggal")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_outgoing_tanggal")
                )

                OutlinedTextField(
                    value = tujuan,
                    onValueChange = { tujuan = it },
                    label = { Text("Tujuan Surat *", fontSize = 12.sp) },
                    placeholder = { Text("Cth: Bupati Mukomuko / Camat se-Kab. Mukomuko", fontSize = 11.5.sp) },
                    singleLine = true,
                    keyboardOptions = formDoneKeyboardOptions(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_outgoing_tujuan")
                )

                OutlinedTextField(
                    value = perihal,
                    onValueChange = { newPerihal ->
                        perihal = newPerihal
                        if (useAutoNumber && !isManualClassificationPinned) {
                            val detected = OfficialDocumentNumbering.suggestClassificationForPerihal(newPerihal)
                            if (detected != selectedClassification) {
                                selectedClassification = detected
                                nomorSurat = onSuggestAutoNumber(detected, tanggal)
                            }
                        }
                    },
                    label = { Text("Perihal *", fontSize = 12.sp) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_outgoing_perihal")
                )

                ExposedDropdownMenuBox(
                    expanded = signatoryDropdownExpanded,
                    onExpandedChange = { signatoryDropdownExpanded = !signatoryDropdownExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = "${pejabatNama.ifBlank { "Pilih Pejabat Penandatangan" }} (NIP. ${pejabatNip.ifBlank { "-" }})",
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Pilih Akun Pejabat Penandatangan TTE", fontSize = 11.5.sp) },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = signatoryDropdownExpanded)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .testTag("dropdown_outgoing_signatory")
                    )
                    ExposedDropdownMenu(
                        expanded = signatoryDropdownExpanded,
                        onDismissRequest = { signatoryDropdownExpanded = false }
                    ) {
                        authorizedSignatories.forEach { officer ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(officer.fullName, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text("${officer.role} • NIP. ${officer.nip}", fontSize = 10.sp)
                                    }
                                },
                                onClick = {
                                    selectedOfficerOption = officer
                                    pejabatNama = officer.fullName
                                    pejabatNip = officer.nip
                                    pejabatJabatan = com.example.data.local.OfficialAsnBpbdPersonnel.resolveOfficialNaskahJabatan(
                                        rawRole = officer.role,
                                        rawNip = officer.nip,
                                        rawName = officer.fullName,
                                        uppercase = false
                                    )
                                    signatoryDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = pejabatNama,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Blok Pejabat Penandatangan (Untuk Draf PDF)", fontSize = 11.5.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_outgoing_pejabat_nama")
                )

                OutlinedTextField(
                    value = pejabatJabatan,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Jabatan Pejabat (Otomatis Sesuai Kewenangan ASN)", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_outgoing_pejabat_jabatan")
                )

                OutlinedTextField(
                    value = ringkasanIsi,
                    onValueChange = { ringkasanIsi = it },
                    label = { Text("Isi Pokok Surat (Opsional untuk Draf PDF)", fontSize = 11.5.sp) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = if (canRequestTte) "Status & Pengajuan TTE Otomatis:" else "Status Surat Keluar:",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canRequestTte) {
                        FilterChip(
                            selected = autoSubmitTte && selectedStatus == EOfficeMailStatus.BARU,
                            onClick = {
                                selectedStatus = EOfficeMailStatus.BARU
                                autoSubmitTte = true
                            },
                            label = {
                                Text(
                                    text = "Simpan & Langsung Ajukan TTE (1-Klik)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                    FilterChip(
                        selected = (!canRequestTte || !autoSubmitTte) && selectedStatus == EOfficeMailStatus.BARU,
                        onClick = {
                            selectedStatus = EOfficeMailStatus.BARU
                            autoSubmitTte = false
                        },
                        label = {
                            Text(
                                text = "Simpan Draf Saja",
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                    FilterChip(
                        selected = selectedStatus == EOfficeMailStatus.SELESAI,
                        onClick = {
                            selectedStatus = EOfficeMailStatus.SELESAI
                            autoSubmitTte = false
                        },
                        label = {
                            Text(
                                text = "Selesai (Sudah TTD)",
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }

                Button(
                    onClick = {
                        onGenerateDraftPdf(
                            nomorSurat,
                            tanggal,
                            tujuan,
                            perihal,
                            ringkasanIsi,
                            pejabatNama,
                            pejabatJabatan,
                            pejabatNip
                        )
                    },
                    enabled = !isUploading && !isSubmitting &&
                        nomorSurat.isNotBlank() && tujuan.isNotBlank() && perihal.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0369A1)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_generate_outgoing_draft_pdf")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pratinjau / Unggah Draf PDF Manual (Opsional)",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }

                EOfficeAttachmentPickerSection(
                    title = "Atau Upload File Scan Surat (Opsional bila memakai Draf Otomatis)",
                    isUploading = isUploading,
                    uploadedFile = uploadedFile,
                    onPickPdfOrFile = { openDocLauncher.launch(arrayOf("application/pdf", "image/*")) },
                    onPickPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )
            }
        },
        confirmButton = {
            val effectiveAutoSubmitTte = canRequestTte && autoSubmitTte && selectedStatus == EOfficeMailStatus.BARU
            Button(
                onClick = {
                    onSubmit(
                        nomorSurat,
                        useAutoNumber,
                        tanggal,
                        tujuan,
                        perihal,
                        selectedStatus,
                        pejabatNama,
                        pejabatJabatan,
                        pejabatNip,
                        ringkasanIsi,
                        effectiveAutoSubmitTte,
                        selectedOfficerOption
                    )
                },
                enabled = !isUploading && !isSubmitting &&
                    nomorSurat.isNotBlank() && tujuan.isNotBlank() &&
                    perihal.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (effectiveAutoSubmitTte) {
                        Color(0xFF15803D)
                    } else {
                        Color(0xFF1E40AF)
                    }
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_submit_outgoing_mail")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (effectiveAutoSubmitTte) {
                        "Simpan & Ajukan TTE"
                    } else {
                        "Simpan Surat Keluar"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isSubmitting && !isUploading) {
                Text("Batal", fontSize = 12.sp)
            }
        }
    )

    if (showDatePicker) {
        val dateState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { millis ->
                            val newDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
                            tanggal = newDate
                            if (useAutoNumber) {
                                nomorSurat = onSuggestAutoNumber(selectedClassification, newDate)
                            }
                        }
                        showDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }
}

@Composable
private fun EOfficeAttachmentPickerSection(
    title: String,
    isUploading: Boolean,
    uploadedFile: EOfficeUploadedFile?,
    onPickPdfOrFile: () -> Unit,
    onPickPhoto: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (uploadedFile != null) Color(0xFFECFDF5) else Color(0xFFF1F5F9),
        border = BorderStroke(
            1.dp,
            if (uploadedFile != null) Color(0xFF10B981) else Color(0xFFCBD5E1)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A)
            )
            Text(
                text = "Batas arsip maks. 5 MB • Otomatis dikompresi agar hemat kuota Firebase Storage",
                fontSize = 10.sp,
                color = Color(0xFF475569),
                lineHeight = 13.5.sp
            )

            if (isUploading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Mengompresi & mengunggah ke Firebase Storage...",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0369A1)
                    )
                }
            } else if (uploadedFile != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Terunggah: ${uploadedFile.fileName} (${FirebaseStorageEOfficeUploader.formatFileSizeLabel(uploadedFile.sizeBytes)})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF065F46),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPickPdfOrFile,
                    enabled = !isUploading,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_pick_pdf_attachment")
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("File / PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onPickPhoto,
                    enabled = !isUploading,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_pick_photo_attachment")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Foto Surat", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun MailDetailDialog(
    mail: EOfficeMailRecord,
    canIssueDisposition: Boolean,
    canCompleteMail: Boolean,
    canRequestTte: Boolean,
    canRevokeDocument: Boolean = false,
    latestTteRequest: SignatureRequestRecord? = null,
    onOpenAttachment: () -> Unit,
    onRequestTte: () -> Unit,
    onVerifyTte: (String) -> Unit,
    onRevokeDocument: () -> Unit = {},
    onDownloadOutgoingPdf: (EOfficeMailRecord) -> Unit,
    onPrintOutgoingPdf: (EOfficeMailRecord) -> Unit,
    onGiveDisposition: () -> Unit,
    onMarkCompleted: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = mail.mailType.label,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                EOfficeStatusBadge(status = mail.status)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailRow("Nomor Surat", mail.nomorSurat)
                DetailRow("Tanggal Surat", mail.tanggal)
                DetailRow(if (mail.mailType == EOfficeMailType.INCOMING) "Asal / Pengirim" else "Tujuan", mail.pengirimTujuan)
                DetailRow("Perihal", mail.perihal)
                DetailRow("Diarsipkan Oleh", mail.createdBy)
                DetailRow("Waktu Input", formatEOfficeTimestamp(mail.createdAtMillis))

                if (mail.mailType == EOfficeMailType.OUTGOING) {
                    val effectiveRevoked = mail.isTteRevoked || (latestTteRequest?.isRevoked == true)
                    val effectiveApproved = !effectiveRevoked && (mail.isTteApproved || (latestTteRequest?.isApproved == true))
                    val effectivePending = !effectiveRevoked && !effectiveApproved && (mail.isTtePending || (latestTteRequest?.isPending == true))
                    val effectiveRejected = !effectiveRevoked && !effectiveApproved && !effectivePending && (mail.isTteRejected || (latestTteRequest?.isRejected == true))

                    if (effectiveRevoked) {
                        val effectiveDocId = mail.tteDocId.ifBlank { latestTteRequest?.docId.orEmpty() }
                        val effectiveUrl = mail.tteVerifyUrl.ifBlank {
                            if (effectiveDocId.isNotBlank()) QrCodeGenerator.buildVerifyUrl(effectiveDocId) else ""
                        }
                        val revokeReason = latestTteRequest?.revokedReason?.ifBlank { mail.tteRejectionReason }
                            ?: mail.tteRejectionReason
                        val revokedBy = latestTteRequest?.revokedBy.orEmpty()
                        Surface(
                            color = Color(0xFFFEF2F2),
                            border = BorderStroke(1.5.dp, Color(0xFFDC2626)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_outgoing_tte_revoked")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Cancel, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "DOKUMEN TELAH DIBATALKAN (REVOKED)",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF991B1B)
                                    )
                                }
                                if (revokeReason.isNotBlank()) {
                                    Text(
                                        text = "Alasan Pembatalan: $revokeReason",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF7F1D1D)
                                    )
                                }
                                if (revokedBy.isNotBlank()) {
                                    Text(
                                        text = "Dibatalkan oleh: $revokedBy",
                                        fontSize = 10.sp,
                                        color = Color(0xFF991B1B)
                                    )
                                }
                                Text(
                                    text = "Pemindaian QR publik otomatis menampilkan tanda silang merah \"DOKUMEN TELAH DIBATALKAN\".",
                                    fontSize = 10.sp,
                                    color = Color(0xFF7F1D1D)
                                )
                                if (effectiveUrl.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { onVerifyTte(effectiveUrl) },
                                        border = BorderStroke(1.dp, Color(0xFFDC2626)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_verify_revoked_outgoing_tte")
                                    ) {
                                        Icon(Icons.Default.QrCode2, contentDescription = null, tint = Color(0xFFB91C1C), modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Cek Status Verifikasi Publik (REVOKED)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFB91C1C)
                                        )
                                    }
                                }
                            }
                        }
                    } else if (effectiveApproved && mail.tteDocId.isNotBlank()) {
                        val effectiveDocId = mail.tteDocId
                        val effectiveUrl = mail.tteVerifyUrl.ifBlank { QrCodeGenerator.buildVerifyUrl(effectiveDocId) }
                        val qrBmp = remember(effectiveUrl) {
                            runCatching { QrCodeGenerator.generateBitmap(effectiveUrl, sizePx = 220) }.getOrNull()
                        }
                        Surface(
                            color = Color(0xFFECFDF5),
                            border = BorderStroke(1.dp, Color(0xFF10B981)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Color(0xFF065F46), modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("TTE Internal BPBD Kab. Mukomuko • Sah", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF065F46))
                                }
                                if (qrBmp != null) {
                                    Image(
                                        bitmap = qrBmp.asImageBitmap(),
                                        contentDescription = "QR Code TTE Surat Keluar",
                                        modifier = Modifier.size(110.dp)
                                    )
                                }
                                Text(
                                    text = "Scan publik (tanpa login) untuk verifikasi keaslian • Non-BSrE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF047857)
                                )
                                Text(
                                    text = "ID: $effectiveDocId",
                                    fontSize = 9.5.sp,
                                    color = Color(0xFF334155),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Button(
                                        onClick = { onVerifyTte(effectiveUrl) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_verify_outgoing_tte")
                                    ) {
                                        Icon(Icons.Default.QrCode2, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Verifikasi Keaslian TTE",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { onDownloadOutgoingPdf(mail) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_download_outgoing_tte_pdf")
                                        ) {
                                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Simpan PDF",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onPrintOutgoingPdf(mail) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_print_outgoing_tte_pdf")
                                        ) {
                                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Cetak PDF",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (canRevokeDocument) {
                                        OutlinedButton(
                                            onClick = onRevokeDocument,
                                            border = BorderStroke(1.2.dp, Color(0xFFDC2626)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_revoke_outgoing_tte")
                                        ) {
                                            Icon(Icons.Default.Cancel, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Batalkan Dokumen (Revoke)",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFFDC2626),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (effectivePending) {
                        val targetName = latestTteRequest?.targetSignatoryName?.ifBlank { mail.tteTargetSignatoryName }
                            ?: mail.tteTargetSignatoryName.ifBlank { "Pejabat Berwenang" }
                        val targetNip = latestTteRequest?.targetSignatory?.ifBlank { mail.tteTargetSignatory }
                            ?: mail.tteTargetSignatory
                        Surface(
                            color = Color(0xFFFEF3C7),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("badge_tte_waiting_approval")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.HourglassTop, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Status TTE: Menunggu Persetujuan",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF92400E)
                                    )
                                }
                                Text(
                                    text = "Pejabat Tujuan: $targetName" + if (targetNip.isNotBlank()) " (NIP. $targetNip)" else "",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF78350F)
                                )
                                latestTteRequest?.let { pendingReq ->
                                    val overdue = pendingReq.isSlaOverdue()
                                    Text(
                                        text = "${pendingReq.formatRelativeSubmittedTime()} • ${pendingReq.formatSlaStatusLabel()}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (overdue) Color(0xFFB91C1C) else Color(0xFF92400E)
                                    )
                                }
                                Text(
                                    text = "QR Code TTE akan otomatis menempel setelah Pejabat melakukan verifikasi Biometrik/PIN di Kotak Masuk TTE.",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF92400E)
                                )
                            }
                        }
                    } else {
                        if (effectiveRejected) {
                            val reason = latestTteRequest?.rejectionReason?.ifBlank { mail.tteRejectionReason }
                                ?: mail.tteRejectionReason
                            Surface(
                                color = Color(0xFFFEF2F2),
                                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Cancel, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Status TTE: DITOLAK Pejabat", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF991B1B))
                                    }
                                    if (reason.isNotBlank()) {
                                        Text("Catatan Pejabat: $reason", fontSize = 11.sp, color = Color(0xFF7F1D1D))
                                    }
                                }
                            }
                        }
                        if (canRequestTte && mail.hasAttachment) {
                            Button(
                                onClick = onRequestTte,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_request_tte")
                            ) {
                                Icon(Icons.Default.Draw, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (effectiveRejected) "Ajukan Ulang TTE QR Pejabat" else "Ajukan TTE QR Pejabat",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        } else if (!canRequestTte && mail.hasAttachment) {
                            Surface(
                                color = Color(0xFFFFFBEB),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("notice_request_tte_operator_only")
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = Color(0xFFB45309),
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Tertib Administrasi: Tombol pengajuan QR TTE hanya dapat diakses oleh akun Operator Pusdalops.",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF78350F),
                                        lineHeight = 14.5.sp
                                    )
                                }
                            }
                        }
                    }
                }

                if (mail.hasAttachment) {
                    if (!mail.isPdfAttachment && mail.fileUrl.startsWith("https://")) {
                        AsyncImage(
                            model = mail.fileUrl,
                            contentDescription = "Pratinjau Scan Surat",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenAttachment,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_open_mail_attachment")
                    ) {
                        Icon(
                            imageVector = if (mail.isPdfAttachment) Icons.Default.PictureAsPdf else Icons.Default.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (mail.isPdfAttachment) "Buka Scan PDF (${mail.fileName.ifBlank { "Surat" }})"
                            else "Buka Scan Lampiran (${mail.fileName.ifBlank { "Foto" }})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (mail.disposisiInstruksi.isNotBlank()) {
                    Surface(
                        color = Color(0xFFE0F2FE),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Riwayat Disposisi Pimpinan", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0369A1))
                            Text("Penerima: ${mail.disposisiPenerimaNama} (NIP. ${mail.disposisiPenerimaNip})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                            Text("Instruksi: ${mail.disposisiInstruksi}", fontSize = 11.5.sp, color = Color(0xFF1E293B))
                            if (mail.disposisiBy.isNotBlank()) {
                                Text("Oleh: ${mail.disposisiBy} • ${formatEOfficeTimestamp(mail.disposisiAtMillis)}", fontSize = 10.sp, color = Color(0xFF475569))
                            }
                        }
                    }
                }

                if (mail.status == EOfficeMailStatus.SELESAI && mail.selesaiBy.isNotBlank()) {
                    Surface(
                        color = Color(0xFFDCFCE7),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Status Penyelesaian: SELESAI", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF166534))
                            if (mail.selesaiCatatan.isNotBlank()) {
                                Text("Catatan: ${mail.selesaiCatatan}", fontSize = 11.sp, color = Color(0xFF14532D))
                            }
                            Text("Diselesaikan oleh: ${mail.selesaiBy}", fontSize = 10.sp, color = Color(0xFF15803D))
                        }
                    }
                }

                // Tombol Aksi sesuai RBAC
                if (mail.mailType == EOfficeMailType.INCOMING &&
                    canIssueDisposition &&
                    mail.status != EOfficeMailStatus.SELESAI
                ) {
                    Button(
                        onClick = onGiveDisposition,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_give_disposition")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Assignment, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (mail.status == EOfficeMailStatus.DIDISPOSISI) "Ubah Disposisi" else "Beri Disposisi",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }

                val canMarkDoneNow = canCompleteMail && (
                    (mail.mailType == EOfficeMailType.INCOMING && mail.status == EOfficeMailStatus.DIDISPOSISI) ||
                        (mail.mailType == EOfficeMailType.OUTGOING && mail.status == EOfficeMailStatus.BARU)
                    )
                if (canMarkDoneNow) {
                    Button(
                        onClick = onMarkCompleted,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_mark_mail_done")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tandai Selesai", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Tutup", fontSize = 12.sp)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DispositionFormDialog(
    mail: EOfficeMailRecord,
    officers: List<EOfficeOfficerOption>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (recipient: EOfficeOfficerOption, instruksi: String) -> Unit
) {
    var officerFilterQuery by remember { mutableStateOf("") }
    var isDropdownExpanded by remember { mutableStateOf(false) }
    var selectedOfficer by remember(mail.id, officers) {
        mutableStateOf(
            officers.find {
                mail.disposisiPenerimaNip.isNotBlank() &&
                    it.nip.equals(mail.disposisiPenerimaNip, ignoreCase = true)
            } ?: officers.firstOrNull()
        )
    }
    var instruksi by remember(mail.id) { mutableStateOf(mail.disposisiInstruksi) }

    val filteredOfficers = remember(officers, officerFilterQuery) {
        val q = officerFilterQuery.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) officers
        else officers.filter {
            it.fullName.lowercase(Locale.ROOT).contains(q) ||
                it.nip.lowercase(Locale.ROOT).contains(q) ||
                it.role.lowercase(Locale.ROOT).contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Beri Disposisi Surat Masuk", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "No: ${mail.nomorSurat} • ${mail.perihal}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0369A1)
                )

                OutlinedTextField(
                    value = officerFilterQuery,
                    onValueChange = { officerFilterQuery = it },
                    label = { Text("Cari Petugas (Nama / NIP / Jabatan)", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(
                    expanded = isDropdownExpanded,
                    onExpandedChange = { isDropdownExpanded = !isDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedOfficer?.displayLabel ?: "Pilih Penerima Disposisi...",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Penerima Disposisi (Koleksi officers) *", fontSize = 11.5.sp) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("dropdown_disposition_officer")
                    )
                    ExposedDropdownMenu(
                        expanded = isDropdownExpanded,
                        onDismissRequest = { isDropdownExpanded = false }
                    ) {
                        filteredOfficers.forEach { officer ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(officer.fullName, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        Text("${officer.role} • NIP. ${officer.nip}", fontSize = 10.sp, color = Color(0xFF64748B))
                                    }
                                },
                                onClick = {
                                    selectedOfficer = officer
                                    isDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = instruksi,
                    onValueChange = { instruksi = it },
                    label = { Text("Instruksi Disposisi *", fontSize = 12.sp) },
                    placeholder = {
                        Text(
                            "Contoh: Mohon segera ditindaklanjuti, koordinasikan jadwal rapat & laporkan hasilnya.",
                            fontSize = 11.sp
                        )
                    },
                    minLines = 4,
                    maxLines = 6,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_disposition_instruction")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    selectedOfficer?.let { recipient ->
                        onSubmit(recipient, instruksi)
                    }
                },
                enabled = !isSubmitting && selectedOfficer != null && instruksi.isNotBlank(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_save_disposition")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Simpan Disposisi", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Batal", fontSize = 12.sp)
            }
        }
    )
}

@Composable
internal fun CompleteMailDialog(
    mail: EOfficeMailRecord,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (note: String) -> Unit
) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Selesaikan Tindak Lanjut Surat", fontWeight = FontWeight.ExtraBold, fontSize = 15.5.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Nomor: ${mail.nomorSurat}\nPerihal: ${mail.perihal}",
                    fontSize = 11.5.sp,
                    color = Color(0xFF334155)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan Penyelesaian (Opsional)", fontSize = 12.sp) },
                    placeholder = { Text("Contoh: Disposisi telah dilaksanakan, surat balasan sudah dikirim.", fontSize = 11.sp) },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_complete_mail_note")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(note) },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_complete_mail")
            ) {
                Text("Konfirmasi Selesai", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Batal", fontSize = 12.sp)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubmitTteRequestDialog(
    mail: EOfficeMailRecord,
    authorizedSignatories: List<EOfficeOfficerOption>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (targetSignatory: EOfficeOfficerOption) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var isDropdownExpanded by remember { mutableStateOf(false) }
    var selectedSignatory by remember(mail.id, authorizedSignatories) {
        val preselected = authorizedSignatories.find { officer ->
            (mail.tteTargetSignatory.isNotBlank() &&
                com.example.model.SignatureRequestRecord.normalizeNip(officer.nip) ==
                com.example.model.SignatureRequestRecord.normalizeNip(mail.tteTargetSignatory)) ||
                (mail.tteTargetSignatoryName.isNotBlank() &&
                    officer.fullName.equals(mail.tteTargetSignatoryName.trim(), ignoreCase = true))
        }
        mutableStateOf(preselected ?: authorizedSignatories.firstOrNull())
    }

    val filteredSignatories = remember(authorizedSignatories, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) authorizedSignatories
        else authorizedSignatories.filter {
            it.fullName.lowercase(Locale.ROOT).contains(q) ||
                it.nip.lowercase(Locale.ROOT).contains(q) ||
                it.role.lowercase(Locale.ROOT).contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Text("Ajukan TTE ke ASN/Pejabat", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF0FDF4),
                    border = BorderStroke(1.dp, Color(0xFF10B981)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Dokumen: ${mail.nomorSurat}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF065F46)
                        )
                        Text(
                            text = mail.perihal,
                            fontSize = 11.sp,
                            color = Color(0xFF047857)
                        )
                    }
                }

                Text(
                    text = "Pilih Pejabat berwenang (Manajer / Kalak / Pengawas / Sekretaris) dari koleksi officers:",
                    fontSize = 11.sp,
                    color = Color(0xFF334155)
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Cari Pejabat (Nama / NIP / Jabatan)", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                ExposedDropdownMenuBox(
                    expanded = isDropdownExpanded,
                    onExpandedChange = { isDropdownExpanded = !isDropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedSignatory?.displayLabel ?: "Pilih Pejabat Penandatangan...",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("ASN / Pejabat Penandatangan TTE *", fontSize = 11.5.sp) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isDropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                            .testTag("dropdown_tte_signatory")
                    )
                    ExposedDropdownMenu(
                        expanded = isDropdownExpanded,
                        onDismissRequest = { isDropdownExpanded = false }
                    ) {
                        if (filteredSignatories.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Tidak ada Pejabat berwenang TTE yang cocok", fontSize = 11.5.sp) },
                                onClick = { isDropdownExpanded = false }
                            )
                        } else {
                            filteredSignatories.forEach { officer ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(officer.fullName, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text("${officer.role} • NIP. ${officer.nip}", fontSize = 10.sp, color = Color(0xFF64748B))
                                        }
                                    },
                                    onClick = {
                                        selectedSignatory = officer
                                        isDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { selectedSignatory?.let(onSubmit) },
                enabled = !isSubmitting && selectedSignatory != null,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_submit_tte")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Kirim Pengajuan TTE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Batal", fontSize = 12.sp)
            }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
        Text(text = value.ifBlank { "-" }, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0F172A))
    }
}
