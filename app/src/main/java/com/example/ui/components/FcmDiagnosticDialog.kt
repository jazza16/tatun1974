package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.fcm.FcmNotificationChannels
import com.example.data.fcm.FcmSyncManager
import com.example.data.fcm.FcmTestHelper
import com.example.data.fcm.FcmTokenManager
import com.example.data.fcm.SupabaseFcmPushClient
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

private data class FcmChannelOption(
    val type: String,
    val label: String,
    val channelId: String,
    val isSilent: Boolean = false
)

private val FCM_DIAGNOSTIC_OPTIONS = listOf(
    FcmChannelOption("SOS", "SOS Kritis", FcmNotificationChannels.CH_SOS_CRITICAL),
    FcmChannelOption("LAPORAN_WARGA", "Laporan Warga", FcmNotificationChannels.CH_LAPORAN_MASUK),
    FcmChannelOption("SLA_OVERDUE", "SLA >25 Menit", FcmNotificationChannels.CH_SLA_OVERDUE),
    FcmChannelOption("PERINGATAN_DINI", "Peringatan Dini", FcmNotificationChannels.CH_PERINGATAN_DINI),
    FcmChannelOption("DELEGASI_AKTIF", "Delegasi Mandat", FcmNotificationChannels.CH_DELEGASI_AKTIF),
    FcmChannelOption("SHIFT_REMINDER", "Pengingat Shift", FcmNotificationChannels.CH_SHIFT_REMINDER),
    FcmChannelOption("CHECKLIST_FAILED", "Checklist Gagal", FcmNotificationChannels.CH_CHECKLIST_FAILED),
    FcmChannelOption("GBV_DARURAT", "GBV (Senyap)", FcmNotificationChannels.CH_GBV_DARURAT, isSilent = true)
)

/**
 * Dialog Diagnostik & Uji FCM di panel petugas/admin dengan tema Tactical Dark HUD.
 * Memungkinkan pemeriksaan status token, refresh/sinkronisasi ke Firestore, smoke test
 * lokal untuk 8 channel Android 8+, serta uji push server via Supabase Edge Function `fcm-push`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FcmDiagnosticDialog(
    officerBadgeId: String,
    officerName: String,
    officerRole: String,
    onDismiss: () -> Unit,
    onFcmStatusChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isFcmActive by remember { mutableStateOf(FcmTokenManager.isFcmActive(context)) }
    var isRegFailed by remember { mutableStateOf(FcmTokenManager.isRegistrationFailed(context)) }
    var lastToken by remember { mutableStateOf(FcmTokenManager.getLastRegisteredToken(context)) }
    val isFirebaseAuthed = remember {
        runCatching { FirebaseAuth.getInstance().currentUser != null }.getOrDefault(false)
    }

    var selectedOption by remember { mutableStateOf(FCM_DIAGNOSTIC_OPTIONS.first()) }
    var isRefreshingToken by remember { mutableStateOf(false) }
    var isSendingCloudTest by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isFeedbackError by remember { mutableStateOf(false) }

    val statusColor = if (isFcmActive) Color(0xFF4ADE80) else Color(0xFFF59E0B)
    val maskedToken = remember(lastToken) {
        val raw = lastToken.orEmpty()
        when {
            raw.isBlank() -> "Belum tersedia"
            raw.length <= 24 -> raw
            else -> "${raw.take(12)}…${raw.takeLast(10)}"
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(1.5.dp, Color(0xFF334155)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .navigationBarsPadding()
                .testTag("dialog_fcm_diagnostic")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .background(statusColor.copy(alpha = 0.14f), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isFcmActive) {
                                    Icons.Default.NotificationsActive
                                } else {
                                    Icons.Default.NotificationsOff
                                },
                                contentDescription = "Status Notifikasi FCM",
                                tint = statusColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "DIAGNOSTIK & UJI FCM",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFF8FAFC),
                                letterSpacing = 0.5.sp
                            )
                            Text(
                                text = "Status Token • 8 Channel • Uji Push",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_fcm_diag_close")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup dialog diagnostik FCM",
                            tint = Color(0xFFCBD5E1)
                        )
                    }
                }

                // Status Card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isFcmActive) "FCM: Aktif" else "FCM: Nonaktif",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusColor,
                                modifier = Modifier.testTag("text_fcm_diag_status")
                            )
                            Text(
                                text = if (isFirebaseAuthed) "Auth: Terhubung" else "Auth: Belum Login",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isFirebaseAuthed) Color(0xFF38BDF8) else Color(0xFFF59E0B)
                            )
                        }
                        if (isRegFailed) {
                            Text(
                                text = "Registrasi terakhir tertunda (offline / jaringan). Akan dicoba ulang otomatis saat online.",
                                fontSize = 11.sp,
                                color = Color(0xFFFCD34D)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Token Perangkat",
                                    fontSize = 10.sp,
                                    color = Color(0xFF94A3B8)
                                )
                                Text(
                                    text = maskedToken,
                                    fontSize = 11.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = Color(0xFFE2E8F0),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!lastToken.isNullOrBlank()) {
                                IconButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("FCM Token", lastToken))
                                        Toast.makeText(context, "Token FCM disalin.", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.testTag("btn_fcm_copy_token")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Salin token FCM",
                                        tint = Color(0xFF38BDF8),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Refresh / Sync Token
                OutlinedButton(
                    onClick = {
                        if (isRefreshingToken) return@OutlinedButton
                        isRefreshingToken = true
                        feedbackMessage = null
                        scope.launch {
                            val entity = FcmTokenManager.registerCurrentToken(
                                context = context,
                                officerNip = officerBadgeId,
                                officerName = officerName,
                                officerRole = officerRole
                            )
                            val syncedPending = FcmSyncManager.syncPendingToFirestore(context)
                            lastToken = FcmTokenManager.getLastRegisteredToken(context)
                            isRegFailed = FcmTokenManager.isRegistrationFailed(context)
                            isFcmActive = FcmTokenManager.isFcmActive(context)
                            onFcmStatusChanged(isFcmActive)
                            isRefreshingToken = false
                            if (entity != null) {
                                isFeedbackError = false
                                feedbackMessage = "Token diperbarui & tersimpan (${entity.syncStatus}). Antrean tersinkron: $syncedPending."
                            } else {
                                isFeedbackError = true
                                feedbackMessage = "Gagal memperbarui token FCM. Periksa koneksi internet dan sesi petugas."
                            }
                        }
                    },
                    enabled = !isRefreshingToken && officerBadgeId.isNotBlank(),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_fcm_refresh_token")
                ) {
                    if (isRefreshingToken) {
                        CircularProgressIndicator(
                            color = Color(0xFF38BDF8),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRefreshingToken) "Menyinkronkan Token..." else "Refresh & Sinkronkan Token",
                        color = Color(0xFF38BDF8),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                HorizontalDivider(color = Color(0xFF1E293B))

                // Channel Picker
                Text(
                    text = "Pilih Jenis & Channel Notifikasi (8 Channel)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE2E8F0)
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FCM_DIAGNOSTIC_OPTIONS.forEach { option ->
                        val isSelected = selectedOption.type == option.type
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) Color(0xFF0284C7).copy(alpha = 0.25f) else Color(0xFF1E293B),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) Color(0xFF38BDF8) else Color(0xFF334155)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { selectedOption = option }
                                .testTag("chip_fcm_channel_${option.type.lowercase()}")
                        ) {
                            Text(
                                text = option.label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color(0xFF7DD3FC) else Color(0xFFCBD5E1),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = if (selectedOption.isSilent) Color(0xFF94A3B8) else Color(0xFF38BDF8),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Channel: ${selectedOption.channelId}" +
                            if (selectedOption.isSilent) " (Mode senyap & teks disamarkan)" else "",
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF94A3B8)
                    )
                }

                // Action Buttons
                Button(
                    onClick = {
                        val testTitle = if (selectedOption.isSilent) {
                            "Pembaruan Layanan Internal"
                        } else {
                            "Uji Lokal: ${selectedOption.label}"
                        }
                        val testBody = if (selectedOption.isSilent) {
                            "Terdapat pembaruan status yang perlu ditinjau di aplikasi."
                        } else {
                            "Smoke test channel ${selectedOption.channelId} berhasil dipicu dari panel petugas."
                        }
                        val ok = FcmTestHelper.triggerLocalChannelSmokeTest(
                            context = context,
                            type = selectedOption.type,
                            title = testTitle,
                            body = testBody
                        )
                        isFeedbackError = !ok
                        feedbackMessage = if (ok) {
                            "Notifikasi lokal '${selectedOption.label}' dikirim ke channel ${selectedOption.channelId}."
                        } else {
                            "Izin notifikasi perangkat belum diberikan. Aktifkan izin notifikasi di pengaturan HP."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0EA5E9),
                        contentColor = Color(0xFF082F49)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_fcm_test_local")
                ) {
                    Icon(
                        imageVector = Icons.Default.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Uji Notifikasi Lokal (${selectedOption.label})",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                Button(
                    onClick = {
                        if (isSendingCloudTest) return@Button
                        isSendingCloudTest = true
                        isFeedbackError = false
                        feedbackMessage = "Mengirim..."
                        val currentToken = lastToken?.takeIf { it.isNotBlank() }
                        val targetTopic = if (currentToken == null) SupabaseFcmPushClient.DEFAULT_OFFICER_TOPIC else null
                        val backendChannel = SupabaseFcmPushClient.mapChannelToBackend(selectedOption.type)
                        val pushTitle = if (selectedOption.isSilent) {
                            "Pembaruan Layanan Internal"
                        } else {
                            "Uji Push ${selectedOption.label}"
                        }
                        val pushBody = if (selectedOption.isSilent) {
                            "Terdapat pembaruan status yang perlu ditinjau di aplikasi."
                        } else {
                            "Tes via Supabase Edge Function"
                        }
                        scope.launch {
                            val result = SupabaseFcmPushClient.sendTestPush(
                                supabaseUrl = BuildConfig.SUPABASE_URL,
                                edgeSecret = BuildConfig.EDGE_FCM_SECRET,
                                channel = backendChannel,
                                topic = targetTopic,
                                token = currentToken,
                                title = pushTitle,
                                body = pushBody,
                                data = mapOf(
                                    "source" to "fcm_diagnostic_dialog",
                                    "ui_type" to selectedOption.type
                                )
                            )
                            isSendingCloudTest = false
                            result.onSuccess { rawResp ->
                                val summary = SupabaseFcmPushClient.extractSafeResponseSummary(rawResp)
                                isFeedbackError = false
                                feedbackMessage = "Uji push server '${selectedOption.label}' berhasil via Supabase Edge Function (HTTP 2xx). $summary"
                            }.onFailure { err ->
                                isFeedbackError = true
                                val rawMsg = err.message.orEmpty().ifBlank { "Kesalahan tidak diketahui." }
                                feedbackMessage = "Uji push server (Supabase Edge Function) gagal: $rawMsg"
                            }
                        }
                    },
                    enabled = !isSendingCloudTest,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1E293B),
                        contentColor = Color(0xFFF8FAFC)
                    ),
                    border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_fcm_test_cloud")
                ) {
                    if (isSendingCloudTest) {
                        CircularProgressIndicator(
                            color = Color(0xFF4ADE80),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isSendingCloudTest) "Mengirim..." else "Uji Push Server (Supabase Edge)",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Result Banner
                if (!feedbackMessage.isNullOrBlank()) {
                    val accent = if (isFeedbackError) Color(0xFFF87171) else Color(0xFF4ADE80)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_fcm_diag_result")
                    ) {
                        Text(
                            text = feedbackMessage.orEmpty(),
                            fontSize = 11.5.sp,
                            color = if (isFeedbackError) Color(0xFFFECACA) else Color(0xFFBBF7D0),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}
