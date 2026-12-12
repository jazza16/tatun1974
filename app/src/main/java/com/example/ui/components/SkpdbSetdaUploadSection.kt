package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.api.FirebaseStorageEOfficeUploader
import com.example.data.repository.IncidentCommandRecord
import com.example.data.repository.IncidentCommandRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SetdaNavyBg = Color(0xFF0F172A)
private val SetdaSurfaceBg = Color(0xFF162033)
private val SetdaBorder = Color(0xFF334155)
private val SetdaEmerald = Color(0xFF16A34A)
private val SetdaEmeraldLight = Color(0xFF4ADE80)
private val SetdaCyan = Color(0xFF38BDF8)
private val SetdaAmber = Color(0xFFFBBF24)
private val SetdaRed = Color(0xFFF87171)

/**
 * Seksi unggah berkas SK Aktivasi SKPDB resmi dari Sekretariat Daerah (Setda) Kab. Mukomuko.
 *
 * Dual-mode:
 * - Sistem tetap menyediakan tombol generate & cetak PDF SK Aktivasi SKPDB otomatis.
 * - Apabila Setda menerbitkan SK resmi terpisah, petugas berwenang (`canEditIcAndSk`) dapat
 *   mengunggah file PDF atau hasil scan/foto (maks. 2 MB) melalui Storage Access Framework
 *   (`OpenDocument`, tanpa izin penyimpanan luas) untuk disinkronkan ke seluruh perangkat.
 */
@Composable
internal fun SkpdbSetdaUploadSection(
    commandRecord: IncidentCommandRecord,
    skSkpdbNumber: String,
    icsRepo: IncidentCommandRepository,
    officerName: String,
    officerNip: String,
    officerRole: String,
    canEditIcAndSk: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isUploading by remember { mutableStateOf(false) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    var showRemoveConfirmDialog by remember { mutableStateOf(false) }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { selectedUri: Uri? ->
        if (selectedUri == null) return@rememberLauncherForActivityResult
        if (!canEditIcAndSk) {
            uploadError = "Hanya Manajer, Pusdalops, IC, atau Tim SKPDB yang berwenang mengunggah SK Resmi Setda."
            return@rememberLauncherForActivityResult
        }
        isUploading = true
        uploadError = null
        scope.launch {
            val uploadResult = FirebaseStorageEOfficeUploader.uploadSkpdbOfficialDocument(
                context = context,
                uri = selectedUri,
                skNumber = skSkpdbNumber.ifBlank { commandRecord.skSkpdbNumber },
                commandId = commandRecord.id
            )
            uploadResult.onSuccess { uploaded ->
                val attachRes = icsRepo.attachUploadedSetdaSk(
                    downloadUrl = uploaded.downloadUrl,
                    fileName = uploaded.fileName,
                    mimeType = uploaded.mimeType,
                    sizeBytes = uploaded.sizeBytes,
                    officerName = officerName,
                    officerNip = officerNip,
                    officerRole = officerRole
                )
                attachRes.onSuccess {
                    uploadError = null
                    Toast.makeText(
                        context,
                        "SK Resmi Setda berhasil diunggah & disinkronkan ke seluruh perangkat.",
                        Toast.LENGTH_SHORT
                    ).show()
                }.onFailure { err ->
                    uploadError = err.message ?: "Gagal menyimpan metadata SK Resmi Setda."
                }
            }.onFailure { err ->
                uploadError = err.message ?: "Gagal mengunggah berkas SK Resmi Setda."
            }
            isUploading = false
        }
    }

    val hasSetdaFile = commandRecord.hasUploadedSetdaSk
    val isPdfFile = commandRecord.uploadedSkSetdaMimeType.equals("application/pdf", ignoreCase = true) ||
        commandRecord.uploadedSkSetdaFileName.endsWith(".pdf", ignoreCase = true)

    val formattedUploadedTime = remember(commandRecord.uploadedSkSetdaUploadedAt) {
        if (commandRecord.uploadedSkSetdaUploadedAt > 0L) {
            runCatching {
                SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID"))
                    .format(Date(commandRecord.uploadedSkSetdaUploadedAt)) + " WIB"
            }.getOrDefault("")
        } else {
            ""
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SetdaNavyBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasSetdaFile) SetdaEmerald.copy(alpha = 0.78f) else SetdaBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_skpdb_setda_upload_section")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                ) {
                    Icon(
                        imageVector = if (hasSetdaFile) Icons.Default.Verified else Icons.Default.CloudUpload,
                        contentDescription = null,
                        tint = if (hasSetdaFile) SetdaEmeraldLight else SetdaCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "UPLOAD SK RESMI SETDA (PDF / SCAN)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (hasSetdaFile) SetdaEmeraldLight else SetdaCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (hasSetdaFile) SetdaEmerald.copy(alpha = 0.22f) else SetdaCyan.copy(alpha = 0.16f),
                    border = BorderStroke(
                        1.dp,
                        if (hasSetdaFile) SetdaEmeraldLight else SetdaCyan.copy(alpha = 0.65f)
                    )
                ) {
                    Text(
                        text = if (hasSetdaFile) "SK SETDA AKTIF" else "MODE SISTEM",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (hasSetdaFile) Color(0xFF86EFAC) else SetdaCyan,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp)
                    )
                }
            }

            Text(
                text = "Antisipasi apabila Sekretariat Daerah (Setda) memfasilitasi penerbitan SK Aktivasi SKPDB terpisah. Unggah file PDF atau foto scan (maks. 2 MB) agar tersinkron ke seluruh perangkat; generate SK sistem tetap tersedia di atas.",
                fontSize = 9.5.sp,
                color = Color(0xFFCBD5E1),
                lineHeight = 13.sp
            )

            if (hasSetdaFile) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SetdaSurfaceBg,
                    border = BorderStroke(1.dp, SetdaEmerald.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_skpdb_setda_file_info")
                ) {
                    Column(
                        modifier = Modifier.padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = SetdaEmeraldLight,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = commandRecord.uploadedSkSetdaFileName,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = Color(0xFF1E3A8A)
                            ) {
                                Text(
                                    text = if (isPdfFile) "PDF" else "SCAN",
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFBFDBFE),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        val sizeLabel = FirebaseStorageEOfficeUploader.formatFileSizeLabel(
                            commandRecord.uploadedSkSetdaSizeBytes
                        )
                        val uploader = commandRecord.uploadedSkSetdaUploadedBy.ifBlank { "Petugas BPBD" }
                        val metaLine = buildString {
                            append("Ukuran: $sizeLabel • Diunggah oleh: $uploader")
                            if (formattedUploadedTime.isNotBlank()) {
                                append(" • $formattedUploadedTime")
                            }
                        }
                        Text(
                            text = metaLine,
                            fontSize = 9.sp,
                            color = Color(0xFF94A3B8),
                            lineHeight = 12.5.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            val url = commandRecord.uploadedSkSetdaUrl.trim()
                            if (!url.startsWith("https://", ignoreCase = true)) {
                                Toast.makeText(
                                    context,
                                    "Tautan berkas SK Resmi Setda tidak valid.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    context.startActivity(intent)
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        "Tidak ditemukan aplikasi penampil PDF/gambar untuk membuka berkas SK.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SetdaEmerald),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_skpdb_open_setda_file")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Buka SK Resmi Setda",
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Buka / Unduh",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (canEditIcAndSk) {
                        OutlinedButton(
                            onClick = {
                                uploadError = null
                                openDocumentLauncher.launch(arrayOf("application/pdf", "image/*"))
                            },
                            enabled = !isUploading,
                            border = BorderStroke(1.dp, SetdaCyan),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_skpdb_replace_setda_file")
                        ) {
                            if (isUploading) {
                                CircularProgressIndicator(
                                    color = SetdaCyan,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = "Ganti SK Resmi Setda",
                                    tint = SetdaCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Ganti",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SetdaCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { showRemoveConfirmDialog = true },
                            enabled = !isUploading,
                            border = BorderStroke(1.dp, SetdaRed.copy(alpha = 0.8f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .weight(0.85f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_skpdb_remove_setda_file")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Hapus SK Resmi Setda",
                                tint = SetdaRed,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Hapus",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = SetdaRed,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        uploadError = null
                        openDocumentLauncher.launch(arrayOf("application/pdf", "image/*"))
                    },
                    enabled = canEditIcAndSk && !isUploading,
                    border = BorderStroke(
                        1.2.dp,
                        if (canEditIcAndSk) SetdaAmber else SetdaBorder
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_skpdb_upload_setda_file")
                ) {
                    if (isUploading) {
                        CircularProgressIndicator(
                            color = SetdaAmber,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "MENGUNGGAH SK RESMI SETDA...",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = SetdaAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = "Unggah SK Resmi Setda",
                            tint = if (canEditIcAndSk) SetdaAmber else Color(0xFF94A3B8),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "UPLOAD SK RESMI SETDA (PDF / FOTO)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (canEditIcAndSk) SetdaAmber else Color(0xFF94A3B8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!canEditIcAndSk) {
                    Text(
                        text = "Hanya Manajer, Pusdalops, IC, atau Tim SKPDB yang berwenang mengunggah SK Resmi Setda.",
                        fontSize = 9.sp,
                        color = Color(0xFF94A3B8),
                        lineHeight = 12.5.sp
                    )
                }
            }

            if (!uploadError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF450A0A),
                    border = BorderStroke(1.dp, SetdaRed.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("banner_skpdb_setda_upload_error")
                ) {
                    Text(
                        text = uploadError.orEmpty(),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFFECACA),
                        lineHeight = 13.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }
    }

    if (showRemoveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirmDialog = false },
            title = {
                Text(
                    text = "Hapus Lampiran SK Setda?",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
            },
            text = {
                Text(
                    text = "Lampiran berkas SK Resmi Setda (${commandRecord.uploadedSkSetdaFileName}) akan dilepas dari papan komando dan mode aktif kembali ke SK Generate Sistem.",
                    fontSize = 12.5.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRemoveConfirmDialog = false
                        val res = icsRepo.clearUploadedSetdaSk(
                            officerName = officerName,
                            officerNip = officerNip,
                            officerRole = officerRole
                        )
                        res.onSuccess {
                            uploadError = null
                            Toast.makeText(
                                context,
                                "Lampiran SK Resmi Setda dilepas. Mode kembali ke SK Sistem.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }.onFailure { err ->
                            uploadError = err.message ?: "Gagal melepas lampiran SK Resmi Setda."
                        }
                    },
                    modifier = Modifier.testTag("btn_confirm_remove_setda_sk")
                ) {
                    Text("Hapus", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRemoveConfirmDialog = false },
                    modifier = Modifier.testTag("btn_cancel_remove_setda_sk")
                ) {
                    Text("Batal")
                }
            },
            modifier = Modifier.testTag("dialog_confirm_remove_setda_sk")
        )
    }
}
