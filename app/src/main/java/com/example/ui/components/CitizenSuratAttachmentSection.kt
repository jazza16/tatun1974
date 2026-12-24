package com.example.ui.components

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.api.CitizenSuratStorageHelper
import com.example.model.CitizenDisasterReport
import com.example.model.CitizenReporterTypes
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Blok form "LAMPIRAN SURAT / PROPOSAL (OPSIONAL)" untuk Form Laporan Warga.
 * Mendukung laporan institusional dari Pemdes, Kelurahan, Kecamatan, Komunitas, dan OPD.
 */
@Composable
fun CitizenSuratFormSection(
    jenisPelapor: String,
    onJenisPelaporChange: (String) -> Unit,
    asalInstansi: String,
    onAsalInstansiChange: (String) -> Unit,
    nomorSurat: String,
    onNomorSuratChange: (String) -> Unit,
    tanggalSurat: Long?,
    onTanggalSuratChange: (Long?) -> Unit,
    perihalSurat: String,
    onPerihalSuratChange: (String) -> Unit,
    selectedAttachment: CitizenSuratStorageHelper.LocalSuratAttachment?,
    onAttachmentSelected: (CitizenSuratStorageHelper.LocalSuratAttachment?) -> Unit,
    onValidationError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var dropdownExpanded by remember { mutableStateOf(false) }
    var pendingSuratPhotoPath by remember { mutableStateOf<String?>(null) }

    val dateFormatter = remember {
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID"))
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val validated = CitizenSuratStorageHelper.inspectAndValidateUri(context, uri)
        validated.onSuccess { att ->
            onAttachmentSelected(att)
        }.onFailure { err ->
            onValidationError(err.message ?: CitizenSuratStorageHelper.VALIDATION_ERROR_MESSAGE)
        }
    }

    val cameraSuratLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val path = pendingSuratPhotoPath
        pendingSuratPhotoPath = null
        if (!success || path.isNullOrBlank()) return@rememberLauncherForActivityResult
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return@rememberLauncherForActivityResult
        val validated = CitizenSuratStorageHelper.inspectAndValidateUri(
            context = context,
            uri = Uri.fromFile(file),
            overrideMime = "image/jpeg",
            overrideName = file.name
        )
        validated.onSuccess { att ->
            onAttachmentSelected(att)
        }.onFailure { err ->
            file.delete()
            onValidationError(err.message ?: CitizenSuratStorageHelper.VALIDATION_ERROR_MESSAGE)
        }
    }

    fun launchSuratCamera() {
        runCatching {
            val dir = File(context.cacheDir, "surat_camera").apply { mkdirs() }
            val photoFile = File(dir, "foto_surat_${System.currentTimeMillis()}.jpg")
            pendingSuratPhotoPath = photoFile.absolutePath
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            cameraSuratLauncher.launch(contentUri)
        }.onFailure {
            Toast.makeText(context, "Gagal membuka kamera untuk foto surat.", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) {
            launchSuratCamera()
        } else {
            Toast.makeText(context, "Izin kamera diperlukan untuk memotret surat.", Toast.LENGTH_SHORT).show()
        }
    }

    val fieldColors = TextFieldDefaults.colors(
        focusedTextColor = Color(0xFF0F172A),
        unfocusedTextColor = Color(0xFF0F172A),
        cursorColor = Color(0xFF0F766E),
        focusedContainerColor = Color.White,
        unfocusedContainerColor = Color.White,
        focusedIndicatorColor = Color(0xFF0F766E),
        unfocusedIndicatorColor = Color(0xFFCBD5E1)
    )

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDFA)),
        border = BorderStroke(1.2.dp, Color(0xFF5EEAD4)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_lampiran_surat_proposal")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.AttachFile,
                    contentDescription = "Lampiran Surat atau Proposal",
                    tint = Color(0xFF0F766E),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LAMPIRAN SURAT / PROPOSAL (OPSIONAL)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF115E59)
                    )
                    Text(
                        text = "Mendukung laporan resmi Pemdes, Kelurahan, Kecamatan, Komunitas & OPD.",
                        fontSize = 10.5.sp,
                        color = Color(0xFF134E4A),
                        lineHeight = 14.sp
                    )
                }
            }

            // Dropdown Jenis Pelapor
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Jenis Pelapor",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF115E59)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFF94A3B8)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { dropdownExpanded = true }
                            .testTag("dropdown_jenis_pelapor")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "$jenisPelapor — ${CitizenReporterTypes.displayLabel(jenisPelapor)}",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Pilih Jenis Pelapor",
                                tint = Color(0xFF0F766E),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        CitizenReporterTypes.ALL.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "$option — ${CitizenReporterTypes.displayLabel(option)}",
                                        fontSize = 12.5.sp,
                                        fontWeight = if (option == jenisPelapor) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onJenisPelaporChange(option)
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Informasi kebijakan khusus untuk Pemdes, Lurah (Kelurahan), dan Camat (Kecamatan)
            AnimatedVisibility(visible = CitizenReporterTypes.isSlaExempt(jenisPelapor)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFECFEFF),
                    border = BorderStroke(1.dp, Color(0xFF06B6D4)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("banner_sla_exempt_auto_daily_report")
                ) {
                    Text(
                        text = "Ketentuan Khusus Pemdes / Lurah / Camat: Fitur SLA 25 menit dikecualikan dan dokumen yang dilampirkan otomatis menjadi Lampiran Laporan Harian pada hari disampaikan.",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF155E75),
                        lineHeight = 14.5.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }

            // Field Institusional (tampil bila bukan WARGA)
            AnimatedVisibility(visible = CitizenReporterTypes.isInstitutional(jenisPelapor)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = asalInstansi,
                        onValueChange = onAsalInstansiChange,
                        label = { Text("Asal Instansi (Opsional)", fontSize = 11.sp) },
                        placeholder = { Text("Contoh: Pemdes Air Dikit / Kantor Camat Ipuh", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_asal_instansi")
                    )

                    OutlinedTextField(
                        value = nomorSurat,
                        onValueChange = onNomorSuratChange,
                        label = { Text("Nomor Surat (Opsional)", fontSize = 11.sp) },
                        placeholder = { Text("Contoh: 140/045/DS-AD/XII/2026", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_nomor_surat")
                    )

                    // DatePicker Tanggal Surat
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFF94A3B8)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                val cal = Calendar.getInstance().apply {
                                    if (tanggalSurat != null) timeInMillis = tanggalSurat
                                }
                                DatePickerDialog(
                                    context,
                                    { _, year, month, day ->
                                        val picked = Calendar.getInstance().apply {
                                            set(Calendar.YEAR, year)
                                            set(Calendar.MONTH, month)
                                            set(Calendar.DAY_OF_MONTH, day)
                                            set(Calendar.HOUR_OF_DAY, 12)
                                            set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0)
                                            set(Calendar.MILLISECOND, 0)
                                        }.timeInMillis
                                        onTanggalSuratChange(picked)
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }
                            .testTag("btn_pick_tanggal_surat")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = "Pilih Tanggal Surat",
                                    tint = Color(0xFF0F766E),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (tanggalSurat != null) {
                                        "Tanggal Surat: ${dateFormatter.format(Date(tanggalSurat))}"
                                    } else {
                                        "Tanggal Surat (Opsional) — Ketuk untuk pilih"
                                    },
                                    fontSize = 12.sp,
                                    color = if (tanggalSurat != null) Color(0xFF0F172A) else Color(0xFF64748B)
                                )
                            }
                            if (tanggalSurat != null) {
                                Text(
                                    text = "Reset",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFDC2626),
                                    modifier = Modifier.clickable { onTanggalSuratChange(null) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = perihalSurat,
                        onValueChange = onPerihalSuratChange,
                        label = { Text("Perihal Surat (Opsional)", fontSize = 11.sp) },
                        placeholder = { Text("Contoh: Permohonan Bantuan Logistik / Normalisasi", fontSize = 12.sp) },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(10.dp),
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_perihal_surat")
                    )
                }
            }

            // Tombol Pilih File & Foto Surat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        openDocumentLauncher.launch(CitizenSuratStorageHelper.PICKER_MIME_ARRAY)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0F766E)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF0F766E)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_pilih_file_surat")
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = "Pilih File PDF atau JPG",
                        tint = Color(0xFF0F766E),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pilih File (PDF/JPG)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        val hasPerm = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.CAMERA
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasPerm) {
                            launchSuratCamera()
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0369A1)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF0369A1)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_foto_surat")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoCamera,
                        contentDescription = "Foto Surat dengan Kamera",
                        tint = Color(0xFF0369A1),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Foto Surat",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(
                text = "Format didukung: PDF, JPG, PNG • Ukuran maksimal 5 MB. Tersimpan aman saat offline dan diunggah otomatis saat sinyal kembali.",
                fontSize = 10.sp,
                color = Color(0xFF475569),
                lineHeight = 13.5.sp
            )

            // Preview file terpilih + Hapus Lampiran
            if (selectedAttachment != null) {
                val isPdf = selectedAttachment.mimeType == "application/pdf"
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFF0D9488)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_selected_surat_attachment")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.Description,
                            contentDescription = if (isPdf) "Dokumen PDF" else "Gambar Surat",
                            tint = if (isPdf) Color(0xFFDC2626) else Color(0xFF0284C7),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedAttachment.fileName,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${CitizenSuratStorageHelper.formatFileSize(selectedAttachment.sizeBytes)} • ${selectedAttachment.mimeType}",
                                fontSize = 10.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                        OutlinedButton(
                            onClick = { onAttachmentSelected(null) },
                            border = BorderStroke(1.dp, Color(0xFFDC2626)),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_hapus_lampiran_surat")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Hapus Lampiran Surat",
                                tint = Color(0xFFDC2626),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Hapus Lampiran",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Kartu kecil Lampiran Surat di Riwayat Warga (hanya ditampilkan untuk pelapor sendiri).
 */
@Composable
fun CitizenSuratHistoryCard(
    report: CitizenDisasterReport,
    modifier: Modifier = Modifier
) {
    val fileName = report.dokumenSuratNama?.trim()?.takeIf { it.isNotBlank() } ?: return
    val context = LocalContext.current
    val isPdf = CitizenSuratStorageHelper.normalizeMimeType(report.dokumenSuratMime, fileName) == "application/pdf"
    val isUploaded = !report.dokumenSuratUrl.isNullOrBlank()

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF0FDFA),
        border = BorderStroke(1.dp, Color(0xFF5EEAD4)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("citizen_history_surat_card_${report.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.Description,
                contentDescription = "Lampiran Surat",
                tint = if (isPdf) Color(0xFFDC2626) else Color(0xFF0F766E),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = fileName,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val statusSub = if (isUploaded) {
                    "Tersedia • ${CitizenSuratStorageHelper.formatFileSize(report.dokumenSuratSize)}"
                } else {
                    "Menunggu unggah online • ${CitizenSuratStorageHelper.formatFileSize(report.dokumenSuratSize)}"
                }
                Text(
                    text = statusSub,
                    fontSize = 9.8.sp,
                    color = if (isUploaded) Color(0xFF0F766E) else Color(0xFFB45309)
                )
            }
            OutlinedButton(
                onClick = {
                    CitizenSuratStorageHelper.downloadAttachment(
                        context = context,
                        reportId = report.id,
                        url = report.dokumenSuratUrl,
                        fileName = fileName,
                        mimeType = report.dokumenSuratMime
                    )
                },
                border = BorderStroke(1.dp, Color(0xFF0F766E)),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_citizen_download_surat_${report.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = "Unduh Lampiran Surat",
                    tint = Color(0xFF0F766E),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Unduh",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F766E)
                )
            }
        }
    }
}

/**
 * Badge & tombol aksi Lampiran Surat / Proposal pada kartu Detail Petugas (Dark HUD).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfficerSuratAttachmentSection(
    report: CitizenDisasterReport,
    modifier: Modifier = Modifier
) {
    val hasInstitutionalMeta = CitizenReporterTypes.isInstitutional(report.jenisPelapor) ||
        !report.nomorSurat.isNullOrBlank() ||
        !report.asalInstansi.isNullOrBlank()
    val hasFile = !report.dokumenSuratNama.isNullOrBlank() || !report.dokumenSuratUrl.isNullOrBlank()
    if (!hasInstitutionalMeta && !hasFile) return

    val context = LocalContext.current
    val fileName = report.dokumenSuratNama?.trim()?.takeIf { it.isNotBlank() } ?: "Lampiran_Surat.pdf"
    val mime = CitizenSuratStorageHelper.normalizeMimeType(report.dokumenSuratMime, fileName)
    val isPdf = mime == "application/pdf"
    val badgeTitle = if (!report.nomorSurat.isNullOrBlank()) {
        "Surat Resmi: ${report.nomorSurat}"
    } else {
        "Surat / Proposal (${CitizenReporterTypes.normalize(report.jenisPelapor)})"
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0C2229),
        border = BorderStroke(1.dp, Color(0xFF14B8A6).copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("officer_surat_section_${report.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF0D9488).copy(alpha = 0.25f),
                    border = BorderStroke(0.8.dp, Color(0xFF2DD4BF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.AttachFile,
                            contentDescription = "Surat Resmi",
                            tint = Color(0xFF5EEAD4),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = badgeTitle,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF99F6E4),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (CitizenReporterTypes.isSlaExempt(report.jenisPelapor)) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF083344),
                    border = BorderStroke(0.8.dp, Color(0xFF22D3EE)),
                    modifier = Modifier.testTag("badge_officer_sla_exempt_${report.id}")
                ) {
                    Text(
                        text = "Bebas SLA 25 Menit • Otomatis Lampiran Laporan Harian",
                        fontSize = 9.8.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFA5F3FC),
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            if (!report.asalInstansi.isNullOrBlank()) {
                Text(
                    text = "Instansi: ${report.asalInstansi} (${report.jenisPelapor})",
                    fontSize = 10.5.sp,
                    color = Color(0xFFCCFBF1)
                )
            }
            if (!report.perihalSurat.isNullOrBlank()) {
                Text(
                    text = "Perihal: ${report.perihalSurat}",
                    fontSize = 10.5.sp,
                    color = Color(0xFFE2E8F0),
                    lineHeight = 14.sp
                )
            }

            if (hasFile) {
                Text(
                    text = "File: $fileName (${CitizenSuratStorageHelper.formatFileSize(report.dokumenSuratSize)})" +
                        if (report.dokumenSuratUrl.isNullOrBlank()) " • Menunggu Upload" else "",
                    fontSize = 10.sp,
                    color = if (report.dokumenSuratUrl.isNullOrBlank()) Color(0xFFFCD34D) else Color(0xFF94A3B8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            CitizenSuratStorageHelper.openAttachment(
                                context = context,
                                reportId = report.id,
                                url = report.dokumenSuratUrl,
                                fileName = fileName,
                                mimeType = mime
                            )
                        },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF0F363B),
                            contentColor = Color(0xFF99F6E4)
                        ),
                        border = BorderStroke(1.dp, Color(0xFF2DD4BF)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_officer_open_surat_${report.id}")
                    ) {
                        Icon(
                            imageVector = if (isPdf) Icons.Default.PictureAsPdf else Icons.Default.Description,
                            contentDescription = if (isPdf) "Buka PDF" else "Lihat Foto",
                            tint = Color(0xFF5EEAD4),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPdf) "Buka PDF" else "Lihat Foto",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            CitizenSuratStorageHelper.downloadAttachment(
                                context = context,
                                reportId = report.id,
                                url = report.dokumenSuratUrl,
                                fileName = fileName,
                                mimeType = mime
                            )
                        },
                        border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_officer_download_surat_${report.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Unduh Lampiran Surat",
                            tint = Color(0xFF7DD3FC),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Unduh",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBAE6FD)
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            CitizenSuratStorageHelper.shareAttachment(
                                context = context,
                                reportId = report.id,
                                url = report.dokumenSuratUrl,
                                fileName = fileName,
                                mimeType = mime
                            )
                        },
                        border = BorderStroke(1.dp, Color(0xFFA78BFA)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_officer_share_surat_${report.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Bagikan Lampiran Surat",
                            tint = Color(0xFFC4B5FD),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Bagikan",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFDDD6FE)
                        )
                    }
                }
            }
        }
    }
}
