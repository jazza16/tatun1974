package com.example.ui.components

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.auth.AuthManager
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.TteApprovalRepository
import com.example.model.District
import com.example.model.MukomukoDistricts
import com.example.model.SignatureRequestRecord
import com.example.security.UserRole
import com.example.util.DisplayScaleLockHelper
import com.example.util.SuratKeluarPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Halaman **Kotak Masuk TTE** untuk ASN/Pejabat Penandatangan BPBD Kabupaten Mukomuko.
 *
 * Fitur:
 * 1. Daftar dokumen `PENDING` (`target_signatory == NIP_SAYA`) & riwayat (`APPROVED`/`REJECTED`).
 * 2. Preview PDF in-app berbasis Android `PdfRenderer` (+ dukungan gambar & buka eksternal).
 * 3. Tombol **"Tolak"** (wajib alasan penolakan) & **"Setujui & TTE"** (wajib verifikasi 2FA
 *    Biometrik atau PIN Pribadi sebelum menempel QR Code ke pojok kanan bawah PDF).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TteInboxScreen(
    officerName: String,
    officerNip: String,
    officerRole: String,
    currentDistrict: District = MukomukoDistricts.defaultDistrict,
    initialRequestId: String? = null,
    onOpenKrbRtrwTab: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isOfficerSessionActive = OfficerAuthManager(context).isOfficerLoggedIn()
    if (!isOfficerSessionActive) {
        InternalModuleLockedScreen(
            moduleTitle = "Kotak Masuk TTE",
            testTag = "tte_inbox_locked",
            onClose = onClose
        )
        return
    }

    val tteRepo = remember(context) { TteApprovalRepository.getInstance(context) }
    LaunchedEffect(officerNip) {
        tteRepo.startRealtimeListener()
        tteRepo.refreshForActiveOfficer()
    }

    val pendingRequests by tteRepo.pendingForCurrentSignatory.collectAsStateWithLifecycle()
    val historyRequests by tteRepo.historyForCurrentSignatory.collectAsStateWithLifecycle()
    val requiresFirebaseAuth by tteRepo.requiresFirebaseAuth.collectAsStateWithLifecycle()
    val canSign = remember(officerRole) { UserRole.canSignTte(officerRole) }
    val canRevoke = remember(officerRole) { UserRole.canRevokeDocument(officerRole) }

    LaunchedEffect(requiresFirebaseAuth) {
        if (requiresFirebaseAuth) {
            val activity = DisplayScaleLockHelper.findActivity(context) ?: return@LaunchedEffect
            val autoRes = AuthManager.getInstance(context).attemptAutoSignIn(activity)
            if (autoRes.isSuccess) {
                tteRepo.startRealtimeListener()
                tteRepo.refreshForActiveOfficer()
            }
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedRequest by remember { mutableStateOf<SignatureRequestRecord?>(null) }
    var autoOpenedInitialId by remember(initialRequestId) { mutableStateOf(false) }
    LaunchedEffect(initialRequestId, pendingRequests, historyRequests) {
        if (!initialRequestId.isNullOrBlank() && !autoOpenedInitialId) {
            val pendingMatch = pendingRequests.firstOrNull { it.id == initialRequestId }
            val historyMatch = if (pendingMatch == null) {
                historyRequests.firstOrNull { it.id == initialRequestId }
            } else {
                null
            }
            val matched = pendingMatch ?: historyMatch
            if (matched != null) {
                selectedTab = if (historyMatch != null) 1 else 0
                selectedRequest = matched
                autoOpenedInitialId = true
            }
        }
    }
    var showSecondFactorDialogFor by remember { mutableStateOf<SignatureRequestRecord?>(null) }
    var showRejectDialogFor by remember { mutableStateOf<SignatureRequestRecord?>(null) }
    var showRevokeDialogFor by remember { mutableStateOf<SignatureRequestRecord?>(null) }
    var verifySignatureUrl by remember { mutableStateOf<String?>(null) }
    var isProcessingAction by remember { mutableStateOf(false) }
    var isLinkingGoogleAuth by remember { mutableStateOf(false) }

    BackHandler {
        if (selectedRequest != null && !isProcessingAction) {
            selectedRequest = null
        } else if (!isProcessingAction) {
            onClose()
        }
    }

    val adaptiveInsets = rememberAdaptiveSystemBarInsets()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = EOfficeBgDark,
        bottomBar = {
            Surface(color = EOfficeBgDark) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(adaptiveInsets.effectiveBottomInset)
                )
            }
        },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(top = adaptiveInsets.topBarInset),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF0F172A),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (selectedRequest != null) {
                                selectedRequest = null
                            } else {
                                onClose()
                            }
                        },
                        enabled = !isProcessingAction,
                        modifier = Modifier.testTag("btn_tte_inbox_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = if (selectedRequest != null) "Pratinjau & Persetujuan TTE" else "Kotak Masuk TTE",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "$officerName • NIP. $officerNip",
                            fontSize = 10.5.sp,
                            color = Color(0xFF6EE7B7)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        val activeRequest = selectedRequest
        if (activeRequest == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                OperationalLegalBasisBadge(
                    moduleCode = "MODUL TTE",
                    isDark = true,
                    onNavigateToTab = onOpenKrbRtrwTab?.let { openKrb ->
                        { _ -> openKrb() }
                    },
                    modifier = Modifier.padding(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 4.dp)
                )

                if (requiresFirebaseAuth) {
                    EOfficeConfidentialAuthBanner(
                        isLoading = isLinkingGoogleAuth,
                        onConnectGoogleClick = {
                            val activity = DisplayScaleLockHelper.findActivity(context)
                            if (activity == null) {
                                Toast.makeText(
                                    context,
                                    "Tidak dapat membuka login Google pada konteks ini.",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@EOfficeConfidentialAuthBanner
                            }
                            isLinkingGoogleAuth = true
                            scope.launch {
                                val res = AuthManager.getInstance(context).signInWithGoogle(activity)
                                isLinkingGoogleAuth = false
                                res.onSuccess {
                                    tteRepo.startRealtimeListener()
                                    tteRepo.refreshForActiveOfficer()
                                    Toast.makeText(
                                        context,
                                        "Akun Google Petugas terhubung. Kotak Masuk TTE tersinkron aman.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.localizedMessage ?: "Gagal menghubungkan Akun Google Petugas.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        onConnectBrowserGoogleClick = {
                            val activity = DisplayScaleLockHelper.findActivity(context)
                            if (activity == null) {
                                Toast.makeText(
                                    context,
                                    "Tidak dapat membuka login Google Browser pada konteks ini.",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@EOfficeConfidentialAuthBanner
                            }
                            isLinkingGoogleAuth = true
                            scope.launch {
                                val res = AuthManager.getInstance(context).signInWithGoogleOAuthBrowser(activity)
                                isLinkingGoogleAuth = false
                                res.onSuccess {
                                    tteRepo.startRealtimeListener()
                                    tteRepo.refreshForActiveOfficer()
                                    Toast.makeText(
                                        context,
                                        "Akun Google Petugas terhubung via Browser. Kotak Masuk TTE tersinkron aman.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.localizedMessage ?: "Gagal menghubungkan Akun Google via Browser.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    )
                }

                if (!canSign) {
                    Surface(
                        color = Color(0xFF3B1219),
                        border = BorderStroke(1.dp, Color(0xFFEF4444)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Akun Anda ($officerRole) hanya memiliki akses baca. Penandatanganan TTE khusus Manajer / Sekretaris / Kalak / Pengawas.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFFCA5A5),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color(0xFF0F172A),
                    contentColor = Color(0xFF34D399)
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.testTag("tab_tte_pending"),
                        text = {
                            EOfficeTabLabelWithPill(
                                label = "Menunggu TTE",
                                count = pendingRequests.size,
                                highlight = pendingRequests.isNotEmpty(),
                                highlightBg = EOfficeAccentAmber,
                                highlightFg = Color.Black
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.testTag("tab_tte_history"),
                        text = {
                            EOfficeTabLabelWithPill(
                                label = "Riwayat TTE",
                                count = historyRequests.size,
                                highlight = false,
                                highlightBg = EOfficeAccentGreen,
                                highlightFg = Color.Black
                            )
                        }
                    )
                }

                val listToShow = if (selectedTab == 0) pendingRequests else historyRequests
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (listToShow.isEmpty()) {
                        item(key = "tte_inbox_empty_state") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.VerifiedUser,
                                        contentDescription = null,
                                        tint = Color(0xFF475569),
                                        modifier = Modifier.size(52.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = if (selectedTab == 0) {
                                            "Tidak ada dokumen yang menunggu TTE Anda"
                                        } else {
                                            "Belum ada riwayat persetujuan atau penolakan TTE"
                                        },
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFCBD5E1),
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Permintaan TTE dari Operator E-Office akan muncul di sini secara real-time.",
                                        fontSize = 11.5.sp,
                                        color = Color(0xFF94A3B8),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        items(listToShow, key = { it.id }) { req ->
                            TteRequestListCard(
                                request = req,
                                onClick = { selectedRequest = req }
                            )
                        }
                    }
                }
            }
        } else {
            val freshReq = (pendingRequests + historyRequests).find { it.id == activeRequest.id } ?: activeRequest
            TteRequestDetailAndPdfPreview(
                request = freshReq,
                canSign = canSign,
                canRevoke = canRevoke,
                isProcessing = isProcessingAction,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                onRejectClick = { showRejectDialogFor = freshReq },
                onApproveAndSignClick = { showSecondFactorDialogFor = freshReq },
                onRevokeClick = { showRevokeDialogFor = freshReq },
                onVerifyQrClick = { url -> verifySignatureUrl = url }
            )
        }
    }

    // 2FA MANDATORY DIALOG BEFORE STAMPING QR CODE
    showSecondFactorDialogFor?.let { targetReq ->
        TteSecondFactorDialog(
            signatoryName = officerName,
            signatoryNip = officerNip,
            documentTitle = targetReq.docTitle,
            onDismiss = { showSecondFactorDialogFor = null },
            onVerified = { authFactor ->
                showSecondFactorDialogFor = null
                isProcessingAction = true
                scope.launch {
                    val res = tteRepo.approveAndSignRequest(
                        request = targetReq,
                        actorName = officerName,
                        actorNip = officerNip,
                        actorRole = officerRole,
                        authFactor = authFactor
                    )
                    isProcessingAction = false
                    res.onSuccess { updated ->
                        selectedRequest = updated
                        Toast.makeText(
                            context,
                            "Dokumen disetujui & QR TTE berhasil ditempelkan ke PDF.",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: "Gagal memproses TTE.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }

    // REJECTION REASON DIALOG
    showRejectDialogFor?.let { targetReq ->
        TteRejectReasonDialog(
            request = targetReq,
            isSubmitting = isProcessingAction,
            onDismiss = { if (!isProcessingAction) showRejectDialogFor = null },
            onConfirmReject = { reason ->
                isProcessingAction = true
                scope.launch {
                    val res = tteRepo.rejectSignatureRequest(
                        request = targetReq,
                        reason = reason,
                        actorName = officerName,
                        actorNip = officerNip,
                        actorRole = officerRole
                    )
                    isProcessingAction = false
                    res.onSuccess { updated ->
                        showRejectDialogFor = null
                        selectedRequest = updated
                        Toast.makeText(
                            context,
                            "Pengajuan TTE ditolak dan notifikasi dikirim ke pengaju.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            err.localizedMessage ?: "Gagal menolak pengajuan TTE.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }

    // REVOKE DOCUMENT DIALOG (KHUSUS MANAJER / PIMPINAN)
    showRevokeDialogFor?.let { targetReq ->
        TteRevokeDocumentDialog(
            documentTitle = targetReq.docTitle,
            docId = targetReq.docId,
            isSubmitting = isProcessingAction,
            onDismiss = { if (!isProcessingAction) showRevokeDialogFor = null },
            onConfirmRevoke = { reason ->
                isProcessingAction = true
                scope.launch {
                    val res = tteRepo.revokeApprovedDocument(
                        docId = targetReq.docId,
                        reason = reason,
                        actorName = officerName,
                        actorNip = officerNip,
                        actorRole = officerRole,
                        requestId = targetReq.id,
                        mailId = targetReq.mailId,
                        mailType = targetReq.mailType
                    )
                    isProcessingAction = false
                    res.onSuccess { revokedSig ->
                        showRevokeDialogFor = null
                        selectedRequest = targetReq.copy(
                            status = com.example.model.SignatureRequestStatus.REVOKED,
                            revokedBy = revokedSig.revokedBy,
                            revokedByRole = revokedSig.revokedByRole,
                            revokedReason = revokedSig.revokedReason,
                            revokedAtMillis = revokedSig.revokedAtMillis
                        )
                        Toast.makeText(
                            context,
                            "Dokumen dibatalkan (REVOKED). QR Code kini menampilkan tanda silang merah.",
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

    verifySignatureUrl?.let { url ->
        Dialog(
            onDismissRequest = { verifySignatureUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            DocumentVerificationScreen(
                initialDocIdOrUrl = url,
                onClose = { verifySignatureUrl = null }
            )
        }
    }
}

@Composable
private fun TteRequestListCard(
    request: SignatureRequestRecord,
    onClick: () -> Unit
) {
    val isOverdue = request.isSlaOverdue()
    val relativeTimeLabel = remember(request.id, request.submittedAtMillis) {
        request.formatRelativeSubmittedTime()
    }
    val (statusLabel, badgeBg, badgeFg) = when {
        request.isRevoked -> Triple("DIBATALKAN (REVOKED)", Color(0xFFDC2626).copy(alpha = 0.30f), Color(0xFFFCA5A5))
        request.isApproved -> Triple("DISETUJUI • TTE SAH", Color(0xFF16A34A).copy(alpha = 0.25f), Color(0xFF86EFAC))
        request.isRejected -> Triple("DITOLAK", Color(0xFFDC2626).copy(alpha = 0.25f), Color(0xFFFCA5A5))
        isOverdue -> Triple("LEWAT SLA > 24 JAM", Color(0xFFDC2626).copy(alpha = 0.30f), Color(0xFFFCA5A5))
        else -> Triple("MENUNGGU TTE", Color(0xFFD97706).copy(alpha = 0.25f), Color(0xFFFDE68A))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = EOfficeCardDark),
        border = BorderStroke(
            1.dp,
            when {
                isOverdue -> Color(0xFFEF4444).copy(alpha = 0.85f)
                request.isPending -> EOfficeAccentAmber.copy(alpha = 0.7f)
                else -> EOfficeBorderDark
            }
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("tte_request_card_${request.id}")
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
                    text = request.nomorSurat.ifBlank { "DOC ${request.docId.take(10)}" },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = EOfficeAccentCyan,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeFg.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = badgeFg,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = request.perihal.ifBlank { request.docTitle },
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Text(
                text = "Pengaju: ${request.requestedByName.ifBlank { "Operator" }} (NIP. ${request.requestedBy})",
                fontSize = 11.sp,
                color = Color(0xFFCBD5E1)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "$relativeTimeLabel • ${formatEOfficeTimestamp(request.submittedAtMillis)}",
                    fontSize = 10.sp,
                    fontWeight = if (isOverdue) FontWeight.Bold else FontWeight.Normal,
                    color = if (isOverdue) Color(0xFFFCA5A5) else Color(0xFF94A3B8),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Preview PDF →",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF6EE7B7),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun TteRequestDetailAndPdfPreview(
    request: SignatureRequestRecord,
    canSign: Boolean,
    canRevoke: Boolean,
    isProcessing: Boolean,
    modifier: Modifier = Modifier,
    onRejectClick: () -> Unit,
    onApproveAndSignClick: () -> Unit,
    onRevokeClick: () -> Unit,
    onVerifyQrClick: (String) -> Unit
) {
    val activePdfUrl = remember(request) {
        if (request.isApproved && request.signedPdfUrl.isNotBlank()) request.signedPdfUrl else request.pdfUrl
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = EOfficeCardDark),
            border = BorderStroke(1.dp, EOfficeBorderDark),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = request.docTitle,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                if (request.pengirimTujuan.isNotBlank()) {
                    Text(
                        text = "Tujuan: ${request.pengirimTujuan}",
                        fontSize = 11.5.sp,
                        color = Color(0xFFCBD5E1)
                    )
                }
                Text(
                    text = "Diajukan oleh: ${request.requestedByName} (NIP. ${request.requestedBy})",
                    fontSize = 11.sp,
                    color = EOfficeAccentCyan
                )
                Text(
                    text = "Waktu Pengajuan: ${request.formatRelativeSubmittedTime()} (${formatEOfficeTimestamp(request.submittedAtMillis)})",
                    fontSize = 10.5.sp,
                    color = if (request.isSlaOverdue()) Color(0xFFFCA5A5) else Color(0xFF94A3B8),
                    fontWeight = if (request.isSlaOverdue()) FontWeight.Bold else FontWeight.Normal
                )
                if (request.isPending) {
                    val overdue = request.isSlaOverdue()
                    Surface(
                        color = if (overdue) Color(0xFF450A0A) else Color(0xFF1E293B),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (overdue) Color(0xFFEF4444) else Color(0xFFF59E0B)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 3.dp)
                    ) {
                        Text(
                            text = if (overdue) {
                                "PERINGATAN SLA: ${request.formatSlaStatusLabel()} — Mohon segera tinjau & proses TTE."
                            } else {
                                "SLA Persetujuan: ${request.formatSlaStatusLabel()}"
                            },
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (overdue) Color(0xFFFCA5A5) else Color(0xFFFDE68A),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                if (request.isApproved) {
                    Surface(
                        color = Color(0xFF064E3B),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF10B981)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "TTE Internal BPBD Sah (${request.authFactor.ifBlank { "2FA" }})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF6EE7B7)
                            )
                            Text(
                                text = "ID Verifikasi: ${request.docId} • Verifikasi publik tanpa login aktif.",
                                fontSize = 10.sp,
                                color = Color(0xFFD1FAE5)
                            )
                            Button(
                                onClick = { onVerifyQrClick(request.effectiveVerifyUrl) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_tte_open_verify_screen")
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Lihat Sertifikat Keaslian TTE", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            if (canRevoke) {
                                OutlinedButton(
                                    onClick = onRevokeClick,
                                    enabled = !isProcessing,
                                    border = BorderStroke(1.2.dp, Color(0xFFEF4444)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color(0xFF450A0A),
                                        contentColor = Color(0xFFFCA5A5)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_tte_inbox_revoke_document")
                                ) {
                                    Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Batalkan Dokumen (Revoke)", fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                } else if (request.isRevoked) {
                    Surface(
                        color = Color(0xFF450A0A),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.5.dp, Color(0xFFDC2626)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "DOKUMEN TELAH DIBATALKAN (REVOKED)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFCA5A5)
                            )
                            if (request.revokedReason.isNotBlank()) {
                                Text(
                                    text = "Alasan: ${request.revokedReason}",
                                    fontSize = 11.sp,
                                    color = Color(0xFFFEE2E2)
                                )
                            }
                            if (request.revokedBy.isNotBlank()) {
                                Text(
                                    text = "Dibatalkan oleh: ${request.revokedBy}",
                                    fontSize = 10.sp,
                                    color = Color(0xFFFCA5A5)
                                )
                            }
                            OutlinedButton(
                                onClick = { onVerifyQrClick(request.effectiveVerifyUrl) },
                                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Lihat Status Pembatalan di Verifikasi QR", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else if (request.isRejected) {
                    Surface(
                        color = Color(0xFF450A0A),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFFEF4444)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "Pengajuan Ditolak",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFCA5A5)
                            )
                            Text(
                                text = "Alasan: ${request.rejectionReason}",
                                fontSize = 11.sp,
                                color = Color(0xFFFEE2E2)
                            )
                        }
                    }
                }
            }
        }

        // PRATINJAU PDF IN-APP
        TtePdfPreviewViewer(
            documentUrl = activePdfUrl,
            label = if (request.isApproved && request.signedPdfUrl.isNotBlank()) {
                "Pratinjau PDF Resmi (Sudah Bertanda Tangan QR TTE)"
            } else {
                "Pratinjau Dokumen PDF (Menunggu Persetujuan TTE)"
            }
        )

        if (isProcessing) {
            Surface(
                color = Color(0xFF0F2942),
                border = BorderStroke(1.dp, EOfficeAccentCyan),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = EOfficeAccentCyan)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Memproses QR Code TTE, menempelkan ke PDF, mengunggah ke Firebase Storage & mencatat keabsahan...",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            }
        }

        if (request.isPending && canSign) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRejectClick,
                    enabled = !isProcessing,
                    border = BorderStroke(1.5.dp, Color(0xFFEF4444)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF2D1215),
                        contentColor = Color(0xFFFCA5A5)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("btn_tte_reject")
                ) {
                    Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tolak", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                }

                Button(
                    onClick = onApproveAndSignClick,
                    enabled = !isProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                    modifier = Modifier
                        .weight(1.3f)
                        .heightIn(min = 52.dp)
                        .testTag("btn_tte_approve_and_sign")
                ) {
                    Icon(Icons.Default.Draw, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Setujui & TTE", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                }
            }
        }
    }
}

@Composable
internal fun TtePdfPreviewViewer(
    documentUrl: String,
    label: String
) {
    val context = LocalContext.current
    var reloadNonce by remember { mutableIntStateOf(0) }
    var isLoading by remember(documentUrl, reloadNonce) { mutableStateOf(true) }
    var loadError by remember(documentUrl, reloadNonce) { mutableStateOf<String?>(null) }
    var cachedFile by remember(documentUrl, reloadNonce) { mutableStateOf<File?>(null) }
    var isImageDoc by remember(documentUrl, reloadNonce) { mutableStateOf(false) }

    var pageIndex by remember(documentUrl, reloadNonce) { mutableIntStateOf(0) }
    var pageCount by remember(documentUrl, reloadNonce) { mutableIntStateOf(0) }
    var renderedPageBitmap by remember(documentUrl, reloadNonce) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(documentUrl, reloadNonce) {
        isLoading = true
        loadError = null
        cachedFile = null
        renderedPageBitmap = null
        pageCount = 0
        pageIndex = 0

        val res = SuratKeluarPdfGenerator.downloadUrlToCachedFile(
            context = context,
            sourceUrl = documentUrl,
            cacheSubDir = "tte_preview_cache",
            filePrefix = "preview"
        )
        res.onSuccess { file ->
            cachedFile = file
            val hasPdfMagic = runCatching {
                val hdr = ByteArray(4)
                file.inputStream().use { it.read(hdr) } == 4 &&
                    hdr[0] == '%'.code.toByte() &&
                    hdr[1] == 'P'.code.toByte() &&
                    hdr[2] == 'D'.code.toByte() &&
                    hdr[3] == 'F'.code.toByte()
            }.getOrDefault(false)
            val lower = file.name.lowercase()
            isImageDoc = !hasPdfMagic && (lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".png") || lower.endsWith(".webp"))
        }.onFailure { err ->
            loadError = err.localizedMessage ?: "Gagal memuat pratinjau dokumen."
        }
        isLoading = false
    }

    // Render halaman aktif menggunakan Android native PdfRenderer
    LaunchedEffect(cachedFile, pageIndex, isImageDoc) {
        val file = cachedFile ?: return@LaunchedEffect
        if (isImageDoc) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val total = renderer.pageCount
                        withContext(Dispatchers.Main) { pageCount = total }
                        if (total > 0) {
                            val safeIdx = pageIndex.coerceIn(0, total - 1)
                            renderer.openPage(safeIdx).use { page ->
                                val targetW = 1080
                                val scale = targetW.toFloat() / page.width.coerceAtLeast(1).toFloat()
                                val targetH = (page.height * scale).roundToInt().coerceIn(200, 3200)
                                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                                Canvas(bmp).drawColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                withContext(Dispatchers.Main) {
                                    renderedPageBitmap = bmp
                                }
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                withContext(Dispatchers.Main) {
                    loadError = "Berkas bukan PDF standar atau gagal dirender: ${t.localizedMessage}"
                }
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = EOfficeCardDark),
        border = BorderStroke(1.dp, EOfficeBorderDark),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_tte_pdf_preview")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = Color(0xFFF87171),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = label,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val scope = rememberCoroutineScope()
                OutlinedButton(
                    onClick = {
                        val localPdf = cachedFile
                        if (localPdf != null && localPdf.exists() && !isImageDoc && localPdf.length() > 128L) {
                            scope.launch {
                                com.example.util.PdfGenerator.openOrSharePdfFallback(
                                    context = context,
                                    jobName = localPdf.name.ifBlank { "Dokumen_TTE_SIPAGAR_KITA.pdf" },
                                    pdfBytes = localPdf.readBytes()
                                )
                            }
                        } else {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(documentUrl)).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                Toast.makeText(
                                    context,
                                    "Tidak ada aplikasi penampil PDF eksternal.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp), tint = EOfficeAccentCyan)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Eksternal", fontSize = 10.5.sp, color = EOfficeAccentCyan, maxLines = 1, softWrap = false)
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .background(Color(0xFF0F172A), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = EOfficeAccentCyan)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Mengunduh & menyiapkan preview PDF...", fontSize = 11.5.sp, color = Color(0xFFCBD5E1))
                        }
                    }
                }
                loadError != null -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1E293B), RoundedCornerShape(8.dp))
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, tint = EOfficeAccentAmber, modifier = Modifier.size(32.dp))
                        Text(
                            text = loadError.orEmpty(),
                            fontSize = 11.5.sp,
                            color = Color(0xFFFCA5A5)
                        )
                        OutlinedButton(
                            onClick = { reloadNonce++ },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Muat Ulang Preview", fontSize = 11.5.sp)
                        }
                    }
                }
                isImageDoc && cachedFile != null -> {
                    AsyncImage(
                        model = cachedFile,
                        contentDescription = "Preview Lampiran Surat",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                    )
                }
                renderedPageBitmap != null -> {
                    val bmp = renderedPageBitmap!!
                    val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.45f, 1.8f)
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Halaman PDF ${pageIndex + 1} dari $pageCount",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspect)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                    )
                    if (pageCount > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { if (pageIndex > 0) pageIndex-- },
                                enabled = pageIndex > 0,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.NavigateBefore,
                                    contentDescription = "Sebelumnya",
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Sebelumnya",
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = "Hal. ${pageIndex + 1} / $pageCount",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = { if (pageIndex < pageCount - 1) pageIndex++ },
                                enabled = pageIndex < pageCount - 1,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = "Berikutnya",
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    Icons.AutoMirrored.Filled.NavigateNext,
                                    contentDescription = "Berikutnya",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TteRejectReasonDialog(
    request: SignatureRequestRecord,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirmReject: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Tolak Pengajuan TTE",
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Dokumen: ${request.docTitle}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF334155)
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Alasan Penolakan *", fontSize = 12.sp) },
                    placeholder = {
                        Text(
                            "Contoh: Perbaiki dulu lampirannya atau nomor surat belum sesuai.",
                            fontSize = 11.sp
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_tte_rejection_reason")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmReject(reason) },
                enabled = !isSubmitting && reason.trim().length >= 3,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_tte_reject")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text("Konfirmasi Tolak", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal", fontSize = 12.sp)
            }
        }
    )
}
