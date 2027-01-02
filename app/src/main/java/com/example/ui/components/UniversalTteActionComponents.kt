package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
 * Helper terpusat untuk mengajukan Tanda Tangan Elektronik (TTE) secara otomatis (1-Klik)
 * saat petugas menyimpan, mengarsipkan, atau mencetak dokumen resmi.
 * - Jika dokumen sudah memiliki pengajuan PENDING atau APPROVED untuk `spec.documentKey`, tidak mengajukan ulang.
 * - Mendukung dokumen Multi-Penandatangan (2–4 kolom) maupun 1 Penandatangan secara otomatis.
 */
suspend fun autoSubmitTteSpecIfNeeded(
    context: android.content.Context,
    spec: TteDocumentDraftSpec
): Result<List<SignatureRequestRecord>> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    val officerAuth = OfficerAuthManager(context)
    if (!officerAuth.isOfficerLoggedIn()) {
        return@withContext Result.failure(IllegalStateException("Hanya Petugas Resmi yang dapat mengajukan TTE."))
    }
    val tteRepo = TteApprovalRepository.getInstance(context)
    val eOfficeRepo = EOfficeRepository.getInstance(context)

    val existing = tteRepo.allRequests.value.filter {
        it.mailId.equals(spec.documentKey, ignoreCase = true) && (it.isPending || it.isApproved)
    }
    if (existing.isNotEmpty()) {
        return@withContext Result.success(existing)
    }

    val allOfficers = eOfficeRepo.officers.value
    val authorizedSignatories = (
        allOfficers.filter { UserRole.canSignTte(it.role) } +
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
        ).distinctBy { SignatureRequestRecord.normalizeNip(it.nip).ifBlank { it.fullName } }

    val actorName = officerAuth.getOfficerName().ifBlank { "Petugas Pusdalops-PB" }
    val actorNip = officerAuth.getOfficerBadgeId()
    val actorRole = officerAuth.getRawStoredRoleFromPrefs().ifBlank { officerAuth.getOfficerRole() }
    val isDemoOrSandbox = officerAuth.isDemoSession() ||
        com.example.training.SandboxTrainingManager.isSandboxModeActive()
    val isAdminAuditSession = !isDemoOrSandbox && officerAuth.isAdministratorSessionActive()
    val isMasterAdmin = !isDemoOrSandbox && officerAuth.isAdminLoggedIn()
    val isLaporanHarianDoc = spec.category.trim().equals(TteDocumentCategory.LAPORAN_HARIAN, ignoreCase = true)
    if (!UserRole.canRequestTteForDocument(
            role = actorRole,
            category = spec.category,
            isAdminSessionActive = isAdminAuditSession,
            isMasterAdminLoggedIn = isMasterAdmin
        )
    ) {
        return@withContext Result.failure(
            SecurityException(
                if (isLaporanHarianDoc) {
                    "Tertib Administrasi: Pengajuan QR TTE Laporan Harian Pusdalops hanya dapat dilakukan oleh Operator Pusdalops atau Sesi Admin untuk Audit."
                } else {
                    "Pengajuan QR TTE hanya dapat dilakukan oleh akun Petugas Resmi BPBD."
                }
            )
        )
    }

    val multiTargets = TteDocumentCategory.resolveDefaultSignatoryTargets(context, spec)
    if (multiTargets.size >= 2) {
        val selections = multiTargets.map { target ->
            val cleanNip = SignatureRequestRecord.normalizeNip(target.nip)
            val matched = authorizedSignatories.firstOrNull {
                cleanNip.isNotBlank() && SignatureRequestRecord.normalizeNip(it.nip).equals(cleanNip, ignoreCase = true)
            } ?: authorizedSignatories.firstOrNull {
                val coreName = target.fullName.substringBefore(",").trim()
                coreName.length >= 4 && it.fullName.contains(coreName, ignoreCase = true)
            } ?: EOfficeOfficerOption(
                id = "SLOT_${target.slotKey}",
                nip = cleanNip.ifBlank { "197906072006041011" },
                fullName = target.fullName.ifBlank { target.roleLabel },
                role = target.role.ifBlank { "Pengawas" },
                unit = target.roleLabel
            )
            target to matched
        }
        return@withContext tteRepo.submitMultiSignatoryDocumentForTteApproval(
            spec = spec,
            signatoryAssignments = selections,
            actorName = actorName,
            actorNip = actorNip,
            actorRole = actorRole
        )
    } else {
        val isDevDoc = spec.isDeveloperPersonalDocument ||
            TteDocumentCategory.isDeveloperDocumentKey(spec.documentKey, spec.category)
        val isFormRapidDoc = TteDocumentCategory.isFormRapidTrc(spec.documentKey, spec.category)
        val presetSingleTarget = spec.signatoryTargets.firstOrNull()
        val defaultSignatory = when {
            isDevDoc -> {
                authorizedSignatories.firstOrNull {
                    SignatureRequestRecord.normalizeNip(it.nip) == "197401282006041006" ||
                        it.fullName.contains("HITATUN", ignoreCase = true) ||
                        it.role.contains("Manajer", ignoreCase = true)
                } ?: authorizedSignatories.firstOrNull() ?: EOfficeOfficerOption(
                    id = "DEV_ARSITEK_SISTEM",
                    nip = "197401282006041006",
                    fullName = TteDocumentCategory.DEVELOPER_PERSONAL_NAME,
                    role = "Manajer Pusdalops-PB",
                    unit = TteDocumentCategory.DEVELOPER_JABATAN_LABEL
                )
            }
            isFormRapidDoc -> {
                val presetNip = SignatureRequestRecord.normalizeNip(presetSingleTarget?.nip.orEmpty())
                val matchedPreset = if (presetNip.isNotBlank()) {
                    authorizedSignatories.firstOrNull {
                        SignatureRequestRecord.normalizeNip(it.nip).equals(presetNip, ignoreCase = true)
                    } ?: EOfficeOfficerOption(
                        id = "KETUA_TRC_${presetNip.takeLast(6)}",
                        nip = presetNip,
                        fullName = presetSingleTarget?.fullName?.ifBlank { "Ketua TRC BPBD Kab. Mukomuko" }
                            ?: "Ketua TRC BPBD Kab. Mukomuko",
                        role = TteDocumentCategory.KETUA_TRC_JABATAN_LABEL,
                        unit = TteDocumentCategory.KETUA_TRC_JABATAN_LABEL
                    )
                } else {
                    null
                }
                matchedPreset
                    ?: authorizedSignatories.firstOrNull {
                        it.role.contains("TRC", ignoreCase = true)
                    }
                    ?: authorizedSignatories.firstOrNull()
                    ?: EOfficeOfficerOption(
                        id = "SIGNATORY_DEFAULT_KETUA_TRC",
                        nip = "KETUA_TRC_BPBD_MMK",
                        fullName = presetSingleTarget?.fullName?.ifBlank { "Ketua TRC BPBD Kab. Mukomuko" }
                            ?: "Ketua TRC BPBD Kab. Mukomuko",
                        role = TteDocumentCategory.KETUA_TRC_JABATAN_LABEL,
                        unit = TteDocumentCategory.KETUA_TRC_JABATAN_LABEL
                    )
            }
            else -> {
                authorizedSignatories.firstOrNull {
                    it.role.contains("Pengawas", ignoreCase = true) ||
                        it.role.contains("Kalak", ignoreCase = true) ||
                        it.role.contains("Manajer", ignoreCase = true)
                } ?: authorizedSignatories.firstOrNull() ?: EOfficeOfficerOption(
                    id = "SIGNATORY_DEFAULT_KALAKSA",
                    nip = "197906072006041011",
                    fullName = "RURI IRWANDI, ST, MT",
                    role = "Pengawas",
                    unit = "Kepala Pelaksana BPBD Kab. Mukomuko"
                )
            }
        }
        return@withContext tteRepo.submitDocumentForTteApproval(
            spec = spec,
            targetSignatory = defaultSignatory,
            actorName = actorName,
            actorNip = actorNip,
            actorRole = actorRole
        ).map { listOf(it) }
    }
}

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

    val documentRequests: List<SignatureRequestRecord> = remember(allRequests, spec.documentKey) {
        allRequests.filter { it.mailId.equals(spec.documentKey, ignoreCase = true) }
    }
    val resolvedMultiSignatories = remember(spec.documentKey, spec.category, spec.signatoryTargets, context) {
        TteDocumentCategory.resolveDefaultSignatoryTargets(context, spec)
    }
    val isMultiSignatoryDoc = resolvedMultiSignatories.size >= 2
    val isDevPersonalDoc = remember(spec) {
        spec.isDeveloperPersonalDocument ||
            TteDocumentCategory.isDeveloperDocumentKey(spec.documentKey, spec.category)
    }
    val isFormRapidDoc = remember(spec) {
        TteDocumentCategory.isFormRapidTrc(spec.documentKey, spec.category)
    }

    val latestRequest: SignatureRequestRecord? = remember(documentRequests) {
        documentRequests.firstOrNull()
    }
    val approvedRequests: List<SignatureRequestRecord> = remember(documentRequests) {
        documentRequests.filter { it.isApproved }
    }
    val pendingRequests: List<SignatureRequestRecord> = remember(documentRequests) {
        documentRequests.filter { it.isPending }
    }
    val latestApprovedPdfRequest: SignatureRequestRecord? = remember(approvedRequests) {
        approvedRequests.maxByOrNull { it.approvedAtMillis }
    }

    var showSubmitDialog by remember { mutableStateOf(false) }
    var isQuickSubmitting by remember { mutableStateOf(false) }
    var verifyDocId by remember { mutableStateOf<String?>(null) }
    var revokeTargetRequest by remember { mutableStateOf<SignatureRequestRecord?>(null) }
    var isRevoking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val activeOfficerRole = remember(isOfficerActive) {
        officerAuth.getRawStoredRoleFromPrefs().ifBlank { officerAuth.getOfficerRole() }
    }
    val isLaporanHarianDoc = remember(spec.category) {
        spec.category.trim().equals(TteDocumentCategory.LAPORAN_HARIAN, ignoreCase = true)
    }
    val isDemoOrSandboxSession = remember(isOfficerActive) {
        officerAuth.isDemoSession() || com.example.training.SandboxTrainingManager.isSandboxModeActive()
    }
    val isAdminAuditSession = remember(isOfficerActive, isDemoOrSandboxSession) {
        !isDemoOrSandboxSession && officerAuth.isAdministratorSessionActive()
    }
    val isMasterAdmin = remember(isOfficerActive, isDemoOrSandboxSession) {
        !isDemoOrSandboxSession && officerAuth.isAdminLoggedIn()
    }
    val isAdminAuditAccessActive = remember(
        isOfficerActive,
        isLaporanHarianDoc,
        activeOfficerRole,
        isAdminAuditSession,
        isMasterAdmin
    ) {
        isOfficerActive &&
            isLaporanHarianDoc &&
            (isAdminAuditSession || isMasterAdmin) &&
            (!UserRole.canRequestTte(activeOfficerRole) || isMasterAdmin)
    }
    val canRequestTte = remember(
        isOfficerActive,
        activeOfficerRole,
        spec.category,
        isAdminAuditSession,
        isMasterAdmin
    ) {
        isOfficerActive && UserRole.canRequestTteForDocument(
            role = activeOfficerRole,
            category = spec.category,
            isAdminSessionActive = isAdminAuditSession,
            isMasterAdminLoggedIn = isMasterAdmin
        )
    }
    val canRevoke = remember(activeOfficerRole) {
        UserRole.canRevokeDocument(activeOfficerRole)
    }

    val openSignedPdf: (String) -> Unit = { url ->
        if (url.isBlank() && spec.category != com.example.model.TteDocumentCategory.PETA_CUACA_15_KECAMATAN) {
            Toast.makeText(context, "Tautan PDF TTE Sah belum tersedia.", Toast.LENGTH_SHORT).show()
        } else {
            scope.launch {
                val localFile: java.io.File? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    if (spec.category == com.example.model.TteDocumentCategory.PETA_CUACA_15_KECAMATAN) {
                        try {
                            spec.generateDraftPdfFile()
                        } catch (_: Throwable) {
                            null
                        }
                    } else if (url.isNotBlank()) {
                        com.example.util.SuratKeluarPdfGenerator.downloadUrlToCachedFile(
                            context = context,
                            sourceUrl = url,
                            cacheSubDir = "tte_open_cache",
                            filePrefix = "tte_sah"
                        ).getOrNull()
                    } else {
                        null
                    }
                }
                if (localFile != null && localFile.exists() && localFile.length() > 128L) {
                    val safeFileName = "TTE_SAH_${spec.nomorSurat.replace(Regex("[^A-Za-z0-9_.-]"), "_")}.pdf"
                    com.example.util.PdfGenerator.openOrSharePdfFallback(
                        context = context,
                        jobName = safeFileName,
                        pdfBytes = localFile.readBytes()
                    )
                } else if (url.isNotBlank()) {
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
        if (isAdminAuditAccessActive) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (darkSurface) Color(0xFF0C4A6E).copy(alpha = 0.55f) else Color(0xFFE0F2FE),
                border = BorderStroke(1.dp, if (darkSurface) Color(0xFF38BDF8) else Color(0xFF0284C7)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("banner_tte_admin_audit_laporan_harian")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.VerifiedUser,
                        contentDescription = "Mode Audit Sesi Admin QR TTE",
                        tint = if (darkSurface) Color(0xFF7DD3FC) else Color(0xFF0369A1),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Mode Audit Sesi Admin: Pengajuan QR TTE Laporan Harian Pusdalops dibuka untuk keperluan Audit.",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (darkSurface) Color(0xFFE0F2FE) else Color(0xFF0C4A6E),
                        lineHeight = 14.sp
                    )
                }
            }
        }
        when {
            documentRequests.isEmpty() -> {
                if (canRequestTte) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (isQuickSubmitting) return@Button
                                isQuickSubmitting = true
                                scope.launch {
                                    val res = autoSubmitTteSpecIfNeeded(context, spec)
                                    isQuickSubmitting = false
                                    res.onSuccess { list ->
                                        val count = list.size
                                        val targetLabel = if (isFormRapidDoc) {
                                            "Ketua TRC (${list.firstOrNull()?.targetSignatoryName ?: TteDocumentCategory.KETUA_TRC_JABATAN_LABEL})"
                                        } else {
                                            list.firstOrNull()?.targetSignatoryName ?: "Pejabat"
                                        }
                                        val msg = if (count >= 2) {
                                            "TTE 1-Klik terkirim sekaligus ke $count Pejabat Penandatangan."
                                        } else {
                                            "TTE 1-Klik terkirim ke Kotak Masuk $targetLabel."
                                        }
                                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    }.onFailure {
                                        // Fallback ke dialog pemilihan manual apabila butuh tautan akun Google atau kustomisasi
                                        showSubmitDialog = true
                                    }
                                }
                            },
                            enabled = !isQuickSubmitting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF15803D),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_ajukan_tte_${spec.category.lowercase()}")
                        ) {
                            if (isQuickSubmitting) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Draw,
                                    contentDescription = if (isFormRapidDoc) "Ajukan TTE Ketua TRC 1-Klik" else "Ajukan TTE Pejabat 1-Klik",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            val btnLabel = when {
                                isQuickSubmitting -> "Mengajukan TTE 1-Klik..."
                                isMultiSignatoryDoc && compact ->
                                    "Ajukan TTE 1-Klik (${resolvedMultiSignatories.size} Pejabat)"
                                isMultiSignatoryDoc ->
                                    "Ajukan TTE QR 1-Klik (${resolvedMultiSignatories.size} Penandatangan Sekaligus)"
                                isDevPersonalDoc && compact ->
                                    "Ajukan TTE ARSITEK SISTEM (1-Klik)"
                                isDevPersonalDoc ->
                                    "Ajukan TTE QR ARSITEK SISTEM (${TteDocumentCategory.toDisplayLabel(spec.category)})"
                                isFormRapidDoc && compact ->
                                    "Ajukan TTE Ketua TRC (1-Klik)"
                                isFormRapidDoc ->
                                    "Ajukan TTE QR Ketua TRC BPBD (1-Klik)"
                                compact ->
                                    "Ajukan TTE QR (1-Klik)"
                                else ->
                                    "Ajukan TTE QR 1-Klik (${TteDocumentCategory.toDisplayLabel(spec.category)})"
                            }
                            Text(
                                text = btnLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        OutlinedButton(
                            onClick = { showSubmitDialog = true },
                            enabled = !isQuickSubmitting,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (darkSurface) Color(0xFF38BDF8) else Color(0xFF0284C7)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = when {
                                    isDevPersonalDoc -> "Pilih Akun TTE"
                                    isFormRapidDoc -> "Pilih Ketua TRC"
                                    else -> "Pilih Pejabat"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (darkSurface) Color(0xFF7DD3FC) else Color(0xFF0369A1)
                            )
                        }
                    }
                } else {
                    TteOperatorOnlyNoticeCard(
                        darkSurface = darkSurface,
                        testTag = "banner_tte_operator_only_${spec.category.lowercase()}",
                        isLaporanHarianDoc = isLaporanHarianDoc
                    )
                }
            }

            isMultiSignatoryDoc -> {
                val totalSlots = resolvedMultiSignatories.size
                val approvedCount = approvedRequests.size.coerceAtMost(totalSlots)
                val pendingCount = pendingRequests.size
                val allApproved = approvedCount >= totalSlots && pendingCount == 0
                val hasOverdue = pendingRequests.any { it.isSlaOverdue() }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        allApproved && darkSurface -> Color(0xFF052E16)
                        allApproved -> Color(0xFFECFDF5)
                        hasOverdue && darkSurface -> Color(0xFF450A0A)
                        hasOverdue -> Color(0xFFFEF2F2)
                        darkSurface -> Color(0xFF1E293B)
                        else -> Color(0xFFFFFBEB)
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            allApproved -> Color(0xFF22C55E)
                            hasOverdue -> Color(0xFFEF4444)
                            else -> Color(0xFFF59E0B)
                        }
                    ),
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
                                imageVector = if (allApproved) Icons.Default.VerifiedUser else Icons.Default.HourglassTop,
                                contentDescription = "Status Multi-Penandatangan TTE",
                                tint = when {
                                    allApproved && darkSurface -> Color(0xFF86EFAC)
                                    allApproved -> Color(0xFF15803D)
                                    hasOverdue -> Color(0xFFEF4444)
                                    darkSurface -> Color(0xFFFDE68A)
                                    else -> Color(0xFFB45309)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (allApproved) {
                                        "TTE Sah Lengkap ($approvedCount/$totalSlots Penandatangan)"
                                    } else {
                                        "Status TTE Multi-Penandatangan ($approvedCount/$totalSlots Disetujui • $pendingCount Menunggu)"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = when {
                                        allApproved && darkSurface -> Color(0xFF86EFAC)
                                        allApproved -> Color(0xFF166534)
                                        darkSurface -> Color(0xFFFDE68A)
                                        else -> Color(0xFF92400E)
                                    }
                                )
                                Text(
                                    text = "Notifikasi TTE terkirim otomatis (auto-request) hanya kepada akun ASN bersangkutan.",
                                    fontSize = 9.8.sp,
                                    color = if (darkSurface) Color(0xFFCBD5E1) else Color(0xFF475569)
                                )
                            }
                        }

                        // Daftar ringkas status tiap kolom penandatangan (1..N)
                        resolvedMultiSignatories.forEachIndexed { idx, slotTarget ->
                            val slotTag = "[SLOT:${slotTarget.slotKey.uppercase()}]"
                            val matchedReq = documentRequests.firstOrNull { req ->
                                req.targetSignatoryJabatan.contains(slotTag, ignoreCase = true)
                            } ?: documentRequests.firstOrNull { req ->
                                val reqNip = SignatureRequestRecord.normalizeNip(req.targetSignatory)
                                val slotNip = SignatureRequestRecord.normalizeNip(slotTarget.nip)
                                (reqNip.isNotBlank() && reqNip == slotNip &&
                                    req.targetSignatoryJabatan.contains(slotTarget.roleLabel.take(12), ignoreCase = true))
                            }

                            val statusLabel = when {
                                matchedReq == null -> "Belum Diajukan"
                                matchedReq.isApproved -> "Disetujui ✓"
                                matchedReq.isRejected -> "Ditolak"
                                matchedReq.isRevoked -> "Dibatalkan"
                                else -> "Menunggu TTE"
                            }
                            val statusColor = when {
                                matchedReq?.isApproved == true -> if (darkSurface) Color(0xFF86EFAC) else Color(0xFF15803D)
                                matchedReq?.isRejected == true || matchedReq?.isRevoked == true -> Color(0xFFFCA5A5)
                                matchedReq?.isPending == true -> if (darkSurface) Color(0xFFFDE68A) else Color(0xFFB45309)
                                else -> textSecondary
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${slotTarget.roleLabel}: ${matchedReq?.targetSignatoryName?.ifBlank { slotTarget.fullName } ?: slotTarget.fullName}",
                                    fontSize = 10.2.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = statusLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = statusColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        if (latestApprovedPdfRequest != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        openSignedPdf(
                                            latestApprovedPdfRequest.signedPdfUrl.ifBlank { latestApprovedPdfRequest.pdfUrl }
                                        )
                                    },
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
                                    onClick = { verifyDocId = latestApprovedPdfRequest.docId },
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

                        if (!allApproved && canRequestTte) {
                            OutlinedButton(
                                onClick = { showSubmitDialog = true },
                                border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    Icons.Default.Draw,
                                    contentDescription = null,
                                    tint = Color(0xFF38BDF8),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Konfigurasi / Ajukan Penandatangan Belum TTE",
                                    fontSize = 10.8.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (darkSurface) Color(0xFFBAE6FD) else Color(0xFF0369A1)
                                )
                            }
                        } else if (!allApproved) {
                            Text(
                                text = if (isLaporanHarianDoc) {
                                    "Tertib Administrasi: Pengajuan QR TTE Laporan Harian dilakukan melalui Operator Pusdalops atau Sesi Admin untuk Audit."
                                } else {
                                    "Pengajuan QR TTE penandatangan hanya tersedia untuk akun Petugas Resmi BPBD."
                                },
                                fontSize = 9.8.sp,
                                fontWeight = FontWeight.Medium,
                                color = textSecondary
                            )
                        }
                    }
                }
            }

            latestRequest == null -> {
                if (canRequestTte) {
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
                            text = if (compact) "Ajukan TTE QR Pejabat" else "Ajukan TTE QR Pejabat (${TteDocumentCategory.toDisplayLabel(spec.category)})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    TteOperatorOnlyNoticeCard(
                        darkSurface = darkSurface,
                        testTag = "banner_tte_operator_only_${spec.category.lowercase()}",
                        isLaporanHarianDoc = isLaporanHarianDoc
                    )
                }
            }

            latestRequest.isPending -> {
                val isOverdue = latestRequest.isSlaOverdue()
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = when {
                        isOverdue && darkSurface -> Color(0xFF450A0A)
                        isOverdue -> Color(0xFFFEF2F2)
                        darkSurface -> Color(0xFF451A03)
                        else -> Color(0xFFFFFBEB)
                    },
                    border = BorderStroke(1.dp, if (isOverdue) Color(0xFFEF4444) else Color(0xFFF59E0B)),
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
                            tint = when {
                                isOverdue && darkSurface -> Color(0xFFFCA5A5)
                                isOverdue -> Color(0xFFDC2626)
                                darkSurface -> Color(0xFFFDE68A)
                                else -> Color(0xFFB45309)
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when {
                                    isOverdue -> "Menunggu TTE • Lewat SLA > 24 Jam"
                                    isFormRapidDoc -> "Menunggu Persetujuan TTE Ketua TRC BPBD"
                                    else -> "Menunggu Persetujuan TTE Pejabat"
                                },
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    isOverdue && darkSurface -> Color(0xFFFCA5A5)
                                    isOverdue -> Color(0xFF991B1B)
                                    darkSurface -> Color(0xFFFDE68A)
                                    else -> Color(0xFF92400E)
                                }
                            )
                            Text(
                                text = "Tujuan: ${latestRequest.targetSignatoryName.ifBlank { latestRequest.targetSignatory }} • ${latestRequest.formatRelativeSubmittedTime()}",
                                fontSize = 10.5.sp,
                                color = when {
                                    isOverdue && darkSurface -> Color(0xFFFECACA)
                                    isOverdue -> Color(0xFF7F1D1D)
                                    darkSurface -> Color(0xFFFEF3C7)
                                    else -> Color(0xFF78350F)
                                }
                            )
                            if (isOverdue) {
                                Text(
                                    text = "Pengingat otomatis (reminder) SLA > 24 jam aktif untuk akun penanda tangan terkait.",
                                    fontSize = 9.8.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (darkSurface) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                )
                            }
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
                                contentDescription = "TTE Internal BPBD Sah",
                                tint = if (darkSurface) Color(0xFF86EFAC) else Color(0xFF15803D),
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = when {
                                        isDevPersonalDoc -> "Disetujui • TTE Mandiri ARSITEK SISTEM"
                                        isFormRapidDoc -> "Disetujui • TTE Ketua TRC BPBD Kab. Mukomuko"
                                        else -> "Disetujui • TTE Internal BPBD Sah"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (darkSurface) Color(0xFF86EFAC) else Color(0xFF166534)
                                )
                                Text(
                                    text = when {
                                        isDevPersonalDoc ->
                                            "Penanda Tangan: ${latestRequest.targetSignatoryName} (ARSITEK SISTEM) • 2FA ${latestRequest.authFactor.ifBlank { "VERIFIED" }}"
                                        isFormRapidDoc ->
                                            "Ketua TRC: ${latestRequest.targetSignatoryName} • 2FA ${latestRequest.authFactor.ifBlank { "VERIFIED" }}"
                                        else ->
                                            "Pejabat: ${latestRequest.targetSignatoryName} • 2FA ${latestRequest.authFactor.ifBlank { "VERIFIED" }}"
                                    },
                                    fontSize = 10.5.sp,
                                    color = if (darkSurface) Color(0xFFDCFCE7) else Color(0xFF14532D)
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

                        if (canRevoke) {
                            OutlinedButton(
                                onClick = { revokeTargetRequest = latestRequest },
                                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (darkSurface) Color(0xFF450A0A) else Color(0xFFFEF2F2),
                                    contentColor = if (darkSurface) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_revoke_tte_${spec.category.lowercase()}")
                            ) {
                                Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Batalkan Dokumen (Revoke)",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            latestRequest.isRevoked -> {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (darkSurface) Color(0xFF450A0A) else Color(0xFFFEF2F2),
                    border = BorderStroke(1.5.dp, Color(0xFFDC2626)),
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
                                contentDescription = "Dokumen Telah Dibatalkan",
                                tint = if (darkSurface) Color(0xFFFCA5A5) else Color(0xFFDC2626),
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "DOKUMEN TELAH DIBATALKAN (REVOKED)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (darkSurface) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (latestRequest.revokedReason.isNotBlank()) {
                                    Text(
                                        text = "Alasan: ${latestRequest.revokedReason}",
                                        fontSize = 10.5.sp,
                                        color = if (darkSurface) Color(0xFFFECACA) else Color(0xFF7F1D1D),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { verifyDocId = latestRequest.docId },
                                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = "Cek Status QR",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (darkSurface) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (canRequestTte) {
                                Button(
                                    onClick = { showSubmitDialog = true },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFD97706),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        text = "Ajukan Ulang TTE",
                                        fontSize = 11.sp,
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
                                    text = "Status: DITOLAK (${latestRequest.targetSignatoryName})",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (darkSurface) Color(0xFFFCA5A5) else Color(0xFF991B1B)
                                )
                                Text(
                                    text = "Catatan Pejabat: ${latestRequest.rejectionReason.ifBlank { "Perlu perbaikan dokumen" }}",
                                    fontSize = 10.5.sp,
                                    color = if (darkSurface) Color(0xFFFECACA) else Color(0xFF7F1D1D)
                                )
                            }
                        }

                        if (canRequestTte) {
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
                        } else {
                            Text(
                                text = if (isLaporanHarianDoc) {
                                    "Pengajuan ulang QR TTE Laporan Harian hanya dapat dilakukan oleh Operator Pusdalops atau Sesi Admin untuk Audit."
                                } else {
                                    "Pengajuan ulang QR TTE hanya tersedia untuk akun Petugas Resmi BPBD."
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (darkSurface) Color(0xFFFCA5A5) else Color(0xFF991B1B)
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

    if (showSubmitDialog && canRequestTte) {
        UniversalTteSubmissionDialog(
            spec = spec,
            onDismiss = { showSubmitDialog = false },
            onSubmittedSuccess = {
                showSubmitDialog = false
            }
        )
    }

    revokeTargetRequest?.let { reqToRevoke ->
        TteRevokeDocumentDialog(
            documentTitle = reqToRevoke.docTitle.ifBlank { spec.docTitle },
            docId = reqToRevoke.docId,
            isSubmitting = isRevoking,
            onDismiss = { if (!isRevoking) revokeTargetRequest = null },
            onConfirmRevoke = { reason ->
                isRevoking = true
                scope.launch {
                    val res = tteRepo.revokeApprovedDocument(
                        docId = reqToRevoke.docId,
                        reason = reason,
                        actorName = officerAuth.getOfficerName(),
                        actorNip = officerAuth.getOfficerBadgeId(),
                        actorRole = officerAuth.getOfficerRole(),
                        requestId = reqToRevoke.id,
                        mailId = reqToRevoke.mailId,
                        mailType = reqToRevoke.mailType
                    )
                    isRevoking = false
                    res.onSuccess {
                        revokeTargetRequest = null
                        Toast.makeText(
                            context,
                            "Dokumen telah DIBATALKAN (REVOKED). QR Code tidak lagi berlaku.",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: "Gagal membatalkan dokumen.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }

    verifyDocId?.let { docId ->
        Dialog(
            onDismissRequest = { verifyDocId = null },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            DocumentVerificationScreen(
                initialDocIdOrUrl = docId,
                onClose = { verifyDocId = null }
            )
        }
    }
}

@Composable
private fun TteOperatorOnlyNoticeCard(
    darkSurface: Boolean,
    testTag: String,
    isLaporanHarianDoc: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (darkSurface) Color(0xFF1E293B) else Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, if (darkSurface) Color(0xFF334155) else Color(0xFFCBD5E1)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = if (isLaporanHarianDoc) "Khusus Operator Pusdalops atau Sesi Admin Audit" else "Khusus Petugas Resmi BPBD",
                tint = if (darkSurface) Color(0xFF94A3B8) else Color(0xFF475569),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (isLaporanHarianDoc) {
                    "Pengajuan QR TTE Laporan Harian dilakukan oleh Operator Pusdalops (serta dibuka bagi Sesi Admin untuk keperluan Audit)."
                } else {
                    "Pengajuan QR TTE hanya tersedia untuk akun Petugas Resmi BPBD."
                },
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (darkSurface) Color(0xFFCBD5E1) else Color(0xFF334155),
                lineHeight = 14.sp
            )
        }
    }
}

/**
 * Dialog Pembatalan Dokumen Resmi (Revoke) — KHUSUS Manajer / Kalak / Sekretaris / Pengawas.
 * Mengubah status di Cloud Firestore `digital_signatures` menjadi `REVOKED` agar saat QR dipindai
 * langsung menampilkan tanda silang merah "DOKUMEN TELAH DIBATALKAN".
 */
@Composable
fun TteRevokeDocumentDialog(
    documentTitle: String,
    docId: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirmRevoke: (reason: String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = Color(0xFF1F0A0A),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFFEE2E2),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Cancel,
                    contentDescription = null,
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Batalkan Dokumen (Revoke)",
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Dokumen: $documentTitle",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFECACA),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "ID TTE: $docId",
                    fontSize = 10.sp,
                    color = Color(0xFFFCA5A5),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF450A0A),
                    border = BorderStroke(1.dp, Color(0xFFEF4444))
                ) {
                    Text(
                        text = "Tindakan ini mengubah status di Firebase digital_signatures menjadi REVOKED. Saat QR Code dipindai oleh siapapun (termasuk Kepolisian/BNPB), halaman verifikasi akan menampilkan tanda silang merah: \"DOKUMEN TELAH DIBATALKAN\".",
                        fontSize = 10.5.sp,
                        color = Color(0xFFFEE2E2),
                        lineHeight = 14.5.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        errorMsg = null
                    },
                    label = { Text("Alasan Pembatalan Dokumen (Wajib)", fontSize = 11.5.sp) },
                    placeholder = {
                        Text(
                            "Contoh: Surat ditarik karena terdapat perbaikan isi/nomor surat.",
                            fontSize = 11.sp
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !isSubmitting,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFEF4444),
                        unfocusedBorderColor = Color(0xFF991B1B),
                        focusedLabelColor = Color(0xFFFCA5A5),
                        unfocusedLabelColor = Color(0xFFFCA5A5)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_tte_revoke_reason")
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFCA5A5)
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Tutup", color = Color(0xFFCBD5E1), fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = reason.trim()
                    if (clean.length < 3) {
                        errorMsg = "Harap tulis alasan pembatalan minimal 3 karakter."
                        return@Button
                    }
                    onConfirmRevoke(clean)
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFDC2626),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_revoke_document")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Membatalkan...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                } else {
                    Text("Ya, Batalkan Dokumen", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    )
}

/**
 * Dialog Universal Pengajuan TTE Pejabat untuk seluruh dokumen resmi BPBD.
 * Mendukung:
 * - Dokumen 1 Penandatangan (mis. SPT TRC, Surat Keluar, Surat Tugas Relawan).
 * - Dokumen Multi-Penandatangan (2, 3, 4 atau lebih Penandatangan, seperti Laporan Harian Pusdalops 2 Penandatangan
 *   [Operator & Supervisor sesuai Perka BNPB No. 15 Tahun 2012], SPT & Surat Jalan Logistik 4 Penandatangan,
 *   Laporan DaLA 3 Penandatangan, Berita Acara Stock Opname 2 Penandatangan):
 *   Konfigurasi pengajuan diatur sekaligus (Auto-Request Sekaligus) ke akun ASN terkait berdasarkan NIP
 *   sehingga notifikasi permintaan TTE langsung muncul HANYA pada akun ASN bersangkutan.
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
        val fromRepo = allOfficers.filter { UserRole.canSignTte(it.role) }
        val fromRoster = officerAuth.getOfficerRoster()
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
        (fromRepo + fromRoster)
            .distinctBy { SignatureRequestRecord.normalizeNip(it.nip).ifBlank { it.fullName } }
    }

    val multiSignatoryTargets = remember(spec.documentKey, spec.category, spec.signatoryTargets, context) {
        TteDocumentCategory.resolveDefaultSignatoryTargets(context, spec)
    }
    val isMultiSignatory = multiSignatoryTargets.size >= 2

    fun resolveOfficerOptionForTarget(
        target: com.example.model.TteSignatoryTarget,
        officers: List<EOfficeOfficerOption> = authorizedSignatories
    ): EOfficeOfficerOption {
        val cleanTargetNip = SignatureRequestRecord.normalizeNip(target.nip)
        if (cleanTargetNip.isNotBlank()) {
            officers.firstOrNull {
                SignatureRequestRecord.normalizeNip(it.nip).equals(cleanTargetNip, ignoreCase = true)
            }?.let { return it }
        }
        val cleanTargetCoreName = target.fullName.substringBefore(",").trim()
        if (cleanTargetCoreName.length >= 4) {
            officers.firstOrNull {
                it.fullName.contains(cleanTargetCoreName, ignoreCase = true)
            }?.let { return it }
        }
        val fallbackNip = cleanTargetNip.ifBlank { "197906072006041011" }
        return EOfficeOfficerOption(
            id = "SLOT_${target.slotKey}",
            nip = fallbackNip,
            fullName = target.fullName.ifBlank { target.roleLabel },
            role = target.role.ifBlank { "Pengawas" },
            unit = target.roleLabel
        )
    }

    var manuallySelectedSlotKeys by remember(spec.documentKey) { mutableStateOf(emptySet<String>()) }
    var multiSlotSelections by remember(spec.documentKey, multiSignatoryTargets) {
        mutableStateOf(
            multiSignatoryTargets.map { slot ->
                slot to resolveOfficerOptionForTarget(slot)
            }
        )
    }
    LaunchedEffect(authorizedSignatories, multiSignatoryTargets) {
        if (multiSignatoryTargets.isEmpty()) return@LaunchedEffect
        val currentMap = multiSlotSelections.associate { it.first.slotKey to it.second }
        multiSlotSelections = multiSignatoryTargets.map { slot ->
            val existing = currentMap[slot.slotKey]
            val resolved = if (slot.slotKey in manuallySelectedSlotKeys && existing != null) {
                existing
            } else {
                resolveOfficerOptionForTarget(slot, authorizedSignatories)
            }
            slot to resolved
        }
    }
    var expandedSlotKey by remember { mutableStateOf<String?>(null) }

    val isDevDocInDialog = remember(spec.documentKey, spec.category, spec.isDeveloperPersonalDocument) {
        spec.isDeveloperPersonalDocument ||
            TteDocumentCategory.isDeveloperDocumentKey(spec.documentKey, spec.category)
    }
    val isFormRapidInDialog = remember(spec.documentKey, spec.category) {
        TteDocumentCategory.isFormRapidTrc(spec.documentKey, spec.category)
    }

    fun resolveDefaultSingleSignatory(officers: List<EOfficeOfficerOption>): EOfficeOfficerOption? {
        return when {
            isDevDocInDialog -> {
                officers.firstOrNull {
                    SignatureRequestRecord.normalizeNip(it.nip) == "197401282006041006" ||
                        it.fullName.contains("HITATUN", ignoreCase = true) ||
                        it.role.contains("Manajer", ignoreCase = true)
                } ?: officers.firstOrNull()
            }
            isFormRapidInDialog -> {
                val presetNip = SignatureRequestRecord.normalizeNip(
                    spec.signatoryTargets.firstOrNull()?.nip.orEmpty()
                )
                (if (presetNip.isNotBlank()) {
                    officers.firstOrNull {
                        SignatureRequestRecord.normalizeNip(it.nip).equals(presetNip, ignoreCase = true)
                    }
                } else null)
                    ?: officers.firstOrNull {
                        it.role.contains("TRC", ignoreCase = true)
                    }
                    ?: officers.firstOrNull()
            }
            else -> {
                officers.firstOrNull {
                    it.role.contains("Pengawas", ignoreCase = true) ||
                        it.role.contains("Kalak", ignoreCase = true) ||
                        it.role.contains("Manajer", ignoreCase = true)
                } ?: officers.firstOrNull()
            }
        }
    }

    var hasUserPickedSingleSignatory by remember(spec.documentKey) { mutableStateOf(false) }
    var selectedSignatory by remember(spec.documentKey, isDevDocInDialog, isFormRapidInDialog, spec.signatoryTargets) {
        mutableStateOf(resolveDefaultSingleSignatory(authorizedSignatories))
    }
    LaunchedEffect(authorizedSignatories, isDevDocInDialog, isFormRapidInDialog, spec.signatoryTargets) {
        if (!hasUserPickedSingleSignatory || selectedSignatory == null) {
            selectedSignatory = resolveDefaultSingleSignatory(authorizedSignatories)
        }
    }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var isLinkingGoogle by remember { mutableStateOf(false) }
    var inlineError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(requiresFirebaseAuth) {
        if (requiresFirebaseAuth) {
            val activity = DisplayScaleLockHelper.findActivity(context) ?: return@LaunchedEffect
            val autoRes = AuthManager.getInstance(context).attemptAutoSignIn(activity)
            if (autoRes.isSuccess) {
                tteRepo.startRealtimeListener()
                eOfficeRepo.startRealtimeListeners()
                inlineError = null
            }
        }
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(inlineError) {
        if (!inlineError.isNullOrBlank()) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    Dialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isSubmitting,
            dismissOnClickOutside = !isSubmitting
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = (maxHeight * 0.92f).coerceAtLeast(320.dp)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xFF0F172A),
                border = BorderStroke(1.dp, Color(0xFF1E293B)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .heightIn(max = maxDialogHeight)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { if (!isSubmitting) onDismiss() },
                            enabled = !isSubmitting,
                            modifier = Modifier.testTag("btn_back_universal_tte_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali ke halaman sebelumnya",
                                tint = if (isSubmitting) Color(0xFF475569) else Color.White
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Draw,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when {
                                isMultiSignatory -> "Auto-Request TTE (${multiSlotSelections.size} Penandatangan)"
                                isDevDocInDialog -> "Ajukan TTE QR ARSITEK SISTEM"
                                isFormRapidInDialog -> "Ajukan TTE Ketua TRC BPBD"
                                else -> "Ajukan TTE QR Pejabat"
                            },
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    HorizontalDivider(color = Color(0xFF1E293B))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                        inDialog = true,
                        onConnectGoogleClick = {
                            val activity = DisplayScaleLockHelper.findActivity(context)
                            if (activity == null) {
                                inlineError = "Konteks Activity tidak tersedia untuk membuka Google Sign-In."
                                return@EOfficeConfidentialAuthBanner
                            }
                            isLinkingGoogle = true
                            inlineError = null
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
                        },
                        onConnectBrowserGoogleClick = {
                            val activity = DisplayScaleLockHelper.findActivity(context)
                            if (activity == null) {
                                inlineError = "Konteks Activity tidak tersedia untuk membuka login Google via Browser."
                                return@EOfficeConfidentialAuthBanner
                            }
                            isLinkingGoogle = true
                            inlineError = null
                            scope.launch {
                                val res = AuthManager.getInstance(context).signInWithGoogleOAuthBrowser(activity)
                                isLinkingGoogle = false
                                res.onSuccess {
                                    tteRepo.startRealtimeListener()
                                    eOfficeRepo.startRealtimeListeners()
                                    inlineError = null
                                    Toast.makeText(
                                        context,
                                        "Akun Google Petugas terhubung via Browser. Silakan lanjutkan pengajuan TTE.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    inlineError = err.message ?: "Gagal menghubungkan Akun Google via Browser."
                                }
                            }
                        }
                    )
                }

                if (isMultiSignatory) {
                    Text(
                        text = "Konfigurasi Auto-Request Sekaligus (${multiSlotSelections.size} Kolom Tanda Tangan):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF38BDF8)
                    )
                    Text(
                        text = "Sistem otomatis memetakan setiap kolom tanda tangan ke akun ASN terkait berdasarkan NIP. Anda dapat menyesuaikan akun ASN per kolom jika diperlukan:",
                        fontSize = 10.sp,
                        color = Color(0xFFCBD5E1),
                        lineHeight = 13.5.sp
                    )

                    multiSlotSelections.forEachIndexed { index, (slotTarget, assignedOfficer) ->
                        val isSlotExpanded = expandedSlotKey == slotTarget.slotKey
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "${index + 1}. ${slotTarget.roleLabel}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF86EFAC)
                            )
                            ExposedDropdownMenuBox(
                                expanded = isSlotExpanded,
                                onExpandedChange = {
                                    if (!isSubmitting) {
                                        expandedSlotKey = if (isSlotExpanded) null else slotTarget.slotKey
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = "${assignedOfficer.fullName} (NIP. ${assignedOfficer.nip})",
                                    onValueChange = {},
                                    readOnly = true,
                                    singleLine = false,
                                    maxLines = 2,
                                    textStyle = androidx.compose.ui.text.TextStyle(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 15.sp
                                    ),
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = isSlotExpanded)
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
                                        .testTag("dropdown_multi_tte_slot_${slotTarget.slotKey}")
                                )

                                ExposedDropdownMenu(
                                    expanded = isSlotExpanded,
                                    onDismissRequest = { expandedSlotKey = null }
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
                                                manuallySelectedSlotKeys = manuallySelectedSlotKeys + slotTarget.slotKey
                                                multiSlotSelections = multiSlotSelections.map { pair ->
                                                    if (pair.first.slotKey == slotTarget.slotKey) {
                                                        pair.first to officer
                                                    } else {
                                                        pair
                                                    }
                                                }
                                                expandedSlotKey = null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = if (isFormRapidInDialog) {
                            "Pilih Personel Penanda Tangan (Ketua TRC BPBD Kab. Mukomuko):"
                        } else {
                            "Pilih ASN / Pejabat Penandatangan:"
                        },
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
                            value = selectedSignatory?.let {
                                if (isFormRapidInDialog) {
                                    "${it.fullName} (${TteDocumentCategory.KETUA_TRC_JABATAN_LABEL})"
                                } else {
                                    "${it.fullName} (${it.role})"
                                }
                            } ?: "Belum ada penanda tangan berwenang",
                            onValueChange = {},
                            readOnly = true,
                            singleLine = false,
                            maxLines = 2,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 17.sp
                            ),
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
                                        hasUserPickedSingleSignatory = true
                                        selectedSignatory = officer
                                        dropdownExpanded = false
                                    }
                                )
                            }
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
                        text = if (isMultiSignatory) {
                            "Permintaan TTE dikirim sekaligus (Auto-Request) ke ${multiSlotSelections.size} akun ASN terkait. Notifikasi permintaan TTE hanya muncul pada sesi login masing-masing ASN bersangkutan."
                        } else {
                            "Draf PDF akan dikompresi otomatis (maks. 5 MB) dan dikirim ke Kotak Masuk TTE Pejabat. QR Code TTE baru ditempel setelah Pejabat menyetujui via Biometrik/PIN pribadi."
                        },
                        fontSize = 10.sp,
                        color = Color(0xFFBAE6FD),
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                        if (!inlineError.isNullOrBlank()) {
                            val isAlreadySubmittedErr = inlineError.orEmpty()
                                .contains("sudah diajukan", ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF450A0A),
                                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = inlineError.orEmpty(),
                                        fontSize = 11.sp,
                                        color = Color(0xFFFCA5A5),
                                        lineHeight = 15.sp
                                    )
                                    if (isAlreadySubmittedErr) {
                                        TextButton(
                                            onClick = { if (!isSubmitting) onDismiss() },
                                            modifier = Modifier
                                                .align(Alignment.End)
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_close_after_already_submitted_tte")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = null,
                                                tint = Color(0xFFFECACA),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Kembali ke Halaman Sebelumnya",
                                                color = Color(0xFFFECACA),
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = Color(0xFF1E293B))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (!isSubmitting) onDismiss() },
                            enabled = !isSubmitting,
                            border = BorderStroke(1.dp, Color(0xFF475569)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_cancel_universal_tte_dialog")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                tint = Color(0xFFE2E8F0),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Kembali",
                                color = Color(0xFFE2E8F0),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        val activeRoleForDialog = officerAuth.getRawStoredRoleFromPrefs().ifBlank { officerAuth.getOfficerRole() }
                        val isDemoOrSandboxForDialog = officerAuth.isDemoSession() ||
                            com.example.training.SandboxTrainingManager.isSandboxModeActive()
                        val isAdminSessionForDialog = !isDemoOrSandboxForDialog && officerAuth.isAdministratorSessionActive()
                        val isMasterAdminForDialog = !isDemoOrSandboxForDialog && officerAuth.isAdminLoggedIn()
                        val isOperatorAllowed = officerAuth.isOfficerLoggedIn() &&
                            UserRole.canRequestTteForDocument(
                                role = activeRoleForDialog,
                                category = spec.category,
                                isAdminSessionActive = isAdminSessionForDialog,
                                isMasterAdminLoggedIn = isMasterAdminForDialog
                            )
                        Button(
                            onClick = {
                                if (!isOperatorAllowed) {
                                    val isDaily = spec.category.trim().equals(TteDocumentCategory.LAPORAN_HARIAN, ignoreCase = true)
                                    inlineError = if (isDaily) {
                                        "Tertib Administrasi: Pengajuan QR TTE Laporan Harian Pusdalops hanya dapat dilakukan oleh Operator Pusdalops atau Sesi Admin untuk Audit."
                                    } else {
                                        "Pengajuan QR TTE hanya dapat dilakukan oleh akun Petugas Resmi BPBD."
                                    }
                                    return@Button
                                }
                                if (isMultiSignatory) {
                                    isSubmitting = true
                                    inlineError = null
                                    scope.launch {
                                        val res = tteRepo.submitMultiSignatoryDocumentForTteApproval(
                                            spec = spec,
                                            signatoryAssignments = multiSlotSelections,
                                            actorName = officerAuth.getOfficerName().ifBlank { "Petugas Pusdalops-PB" },
                                            actorNip = officerAuth.getOfficerBadgeId(),
                                            actorRole = activeRoleForDialog
                                        )
                                        isSubmitting = false
                                        res.onSuccess { createdList ->
                                            val namesSummary = createdList.joinToString(", ") { it.targetSignatoryName }
                                            Toast.makeText(
                                                context,
                                                "Auto-Request TTE terkirim sekaligus ke ${createdList.size} penandatangan: $namesSummary.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                            val firstCreated = createdList.firstOrNull()
                                            if (firstCreated != null) {
                                                onSubmittedSuccess(firstCreated)
                                            } else {
                                                onDismiss()
                                            }
                                        }.onFailure { err ->
                                            inlineError = err.message ?: "Gagal mengirim pengajuan TTE simultan."
                                        }
                                    }
                                } else {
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
                                            actorRole = activeRoleForDialog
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
                                }
                            },
                            enabled = isOperatorAllowed && !isSubmitting && (isMultiSignatory || selectedSignatory != null),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF15803D),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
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
                                Text(
                                    text = if (isMultiSignatory) {
                                        "Ajukan Sekaligus (${multiSlotSelections.size} ASN)"
                                    } else {
                                        "Kirim Pengajuan TTE"
                                    },
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
