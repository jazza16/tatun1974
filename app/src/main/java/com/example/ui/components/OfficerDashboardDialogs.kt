package com.example.ui.components

import android.Manifest
import com.example.util.setMergeWithVersion
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import com.example.data.api.BmkgNowcastingCapSyncResult
import com.example.data.api.HydrometeorologyAnomalySnapshot
import com.example.data.local.AppDatabase
import com.example.data.local.FirestoreHelper
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerCredentialEntity
import com.example.data.local.OfficerProfile
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.data.local.Personnel
import com.example.data.local.SlaDelegationMandateEntity
import com.example.data.local.VolunteerDatabase
import com.example.data.local.WeatherDao
import com.example.data.repository.SmartOfficerAuthRepository
import com.example.data.repository.TmaObservationRecord
import com.example.data.repository.WeatherRepository
import com.example.model.BmkgEarthquake
import com.example.model.CitizenDisasterReport
import com.example.model.CitizenReportStatusHelper
import com.example.model.District
import com.example.model.TteDocumentCategory
import com.example.model.TteDocumentDraftSpec
import com.example.model.SignatureRequestRecord
import com.example.security.CitizenHoaxBlockManager
import com.example.security.DeviceSecuritySession
import com.example.security.OfficerLoginActivity
import com.example.security.PlayIntegritySecurityManager
import com.example.security.SecurityManager
import com.example.security.UserRole
import com.example.ui.fielddoc.FieldDocPanel
import com.example.ui.shift.ShiftPanel
import com.example.util.ImageUtils
import com.example.util.VolunteerDirectoryExporter
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun OfficerChangePinDialog(
    officerName: String,
    officerBadgeId: String,
    officerAuthManager: OfficerAuthManager,
    coroutineScope: CoroutineScope,
    onPinChanged: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var oldPinInput by remember { mutableStateOf("") }
    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var isOldPinVisible by remember { mutableStateOf(false) }
    var isNewPinVisible by remember { mutableStateOf(false) }
    var isConfirmPinVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isProcessingSecurity by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isProcessingSecurity) onDismiss() },
        icon = {
            Surface(
                shape = CircleShape,
                color = Color(0xFFFEF3C7),
                modifier = Modifier.size(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color(0xFFD97706),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "Ganti PIN / Sandi Petugas",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                textAlign = TextAlign.Center
            )
        },
        text = {
            val pinKeyboardActions = rememberFormKeyboardActions()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Petugas: $officerName (ID/NIP: $officerBadgeId)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "PIN pribadi tersimpan terenkripsi di server Cloud Firestore dan tidak pernah dikembalikan ke PIN default.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 14.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = oldPinInput,
                    onValueChange = { oldPinInput = it; errorMessage = null },
                    label = { Text("PIN / Sandi Lama", fontSize = 11.sp) },
                    placeholder = { Text("Masukkan PIN lama Anda", fontSize = 11.sp) },
                    visualTransformation = if (isOldPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                    keyboardActions = pinKeyboardActions,
                    trailingIcon = {
                        IconButton(onClick = { isOldPinVisible = !isOldPinVisible }) {
                            Icon(
                                imageVector = if (isOldPinVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isOldPinVisible) "Sembunyikan PIN lama" else "Tampilkan PIN lama",
                                tint = Color.Gray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding()
                        .testTag("input_old_pin")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = newPinInput,
                    onValueChange = { newPinInput = it; errorMessage = null },
                    label = { Text("PIN / Sandi Baru (Min. 4 Digit)", fontSize = 11.sp) },
                    placeholder = { Text("Buat PIN baru yang aman", fontSize = 11.sp) },
                    visualTransformation = if (isNewPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                    keyboardActions = pinKeyboardActions,
                    trailingIcon = {
                        IconButton(onClick = { isNewPinVisible = !isNewPinVisible }) {
                            Icon(
                                imageVector = if (isNewPinVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isNewPinVisible) "Sembunyikan PIN baru" else "Tampilkan PIN baru",
                                tint = Color.Gray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding()
                        .testTag("input_new_pin")
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = confirmPinInput,
                    onValueChange = { confirmPinInput = it; errorMessage = null },
                    label = { Text("Konfirmasi PIN Baru", fontSize = 11.sp) },
                    placeholder = { Text("Ulangi PIN baru", fontSize = 11.sp) },
                    visualTransformation = if (isConfirmPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = pinKeyboardActions,
                    trailingIcon = {
                        IconButton(onClick = { isConfirmPinVisible = !isConfirmPinVisible }) {
                            Icon(
                                imageVector = if (isConfirmPinVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (isConfirmPinVisible) "Sembunyikan konfirmasi PIN" else "Tampilkan konfirmasi PIN",
                                tint = Color.Gray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding()
                        .testTag("input_confirm_new_pin")
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = errorMessage.orEmpty(),
                        color = Color(0xFFDC2626),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isProcessingSecurity) return@Button
                    val trimmedNew = newPinInput.trim()
                    val defaultNipPin = OfficerCredentialEntity.generateInitialPinForNip(officerBadgeId)
                    if (oldPinInput.isBlank()) {
                        errorMessage = "Mohon isi PIN / sandi lama Anda saat ini."
                        return@Button
                    }
                    if (trimmedNew.length < 4) {
                        errorMessage = "PIN baru harus minimal 4 karakter / angka."
                        return@Button
                    }
                    if (newPinInput != confirmPinInput) {
                        errorMessage = "Konfirmasi PIN baru tidak sama."
                        return@Button
                    }
                    if (SmartOfficerAuthRepository.FORBIDDEN_DEFAULT_PINS.any { it.equals(trimmedNew, ignoreCase = true) }) {
                        errorMessage = "PIN baru dilarang menggunakan PIN default umum (117 / TRC2026 / dsb)."
                        return@Button
                    }
                    if (trimmedNew.equals(defaultNipPin, ignoreCase = true) ||
                        trimmedNew.equals(officerBadgeId.trim().takeLast(6), ignoreCase = true)
                    ) {
                        errorMessage = "PIN baru dilarang menggunakan 6 digit terakhir NIP (PIN default)."
                        return@Button
                    }
                    isProcessingSecurity = true
                    coroutineScope.launch {
                        try {
                            val (integrityResult, result) = withTimeout(25_000L) {
                                val integrity = PlayIntegritySecurityManager.getInstance(context)
                                    .verifyCriticalAction(officerBadgeId.ifBlank { "OFFICER" }, "CHANGE_PIN")
                                val smartRepo = SmartOfficerAuthRepository.getInstance(context)
                                val res = smartRepo.changePersonalPin(officerBadgeId, oldPinInput, trimmedNew)
                                integrity to res
                            }
                            result.onSuccess { msg ->
                                officerAuthManager.markCloudCustomPinStatus(true)
                                onPinChanged()
                                onDismiss()
                                Toast.makeText(context, "$msg (${integrityResult.verdict})", Toast.LENGTH_LONG).show()
                            }.onFailure { err ->
                                errorMessage = err.message ?: "Gagal memperbarui PIN."
                            }
                        } catch (_: TimeoutCancellationException) {
                            errorMessage = "Waktu koneksi ke server Firebase habis. Periksa sinyal internet lalu coba lagi."
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            errorMessage = e.localizedMessage ?: "Gagal memperbarui PIN."
                        } finally {
                            isProcessingSecurity = false
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                enabled = !isProcessingSecurity,
                modifier = Modifier.testTag("btn_save_changed_pin")
            ) {
                if (isProcessingSecurity) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Memverifikasi...")
                } else {
                    Text("Simpan PIN Baru")
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isProcessingSecurity
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
internal fun OfficerDeletePersonnelDialog(
    targetOff: OfficerProfile,
    dbPersonnelList: List<Personnel>,
    officerAuthManager: OfficerAuthManager,
    smartOfficerAuthRepo: SmartOfficerAuthRepository,
    coroutineScope: CoroutineScope,
    onRosterUpdated: (List<OfficerProfile>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val deleteReasons = remember {
        listOf(
            "ASN Pindah Tugas / Mutasi",
            "Pensiun Tugas BPBD",
            "Koreksi Data / Typo",
            "Maintenance Aplikasi"
        )
    }
    var selectedDeleteReason by remember(targetOff) { mutableStateOf(deleteReasons.first()) }
    var isDeletingNow by remember(targetOff) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isDeletingNow) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = null,
                tint = Color(0xFFDC2626)
            )
        },
        title = {
            Text(
                text = "Hapus Personil Permanen?",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Data personil berikut akan dihapus secara permanen dari direktori lokal & Cloud (tidak akan muncul kembali setelah sinkronisasi):",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 17.sp
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = targetOff.fullName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFF991B1B)
                        )
                        Text(
                            text = "NIP: ${targetOff.nip} • ${targetOff.role}",
                            fontSize = 11.5.sp,
                            color = Color(0xFF7F1D1D)
                        )
                    }
                }
                Text(
                    text = "Alasan Penghapusan (Audit Log):",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    deleteReasons.forEach { reason ->
                        val isSelected = selectedDeleteReason == reason
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) Color(0xFFFEE2E2) else Color(0xFFF8FAFC),
                            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) Color(0xFFDC2626) else Color(0xFFE2E8F0)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedDeleteReason = reason }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = reason,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Color(0xFF991B1B) else Color(0xFF334155),
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFFDC2626),
                                        modifier = Modifier.size(16.dp)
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
                onClick = {
                    if (!isDeletingNow) {
                        isDeletingNow = true
                        coroutineScope.launch {
                            val cleanTargetNip = targetOff.nip.trim().replace(Regex("[\\s\\-]+"), "")
                            val matchInDb = dbPersonnelList.firstOrNull {
                                it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanTargetNip, ignoreCase = true)
                            }
                            val delRes = smartOfficerAuthRepo.deleteOfficerPermanently(
                                nip = cleanTargetNip,
                                officerId = targetOff.id,
                                roomId = matchInDb?.id,
                                fullName = targetOff.fullName,
                                role = targetOff.role,
                                shift = targetOff.shift,
                                reason = selectedDeleteReason
                            )
                            isDeletingNow = false
                            onDismiss()
                            delRes.fold(
                                onSuccess = { cloudSynced ->
                                    onRosterUpdated(
                                        withContext(Dispatchers.IO) { officerAuthManager.getOfficerRoster() }
                                    )
                                    val syncSuffix = if (cloudSynced) " & Cloud Firestore" else " (lokal)"
                                    Toast.makeText(
                                        context,
                                        "Personil '${targetOff.fullName}' berhasil dihapus permanen$syncSuffix.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onFailure = { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Gagal menghapus data personil.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            )
                        }
                    }
                },
                enabled = !isDeletingNow,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier.testTag("btn_confirm_delete_officer")
            ) {
                Text(if (isDeletingNow) "Menghapus..." else "Hapus Permanen")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isDeletingNow
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
internal fun OfficerResetDefaultRosterDialog(
    smartOfficerAuthRepo: SmartOfficerAuthRepository,
    coroutineScope: CoroutineScope,
    onRosterRestored: (List<OfficerProfile>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isResettingRoster by remember { mutableStateOf(false) }
    val officialAsnCount = OfficialAsnBpbdPersonnel.ALL_OFFICIAL_PERSONNEL.size
    AlertDialog(
        onDismissRequest = { if (!isResettingRoster) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                tint = Color(0xFF2563EB)
            )
        },
        title = {
            Text(
                text = "Pulihkan & Simpan Daftar Default ASN?",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Text(
                text = "Tindakan maintenance ini akan memulihkan dan menyimpan secara permanen seluruh daftar resmi $officialAsnCount ASN BPBD Kabupaten Mukomuko (termasuk ASN yang sebelumnya dihapus) ke direktori Lokal & Cloud Firestore, serta tetap mempertahankan perubahan data yang pernah Anda edit.",
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!isResettingRoster) {
                        isResettingRoster = true
                        coroutineScope.launch {
                            val restoreRes = smartOfficerAuthRepo.restoreDefaultAsnRosterPermanently(
                                preserveExistingEdits = true
                            )
                            isResettingRoster = false
                            onDismiss()
                            restoreRes.fold(
                                onSuccess = { (restoredList, cloudSynced) ->
                                    onRosterRestored(restoredList)
                                    val syncSuffix = if (cloudSynced) "ke Lokal & Cloud Firestore" else "ke Database Lokal"
                                    Toast.makeText(
                                        context,
                                        "Daftar default ASN BPBD berhasil dipulihkan & disimpan permanen (${restoredList.size} personil $syncSuffix).",
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                onFailure = { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Gagal memulihkan daftar default ASN.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            )
                        }
                    }
                },
                enabled = !isResettingRoster,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                modifier = Modifier.testTag("btn_confirm_reset_default_roster")
            ) {
                Text(if (isResettingRoster) "Memulihkan & Menyimpan..." else "Pulihkan & Simpan Permanen")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isResettingRoster
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
internal fun OfficerRestorePersonnelSessionDialog(
    targetOfficer: OfficerProfile,
    officerName: String,
    revokedNipsInSession: Set<String>,
    securitySessionsList: List<DeviceSecuritySession>,
    securityManager: SecurityManager,
    coroutineScope: CoroutineScope,
    onStateUpdated: (
        updatedRevoked: Set<String>,
        updatedSessions: List<DeviceSecuritySession>,
        updatedActivities: List<OfficerLoginActivity>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val cleanTargetNip = targetOfficer.nip.trim().replace(Regex("[\\s\\-]+"), "")
    var isRestoringSession by remember(targetOfficer) { mutableStateOf(false) }
    var restoreError by remember(targetOfficer) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isRestoringSession) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = "Pulihkan Akses Sesi",
                tint = Color(0xFF15803D),
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "Pulihkan Akses Sesi Petugas",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF0FDF4),
                    border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = targetOfficer.fullName,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "NIP: ${targetOfficer.nip} • ${targetOfficer.role}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF166534)
                        )
                    }
                }

                Text(
                    text = "Pemulihan ini membuka kembali akses perangkat/sesi yang diblokir atau dicabut tanpa mengubah maupun mereset PIN pribadi petugas.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )

                Button(
                    onClick = {
                        if (isRestoringSession) return@Button
                        isRestoringSession = true
                        restoreError = null
                        coroutineScope.launch {
                            try {
                                val normalizedTarget = cleanTargetNip.lowercase()
                                val updatedRevoked = revokedNipsInSession - normalizedTarget
                                val res = securityManager.restoreAndVerifyOfficerSessionByAdmin(
                                    officerNip = cleanTargetNip,
                                    officerName = targetOfficer.fullName,
                                    officerRole = targetOfficer.role,
                                    adminName = officerName.ifBlank { "Admin Pusdalops" }
                                )
                                res.fold(
                                    onSuccess = { restoredSess ->
                                        val updatedSessions = listOf(restoredSess) + securitySessionsList.filterNot {
                                            it.officerNip.trim().equals(cleanTargetNip, ignoreCase = true)
                                        }
                                        val updatedActivities = securityManager.fetchLoginActivities()
                                        onStateUpdated(updatedRevoked, updatedSessions, updatedActivities)
                                        isRestoringSession = false
                                        onDismiss()
                                        Toast.makeText(
                                            context,
                                            "Akses & sesi ${targetOfficer.fullName} (NIP: $cleanTargetNip) berhasil dipulihkan (PIN tetap aman). Petugas dapat langsung login kembali.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    },
                                    onFailure = { err ->
                                        isRestoringSession = false
                                        restoreError = err.message ?: "Gagal memulihkan akses sesi petugas."
                                    }
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                isRestoringSession = false
                                restoreError = e.localizedMessage ?: "Gagal memulihkan akses sesi."
                            }
                        }
                    },
                    enabled = !isRestoringSession,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_confirm_restore_session_only")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "Pulihkan Akses Sesi (PIN Tetap)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Aktifkan kembali sesi yang tercabut tanpa menyentuh PIN pribadi",
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }

                if (isRestoringSession) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF15803D)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Menyinkronkan pemulihan akses ke Cloud Firestore...",
                            fontSize = 11.sp,
                            color = Color(0xFF15803D),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (restoreError != null) {
                    Text(
                        text = restoreError!!,
                        color = Color(0xFFDC2626),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isRestoringSession
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
internal fun OfficerModuleOverlayDialogs(
    hasVerifiedOfficerSession: Boolean,
    isOfficerLoggedIn: Boolean,
    canAccessSystemSettings: Boolean,
    canDeleteReports: Boolean,
    isAdminSessionForTteNotification: Boolean,
    database: AppDatabase,
    currentDistrict: District,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    liveReports: List<CitizenDisasterReport>,
    capSyncResult: BmkgNowcastingCapSyncResult?,
    hydroAnomalySnapshot: HydrometeorologyAnomalySnapshot?,
    tmaObservations: List<TmaObservationRecord>,
    latestEarthquake: BmkgEarthquake?,
    showDatabaseExplorer: Boolean,
    reportPendingDeletion: CitizenDisasterReport?,
    reportPendingHoax: CitizenDisasterReport?,
    isProcessingHoaxAction: Boolean,
    showFormLaporanHarian: Boolean,
    showMonthlyDailyArchiveDialog: Boolean,
    showShareJpgDialog: Boolean,
    showDalaModule: Boolean,
    showFieldDocModule: Boolean,
    showShiftModule: Boolean,
    showVolunteerModule: Boolean,
    showPoskoLogisticsModule: Boolean,
    showTrcCommandModule: Boolean,
    pendingTrcSubTab: Int,
    pendingIcInstructionId: String?,
    showFourEyesSirenModule: Boolean,
    showEOfficeModule: Boolean,
    pendingAutoOpenEOfficeMailId: String? = null,
    showTteInboxModule: Boolean,
    pendingAutoOpenTteRequestId: String?,
    pendingTteRequests: List<SignatureRequestRecord>,
    dismissedTtePopupSession: Boolean,
    activeJarvisPrefill: com.example.service.JarvisDailyReportPrefill? = null,
    showJarvisPreview: Boolean = false,
    showJarvisNlsPermission: Boolean = false,
    pendingJarvisSharedText: String? = null,
    coroutineScope: CoroutineScope,
    onOpenKrbRtrwTab: (() -> Unit)?,
    onDeleteReport: ((String) -> Unit)?,
    onUpdateReportStatus: (String, String) -> Unit,
    onUpdateReportStatusAndNotes: ((String, String, String) -> Unit)?,
    onCloseDatabaseExplorer: () -> Unit,
    onDismissDeleteReport: () -> Unit,
    onDismissHoax: () -> Unit,
    onProcessingHoaxChange: (Boolean) -> Unit,
    onCloseFormLaporanHarian: () -> Unit,
    onOpenEOfficeFromForm: () -> Unit,
    onCloseMonthlyDailyArchive: () -> Unit,
    onCloseShareJpg: () -> Unit,
    onCloseDala: () -> Unit,
    onCloseFieldDoc: () -> Unit,
    onCloseShift: () -> Unit,
    onCloseVolunteer: () -> Unit,
    onClosePoskoLogistics: () -> Unit,
    onOpenDalaFromTrc: () -> Unit,
    onOpenPoskoFromTrc: () -> Unit,
    onCloseTrcCommand: () -> Unit,
    onCloseFourEyesSiren: () -> Unit,
    onCloseEOffice: () -> Unit,
    onEOfficeMailConsumed: (() -> Unit)? = null,
    onCloseTteInbox: () -> Unit,
    onDismissTtePopup: () -> Unit,
    onOpenTteInboxFromPopup: () -> Unit,
    onJarvisSharedTextConsumed: () -> Unit = {},
    onOpenJarvisNlsPermission: () -> Unit = {},
    onApplyJarvisDraftToDailyForm: (com.example.service.JarvisDailyReportPrefill) -> Unit = {},
    onCloseJarvisPreview: () -> Unit = {},
    onCloseJarvisNlsPermission: () -> Unit = {}
) {
    val context = LocalContext.current

    if (hasVerifiedOfficerSession && showDatabaseExplorer && canAccessSystemSettings) {
        Dialog(
            onDismissRequest = onCloseDatabaseExplorer,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            DatabaseExplorerScreen(
                database = database,
                onClose = onCloseDatabaseExplorer
            )
        }
    }

    if (reportPendingDeletion != null && canDeleteReports) {
        AlertDialog(
            onDismissRequest = onDismissDeleteReport,
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Hapus Laporan",
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { Text("Hapus Laporan Warga?", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Text(
                    text = "Akses Tier 1 (Manajer): Laporan #${reportPendingDeletion.id.takeLast(7)} (${reportPendingDeletion.disasterType} - Desa ${reportPendingDeletion.village}) akan dihapus permanen dari database lokal dan Cloud Firestore.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteReport?.invoke(reportPendingDeletion.id)
                        Toast.makeText(
                            context,
                            "Laporan #${reportPendingDeletion.id.takeLast(7)} berhasil dihapus oleh Manajer $officerName.",
                            Toast.LENGTH_SHORT
                        ).show()
                        onDismissDeleteReport()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("btn_confirm_delete_report")
                ) {
                    Text("Ya, Hapus Permanen", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = onDismissDeleteReport) {
                    Text("Batal", fontSize = 11.sp)
                }
            }
        )
    }

    if (reportPendingHoax != null) {
        HoaxReportConfirmationDialog(
            report = reportPendingHoax,
            officerName = officerName,
            officerNip = officerBadgeId,
            officerRole = officerRole,
            isProcessing = isProcessingHoaxAction,
            onDismiss = onDismissHoax,
            onConfirmHoax = { hoaxReason, blockReporter, reverseVerification ->
                onProcessingHoaxChange(true)
                coroutineScope.launch {
                    val outcome = CitizenHoaxBlockManager.recordHoaxAuditAndOptionalBlock(
                        context = context,
                        report = reportPendingHoax,
                        hoaxReason = hoaxReason,
                        officerName = officerName,
                        officerNip = officerBadgeId,
                        officerRole = officerRole,
                        blockReporter = blockReporter,
                        reverseVerification = reverseVerification
                    )
                    if (onUpdateReportStatusAndNotes != null) {
                        onUpdateReportStatusAndNotes(
                            reportPendingHoax.id,
                            CitizenReportStatusHelper.STATUS_HOAX,
                            outcome.formattedAuditNote
                        )
                    } else {
                        onUpdateReportStatus(
                            reportPendingHoax.id,
                            CitizenReportStatusHelper.STATUS_HOAX
                        )
                    }
                    onProcessingHoaxChange(false)
                    onDismissHoax()
                    val blockToastPart = if (outcome.reporterBlocked) " & perangkat/pelapor diblokir" else ""
                    Toast.makeText(
                        context,
                        "Laporan #${reportPendingHoax.id.takeLast(7)} ditandai HOAX via Pembuktian Terbalik (${reverseVerification.authorityType}; Audit NIP $officerBadgeId tercatat$blockToastPart).",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    if (hasVerifiedOfficerSession && showFormLaporanHarian) {
        Dialog(
            onDismissRequest = onCloseFormLaporanHarian,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            FormLaporanHarianScreen(
                database = database,
                onClose = onCloseFormLaporanHarian,
                currentDistrict = currentDistrict,
                capSyncResult = capSyncResult,
                hydroAnomalySnapshot = hydroAnomalySnapshot,
                tmaObservations = tmaObservations,
                latestEarthquake = latestEarthquake,
                onOpenEOfficeWorkspace = onOpenEOfficeFromForm,
                initialJarvisPrefill = activeJarvisPrefill
            )
        }
    }

    if (hasVerifiedOfficerSession && showJarvisPreview) {
        Dialog(
            onDismissRequest = onCloseJarvisPreview,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            JarvisDraftPreviewScreen(
                database = database,
                pendingSharedText = pendingJarvisSharedText,
                onSharedTextConsumed = onJarvisSharedTextConsumed,
                onOpenNlsPermissionScreen = onOpenJarvisNlsPermission,
                onApplyDraftToDailyForm = onApplyJarvisDraftToDailyForm,
                onClose = onCloseJarvisPreview
            )
        }
    }

    if (hasVerifiedOfficerSession && showJarvisNlsPermission) {
        Dialog(
            onDismissRequest = onCloseJarvisNlsPermission,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            JarvisNlsPermissionScreen(
                onClose = onCloseJarvisNlsPermission
            )
        }
    }

    if (hasVerifiedOfficerSession && showMonthlyDailyArchiveDialog) {
        MonthlyDailyReportArchiveDialog(onDismiss = onCloseMonthlyDailyArchive)
    }

    if (isOfficerLoggedIn && UserRole.canShareReportAsJpg(officerRole) && showShareJpgDialog) {
        ShareReportAsJpgDialog(
            reports = liveReports,
            officerName = officerName,
            officerNip = officerBadgeId,
            onDismiss = onCloseShareJpg
        )
    }

    if (hasVerifiedOfficerSession && showDalaModule) {
        Dialog(
            onDismissRequest = onCloseDala,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            DalaAssessmentScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                onClose = onCloseDala
            )
        }
    }

    if (hasVerifiedOfficerSession && showFieldDocModule) {
        StandardFullScreenModalDialog(
            onDismissRequest = onCloseFieldDoc
        ) { adaptiveInsets ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B1220))
                    .padding(
                        start = adaptiveInsets.leftSafeInset,
                        end = adaptiveInsets.rightSafeInset,
                        bottom = adaptiveInsets.effectiveBottomInset
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF111C2E))
                        .padding(
                            top = adaptiveInsets.topBarInset,
                            start = 8.dp,
                            end = 8.dp,
                            bottom = 4.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Dokumentasi Lapangan BPBD",
                        color = Color(0xFFF1F5F9),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                    IconButton(
                        onClick = onCloseFieldDoc,
                        modifier = Modifier.testTag("btn_close_field_doc_module")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup Dokumentasi Lapangan",
                            tint = Color(0xFFF1F5F9)
                        )
                    }
                }
                val fieldDocCtx = androidx.compose.ui.platform.LocalContext.current
                val activeIncidentId = remember(fieldDocCtx) {
                    val trcCode = runCatching {
                        com.example.data.repository.TrcRapidAssessmentRepository
                            .getInstance(fieldDocCtx).assessment.value.incidentCode.trim()
                    }.getOrDefault("")
                    val icsCode = runCatching {
                        com.example.data.repository.IncidentCommandRepository
                            .getInstance(fieldDocCtx).incidentCommand.value.id.trim()
                    }.getOrDefault("")
                    trcCode.ifBlank { icsCode }.ifBlank { "INCIDENT_AKTIF" }
                }
                FieldDocPanel(
                    officerNip = officerBadgeId,
                    officerName = officerName,
                    officerRole = officerRole,
                    incidentId = activeIncidentId,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (hasVerifiedOfficerSession && showShiftModule) {
        StandardFullScreenModalDialog(
            onDismissRequest = onCloseShift
        ) { adaptiveInsets ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0B1220))
                    .padding(
                        start = adaptiveInsets.leftSafeInset,
                        end = adaptiveInsets.rightSafeInset,
                        bottom = adaptiveInsets.effectiveBottomInset
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF111C2E))
                        .padding(
                            top = adaptiveInsets.topBarInset,
                            start = 8.dp,
                            end = 8.dp,
                            bottom = 4.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Shift Petugas Pusdalops",
                        color = Color(0xFFF1F5F9),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                    IconButton(
                        onClick = onCloseShift,
                        modifier = Modifier.testTag("btn_close_shift_module")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup Manajemen Shift Petugas",
                            tint = Color(0xFFF1F5F9)
                        )
                    }
                }
                ShiftPanel(
                    officerNip = officerBadgeId,
                    officerName = officerName,
                    officerRole = officerRole,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (hasVerifiedOfficerSession && showVolunteerModule) {
        Dialog(
            onDismissRequest = onCloseVolunteer,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            VolunteerCoordinationScreen(
                isOfficerLoggedIn = isOfficerLoggedIn,
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                onClose = onCloseVolunteer
            )
        }
    }

    if (hasVerifiedOfficerSession && showPoskoLogisticsModule) {
        Dialog(
            onDismissRequest = onClosePoskoLogistics,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            PoskoLogisticsManagementScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                onClose = onClosePoskoLogistics
            )
        }
    }

    if (hasVerifiedOfficerSession && showTrcCommandModule) {
        Dialog(
            onDismissRequest = onCloseTrcCommand,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                dialogWindow?.let { win ->
                    WindowCompat.setDecorFitsSystemWindows(win, false)
                    win.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
                    win.setLayout(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    win.addFlags(
                        WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS or
                            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    )
                    @Suppress("DEPRECATION")
                    win.clearFlags(
                        WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or
                            WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION or
                            WindowManager.LayoutParams.FLAG_DIM_BEHIND
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        win.attributes = win.attributes.apply {
                            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                            } else {
                                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                            }
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        win.isStatusBarContrastEnforced = false
                        win.isNavigationBarContrastEnforced = false
                    }
                    @Suppress("DEPRECATION")
                    win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
                    @Suppress("DEPRECATION")
                    run {
                        win.statusBarColor = android.graphics.Color.TRANSPARENT
                        win.navigationBarColor = android.graphics.Color.TRANSPARENT
                    }
                    WindowCompat.getInsetsController(win, win.decorView)?.apply {
                        isAppearanceLightStatusBars = false
                        isAppearanceLightNavigationBars = false
                    }
                    win.setDimAmount(0f)
                }
            }
            TrcCommandAndRapidAssessmentScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                initialSubTab = pendingTrcSubTab,
                highlightIcInstructionId = pendingIcInstructionId,
                onOpenDalaModule = onOpenDalaFromTrc,
                onOpenPoskoLogisticsModule = onOpenPoskoFromTrc,
                onClose = onCloseTrcCommand
            )
        }
    }

    if (hasVerifiedOfficerSession && showFourEyesSirenModule) {
        Dialog(
            onDismissRequest = onCloseFourEyesSiren,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            FourEyesSirenControlScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                onClose = onCloseFourEyesSiren
            )
        }
    }

    if (hasVerifiedOfficerSession && showEOfficeModule) {
        Dialog(
            onDismissRequest = onCloseEOffice,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            EOfficeSecretariatScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                initialMailId = pendingAutoOpenEOfficeMailId,
                onInitialMailConsumed = onEOfficeMailConsumed,
                currentDistrict = currentDistrict,
                onOpenKrbRtrwTab = onOpenKrbRtrwTab?.let { openTab ->
                    {
                        onCloseEOffice()
                        openTab()
                    }
                },
                onClose = onCloseEOffice
            )
        }
    }

    if (hasVerifiedOfficerSession && showTteInboxModule) {
        Dialog(
            onDismissRequest = onCloseTteInbox,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            TteInboxScreen(
                officerName = officerName,
                officerNip = officerBadgeId,
                officerRole = officerRole,
                currentDistrict = currentDistrict,
                initialRequestId = pendingAutoOpenTteRequestId,
                onOpenKrbRtrwTab = onOpenKrbRtrwTab?.let { openTab ->
                    {
                        onCloseTteInbox()
                        openTab()
                    }
                },
                onClose = onCloseTteInbox
            )
        }
    }

    if (hasVerifiedOfficerSession &&
        !isAdminSessionForTteNotification &&
        pendingTteRequests.isNotEmpty() &&
        !dismissedTtePopupSession &&
        !showTteInboxModule &&
        !showEOfficeModule
    ) {
        val latestPending = pendingTteRequests.first()
        AlertDialog(
            onDismissRequest = onDismissTtePopup,
            modifier = Modifier.testTag("dialog_popup_pending_tte"),
            icon = {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = "Notifikasi Dokumen Menunggu TTE",
                    tint = Color(0xFF059669),
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    text = "Permintaan TTE Masuk",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Anda memiliki ${pendingTteRequests.size} dokumen yang menunggu TTE.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Terbaru: ${latestPending.docTitle}\nPengaju: ${latestPending.requestedByName} (NIP. ${latestPending.requestedBy})",
                        fontSize = 11.5.sp,
                        color = Color(0xFF334155)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onOpenTteInboxFromPopup,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_popup_open_tte_inbox")
                ) {
                    Text("Buka Kotak Masuk TTE", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissTtePopup,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Nanti Saja", fontSize = 12.sp)
                }
            }
        )
    }
}

@Composable
internal fun OfficerDownloadVolunteerArchiveDialog(
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    coroutineScope: CoroutineScope,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val archivePurposeOptions = remember {
        listOf(
            "Arsip & Pelaporan Berjenjang kepada Pihak Berkompeten",
            "Dokumentasi Kegiatan Pengakhiran Waktu Penanggulangan Bencana",
            "Arsip Gabungan Pelaporan Berjenjang & Dokumentasi Pasca Tanggap Darurat"
        )
    }
    var selectedArchivePurpose by remember { mutableStateOf(archivePurposeOptions.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("dialog_download_volunteer_archive"),
        icon = {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0D9488),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "Unduh Daftar Data Seluruh Relawan",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Dokumen ini memuat daftar lengkap seluruh relawan kebencanaan terdaftar (NIK KTP 16 digit, Organisasi, Keahlian, Lokasi Posko, Waktu Check-in/Check-out, & Nomor Surat Tugas) untuk keperluan arsip resmi, pelaporan berjenjang kepada pihak berkompeten, serta dokumentasi pengakhiran waktu penanggulangan bencana.",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )

                Text(
                    text = "Pilih Peruntukan Dokumen:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                archivePurposeOptions.forEachIndexed { idx, purpose ->
                    val isSelected = selectedArchivePurpose == purpose
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) Color(0xFFF0FDFA) else Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, if (isSelected) Color(0xFF0D9488) else Color(0xFFCBD5E1)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedArchivePurpose = purpose }
                            .testTag("option_volunteer_archive_purpose_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.AutoMirrored.Filled.Assignment,
                                contentDescription = null,
                                tint = if (isSelected) Color(0xFF0D9488) else Color(0xFF64748B),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = purpose,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color(0xFF0F766E) else Color(0xFF334155)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val dialogMonthTag = remember {
                    SimpleDateFormat("yyyyMM", Locale.US).format(Date())
                }
                val dialogPurposeSlug = remember(selectedArchivePurpose) {
                    selectedArchivePurpose.take(18).uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9]+"), "_")
                }
                val dialogDirectoryTteSpec = TteDocumentDraftSpec(
                    documentKey = TteDocumentCategory.buildStableKey(
                        TteDocumentCategory.DIREKTORI_RELAWAN,
                        "${dialogMonthTag}_ALL_$dialogPurposeSlug"
                    ),
                    category = TteDocumentCategory.DIREKTORI_RELAWAN,
                    nomorSurat = "005/REL-DIR/BPBD-MMK/$dialogMonthTag",
                    docTitle = "Direktori Relawan Kebencanaan ($dialogMonthTag)",
                    perihal = "Arsip Direktori Relawan Kebencanaan ($selectedArchivePurpose)",
                    pengirimTujuan = "Pimpinan BPBD Kab. Mukomuko & Arsip Pelaporan Berjenjang",
                    generateDraftPdfFile = {
                        val allVols = try {
                            VolunteerDatabase.getInstance(context).volunteerDao().getAllVolunteersOnce()
                        } catch (_: Exception) {
                            emptyList()
                        }
                        VolunteerDirectoryExporter.generateDraftPdfFile(
                            context = context,
                            volunteers = allVols,
                            officerName = officerName,
                            officerNip = officerBadgeId,
                            officerRole = officerRole,
                            documentPurpose = selectedArchivePurpose
                        )
                    }
                )
                UniversalTteActionBar(
                    spec = dialogDirectoryTteSpec,
                    darkSurface = false,
                    compact = true
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val chosenPurpose = selectedArchivePurpose
                            onDismiss()
                            coroutineScope.launch {
                                VolunteerDirectoryExporter.exportAllVolunteersFromDbToPdf(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerBadgeId,
                                    officerRole = officerRole,
                                    documentPurpose = chosenPurpose
                                )
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("btn_dialog_export_all_volunteers_pdf")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Unduh PDF",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Button(
                        onClick = {
                            val chosenPurpose = selectedArchivePurpose
                            onDismiss()
                            coroutineScope.launch {
                                VolunteerDirectoryExporter.exportAllVolunteersFromDbToCsv(
                                    context = context,
                                    officerName = officerName,
                                    officerNip = officerBadgeId,
                                    officerRole = officerRole,
                                    documentPurpose = chosenPurpose
                                )
                            }
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("btn_dialog_export_all_volunteers_csv")
                    ) {
                        Icon(
                            imageVector = Icons.Default.TableChart,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Unduh CSV (Excel)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Tutup", fontSize = 11.5.sp)
            }
        }
    )
}

@Composable
internal fun OfficerFollowUpProofDialog(
    activeRep: CitizenDisasterReport,
    followUpNoteText: String,
    followUpStatusTarget: String,
    canValidateReports: Boolean,
    officerName: String,
    officerBadgeId: String,
    officerRole: String,
    coroutineScope: CoroutineScope,
    onFollowUpNoteChange: (String) -> Unit,
    onFollowUpStatusChange: (String) -> Unit,
    onUpdateReportStatus: (String, String) -> Unit,
    onUpdateReportStatusAndNotes: ((String, String, String) -> Unit)?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var capturedRawBitmap by remember(activeRep.id) { mutableStateOf<Bitmap?>(null) }
    var previewWatermarkedBitmap by remember(activeRep.id) { mutableStateOf<Bitmap?>(null) }
    var uploadedProofPhotoUrl by remember(activeRep.id) { mutableStateOf<String?>(null) }
    var isUploadingProofPhoto by remember(activeRep.id) { mutableStateOf(false) }
    var isProcessingCapturedPhoto by remember(activeRep.id) { mutableStateOf(false) }
    var proofUploadStatusMessage by remember(activeRep.id) { mutableStateOf<String?>(null) }
    var proofUploadSuccess by remember(activeRep.id) { mutableStateOf(false) }
    var pendingTrcCameraFilePath by rememberSaveable(activeRep.id) { mutableStateOf<String?>(null) }
    val pendingTrcCameraPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("sipagar_trc_camera_state", Context.MODE_PRIVATE)
    }

    val hasVerifiedProofInDialog = remember(
        activeRep.photoUri,
        activeRep.proofPhotoUri,
        activeRep.additionalNotes,
        followUpNoteText,
        uploadedProofPhotoUrl
    ) {
        ImageUtils.hasVerifiedTrcProofPhoto(
            photoUri = activeRep.photoUri,
            additionalNotes = followUpNoteText.ifBlank { activeRep.additionalNotes },
            sessionUploadedUri = uploadedProofPhotoUrl,
            proofPhotoUri = activeRep.proofPhotoUri
        )
    }

    val prepareWatermarkedPreview: (Bitmap) -> Unit = { rawBmp ->
        capturedRawBitmap = rawBmp
        val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
        val handlingTimeStr = sdf.format(Date())
        previewWatermarkedBitmap = ImageUtils.renderTrcProofWatermarkOnBitmap(
            source = rawBmp,
            latitude = activeRep.latitude,
            longitude = activeRep.longitude,
            handlingTime = handlingTimeStr,
            officerName = officerName,
            officerNip = officerBadgeId,
            locationLabel = "${activeRep.village}, Kec. ${activeRep.district}"
        )
        proofUploadStatusMessage = "Foto Full HD 1080p berhasil dipotret & diberi Watermark otomatis (GPS, Waktu, Nama Petugas). Tekan 'Upload' untuk menyimpan ke server."
        proofUploadSuccess = false
    }

    val trcCameraPreviewFallbackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        val effectiveBmp = bmp ?: ImageUtils.createFieldDocumentationBaseBitmap(
            disasterType = activeRep.disasterType,
            locationLabel = "${activeRep.village}, Kec. ${activeRep.district}"
        )
        prepareWatermarkedPreview(effectiveBmp)
    }

    val trcCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        val capturedPath = pendingTrcCameraFilePath
            ?: pendingTrcCameraPrefs.getString("pending_trc_camera_file_path", null)
        pendingTrcCameraFilePath = null
        pendingTrcCameraPrefs.edit().remove("pending_trc_camera_file_path").apply()

        if (success && !capturedPath.isNullOrBlank()) {
            isProcessingCapturedPhoto = true
            proofUploadStatusMessage = "Memproses foto resolusi Full HD 1080p & menanamkan watermark GPS TRC..."
            val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale.forLanguageTag("id-ID"))
            val handlingTimeStr = sdf.format(Date())
            val snapLat = activeRep.latitude
            val snapLon = activeRep.longitude
            val snapLoc = "${activeRep.village}, Kec. ${activeRep.district}"
            val snapOfficerName = officerName
            val snapOfficerNip = officerBadgeId

            coroutineScope.launch {
                val processed = withContext(Dispatchers.IO) {
                    val fullResBitmap = ImageUtils.decodeCapturedFileSafely(
                        filePath = capturedPath,
                        maxDimension = ImageUtils.OPTIMAL_MAX_DIMENSION
                    ) ?: return@withContext null
                    val watermarkedBitmap = ImageUtils.renderTrcProofWatermarkOnBitmap(
                        source = fullResBitmap,
                        latitude = snapLat,
                        longitude = snapLon,
                        handlingTime = handlingTimeStr,
                        officerName = snapOfficerName,
                        officerNip = snapOfficerNip,
                        locationLabel = snapLoc
                    )
                    try {
                        val outFile = File(capturedPath)
                        FileOutputStream(outFile).use { out ->
                            watermarkedBitmap.compress(
                                Bitmap.CompressFormat.JPEG,
                                ImageUtils.OPTIMAL_JPEG_QUALITY,
                                out
                            )
                        }
                    } catch (_: Exception) {
                    }
                    fullResBitmap to watermarkedBitmap
                }
                isProcessingCapturedPhoto = false
                if (processed != null) {
                    capturedRawBitmap = processed.first
                    previewWatermarkedBitmap = processed.second
                    proofUploadStatusMessage = "Foto Full HD 1080p (${processed.second.width}×${processed.second.height} px) berhasil dipotret & diberi Watermark TRC. Tekan 'Upload' untuk menyimpan ke server."
                    proofUploadSuccess = false
                } else {
                    Toast.makeText(
                        context,
                        "Gagal membaca hasil foto kamera 1080p, silakan ulangi pemotretan.",
                        Toast.LENGTH_SHORT
                    ).show()
                    proofUploadStatusMessage = "Gagal membaca hasil foto kamera. Silakan ulangi."
                }
            }
        }
    }

    val launchTrcLiveCamera: () -> Unit = {
        try {
            val photoFile = ImageUtils.createPersistentReportPhotoFile(context)
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                photoFile
            )
            pendingTrcCameraFilePath = photoFile.absolutePath
            pendingTrcCameraPrefs.edit()
                .putString("pending_trc_camera_file_path", photoFile.absolutePath)
                .commit()
            trcCameraLauncher.launch(contentUri)
        } catch (_: Exception) {
            pendingTrcCameraFilePath = null
            pendingTrcCameraPrefs.edit().remove("pending_trc_camera_file_path").apply()
            trcCameraPreviewFallbackLauncher.launch(null)
        }
    }

    val trcCameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            launchTrcLiveCamera()
        } else {
            Toast.makeText(
                context,
                "Izin kamera diperlukan untuk mengambil Foto Bukti Penanganan TRC resolusi HD 1080p.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val performUploadTrcProofPhoto: () -> Unit = {
        val sourceBmp = capturedRawBitmap ?: ImageUtils.createFieldDocumentationBaseBitmap(
            disasterType = activeRep.disasterType,
            locationLabel = "${activeRep.village}, Kec. ${activeRep.district}"
        )
        if (!isUploadingProofPhoto) {
            isUploadingProofPhoto = true
            proofUploadStatusMessage = "Sedang mengunggah Foto Bukti Penanganan TRC ke Cloud Storage... Jangan menutup aplikasi hingga muncul pesan 'Berhasil'."
            proofUploadSuccess = false
            coroutineScope.launch {
                val uploadRes = ImageUtils.processAndUploadTrcProofPhoto(
                    context = context,
                    rawBitmap = sourceBmp,
                    reportId = activeRep.id,
                    latitude = activeRep.latitude,
                    longitude = activeRep.longitude,
                    locationLabel = "${activeRep.village}, Kec. ${activeRep.district}",
                    officerName = officerName,
                    officerNip = officerBadgeId,
                    existingNotes = followUpNoteText.ifBlank { activeRep.additionalNotes }
                )
                previewWatermarkedBitmap = uploadRes.watermarkedBitmap
                if (uploadRes.success) {
                    uploadedProofPhotoUrl = uploadRes.uploadedPhotoUrl
                    onFollowUpNoteChange(uploadRes.updatedNotes)
                    proofUploadSuccess = true
                    proofUploadStatusMessage = uploadRes.message

                    val currentEffectiveStatus = CitizenReportStatusHelper.normalizeStatus(
                        followUpStatusTarget.ifBlank { activeRep.status }
                    )
                    val db = AppDatabase.getDatabase(context)
                    val repo = WeatherRepository(db.weatherDao())
                    repo.updateCitizenReportStatusAndNotes(
                        reportId = activeRep.id,
                        newStatus = currentEffectiveStatus,
                        notes = uploadRes.updatedNotes,
                        officerName = officerName,
                        officerNip = officerBadgeId,
                        officerRole = officerRole,
                        proofPhotoUri = uploadRes.uploadedPhotoUrl
                    )
                    Toast.makeText(
                        context,
                        "Berhasil! Foto Bukti Penanganan TRC tersimpan di citizen_disaster_reports. Tombol 'Selesai' kini aktif.",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    proofUploadSuccess = false
                    proofUploadStatusMessage = uploadRes.message
                    Toast.makeText(context, uploadRes.message, Toast.LENGTH_LONG).show()
                }
                isUploadingProofPhoto = false
            }
        }
    }

    val isTargetSelesai = followUpStatusTarget.equals("Selesai", ignoreCase = true)
    val canSaveDialog = !isUploadingProofPhoto && (!isTargetSelesai || hasVerifiedProofInDialog)

    AlertDialog(
        onDismissRequest = { if (!isUploadingProofPhoto) onDismiss() },
        icon = {
            Surface(
                shape = CircleShape,
                color = Color(0xFF15803D),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Assignment,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        },
        title = {
            Text(
                text = "Bukti Penanganan (Proof of Work) & Log TRC",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                textAlign = TextAlign.Center
            )
        },
        text = {
            val followUpKeyboardActions = rememberFormKeyboardActions()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Laporan: #${activeRep.id.takeLast(7)} • ${activeRep.disasterType}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF15803D)
                )
                Text(
                    text = "Lokasi: ${activeRep.village}, Kec. ${activeRep.district} • GPS: ${
                        String.format(Locale.US, "%.5f, %.5f", activeRep.latitude, activeRep.longitude)
                    }",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasVerifiedProofInDialog) Color(0xFFECFDF5) else Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, if (hasVerifiedProofInDialog) Color(0xFF10B981) else Color(0xFFF59E0B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (hasVerifiedProofInDialog) Icons.Default.Verified else Icons.Default.PhotoCamera,
                                contentDescription = null,
                                tint = if (hasVerifiedProofInDialog) Color(0xFF059669) else Color(0xFFD97706),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "1. Bukti Penanganan Lapangan (Proof of Work)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (hasVerifiedProofInDialog) Color(0xFF065F46) else Color(0xFF92400E)
                            )
                        }

                        Text(
                            text = "Foto 1 (Bukti GPS dari Warga) tetap tersimpan utuh. Foto Bukti Penanganan TRC di bawah ini disimpan terpisah sebagai Foto ke-2 (Work of Proof) ber-Watermark GPS, Waktu & Nama Petugas.",
                            fontSize = 10.sp,
                            lineHeight = 13.5.sp,
                            color = Color(0xFF334155)
                        )

                        if (previewWatermarkedBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 150.dp, max = 230.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF0F172A))
                                    .border(1.dp, Color(0xFF10B981), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    bitmap = previewWatermarkedBitmap!!.asImageBitmap(),
                                    contentDescription = "Pratinjau Foto Bukti Penanganan TRC Ber-Watermark",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 150.dp, max = 230.dp)
                                        .testTag("img_trc_proof_watermark_preview")
                                )
                            }
                        }

                        if (isUploadingProofPhoto) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .testTag("trc_proof_uploading_indicator")
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFFD97706)
                                )
                                Text(
                                    text = "Sedang mengunggah ke Cloud Storage... Jangan menutup aplikasi.",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB45309)
                                )
                            }
                        }

                        if (!proofUploadStatusMessage.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (proofUploadSuccess || hasVerifiedProofInDialog) Color(0xFFD1FAE5) else Color(0xFFFEF3C7),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = proofUploadStatusMessage!!,
                                    fontSize = 10.sp,
                                    lineHeight = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (proofUploadSuccess || hasVerifiedProofInDialog) Color(0xFF065F46) else Color(0xFF92400E),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val cameraGranted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (cameraGranted) {
                                        launchTrcLiveCamera()
                                    } else {
                                        trcCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                enabled = !isUploadingProofPhoto && !isProcessingCapturedPhoto,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .testTag("btn_dialog_capture_trc_proof_camera")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PhotoCamera,
                                    contentDescription = "Ambil Foto Bukti Penanganan",
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Ambil Foto Bukti",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Button(
                                onClick = performUploadTrcProofPhoto,
                                enabled = !isUploadingProofPhoto && !isProcessingCapturedPhoto,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hasVerifiedProofInDialog) Color(0xFF059669) else Color(0xFFD97706)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .testTag("btn_dialog_upload_trc_proof_photo")
                            ) {
                                Icon(
                                    imageVector = if (hasVerifiedProofInDialog) Icons.Default.CheckCircle else Icons.Default.CloudUpload,
                                    contentDescription = "Upload Bukti Penanganan TRC",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (hasVerifiedProofInDialog) "Ter-upload (Ulang)" else "Upload",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "2. Ubah Status Operasional:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                val allowedStatuses = if (canValidateReports) {
                    listOf("Diproses", "Divalidasi", "Selesai")
                } else {
                    listOf("Diproses")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allowedStatuses.forEach { st ->
                        val isSelesaiChip = st.equals("Selesai", ignoreCase = true)
                        val isChipLocked = isSelesaiChip && !hasVerifiedProofInDialog
                        val isSel = followUpStatusTarget.equals(st, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = when {
                                isChipLocked -> Color(0xFFE2E8F0)
                                isSel -> Color(0xFF15803D)
                                else -> Color(0xFFF1F5F9)
                            },
                            border = BorderStroke(1.dp, if (isSel && !isChipLocked) Color(0xFF15803D) else Color(0xFFCBD5E1)),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    if (isChipLocked) {
                                        Toast.makeText(
                                            context,
                                            "Validasi Keras SOP TRC: Ambil & Upload Foto Bukti Penanganan terlebih dahulu untuk memilih status 'Selesai'.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    } else {
                                        onFollowUpStatusChange(st)
                                    }
                                }
                        ) {
                            Text(
                                text = if (isChipLocked) "🔒 Selesai" else st,
                                fontSize = 11.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isChipLocked -> Color(0xFF94A3B8)
                                    isSel -> Color.White
                                    else -> Color(0xFF334155)
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "3. Catatan Tindak Lanjut Personel TRC:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = followUpNoteText,
                    onValueChange = onFollowUpNoteChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(105.dp)
                        .formScrollPadding(),
                    keyboardOptions = formDoneKeyboardOptions(),
                    keyboardActions = followUpKeyboardActions,
                    placeholder = {
                        Text(
                            "Contoh: Regu TRC Posko Ipuh diterjunkan dengan 2 perahu karet & 1 unit genset. Logistik sembako disalurkan ke posko darurat balai desa.",
                            fontSize = 11.sp
                        )
                    },
                    shape = RoundedCornerShape(8.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalStatus = CitizenReportStatusHelper.normalizeStatus(
                        followUpStatusTarget.ifBlank { activeRep.status }
                    )
                    if (finalStatus.equals("Selesai", ignoreCase = true) && !hasVerifiedProofInDialog) {
                        Toast.makeText(
                            context,
                            "Validasi Keras SOP TRC: Wajib mengunggah Foto Bukti Penanganan sebelum menutup laporan menjadi 'Selesai'.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@Button
                    }
                    val finalNote = followUpNoteText.trim()
                    if (!uploadedProofPhotoUrl.isNullOrBlank()) {
                        coroutineScope.launch {
                            val db = AppDatabase.getDatabase(context)
                            val repo = WeatherRepository(db.weatherDao())
                            repo.updateCitizenReportStatusAndNotes(
                                reportId = activeRep.id,
                                newStatus = finalStatus,
                                notes = finalNote,
                                officerName = officerName,
                                officerNip = officerBadgeId,
                                officerRole = officerRole,
                                proofPhotoUri = uploadedProofPhotoUrl
                            )
                        }
                    } else if (onUpdateReportStatusAndNotes != null) {
                        onUpdateReportStatusAndNotes(activeRep.id, finalStatus, finalNote)
                    } else {
                        onUpdateReportStatus(activeRep.id, finalStatus)
                    }
                    Toast.makeText(
                        context,
                        "Log tindak lanjut tersimpan resmi oleh $officerName (NIP. $officerBadgeId)",
                        Toast.LENGTH_SHORT
                    ).show()
                    onDismiss()
                },
                enabled = canSaveDialog,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D))
            ) {
                Text("Simpan Tindak Lanjut", fontSize = 11.sp)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = { if (!isUploadingProofPhoto) onDismiss() },
                enabled = !isUploadingProofPhoto
            ) {
                Text("Batal", fontSize = 11.sp)
            }
        }
    )
}

@Composable
internal fun OfficerSlaOverdueDialog(
    slaDialogMode: String,
    activeSlaMandate: SlaDelegationMandateEntity?,
    overdueSlaReports: List<CitizenDisasterReport>,
    activeSlaReport: CitizenDisasterReport,
    kalaksaReasonInput: String,
    isSavingKalaksaReason: Boolean,
    officerRole: String,
    officerBadgeId: String,
    allowedSlaRoles: Set<String>,
    isDemoSessionActive: Boolean,
    isSandboxModeActive: Boolean,
    slaDao: WeatherDao,
    coroutineScope: CoroutineScope,
    onSelectReport: (String) -> Unit,
    onReasonInputChange: (String) -> Unit,
    onSavingChange: (Boolean) -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val delegatedMandate = if (slaDialogMode == "DELEGATED") activeSlaMandate else null
    AlertDialog(
        onDismissRequest = { /* Wajib diisi, tidak dapat ditutup */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        ),
        title = {
            Text(
                text = "TANGGAPAN WAJIB KALAKSA",
                fontWeight = FontWeight.Bold,
                color = Color(0xFFB91C1C)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (delegatedMandate != null) {
                    val endHour = remember(delegatedMandate.expiresAt) {
                        SimpleDateFormat("HH:mm 'WIB' (dd MMM)", Locale.forLanguageTag("id-ID"))
                            .format(Date(delegatedMandate.expiresAt))
                    }
                    Surface(
                        color = Color(0xFFFFF7ED),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFFEA580C)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Didelegasikan oleh Kalaksa ${delegatedMandate.delegatorName} — Mandat ${delegatedMandate.mandateId}, berlaku s.d. $endHour",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF9A3412),
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                Text(
                    text = "${overdueSlaReports.size} laporan warga melewati SLA 25 menit sejak diterima hingga SPT terbit.",
                    style = MaterialTheme.typography.bodySmall
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(overdueSlaReports, key = { it.id }) { item ->
                        FilterChip(
                            selected = item.id == activeSlaReport.id,
                            onClick = { onSelectReport(item.id) },
                            label = { Text("${item.disasterType} #${item.id.takeLast(5)}") }
                        )
                    }
                }
                Text(
                    text = "Lokasi: Desa ${activeSlaReport.village}, Kec. ${activeSlaReport.district}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = kalaksaReasonInput,
                    onValueChange = onReasonInputChange,
                    label = { Text("Alasan Keterlambatan SLA (Wajib min. 10 karakter)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val trimmed = kalaksaReasonInput.trim()
            Button(
                enabled = !isSavingKalaksaReason && trimmed.length >= 10,
                onClick = {
                    val isAuthorizedDirect = officerRole.trim().lowercase() in allowedSlaRoles
                    val isAuthorizedDelegated = delegatedMandate != null &&
                        officerBadgeId.trim().equals(delegatedMandate.delegateNip.trim(), ignoreCase = true) &&
                        delegatedMandate.scope.contains("SLA_REASON", ignoreCase = true) &&
                        delegatedMandate.expiresAt > System.currentTimeMillis()
                    if (!isAuthorizedDirect && !isAuthorizedDelegated) return@Button
                    val targetId = activeSlaReport.id
                    val now = System.currentTimeMillis()
                    val actingNip = officerBadgeId.trim()
                    val effectiveKalaksaNip = delegatedMandate?.delegatorNip ?: actingNip
                    val effectiveDelegationId = delegatedMandate?.mandateId
                    onSavingChange(true)
                    coroutineScope.launch(Dispatchers.IO) {
                        slaDao.updateKalaksaReason(
                            reportId = targetId,
                            reason = trimmed,
                            now = now,
                            nip = effectiveKalaksaNip,
                            slaActedByNip = actingNip,
                            slaDelegationId = effectiveDelegationId
                        )
                        if (!isDemoSessionActive && !isSandboxModeActive) {
                            runCatching {
                                val payload = mutableMapOf<String, Any>(
                                    "kalaksaReason" to trimmed,
                                    "kalaksaReasonAt" to now,
                                    "kalaksaNip" to effectiveKalaksaNip,
                                    "slaActedByNip" to actingNip,
                                    "handledByOfficerRole" to officerRole.trim(),
                                    "updatedAt" to now
                                )
                                effectiveDelegationId?.let { payload["slaDelegationId"] = it }
                                FirestoreHelper.getFirestoreOrThrow(context).getOrNull()
                                    ?.collection("citizen_disaster_reports")
                                    ?.document(targetId)
                                    ?.setMergeWithVersion(payload)
                            }
                        }
                        withContext(Dispatchers.Main) {
                            onSaved()
                        }
                    }
                }
            ) {
                Text("Kirim Tanggapan")
            }
        }
    )
}
