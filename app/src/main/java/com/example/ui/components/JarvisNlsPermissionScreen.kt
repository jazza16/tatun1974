package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.WaCapturePolicyRepository
import com.example.service.JarvisStandbyManager
import com.example.training.SandboxTrainingManager
import kotlinx.coroutines.launch

/**
 * Layar Izin NotificationListenerService (NLS) & Kebijakan Jarvis Standby (UU PDP No. 27/2022).
 *
 * - Menampilkan status izin Notification Listener Android secara live.
 * - Membuka `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS` untuk mengaktifkan atau mencabut izin sistem.
 * - Menyediakan persetujuan opt-in eksplisit PDP lokal serta tombol cabut opt-in instan.
 * - Menampilkan status kebijakan dinamis `app_settings/wa_capture_policy` dari Cloud Firestore.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarvisNlsPermissionScreen(
    onClose: () -> Unit,
    onOpenPreview: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val adaptiveInsets = rememberAdaptiveSystemBarInsets()

    val policyRepo = remember(context) { WaCapturePolicyRepository(context) }
    var policy by remember { mutableStateOf(policyRepo.getCachedPolicy()) }
    var isLocalOptIn by remember { mutableStateOf(policyRepo.isLocalPdpOptInEnabled()) }
    var isNlsPermissionGranted by remember {
        mutableStateOf(JarvisStandbyManager.isNlsServiceComponentActive(context))
    }
    var isRefreshingPolicy by remember { mutableStateOf(false) }

    val isSandboxOrDemo = remember(context) {
        SandboxTrainingManager.isSandboxModeActive() || OfficerAuthManager.isDemoSessionActive(context)
    }

    BackHandler(onBack = onClose)

    // Segarkan status izin NLS setiap kali petugas kembali dari Pengaturan Sistem Android
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isNlsPermissionGranted = JarvisStandbyManager.isNlsServiceComponentActive(context)
                policy = policyRepo.getCachedPolicy()
                isLocalOptIn = policyRepo.isLocalPdpOptInEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (!isSandboxOrDemo) {
            isRefreshingPolicy = true
            policyRepo.refreshPolicyFromFirestore().onSuccess { updated ->
                policy = updated
            }
            isRefreshingPolicy = false
        }
    }

    fun launchAndroidNotificationListenerSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(
                context,
                "Tidak dapat membuka Pengaturan Akses Notifikasi di perangkat ini.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier
            .fillMaxSize()
            .testTag("jarvis_nls_permission_screen"),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(top = adaptiveInsets.topBarInset),
                title = {
                    Text(
                        text = stringResource(R.string.jarvis_nls_screen_title),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("btn_close_jarvis_nls_screen")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (isRefreshingPolicy) return@IconButton
                            scope.launch {
                                isRefreshingPolicy = true
                                val res = policyRepo.refreshPolicyFromFirestore()
                                res.onSuccess { updated ->
                                    policy = updated
                                    Toast.makeText(
                                        context,
                                        "Kebijakan wa_capture_policy diperbarui.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }.onFailure {
                                    Toast.makeText(
                                        context,
                                        "Memakai kebijakan lokal/cache aman (enabled=${policy.enabled}).",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                isRefreshingPolicy = false
                            }
                        },
                        modifier = Modifier.testTag("btn_refresh_wa_capture_policy")
                    ) {
                        if (isRefreshingPolicy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sinkron Kebijakan Firestore"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    titleContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isSandboxOrDemo) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_jarvis_sandbox_disabled")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Mode Demo Sandbox",
                                tint = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "Mode Demo / Sandbox aktif: NLS & Jarvis Standby otomatis dinonaktifkan penuh dan tidak menangkap notifikasi WhatsApp.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // Kartu Status Izin NotificationListenerService Android
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isNlsPermissionGranted) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isNlsPermissionGranted) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isNlsPermissionGranted) {
                                    Icons.Default.NotificationsActive
                                } else {
                                    Icons.Default.NotificationsOff
                                },
                                contentDescription = "Status Izin Akses Notifikasi",
                                tint = if (isNlsPermissionGranted) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Status Izin Notification Listener (Android)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isNlsPermissionGranted) {
                                        "AKTIF — SIPAGAR KITA diizinkan membaca notifikasi masuk."
                                    } else {
                                        "NONAKTIF — Izin akses notifikasi belum diberikan."
                                    },
                                    fontSize = 12.sp,
                                    color = if (isNlsPermissionGranted) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("txt_nls_permission_status")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { launchAndroidNotificationListenerSettings() },
                                enabled = !isSandboxOrDemo,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_open_android_nls_settings")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isNlsPermissionGranted) "Kelola di Pengaturan" else "Berikan Izin NLS",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (isNlsPermissionGranted || isLocalOptIn) {
                                OutlinedButton(
                                    onClick = {
                                        policyRepo.setLocalPdpOptInEnabled(false)
                                        isLocalOptIn = false
                                        Toast.makeText(
                                            context,
                                            "Opt-in Jarvis Standby dicabut di perangkat ini. Anda juga dapat mematikan izin sistem di halaman berikutnya.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        if (isNlsPermissionGranted) {
                                            launchAndroidNotificationListenerSettings()
                                        }
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_revoke_nls_permission")
                                ) {
                                    Text(
                                        text = "Cabut Izin",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // Kartu Opt-In Eksplisit PDP & Penjelasan Privasi
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = "Perlindungan Data Pribadi",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Persetujuan Opt-In & Kepatuhan UU PDP",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = "• Hanya memproses notifikasi dari paket & grup whitelist resmi BPBD.\n" +
                                "• Chat pribadi maupun grup di luar whitelist langsung diabaikan dan tidak pernah disimpan.\n" +
                                "• NIP 18 digit, nomor HP/WA, email, dan koordinat GPS otomatis diredaksi di perangkat sebelum dikirim ke ai-proxy.\n" +
                                "• Hasil ekstraksi hanya masuk sebagai DRAF_AI lokal (tidak pernah auto-simpan atau auto-sync ke Firestore).",
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        HorizontalDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Opt-In Aktifkan Jarvis Standby",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (isLocalOptIn) "Disetujui di perangkat ini" else "Nonaktif (butuh persetujuan eksplisit)",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isLocalOptIn && !isSandboxOrDemo,
                                onCheckedChange = { checked ->
                                    if (!isSandboxOrDemo) {
                                        policyRepo.setLocalPdpOptInEnabled(checked)
                                        isLocalOptIn = checked
                                    }
                                },
                                enabled = !isSandboxOrDemo,
                                modifier = Modifier.testTag("switch_jarvis_pdp_opt_in")
                            )
                        }
                    }
                }

                // Kartu Kebijakan Dinamis Firestore (app_settings/wa_capture_policy)
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = "Kebijakan Server Firestore",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Kebijakan Server (app_settings/wa_capture_policy)",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        val readyForCapture = !isSandboxOrDemo && isNlsPermissionGranted && isLocalOptIn && policy.enabled
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (readyForCapture) {
                                Color(0xFF15803D).copy(alpha = 0.14f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (readyForCapture) Icons.Default.CheckCircle else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (readyForCapture) Color(0xFF15803D) else MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (readyForCapture) {
                                        "Status Siaga Penuh: Auto-Capture grup resmi aktif."
                                    } else {
                                        "Status Standby Terkunci: policy.enabled=${policy.enabled}, optIn=$isLocalOptIn, izinNLS=$isNlsPermissionGranted (${policy.policySource})."
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        PolicyDetailLine("enabled", policy.enabled.toString())
                        PolicyDetailLine("allowedPackages", policy.allowedPackages.joinToString(", "))
                        PolicyDetailLine("allowedGroups", policy.allowedGroups.joinToString(", "))
                        PolicyDetailLine(
                            "allowedSenders",
                            if (policy.allowedSenders.isEmpty()) "(Semua anggota grup diizinkan)" else policy.allowedSenders.joinToString(", ")
                        )
                        PolicyDetailLine("requiredKeywords", policy.requiredKeywords.joinToString(", "))
                        PolicyDetailLine(
                            "requireClosingMarker",
                            policy.requireClosingMarker.ifBlank { "(Tidak diwajibkan; tetap cek … / ... & ringkasan)" }
                        )
                        PolicyDetailLine("ignoreMediaOnly", policy.ignoreMediaOnly.toString())
                        PolicyDetailLine("fallbackToShareIntent", policy.fallbackToShareIntent.toString())
                    }
                }

                if (onOpenPreview != null) {
                    OutlinedButton(
                        onClick = onOpenPreview,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_open_preview_from_nls")
                    ) {
                        Text(
                            text = "Buka Layar Preview Draf Jarvis",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(adaptiveInsets.effectiveBottomInset + 16.dp))
            }
        }
    }
}

@Composable
private fun PolicyDetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "$label:",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(138.dp)
        )
        Text(
            text = value,
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
