package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.auth.AuthManager
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.EOfficeRepository
import com.example.data.repository.TteApprovalRepository
import com.example.model.EOfficeOfficerOption
import com.example.model.SignatureRequestRecord
import com.example.model.TteDocumentCategory
import com.example.model.TteDocumentDraftSpec
import com.example.security.UserRole
import com.example.util.DisplayScaleLockHelper
import kotlinx.coroutines.launch

/**
 * Panel & tombol alur persetujuan Tanda Tangan Elektronik (TTE) QR Code universal
 * untuk seluruh dokumen resmi BPBD (SPT TRC, Surat Jalan Logistik, Surat Tugas Relawan,
 * Laporan Harian, Laporan DaLA, Berita Acara Stock Opname, Tren Bencana, Direktori Relawan, SOP).
 *
 * Prinsip Keamanan & Anti-Tabrakan UI:
 * - TTE QR tidak pernah menempel otomatis pada draf; harus diajukan & disetujui Pejabat via 2FA.
 * - Menampilkan status live: Belum TTE -> Menunggu Persetujuan -> TTE Sah (+ Buka PDF TTE & Verifikasi) / Ditolak.
 * - Seluruh tombol & badge memiliki jarak bersih (`spacedBy(8.dp)`), tinggi minimal `48.dp`, dan `maxLines` aman.
 */
@Composable
fun UniversalTteActionBar(
    spec: TteDocumentDraftSpec,
    modifier: Modifier = Modifier,
    darkSurface: Boolean = true,
    compact: Boolean = false
) {
    val context = LocalContext.current
    val officerAuth = remember { OfficerAuthManager(context) }
    val isOfficerActive = officerAuth.isOfficerLoggedIn()
    if (!isOfficerActive) return

    val tteRepo = remember { TteApprovalRepository.getInstance(context) }
    val allRequests by tteRepo.allRequests.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        tteRepo.startRealtimeListener()
    }

    val latestRequest: SignatureRequestRecord? = remember(allRequests, spec.documentKey) {
        allRequests.firstOrNull { it.mailId.equals(spec.documentKey, ignoreCase = true) }
    }

    var showSubmitDialog by remember { mutableStateOf(false) }
    var verifyDocId by remember { mutableStateOf<String?>(null) }

    val openSignedPdf: (String) -> Unit = { url ->
        if (url.isBlank()) {
            Toast.makeText(context, "Tautan PDF TTE Sah belum tersedia.", Toast.LENGTH_SHORT).show()
        } else {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }.onFailure {
                Toast.makeText(
                    context,
                    "Tidak ditemukan aplikasi penampil PDF untuk membuka berkas TTE Sah.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val containerBg = if (darkSurface) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val textPrimary = if (darkSurface) Color.White else Color(0xFF0F172A)
    val textSecondary = if (darkSurface) Color(0xFF94A3B8) else Color(0xFF475569)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("tte_action_bar_${spec.category.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when {
            latestRequest == null -> {
                Button(
                    onClick = { showSubmitDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF15803D),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_ajukan_tte_${spec.category.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Draw,
                        contentDescription = "Ajukan TTE Pejabat",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (compact) "Ajukan TTE Pejabat" else "Ajukan TTE QR Pejabat (${TteDocumentCategory.toDisplayLabel(spec.category)})",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            latestRequest.isPending -> {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (darkSurface) Color(0xFF451A03) else Color(0xFFFFFBEB),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.HourglassTop,
                            contentDescription = "Menunggu Persetujuan TTE",
                            tint = if (darkSurface) Color(0xFFFDE68A) else Color(0xFFB45309),
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Menunggu Persetujuan TTE Pejabat",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (darkSurface) Color(0xFFFDE68A) else Color(0xFF92400E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tujuan: ${latestRequest.targetSignatoryName.ifBlank { latestRequest.targetSignatory }} • ${latestRequest.nomorSurat.ifBlank { spec.nomorSurat }}",
                                fontSize = 10.5.sp,
                                color = if (darkSurface) Color(0xFFFEF3C7) else Color(0xFF78350F),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            latestRequest.isApproved -> {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (darkSurface) Color(0xFF052E16) else Color(0xFFECFDF5),
                    border = BorderStroke(1.dp, Color(0xFF22C55E)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = "TTE QR Sah",
                                tint = if (darkSurface) Color(0xFF86EFAC) else Color(0xFF15803D),
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Disetujui & TTE QR Sah",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (darkSurface) Color(0xFF86EFAC) else Color(0xFF166534),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Pejabat: ${latestRequest.targetSignatoryName} • 2FA ${latestRequest.authFactor.ifBlank { "VERIFIED" }}",
                                    fontSize = 10.5.sp,
                                    color = if (darkSurface) Color(0xFFDCFCE7) else Color(0xFF14532D),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { openSignedPdf(latestRequest.signedPdfUrl.ifBlank { latestRequest.pdfUrl }) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF15803D),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_open_signed_tte_${spec.category.lowercase()}")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Buka PDF TTE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = { verifyDocId = latestRequest.docId },
                                border = BorderStroke(1.dp, Color(0xFF22C55E)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_verify_signed_tte_${spec.category.lowercase()}")
                            ) {
                                Icon(
                                    Icons.Default.QrCode2,
                                    contentDescription = null,
                                    tint = if (darkSurface) Color(0xFF86EFAC) else Color(0xFF15803D),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Verifikasi TTE",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (darkSurface) Color(0xFF86EFAC) else Color(0xFF15803D),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            latestRequest.isRejected -> {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (darkSurface) Color(0xFF450A0A) else Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFEF4444)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cancel,
                                contentDescription = "Pengajuan TTE Ditolak",
                                tint = if (darkSurface) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Pengajuan TTE Ditolak (${latestRequest.targetSignatoryName})",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (darkSurface) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Alasan: ${latestRequest.rejectionReason.ifBlank { "Perlu perbaikan dokumen" }}",
                                    fontSize = 10.5.sp,
                                    color = if (darkSurface) Color(0xFFFECACA) else Color(0xFF7F1D1D),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = { showSubmitDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFD97706),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_reapply_tte_${spec.category.lowercase()}")
                        ) {
                            Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Ajukan Ulang TTE Pejabat",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            else -> {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = containerBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Status TTE: ${latestRequest.status}",
                        fontSize = 11.sp,
                        color = textSecondary,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }

    if (showSubmitDialog) {
        UniversalTteSubmissionDialog(
            spec = spec,
            onDismiss = { showSubmitDialog = false },
            onSubmittedSuccess = {
                showSubmitDialog = false
            }
        )
    }

    verifyDocId?.let { docId ->
        Dialog(
            onDismissRequest = { verifyDocId = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            DocumentVerificationScreen(
                initialDocIdOrUrl = docId,
                onClose = { verifyDocId = null }
            )
        }
    }
}

/**
 * Dialog Universal Pengajuan TTE Pejabat untuk seluruh dokumen resmi BPBD.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversalTteSubmissionDialog(
    spec: TteDocumentDraftSpec,
    onDismiss: () -> Unit,
    onSubmittedSuccess: (SignatureRequestRecord) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val officerAuth = remember { OfficerAuthManager(context) }
    val eOfficeRepo = remember { EOfficeRepository.getInstance(context) }
    val tteRepo = remember { TteApprovalRepository.getInstance(context) }

    val allOfficers by eOfficeRepo.officers.collectAsStateWithLifecycle()
    val requiresFirebaseAuth by tteRepo.requiresFirebaseAuth.collectAsStateWithLifecycle()

    val authorizedSignatories = remember(allOfficers) {
        allOfficers.filter { UserRole.canSignTte(it.role) }
            .ifEmpty {
                officerAuth.getOfficerRoster()
                    .filter { UserRole.canSignTte(it.role) }
                    .map {
                        EOfficeOfficerOption(
                            id = it.id,
                            nip = it.nip,
                            fullName = it.fullName,
                            role = it.role,
                            unit = it.unit
                        )
                    }
            }
    }

    var selectedSignatory by remember(authorizedSignatories) {
        mutableStateOf(
            authorizedSignatories.firstOrNull {
                it.role.contains("Pengawas", ignoreCase = true) ||
                    it.role.contains("Kalak", ignoreCase = true) ||
                    it.role.contains("Manajer", ignoreCase = true)
            } ?: authorizedSignatories.firstOrNull()
        )
    }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var isLinkingGoogle by remember { mutableStateOf(false) }
    var inlineError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = Color(0xFF0F172A),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Draw,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Ajukan TTE QR Pejabat",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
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
                    color = Color(0xFF162032),
                    border = BorderStroke(1.dp, Color(0xFF283548)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF0C4A6E)
                        ) {
                            Text(
                                text = TteDocumentCategory.toDisplayLabel(spec.category),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFBAE6FD),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = spec.docTitle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (spec.nomorSurat.isNotBlank()) {
                            Text(
                                text = "No. Dokumen: ${spec.nomorSurat}",
                                fontSize = 10.5.sp,
                                color = Color(0xFF38BDF8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (spec.perihal.isNotBlank()) {
                            Text(
                                text = spec.perihal,
                                fontSize = 10.5.sp,
                                color = Color(0xFFCBD5E1),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (requiresFirebaseAuth) {
                    EOfficeConfidentialAuthBanner(
                        isLoading = isLinkingGoogle,
                        onConnectGoogleClick = {
                            val activity = DisplayScaleLockHelper.findActivity(context)
                            if (activity == null) {
                                Toast.makeText(
                                    context,
                                    "Konteks Activity tidak tersedia untuk membuka Google Sign-In.",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@EOfficeConfidentialAuthBanner
                            }
                            isLinkingGoogle = true
                            scope.launch {
                                val res = AuthManager.getInstance(context).signInWithGoogle(activity)
                                isLinkingGoogle = false
                                res.onSuccess {
                                    tteRepo.startRealtimeListener()
                                    eOfficeRepo.startRealtimeListeners()
                                    inlineError = null
                                    Toast.makeText(
                                        context,
                                        "Akun Google Petugas terhubung. Silakan lanjutkan pengajuan TTE.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    inlineError = err.message ?: "Gagal menghubungkan Akun Google Petugas."
                                }
                            }
                        }
                    )
                }

                Text(
                    text = "Pilih ASN / Pejabat Penandatangan (Manajer / Kalak / Pengawas / Sekretaris):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFCBD5E1)
                )

                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { if (!isSubmitting) dropdownExpanded = !dropdownExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = selectedSignatory?.let { "${it.fullName} (${it.role})" }
                            ?: "Belum ada pejabat berwenang",
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded)
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF38BDF8),
                            unfocusedBorderColor = Color(0xFF334155),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = Color(0xFF162032),
                            unfocusedContainerColor = Color(0xFF162032)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = !isSubmitting)
                            .testTag("dropdown_universal_tte_signatory")
                    )

                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        authorizedSignatories.forEach { officer ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = officer.fullName,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${officer.role} • NIP. ${officer.nip}",
                                            fontSize = 10.sp,
                                            color = Color(0xFF64748B),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                },
                                onClick = {
                                    selectedSignatory = officer
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF0C4A6E).copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Draf PDF akan dikompresi otomatis (maks. 2 MB) dan dikirim ke Kotak Masuk TTE Pejabat. QR Code TTE baru ditempel setelah Pejabat menyetujui via Biometrik/PIN pribadi.",
                        fontSize = 10.sp,
                        color = Color(0xFFBAE6FD),
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                if (!inlineError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF450A0A),
                        border = BorderStroke(1.dp, Color(0xFFEF4444)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = inlineError.orEmpty(),
                            fontSize = 10.5.sp,
                            color = Color(0xFFFCA5A5),
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal", color = Color(0xFF94A3B8), fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = selectedSignatory
                    if (target == null) {
                        inlineError = "Harap pilih ASN/Pejabat penandatangan terlebih dahulu."
                        return@Button
                    }
                    isSubmitting = true
                    inlineError = null
                    scope.launch {
                        val res = tteRepo.submitDocumentForTteApproval(
                            spec = spec,
                            targetSignatory = target,
                            actorName = officerAuth.getOfficerName().ifBlank { "Petugas Pusdalops-PB" },
                            actorNip = officerAuth.getOfficerBadgeId(),
                            actorRole = officerAuth.getOfficerRole()
                        )
                        isSubmitting = false
                        res.onSuccess { created ->
                            Toast.makeText(
                                context,
                                "Pengajuan TTE terkirim ke ${target.fullName} (Menunggu Persetujuan).",
                                Toast.LENGTH_LONG
                            ).show()
                            onSubmittedSuccess(created)
                        }.onFailure { err ->
                            inlineError = err.message ?: "Gagal mengirim pengajuan TTE."
                        }
                    }
                },
                enabled = !isSubmitting && selectedSignatory != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF15803D),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_submit_universal_tte")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Mengirim...", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                } else {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Kirim Pengajuan TTE", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
            }
        }
    )
}
