package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.auth.AuthManager
import com.example.data.local.OfficerAuthManager
import com.example.model.District
import com.example.model.EOfficeMailRecord
import com.example.model.EOfficeMailStatus
import com.example.model.EOfficeMailType
import com.example.model.MukomukoDistricts
import com.example.security.UserRole
import com.example.ui.viewmodel.EOfficeViewModel
import com.example.ui.viewmodel.EOfficeViewModelFactory
import com.example.util.DisplayScaleLockHelper
import com.example.util.SuratKeluarPdfGenerator
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal val EOfficeBgDark = Color(0xFF0B1120)
internal val EOfficeCardDark = Color(0xFF162032)
internal val EOfficeBorderDark = Color(0xFF283548)
internal val EOfficeAccentCyan = Color(0xFF38BDF8)
internal val EOfficeAccentGreen = Color(0xFF22C55E)
internal val EOfficeAccentAmber = Color(0xFFF59E0B)

/**
 * Modul Kesekretariatan (E-Office) BPBD Kabupaten Mukomuko.
 * Menyediakan 3 Tab utama:
 * 1. Surat Masuk (`incoming_mails`)
 * 2. Surat Keluar (`outgoing_mails`)
 * 3. Disposisi (daftar disposisi pimpinan + penyelesaian oleh Koord. Administrasi / Operator)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EOfficeSecretariatScreen(
    officerName: String,
    officerNip: String,
    officerRole: String,
    initialTab: Int = 0,
    initialMailId: String? = null,
    onInitialMailConsumed: (() -> Unit)? = null,
    currentDistrict: District = MukomukoDistricts.defaultDistrict,
    onOpenKrbRtrwTab: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val isOfficerSessionActive = OfficerAuthManager(context).isOfficerLoggedIn()
    if (!isOfficerSessionActive) {
        InternalModuleLockedScreen(
            moduleTitle = "Kesekretariatan (E-Office)",
            testTag = "eoffice_screen_locked",
            onClose = onClose
        )
        return
    }
    BackHandler { onClose() }

    val viewModel: EOfficeViewModel = viewModel(factory = EOfficeViewModelFactory(context))
    val incomingMails by viewModel.incomingMails.collectAsStateWithLifecycle()
    val outgoingMails by viewModel.outgoingMails.collectAsStateWithLifecycle()
    val dispositionMails by viewModel.dispositionMails.collectAsStateWithLifecycle()
    val officers by viewModel.officers.collectAsStateWithLifecycle()
    val authorizedTteSignatories by viewModel.authorizedTteSignatories.collectAsStateWithLifecycle()
    val signatureRequests by viewModel.signatureRequests.collectAsStateWithLifecycle()
    val pendingTteForMe by viewModel.pendingTteForMe.collectAsStateWithLifecycle()
    val isAdminSessionForTteNotification = remember(officerRole, officerNip) {
        OfficerAuthManager(context).isAdminTteNotificationExcludedSession()
    }
    val showPendingTteNotice = !isAdminSessionForTteNotification && pendingTteForMe.isNotEmpty()
    val myPendingDispositions by viewModel.myPendingDispositions.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val requiresFirebaseAuth by viewModel.requiresFirebaseAuth.collectAsStateWithLifecycle()
    val isUploadingAttachment by viewModel.isUploadingAttachment.collectAsStateWithLifecycle()
    val uploadedAttachment by viewModel.uploadedAttachment.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isFeedbackError by viewModel.isFeedbackError.collectAsStateWithLifecycle()
    val coroutineScope = rememberCoroutineScope()
    var isLinkingGoogleAuth by remember { mutableStateOf(false) }

    val canIssueDisposition = remember(officerRole) { UserRole.canIssueEOfficeDisposition(officerRole) }
    val canCompleteMail = remember(officerRole) { UserRole.canCompleteEOfficeMail(officerRole) }
    val canCreateMail = remember(officerRole) { UserRole.canCreateEOfficeMail(officerRole) }
    val canRequestTte = remember(officerRole) {
        val authMgr = OfficerAuthManager(context)
        val rawRole = authMgr.getRawStoredRoleFromPrefs().ifBlank { officerRole }
        authMgr.isOfficerLoggedIn() &&
            UserRole.canRequestTteForDocument(
                role = rawRole,
                category = com.example.model.TteDocumentCategory.OUTGOING_MAIL,
                isAdminSessionActive = authMgr.isAdministratorSessionActive(),
                isMasterAdminLoggedIn = authMgr.isAdminLoggedIn()
            )
    }
    val canRevokeDocument = remember(officerRole) { UserRole.canRevokeDocument(officerRole) }
    val canAccessOfficialBpbdRelease = remember(officerRole) {
        UserRole.canAccessOfficialReleaseAndLeadershipReport(officerRole)
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    var searchQuery by remember { mutableStateOf("") }
    var incomingStatusFilter by remember { mutableStateOf("Semua") }
    var outgoingStatusFilter by remember { mutableStateOf("Semua") }
    var dispositionFilter by remember { mutableStateOf("Semua") }

    var showAddIncomingDialog by remember { mutableStateOf(false) }
    var showAddOutgoingDialog by remember { mutableStateOf(false) }
    var showOfficialBpbdReleaseDialog by remember { mutableStateOf(false) }
    var selectedMailDetail by remember { mutableStateOf<EOfficeMailRecord?>(null) }
    var dispositionTargetMail by remember { mutableStateOf<EOfficeMailRecord?>(null) }
    var completeTargetMail by remember { mutableStateOf<EOfficeMailRecord?>(null) }
    var tteRequestTargetMail by remember { mutableStateOf<EOfficeMailRecord?>(null) }
    var revokeTargetMail by remember { mutableStateOf<EOfficeMailRecord?>(null) }
    var showTteInboxDialog by remember { mutableStateOf(false) }
    var verifySignatureQuery by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialMailId, incomingMails, outgoingMails, dispositionMails) {
        val targetId = initialMailId?.trim()?.takeIf { it.isNotEmpty() } ?: return@LaunchedEffect
        val incomingMatch = incomingMails.firstOrNull { it.id == targetId }
        val outgoingMatch = outgoingMails.firstOrNull { it.id == targetId }
        val dispositionMatch = dispositionMails.firstOrNull { it.id == targetId }
        when {
            incomingMatch != null -> {
                selectedTab = 0
                selectedMailDetail = incomingMatch
                onInitialMailConsumed?.invoke()
            }
            outgoingMatch != null -> {
                selectedTab = 1
                selectedMailDetail = outgoingMatch
                onInitialMailConsumed?.invoke()
            }
            dispositionMatch != null -> {
                selectedTab = 2
                selectedMailDetail = dispositionMatch
                onInitialMailConsumed?.invoke()
            }
        }
    }

    LaunchedEffect(feedbackMessage) {
        feedbackMessage?.let { msg ->
            Toast.makeText(context, msg, if (isFeedbackError) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(requiresFirebaseAuth) {
        if (requiresFirebaseAuth) {
            val activity = DisplayScaleLockHelper.findActivity(context) ?: return@LaunchedEffect
            val autoRes = AuthManager.getInstance(context).attemptAutoSignIn(activity)
            if (autoRes.isSuccess) {
                viewModel.onFirebaseAuthConnected()
            }
        }
    }

    val openAttachmentUrl: (EOfficeMailRecord) -> Unit = { mail ->
        if (mail.fileUrl.isBlank()) {
            Toast.makeText(context, "Lampiran belum tersedia.", Toast.LENGTH_SHORT).show()
        } else {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(mail.fileUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Exception) {
                Toast.makeText(
                    context,
                    "Tidak ditemukan aplikasi penampil PDF/gambar untuk membuka tautan lampiran.",
                    Toast.LENGTH_LONG
                ).show()
            }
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
                        onClick = onClose,
                        modifier = Modifier.testTag("btn_eoffice_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali ke Dashboard Petugas"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Kesekretariatan (E-Office)",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "${if (canIssueDisposition) "Otoritas Disposisi: " else "Operator/Adm: "}$officerName ($officerRole)",
                            fontSize = 10.5.sp,
                            color = EOfficeAccentCyan
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showTteInboxDialog = true },
                        modifier = Modifier.testTag("btn_eoffice_open_tte_inbox")
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Draw,
                                contentDescription = "Kotak Masuk TTE",
                                tint = if (showPendingTteNotice) Color(0xFFFDE68A) else Color(0xFF38BDF8),
                                modifier = Modifier.size(22.dp)
                            )
                            if (showPendingTteNotice) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFEF4444),
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(16.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (pendingTteForMe.size > 9) "9+" else pendingTteForMe.size.toString(),
                                            fontSize = 8.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = { verifySignatureQuery = "" },
                        modifier = Modifier.testTag("btn_eoffice_verify_qr")
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCode2,
                            contentDescription = "Verifikasi TTE QR Code",
                            tint = Color(0xFF6EE7B7)
                        )
                    }
                    ContextualSopInfoButton(
                        moduleKey = com.example.model.SopModuleKey.KESEKRETARIATAN,
                        iconTint = Color.White,
                        buttonSize = 40.dp,
                        iconSize = 22.dp,
                        isDark = true
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // RBAC & Sync Info Strip (2 baris rapi agar tidak pernah bertabrakan)
            Surface(
                color = Color(0xFF111C30),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = if (canIssueDisposition) EOfficeAccentGreen else EOfficeAccentAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (canIssueDisposition) {
                                "Hak Akses: Lihat, Tambah & Beri Disposisi"
                            } else {
                                "Hak Akses: Lihat, Tambah & Tandai Selesai (Arsip Terkunci)"
                            },
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                    Text(
                        text = syncStatus,
                        fontSize = 9.5.sp,
                        color = if (requiresFirebaseAuth) EOfficeAccentAmber else Color(0xFF94A3B8)
                    )
                }
            }

            OperationalLegalBasisBadge(
                moduleCode = "MODUL E-OFFICE",
                isDark = true,
                onNavigateToTab = onOpenKrbRtrwTab?.let { openKrb ->
                    { _ -> openKrb() }
                },
                modifier = Modifier.padding(start = 12.dp, top = 8.dp, end = 12.dp)
            )

            // Banner Keamanan Surat Rahasia (Wajib Autentikasi Google Petugas untuk baca/tulis Firestore)
            if (requiresFirebaseAuth) {
                EOfficeConfidentialAuthBanner(
                    isLoading = isLinkingGoogleAuth,
                    onConnectGoogleClick = {
                        val activity = DisplayScaleLockHelper.findActivity(context)
                        if (activity == null) {
                            Toast.makeText(
                                context,
                                "Tidak dapat membuka dialog login Google pada konteks ini.",
                                Toast.LENGTH_LONG
                            ).show()
                            return@EOfficeConfidentialAuthBanner
                        }
                        isLinkingGoogleAuth = true
                        coroutineScope.launch {
                            val res = AuthManager.getInstance(context).signInWithGoogle(activity)
                            isLinkingGoogleAuth = false
                            res.onSuccess {
                                viewModel.onFirebaseAuthConnected()
                                Toast.makeText(
                                    context,
                                    "Akun Google Petugas terhubung. Arsip rahasia E-Office tersinkron aman.",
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
                        coroutineScope.launch {
                            val res = AuthManager.getInstance(context).signInWithGoogleOAuthBrowser(activity)
                            isLinkingGoogleAuth = false
                            res.onSuccess {
                                viewModel.onFirebaseAuthConnected()
                                Toast.makeText(
                                    context,
                                    "Akun Google Petugas terhubung via Browser. Arsip rahasia tersinkron aman.",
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

            // Banner Kotak Masuk TTE untuk Pejabat Penandatangan Aktif (Dikecualikan pada sesi login Admin)
            if (showPendingTteNotice) {
                Surface(
                    color = Color(0xFF064E3B),
                    border = BorderStroke(1.dp, Color(0xFF34D399)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clickable { showTteInboxDialog = true }
                        .testTag("banner_eoffice_pending_tte")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Draw,
                            contentDescription = "Notifikasi Menunggu TTE",
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Anda memiliki ${pendingTteForMe.size} dokumen yang menunggu TTE. Ketuk untuk membuka Kotak Masuk TTE.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            lineHeight = 14.sp
                        )
                    }
                }
            }

            // Banner Disposisi Pending untuk Petugas Aktif
            if (myPendingDispositions.isNotEmpty()) {
                Surface(
                    color = Color(0xFF1E3A5F),
                    border = BorderStroke(1.dp, EOfficeAccentCyan.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clickable { selectedTab = 2; dispositionFilter = "Tugas Saya" }
                        .testTag("banner_my_pending_dispositions")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Notifikasi Disposisi",
                            tint = EOfficeAccentAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Anda memiliki ${myPendingDispositions.size} disposisi surat aktif yang perlu ditindaklanjuti. Ketuk untuk membuka.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            lineHeight = 14.sp
                        )
                    }
                }
            }

            // 3 Tab Utama: Surat Masuk, Surat Keluar, Disposisi
            val newIncomingCount = remember(incomingMails) {
                incomingMails.count { it.status == EOfficeMailStatus.BARU }
            }
            val activeDispositionCount = remember(dispositionMails) {
                dispositionMails.count { it.status == EOfficeMailStatus.DIDISPOSISI }
            }
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color(0xFF0F172A),
                contentColor = EOfficeAccentCyan
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.testTag("tab_eoffice_surat_masuk"),
                    text = {
                        EOfficeTabLabelWithPill(
                            label = "Masuk",
                            count = incomingMails.size,
                            highlight = newIncomingCount > 0,
                            highlightBg = EOfficeAccentAmber,
                            highlightFg = Color.Black
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.testTag("tab_eoffice_surat_keluar"),
                    text = {
                        EOfficeTabLabelWithPill(
                            label = "Keluar",
                            count = outgoingMails.size,
                            highlight = false,
                            highlightBg = EOfficeAccentGreen,
                            highlightFg = Color.Black
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    modifier = Modifier.testTag("tab_eoffice_disposisi"),
                    text = {
                        EOfficeTabLabelWithPill(
                            label = "Disposisi",
                            count = dispositionMails.size,
                            highlight = activeDispositionCount > 0,
                            highlightBg = EOfficeAccentCyan,
                            highlightFg = Color.Black
                        )
                    }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    modifier = Modifier.testTag("tab_eoffice_arsip_surat"),
                    text = {
                        Text(
                            text = "Arsip Surat",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }

            // Search Bar (khusus tab Masuk / Keluar / Disposisi; tab Arsip Surat memiliki filter lengkap tersendiri)
            if (selectedTab != 3) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        "Cari nomor surat, pengirim/tujuan, atau perihal...",
                        fontSize = 12.sp,
                        color = Color(0xFF94A3B8)
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null, tint = EOfficeAccentCyan)
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus Pencarian", tint = Color(0xFF94A3B8))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = EOfficeAccentCyan,
                    unfocusedBorderColor = EOfficeBorderDark,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = EOfficeCardDark,
                    unfocusedContainerColor = EOfficeCardDark
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("input_eoffice_search")
            )
            }

            when (selectedTab) {
                0 -> {
                    val filtered = remember(incomingMails, searchQuery, incomingStatusFilter) {
                        incomingMails.filter { mail ->
                            val matchesStatus = incomingStatusFilter == "Semua" ||
                                mail.status.equals(incomingStatusFilter, ignoreCase = true)
                            val q = searchQuery.trim().lowercase(Locale.ROOT)
                            val matchesQuery = q.isBlank() ||
                                mail.nomorSurat.lowercase(Locale.ROOT).contains(q) ||
                                mail.pengirimTujuan.lowercase(Locale.ROOT).contains(q) ||
                                mail.perihal.lowercase(Locale.ROOT).contains(q)
                            matchesStatus && matchesQuery
                        }
                    }
                    IncomingMailTabContent(
                        mails = filtered,
                        statusFilter = incomingStatusFilter,
                        onStatusFilterChange = { incomingStatusFilter = it },
                        canCreateMail = canCreateMail,
                        onAddIncomingClick = {
                            viewModel.clearAttachmentState()
                            showAddIncomingDialog = true
                        },
                        onMailClick = { selectedMailDetail = it }
                    )
                }

                1 -> {
                    val filtered = remember(outgoingMails, searchQuery, outgoingStatusFilter) {
                        outgoingMails.filter { mail ->
                            val matchesStatus = outgoingStatusFilter == "Semua" ||
                                mail.status.equals(outgoingStatusFilter, ignoreCase = true)
                            val q = searchQuery.trim().lowercase(Locale.ROOT)
                            val matchesQuery = q.isBlank() ||
                                mail.nomorSurat.lowercase(Locale.ROOT).contains(q) ||
                                mail.pengirimTujuan.lowercase(Locale.ROOT).contains(q) ||
                                mail.perihal.lowercase(Locale.ROOT).contains(q)
                            matchesStatus && matchesQuery
                        }
                    }
                    OutgoingMailTabContent(
                        mails = filtered,
                        statusFilter = outgoingStatusFilter,
                        onStatusFilterChange = { outgoingStatusFilter = it },
                        canCreateMail = canCreateMail,
                        canAccessOfficialBpbdRelease = canAccessOfficialBpbdRelease,
                        onAddOutgoingClick = {
                            viewModel.clearAttachmentState()
                            showAddOutgoingDialog = true
                        },
                        onOpenOfficialBpbdReleaseFormClick = {
                            showOfficialBpbdReleaseDialog = true
                        },
                        onMailClick = { selectedMailDetail = it }
                    )
                }

                2 -> {
                    val cleanCurrentNip = officerNip.trim().replace(Regex("[\\s\\-]+"), "")
                    val filtered = remember(dispositionMails, searchQuery, dispositionFilter, cleanCurrentNip, officerName) {
                        dispositionMails.filter { mail ->
                            val matchesTabFilter = when (dispositionFilter) {
                                "Tugas Saya" -> (cleanCurrentNip.isNotBlank() &&
                                    mail.disposisiPenerimaNip.replace(Regex("[\\s\\-]+"), "").equals(cleanCurrentNip, ignoreCase = true)) ||
                                    mail.disposisiPenerimaNama.equals(officerName.trim(), ignoreCase = true)
                                "Didisposisi" -> mail.status == EOfficeMailStatus.DIDISPOSISI
                                "Selesai" -> mail.status == EOfficeMailStatus.SELESAI
                                else -> true
                            }
                            val q = searchQuery.trim().lowercase(Locale.ROOT)
                            val matchesQuery = q.isBlank() ||
                                mail.nomorSurat.lowercase(Locale.ROOT).contains(q) ||
                                mail.perihal.lowercase(Locale.ROOT).contains(q) ||
                                mail.disposisiPenerimaNama.lowercase(Locale.ROOT).contains(q) ||
                                mail.disposisiInstruksi.lowercase(Locale.ROOT).contains(q)
                            matchesTabFilter && matchesQuery
                        }
                    }
                    DispositionTabContent(
                        dispositions = filtered,
                        filter = dispositionFilter,
                        onFilterChange = { dispositionFilter = it },
                        canIssueDisposition = canIssueDisposition,
                        canCompleteMail = canCompleteMail,
                        onViewDetail = { selectedMailDetail = it },
                        onEditDisposition = { dispositionTargetMail = it },
                        onMarkCompleted = { completeTargetMail = it }
                    )
                }

                else -> {
                    EOfficeArchiveTabSection(
                        officerName = officerName,
                        officerNip = officerNip,
                        officerRole = officerRole
                    )
                }
            }
        }
    }

    // DIALOG TAMBAH SURAT MASUK
    if (showAddIncomingDialog) {
        AddIncomingMailDialog(
            isUploading = isUploadingAttachment,
            isSubmitting = isSubmitting,
            uploadedFile = uploadedAttachment,
            onPickAttachment = { uri -> viewModel.uploadAttachment(uri, EOfficeMailType.INCOMING) },
            onDismiss = { if (!isSubmitting && !isUploadingAttachment) showAddIncomingDialog = false },
            onSubmit = { nomor, tanggal, pengirim, perihal ->
                viewModel.submitIncomingMail(
                    nomorSurat = nomor,
                    tanggal = tanggal,
                    pengirim = pengirim,
                    perihal = perihal,
                    actorName = officerName,
                    actorNip = officerNip,
                    actorRole = officerRole,
                    onSuccess = { showAddIncomingDialog = false }
                )
            }
        )
    }

    // DIALOG TAMBAH SURAT KELUAR (DRAF TANPA AUTO-QR TTE)
    if (showAddOutgoingDialog) {
        AddOutgoingMailDialog(
            suggestedAutoNumber = viewModel.suggestNextOutgoingNumber(),
            canRequestTte = canRequestTte,
            isUploading = isUploadingAttachment,
            isSubmitting = isSubmitting,
            uploadedFile = uploadedAttachment,
            onPickAttachment = { uri -> viewModel.uploadAttachment(uri, EOfficeMailType.OUTGOING) },
            onSuggestAutoNumber = { classification, dateIso ->
                viewModel.suggestNextOutgoingNumber(classification = classification, dateIso = dateIso)
            },
            onGenerateDraftPdf = { nomor, tanggal, tujuan, perihal, ringkasan, pNama, pJabatan, pNip ->
                viewModel.generateAndUploadDraftOutgoingPdf(
                    nomorSurat = nomor,
                    tanggal = tanggal,
                    tujuan = tujuan,
                    perihal = perihal,
                    ringkasanIsi = ringkasan,
                    pejabatNama = pNama,
                    pejabatJabatan = pJabatan,
                    pejabatNip = pNip
                )
            },
            onDismiss = { if (!isSubmitting && !isUploadingAttachment) showAddOutgoingDialog = false },
            onSubmit = { nomor, isAuto, tanggal, tujuan, perihal, status, pNama, pJabatan, pNip, ringkasan, autoTte, selectedOfficer ->
                viewModel.submitOutgoingMail(
                    nomorSurat = nomor,
                    isAutoNumber = isAuto,
                    tanggal = tanggal,
                    tujuan = tujuan,
                    perihal = perihal,
                    status = status,
                    actorName = officerName,
                    actorNip = officerNip,
                    actorRole = officerRole,
                    pejabatNama = pNama,
                    pejabatJabatan = pJabatan,
                    pejabatNip = pNip,
                    ringkasanIsi = ringkasan,
                    autoSubmitTte = autoTte,
                    targetSignatoryOption = selectedOfficer,
                    onSuccess = { showAddOutgoingDialog = false }
                )
            }
        )
    }

    // DIALOG DETAIL SURAT MASUK / KELUAR
    selectedMailDetail?.let { mail ->
        val freshMail = if (mail.mailType == EOfficeMailType.INCOMING) {
            incomingMails.find { it.id == mail.id } ?: mail
        } else {
            outgoingMails.find { it.id == mail.id } ?: mail
        }
        val latestTteRequest = signatureRequests.firstOrNull { it.mailId == freshMail.id }
        MailDetailDialog(
            mail = freshMail,
            canIssueDisposition = canIssueDisposition,
            canCompleteMail = canCompleteMail,
            canRequestTte = canRequestTte,
            canRevokeDocument = canRevokeDocument,
            latestTteRequest = latestTteRequest,
            onOpenAttachment = { openAttachmentUrl(freshMail) },
            onRequestTte = {
                selectedMailDetail = null
                tteRequestTargetMail = freshMail
            },
            onVerifyTte = { verifyUrlOrId ->
                selectedMailDetail = null
                verifySignatureQuery = verifyUrlOrId
            },
            onRevokeDocument = {
                selectedMailDetail = null
                revokeTargetMail = freshMail
            },
            onDownloadOutgoingPdf = { targetMail ->
                SuratKeluarPdfGenerator.generateAndDownloadPdf(
                    context = context,
                    mail = targetMail,
                    launchShareIntent = true
                )
            },
            onPrintOutgoingPdf = { targetMail ->
                SuratKeluarPdfGenerator.printOutgoingMailPdf(
                    context = context,
                    mail = targetMail
                )
            },
            onGiveDisposition = {
                selectedMailDetail = null
                dispositionTargetMail = freshMail
            },
            onMarkCompleted = {
                selectedMailDetail = null
                completeTargetMail = freshMail
            },
            onDismiss = { selectedMailDetail = null }
        )
    }

    // DIALOG PEMBATALAN DOKUMEN (REVOKE — KHUSUS MANAJER)
    revokeTargetMail?.let { targetMail ->
        TteRevokeDocumentDialog(
            documentTitle = "${targetMail.nomorSurat} • ${targetMail.perihal}",
            docId = targetMail.tteDocId,
            isSubmitting = isSubmitting,
            onDismiss = { if (!isSubmitting) revokeTargetMail = null },
            onConfirmRevoke = { reason ->
                viewModel.revokeOutgoingDocument(
                    mail = targetMail,
                    reason = reason,
                    actorName = officerName,
                    actorNip = officerNip,
                    actorRole = officerRole,
                    onSuccess = { revokeTargetMail = null }
                )
            }
        )
    }

    // DIALOG AJUKAN TTE KE ASN / PEJABAT
    tteRequestTargetMail?.let { mail ->
        SubmitTteRequestDialog(
            mail = mail,
            authorizedSignatories = authorizedTteSignatories,
            isSubmitting = isSubmitting,
            onDismiss = { if (!isSubmitting) tteRequestTargetMail = null },
            onSubmit = { targetSignatory ->
                viewModel.submitTteRequest(
                    mail = mail,
                    targetSignatory = targetSignatory,
                    actorName = officerName,
                    actorNip = officerNip,
                    actorRole = officerRole,
                    onSuccess = { tteRequestTargetMail = null }
                )
            }
        )
    }

    // DIALOG BERI DISPOSISI (KHUSUS MANAJER / SEKRETARIS / KALAK)
    dispositionTargetMail?.let { mail ->
        DispositionFormDialog(
            mail = mail,
            officers = officers,
            isSubmitting = isSubmitting,
            onDismiss = { if (!isSubmitting) dispositionTargetMail = null },
            onSubmit = { recipient, instruksi ->
                viewModel.submitDisposition(
                    mail = mail,
                    recipient = recipient,
                    instruksi = instruksi,
                    actorName = officerName,
                    actorNip = officerNip,
                    actorRole = officerRole,
                    onSuccess = { dispositionTargetMail = null }
                )
            }
        )
    }

    // DIALOG TANDAI SELESAI (KOORD. ADMINISTRASI / OPERATOR / MANAJER)
    completeTargetMail?.let { mail ->
        CompleteMailDialog(
            mail = mail,
            isSubmitting = isSubmitting,
            onDismiss = { if (!isSubmitting) completeTargetMail = null },
            onConfirm = { note ->
                viewModel.markCompleted(
                    mail = mail,
                    completionNote = note,
                    actorName = officerName,
                    actorNip = officerNip,
                    actorRole = officerRole,
                    onSuccess = { completeTargetMail = null }
                )
            }
        )
    }

    // HALAMAN KOTAK MASUK TTE (PEJABAT PENANDATANGAN)
    if (showTteInboxDialog) {
        Dialog(
            onDismissRequest = { showTteInboxDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            TteInboxScreen(
                officerName = officerName,
                officerNip = officerNip,
                officerRole = officerRole,
                currentDistrict = currentDistrict,
                onOpenKrbRtrwTab = onOpenKrbRtrwTab?.let { openTab ->
                    {
                        showTteInboxDialog = false
                        openTab()
                    }
                },
                onClose = { showTteInboxDialog = false }
            )
        }
    }

    // HALAMAN VERIFIKASI TTE QR CODE DOKUMEN
    verifySignatureQuery?.let { query ->
        Dialog(
            onDismissRequest = { verifySignatureQuery = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            DocumentVerificationScreen(
                initialDocIdOrUrl = query,
                onClose = { verifySignatureQuery = null }
            )
        }
    }

    // FORM KOP RESMI BPBD: PEMBERITAHUAN/RILIS & LAPORAN BERJENJANG PIMPINAN (HANYA 5 JABATAN BERWENANG)
    if (showOfficialBpbdReleaseDialog && canAccessOfficialBpbdRelease) {
        val currentTmaList: List<com.example.data.repository.TmaObservationRecord> = remember(context) {
            com.example.data.repository.TmaMonitoringRepository.getObservations(context)
        }
        OfficialBpbdReleaseReportFormDialog(
            initialMode = com.example.util.OfficialReleaseDocumentMode.LAPORAN_BERJENJANG_PIMPINAN,
            currentDistrict = currentDistrict,
            capSyncResult = null,
            hydroAnomalySnapshot = null,
            tmaObservations = currentTmaList,
            latestEarthquake = null,
            onSavedToEOffice = {
                showOfficialBpbdReleaseDialog = false
            },
            onDismiss = { showOfficialBpbdReleaseDialog = false }
        )
    }
}

@Composable
private fun IncomingMailTabContent(
    mails: List<EOfficeMailRecord>,
    statusFilter: String,
    onStatusFilterChange: (String) -> Unit,
    canCreateMail: Boolean,
    onAddIncomingClick: () -> Unit,
    onMailClick: (EOfficeMailRecord) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (canCreateMail) {
            Button(
                onClick = onAddIncomingClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .heightIn(min = 48.dp)
                    .testTag("btn_add_incoming_mail")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "+ Tambah Surat Masuk",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Semua", EOfficeMailStatus.BARU, EOfficeMailStatus.DIDISPOSISI, EOfficeMailStatus.SELESAI).forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { onStatusFilterChange(st) },
                    label = {
                        Text(
                            text = st,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = HudFilterChipDefaults.colors(accent = EOfficeAccentCyan),
                    border = HudFilterChipDefaults.border(selected = statusFilter == st, accent = EOfficeAccentCyan),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (mails.isEmpty()) {
                item(key = "incoming_empty_state") {
                    EOfficeEmptyState(
                        title = "Belum ada arsip Surat Masuk",
                        subtitle = "Tekan \"+ Tambah Surat Masuk\" untuk mengunggah scan PDF atau Foto surat masuk."
                    )
                }
            } else {
                items(mails, key = { it.id }) { mail ->
                    EOfficeMailCard(mail = mail, onClick = { onMailClick(mail) })
                }
            }
        }
    }
}

@Composable
private fun OutgoingMailTabContent(
    mails: List<EOfficeMailRecord>,
    statusFilter: String,
    onStatusFilterChange: (String) -> Unit,
    canCreateMail: Boolean,
    canAccessOfficialBpbdRelease: Boolean = false,
    onAddOutgoingClick: () -> Unit,
    onOpenOfficialBpbdReleaseFormClick: () -> Unit = {},
    onMailClick: (EOfficeMailRecord) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (canCreateMail) {
            Button(
                onClick = onAddOutgoingClick,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .heightIn(min = 48.dp)
                    .testTag("btn_add_outgoing_mail")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "+ Tambah Surat Keluar",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
            if (canAccessOfficialBpbdRelease) {
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onOpenOfficialBpbdReleaseFormClick,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E40AF)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_eoffice_official_bpbd_release_form")
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "+ Form Kop Resmi BPBD (Rilis & Laporan Berjenjang Pimpinan)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Semua", EOfficeMailStatus.SELESAI, EOfficeMailStatus.BARU).forEach { st ->
                FilterChip(
                    selected = statusFilter == st,
                    onClick = { onStatusFilterChange(st) },
                    label = {
                        Text(
                            text = st,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = HudFilterChipDefaults.colors(accent = EOfficeAccentGreen),
                    border = HudFilterChipDefaults.border(selected = statusFilter == st, accent = EOfficeAccentGreen),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (mails.isEmpty()) {
                item(key = "outgoing_empty_state") {
                    EOfficeEmptyState(
                        title = "Belum ada arsip Surat Keluar",
                        subtitle = "Catat nomor surat otomatis/manual beserta unggahan scan surat yang sudah ditandatangani."
                    )
                }
            } else {
                items(mails, key = { it.id }) { mail ->
                    EOfficeMailCard(mail = mail, onClick = { onMailClick(mail) })
                }
            }
        }
    }
}

@Composable
private fun DispositionTabContent(
    dispositions: List<EOfficeMailRecord>,
    filter: String,
    onFilterChange: (String) -> Unit,
    canIssueDisposition: Boolean,
    canCompleteMail: Boolean,
    onViewDetail: (EOfficeMailRecord) -> Unit,
    onEditDisposition: (EOfficeMailRecord) -> Unit,
    onMarkCompleted: (EOfficeMailRecord) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Semua", "Tugas Saya", EOfficeMailStatus.DIDISPOSISI, EOfficeMailStatus.SELESAI).forEach { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { onFilterChange(f) },
                    label = {
                        Text(
                            text = f,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    },
                    colors = HudFilterChipDefaults.colors(accent = EOfficeAccentAmber),
                    border = HudFilterChipDefaults.border(selected = filter == f, accent = EOfficeAccentAmber),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (dispositions.isEmpty()) {
                item(key = "disposition_empty_state") {
                    EOfficeEmptyState(
                        title = "Belum ada data Disposisi",
                        subtitle = "Manajer / Sekretaris / Kalak dapat membuka detail Surat Masuk lalu menekan tombol \"Beri Disposisi\"."
                    )
                }
            } else {
                items(dispositions, key = { it.id }) { mail ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = EOfficeCardDark),
                        border = BorderStroke(
                            1.dp,
                            if (mail.status == EOfficeMailStatus.DIDISPOSISI) EOfficeAccentCyan.copy(alpha = 0.6f)
                            else EOfficeAccentGreen.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onViewDetail(mail) }
                            .testTag("disposition_card_${mail.id}")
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
                                    text = mail.nomorSurat,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = EOfficeAccentCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                EOfficeStatusBadge(status = mail.status)
                            }
                            Text(
                                text = mail.perihal,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Asal: ${mail.pengirimTujuan} • Tgl: ${mail.tanggal}",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                            Surface(
                                color = Color(0xFF0F172A),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, EOfficeBorderDark),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Penerima: ${mail.disposisiPenerimaNama} (NIP. ${mail.disposisiPenerimaNip})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EOfficeAccentAmber
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Instruksi: ${mail.disposisiInstruksi}",
                                        fontSize = 11.5.sp,
                                        color = Color(0xFFE2E8F0)
                                    )
                                    if (mail.disposisiBy.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Pemberi Disposisi: ${mail.disposisiBy}",
                                            fontSize = 10.sp,
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onViewDetail(mail) },
                                    border = BorderStroke(1.dp, EOfficeBorderDark),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Detail Surat", fontSize = 11.sp, color = Color.White)
                                }
                                if (mail.status == EOfficeMailStatus.DIDISPOSISI && canCompleteMail) {
                                    Button(
                                        onClick = { onMarkCompleted(mail) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_complete_disposition_${mail.id}")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Tandai Selesai", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                } else if (mail.status == EOfficeMailStatus.DIDISPOSISI && canIssueDisposition) {
                                    OutlinedButton(
                                        onClick = { onEditDisposition(mail) },
                                        border = BorderStroke(1.dp, EOfficeAccentAmber),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Ubah Disposisi", fontSize = 11.sp, color = EOfficeAccentAmber)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EOfficeMailCard(
    mail: EOfficeMailRecord,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = EOfficeCardDark),
        border = BorderStroke(1.dp, EOfficeBorderDark),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("mail_card_${mail.id}")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (mail.status == EOfficeMailStatus.BARU) Icons.Default.MarkEmailUnread else Icons.Default.MarkEmailRead,
                        contentDescription = null,
                        tint = EOfficeAccentCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = mail.nomorSurat,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = EOfficeAccentCyan
                    )
                }
                EOfficeStatusBadge(status = mail.status)
            }

            Text(
                text = mail.perihal,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Text(
                text = "${if (mail.mailType == EOfficeMailType.INCOMING) "Dari" else "Tujuan"}: ${mail.pengirimTujuan}",
                fontSize = 11.5.sp,
                color = Color(0xFFCBD5E1)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tgl Surat: ${mail.tanggal}",
                    fontSize = 10.5.sp,
                    color = Color(0xFF94A3B8),
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (mail.isPdfAttachment) Icons.Default.PictureAsPdf else if (mail.hasAttachment) Icons.Default.Image else Icons.Default.AttachFile,
                        contentDescription = null,
                        tint = if (mail.isPdfAttachment) Color(0xFFF87171) else EOfficeAccentGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (mail.isPdfAttachment) "Scan PDF" else if (mail.hasAttachment) "Scan Foto" else "Tanpa File",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFCBD5E1),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (mail.mailType == EOfficeMailType.OUTGOING) {
                when {
                    mail.isTteApproved && mail.tteDocId.isNotBlank() -> {
                        Surface(
                            color = Color(0xFF064E3B).copy(alpha = 0.6f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCode2,
                                    contentDescription = null,
                                    tint = Color(0xFF6EE7B7),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Disetujui & TTE QR Sah • ID: ${mail.tteDocId.take(14)}",
                                    fontSize = 10.sp,
                                    color = Color(0xFF6EE7B7),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    mail.isTtePending -> {
                        Surface(
                            color = Color(0xFF78350F).copy(alpha = 0.55f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HourglassTop,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE68A),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Menunggu Persetujuan TTE (${mail.tteTargetSignatoryName.ifBlank { "Pejabat" }})",
                                    fontSize = 10.sp,
                                    color = Color(0xFFFDE68A),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    mail.isTteRejected -> {
                        Surface(
                            color = Color(0xFF7F1D1D).copy(alpha = 0.55f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Draw,
                                    contentDescription = null,
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Pengajuan TTE Ditolak — Ketuk detail untuk ajukan ulang",
                                    fontSize = 10.sp,
                                    color = Color(0xFFFCA5A5),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (mail.disposisiPenerimaNama.isNotBlank()) {
                Surface(
                    color = Color(0xFF0F172A),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Assignment,
                            contentDescription = null,
                            tint = EOfficeAccentAmber,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Disposisi ke: ${mail.disposisiPenerimaNama}",
                            fontSize = 10.5.sp,
                            color = EOfficeAccentAmber,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun EOfficeTabLabelWithPill(
    label: String,
    count: Int,
    highlight: Boolean,
    highlightBg: Color,
    highlightFg: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (highlight) highlightBg else Color(0xFF1E293B),
            border = if (highlight) null else BorderStroke(1.dp, Color(0xFF334155))
        ) {
            Text(
                text = if (count > 99) "99+" else count.toString(),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (highlight) highlightFg else Color(0xFFCBD5E1),
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }
    }
}

@Composable
internal fun EOfficeConfidentialAuthBanner(
    isLoading: Boolean,
    onConnectGoogleClick: () -> Unit,
    inDialog: Boolean = false,
    onConnectBrowserGoogleClick: (() -> Unit)? = null
) {
    Surface(
        color = Color(0xFF1E1B4B),
        border = BorderStroke(1.dp, Color(0xFF818CF8)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (inDialog) 0.dp else 12.dp,
                vertical = if (inDialog) 2.dp else 6.dp
            )
            .testTag("banner_eoffice_require_google_auth")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Keamanan Arsip Surat Rahasia",
                    tint = Color(0xFFFDE68A),
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Keamanan Arsip Rahasia (Wajib Login Google Petugas)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    lineHeight = 15.sp
                )
            }
            Text(
                text = "Koleksi Surat Masuk, Surat Keluar, dan TTE dikunci dari akses publik. Hubungkan akun Google Petugas Anda untuk membuka & menyinkronkan arsip secara aman.",
                fontSize = 10.5.sp,
                color = Color(0xFFE0E7FF),
                lineHeight = 14.5.sp
            )
            Button(
                onClick = onConnectGoogleClick,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_eoffice_google_signin")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = if (isLoading) "Menghubungkan Akun Google..." else "Login Akun Google Petugas",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onConnectBrowserGoogleClick != null) {
                OutlinedButton(
                    onClick = onConnectBrowserGoogleClick,
                    enabled = !isLoading,
                    border = BorderStroke(1.dp, Color(0xFF818CF8).copy(alpha = 0.75f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("btn_eoffice_google_browser_signin")
                ) {
                    Text(
                        text = "Alternatif: Login Google via Browser",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFE0E7FF),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun EOfficeStatusBadge(status: String) {
    val (bg, fg) = when (EOfficeMailStatus.normalize(status)) {
        EOfficeMailStatus.DIDISPOSISI -> Color(0xFF0284C7).copy(alpha = 0.25f) to Color(0xFF7DD3FC)
        EOfficeMailStatus.SELESAI -> Color(0xFF16A34A).copy(alpha = 0.25f) to Color(0xFF86EFAC)
        else -> Color(0xFFD97706).copy(alpha = 0.25f) to Color(0xFFFDE68A)
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.6f))
    ) {
        Text(
            text = EOfficeMailStatus.normalize(status),
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            color = fg,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun EOfficeEmptyState(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 44.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = Color(0xFF475569),
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFCBD5E1),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = Color(0xFF94A3B8),
                textAlign = TextAlign.Center
            )
        }
    }
}

internal fun formatEOfficeTimestamp(millis: Long): String {
    if (millis <= 0L) return "-"
    return try {
        SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale("id", "ID")).format(Date(millis))
    } catch (_: Exception) {
        "-"
    }
}
