package com.example.ui.components

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.auth.AuthManager
import com.example.data.repository.PreparednessEducationRepository
import com.example.model.PreparednessBuiltInBank
import com.example.model.PreparednessCategory
import com.example.model.PreparednessEducationMessage
import com.example.util.DisplayScaleLockHelper
import com.example.util.PreparednessEducationNotificationHelper
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel Tambah & Kelola Pesan Edukasi Kesiapsiagaan dari Pusdalops-PB via Cloud Firestore
 * (`preparedness_education_messages`).
 *
 * Setiap pesan baru yang diterbitkan oleh petugas Pusdalops langsung tersinkron ke perangkat
 * masyarakat dan otomatis masuk antrean acak anti-pengulangan tanpa perlu update APK.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PusdalopsPreparednessCloudPanelDialog(
    officerName: String,
    officerNip: String,
    officerRole: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember(context) { PreparednessEducationRepository.getInstance(context) }
    val cloudMessages by repository.cloudMessages.collectAsStateWithLifecycle()

    var isFirebaseSignedIn by remember {
        mutableStateOf(runCatching { FirebaseAuth.getInstance().currentUser != null }.getOrDefault(false))
    }
    var firebaseUserEmail by remember {
        mutableStateOf(runCatching { FirebaseAuth.getInstance().currentUser?.email }.getOrNull())
    }
    var isLinkingGoogle by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
        val listener = FirebaseAuth.AuthStateListener { fa ->
            isFirebaseSignedIn = fa.currentUser != null
            firebaseUserEmail = fa.currentUser?.email
        }
        auth?.addAuthStateListener(listener)
        onDispose { auth?.removeAuthStateListener(listener) }
    }

    var titleInput by remember { mutableStateOf("") }
    var bodyInput by remember { mutableStateOf("") }
    var actionTipInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PreparednessCategory.EARLY_ACTION) }
    var feedbackBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var pendingDeleteMessage by remember { mutableStateOf<PreparednessEducationMessage?>(null) }
    var pendingPreviewMessage by remember { mutableStateOf<PreparednessEducationMessage?>(null) }

    LaunchedEffect(Unit) {
        if (!isFirebaseSignedIn) {
            val activity = DisplayScaleLockHelper.findActivity(context) ?: return@LaunchedEffect
            val autoRes = AuthManager.getInstance(context).attemptAutoSignIn(activity)
            autoRes.onSuccess { user ->
                isFirebaseSignedIn = true
                firebaseUserEmail = user.email
            }
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val msg = pendingPreviewMessage
        pendingPreviewMessage = null
        if (granted && msg != null) {
            PreparednessEducationNotificationHelper.showEducationNotification(
                context = context,
                message = msg,
                isTestPreview = true
            )
            Toast.makeText(context, "Pratinjau notifikasi dikirim ke bilah status.", Toast.LENGTH_SHORT).show()
        }
    }

    val activeCloudCount = remember(cloudMessages) { cloudMessages.count { it.isActive } }
    val dateFormatter = remember {
        SimpleDateFormat("dd MMM yyyy, HH:mm 'WIB'", Locale("id", "ID"))
    }

    val panelBg = Color(0xFF0F172A)
    val cardBg = Color(0xFF1E293B)
    val cyanAccent = Color(0xFF38BDF8)
    val emeraldAccent = Color(0xFF34D399)
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color(0xFFE2E8F0),
        focusedBorderColor = cyanAccent,
        unfocusedBorderColor = Color(0xFF475569),
        focusedLabelColor = cyanAccent,
        unfocusedLabelColor = Color(0xFF94A3B8),
        cursorColor = cyanAccent
    )

    if (pendingDeleteMessage != null) {
        val target = pendingDeleteMessage!!
        AlertDialog(
            onDismissRequest = { pendingDeleteMessage = null },
            containerColor = cardBg,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Hapus Pesan Edukasi Cloud?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Pesan \"${target.title}\" akan dihapus dari rotasi notifikasi kesiapsiagaan warga. Lanjutkan?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val res = repository.deleteCloudMessage(target.id, officerRole)
                        pendingDeleteMessage = null
                        feedbackBanner = if (res.isSuccess) {
                            true to "Pesan edukasi Cloud berhasil dihapus dari rotasi warga."
                        } else {
                            false to (res.exceptionOrNull()?.message ?: "Gagal menghapus pesan.")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("btn_confirm_delete_cloud_edu")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMessage = null }) {
                    Text("Batal", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 20.dp)
                .testTag("dialog_pusdalops_preparedness_cloud_panel"),
            shape = RoundedCornerShape(24.dp),
            color = panelBg,
            border = BorderStroke(1.dp, cyanAccent.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header Panel Pusdalops
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF172554).copy(alpha = 0.55f))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TipsAndUpdates,
                            contentDescription = "Ikon Panel Edukasi Cloud Pusdalops",
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Edukasi Kesiapsiagaan (Cloud)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "Pusdalops-PB • $officerName ($officerRole)",
                                fontSize = 11.sp,
                                color = Color(0xFF93C5FD)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_close_cloud_edu_panel")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup Panel Edukasi Cloud",
                            tint = Color.White
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Ringkasan Bank Pesan Offline + Cloud
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, Color(0xFF334155))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "${PreparednessBuiltInBank.MESSAGES.size} Pesan",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFFBBF24)
                                    )
                                    Text(
                                        text = "Bank Offline Bawaan",
                                        fontSize = 11.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, cyanAccent.copy(alpha = 0.4f))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "$activeCloudCount Aktif / ${cloudMessages.size} Total",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = cyanAccent
                                    )
                                    Text(
                                        text = "Pesan Cloud Pusdalops",
                                        fontSize = 11.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                }
                            }
                        }
                    }

                    // Status koneksi Google Petugas untuk sinkronisasi tulis Firestore Terautentikasi
                    if (!isFirebaseSignedIn) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF451A03),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B))
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Hubungkan akun Google Petugas agar publikasi, ubah status, dan hapus pesan edukasi dapat tersimpan aman ke Cloud Firestore.",
                                        fontSize = 11.5.sp,
                                        color = Color(0xFFFDE68A),
                                        lineHeight = 16.sp
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val activity = DisplayScaleLockHelper.findActivity(context) ?: return@OutlinedButton
                                            isLinkingGoogle = true
                                            coroutineScope.launch {
                                                val res = AuthManager.getInstance(context).signInWithGoogle(activity)
                                                isLinkingGoogle = false
                                                res.onSuccess { user ->
                                                    isFirebaseSignedIn = true
                                                    firebaseUserEmail = user.email
                                                    feedbackBanner = true to "Akun Google (${user.email ?: "Petugas"}) terhubung untuk sinkronisasi Cloud."
                                                }.onFailure { err ->
                                                    feedbackBanner = false to (err.localizedMessage ?: "Gagal masuk Google.")
                                                }
                                            }
                                        },
                                        enabled = !isLinkingGoogle,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_cloud_edu_google_signin"),
                                        border = BorderStroke(1.dp, Color(0xFFFBBF24))
                                    ) {
                                        Text(
                                            text = if (isLinkingGoogle) "Menghubungkan..." else "Masuk dengan Google Petugas",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFFEF3C7)
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            val activity = DisplayScaleLockHelper.findActivity(context) ?: return@TextButton
                                            isLinkingGoogle = true
                                            coroutineScope.launch {
                                                val res = AuthManager.getInstance(context).signInWithGoogleOAuthBrowser(activity)
                                                isLinkingGoogle = false
                                                res.onSuccess { user ->
                                                    isFirebaseSignedIn = true
                                                    firebaseUserEmail = user.email
                                                    feedbackBanner = true to "Akun Google (${user.email ?: "Petugas"}) terhubung via Browser."
                                                }.onFailure { err ->
                                                    feedbackBanner = false to (err.localizedMessage ?: "Gagal masuk Google via Browser.")
                                                }
                                            }
                                        },
                                        enabled = !isLinkingGoogle,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_cloud_edu_google_browser")
                                    ) {
                                        Text("Alternatif: Login Google via Browser", fontSize = 11.sp, color = Color(0xFFFDE68A))
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Text(
                                text = "Sinkron Cloud aktif (${firebaseUserEmail ?: "Terautentikasi Google"})",
                                fontSize = 11.sp,
                                color = emeraldAccent
                            )
                        }
                    }

                    // Banner Umpan Balik
                    if (feedbackBanner != null) {
                        val (isSuccess, msg) = feedbackBanner!!
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("banner_cloud_edu_feedback"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSuccess) Color(0xFF064E3B) else Color(0xFF7F1D1D),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSuccess) emeraldAccent else Color(0xFFF87171)
                                )
                            ) {
                                Text(
                                    text = msg,
                                    modifier = Modifier.padding(12.dp),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Form Tambah Pesan Baru ke Cloud
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = cardBg),
                            border = BorderStroke(1.dp, Color(0xFF334155))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.AddCircle,
                                        contentDescription = "Tambah pesan baru",
                                        tint = emeraldAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Tambah Pesan Edukasi Baru ke Cloud",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }

                                Text(
                                    text = "Pilih Pilar Kesiapsiagaan:",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF94A3B8)
                                )

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PreparednessCategory.entries.forEach { cat ->
                                        val isSelected = selectedCategory == cat
                                        val catColor = Color(cat.badgeColorHex)
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { selectedCategory = cat },
                                            label = {
                                                Text(
                                                    text = "${cat.emoji} ${cat.label}",
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = panelBg,
                                                labelColor = Color(0xFFCBD5E1),
                                                selectedContainerColor = catColor.copy(alpha = 0.28f),
                                                selectedLabelColor = Color.White
                                            ),
                                            modifier = Modifier.testTag("chip_cloud_cat_${cat.name}")
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = titleInput,
                                    onValueChange = { if (it.length <= 120) titleInput = it },
                                    label = { Text("Judul Singkat (min. 5 karakter)") },
                                    placeholder = {
                                        Text(
                                            "Contoh: Early Warning harus menghasilkan Early Action",
                                            color = Color(0xFF64748B),
                                            fontSize = 12.sp
                                        )
                                    },
                                    supportingText = {
                                        Text(
                                            "${titleInput.length}/120 karakter",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 10.5.sp
                                        )
                                    },
                                    singleLine = true,
                                    colors = textFieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("input_cloud_edu_title")
                                )

                                OutlinedTextField(
                                    value = bodyInput,
                                    onValueChange = { if (it.length <= 600) bodyInput = it },
                                    label = { Text("Isi Pesan Kesiapsiagaan (min. 15 karakter)") },
                                    placeholder = {
                                        Text(
                                            "Tulis pesan edukasi yang jernih, menenangkan, dan mendorong aksi nyata warga...",
                                            color = Color(0xFF64748B),
                                            fontSize = 12.sp
                                        )
                                    },
                                    supportingText = {
                                        Text(
                                            "${bodyInput.length}/600 karakter",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 10.5.sp
                                        )
                                    },
                                    minLines = 3,
                                    maxLines = 6,
                                    colors = textFieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("input_cloud_edu_body")
                                )

                                OutlinedTextField(
                                    value = actionTipInput,
                                    onValueChange = { if (it.length <= 220) actionTipInput = it },
                                    label = { Text("Tips Aksi Singkat (Opsional)") },
                                    placeholder = {
                                        Text(
                                            "Contoh: Simpan nomor 117 dan kenali titik kumpul desa Anda.",
                                            color = Color(0xFF64748B),
                                            fontSize = 12.sp
                                        )
                                    },
                                    singleLine = false,
                                    maxLines = 2,
                                    colors = textFieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("input_cloud_edu_tip")
                                )

                                Button(
                                    onClick = {
                                        val result = repository.addCloudMessage(
                                            title = titleInput,
                                            body = bodyInput,
                                            category = selectedCategory,
                                            actionTip = actionTipInput,
                                            officerName = officerName,
                                            officerNip = officerNip,
                                            officerRole = officerRole
                                        )
                                        if (result.isSuccess) {
                                            titleInput = ""
                                            bodyInput = ""
                                            actionTipInput = ""
                                            feedbackBanner = true to "Berhasil! Pesan edukasi diterbitkan ke Cloud dan langsung masuk antrean acak seluruh perangkat warga."
                                        } else {
                                            feedbackBanner = false to (
                                                result.exceptionOrNull()?.message
                                                    ?: "Gagal menerbitkan pesan edukasi."
                                                )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_publish_cloud_edu")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudUpload,
                                        contentDescription = "Terbitkan ke Cloud",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "TERBITKAN KE CLOUD SEMUA WARGA",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    // Header Daftar Pesan Cloud
                    item {
                        Text(
                            text = "DAFTAR PESAN CLOUD PUSDALOPS (${cloudMessages.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF94A3B8)
                        )
                    }

                    if (cloudMessages.isEmpty()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = cardBg.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, Color(0xFF334155))
                            ) {
                                Text(
                                    text = "Belum ada pesan tambahan Cloud dari Pusdalops. Saat ini perangkat warga menayangkan 36 pesan bawaan offline yang sudah terkurasi. Tambahkan pesan musiman (mis. puncak musim hujan, kemarau/karhutla, atau imbauan pimpinan) di formulir atas.",
                                    modifier = Modifier.padding(14.dp),
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }
                    } else {
                        items(cloudMessages, key = { it.id }) { item ->
                            val cat = item.categoryEnum
                            val catColor = Color(cat.badgeColorHex)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("card_cloud_edu_${item.id}"),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                border = BorderStroke(
                                    1.dp,
                                    if (item.isActive) catColor.copy(alpha = 0.45f) else Color(0xFF334155)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = catColor.copy(alpha = 0.2f)
                                        ) {
                                            Text(
                                                text = "${cat.emoji} ${cat.label}",
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = if (item.isActive) "AKTIF" else "NONAKTIF",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (item.isActive) emeraldAccent else Color(0xFF94A3B8)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Switch(
                                                checked = item.isActive,
                                                onCheckedChange = { active ->
                                                    val res = repository.toggleCloudMessageActive(
                                                        messageId = item.id,
                                                        isActive = active,
                                                        officerName = officerName,
                                                        officerNip = officerNip,
                                                        officerRole = officerRole
                                                    )
                                                    if (res.isFailure) {
                                                        feedbackBanner = false to (
                                                            res.exceptionOrNull()?.message
                                                                ?: "Gagal mengubah status pesan."
                                                            )
                                                    }
                                                },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = Color.White,
                                                    checkedTrackColor = Color(0xFF059669)
                                                ),
                                                modifier = Modifier.testTag("switch_cloud_edu_active_${item.id}")
                                            )
                                        }
                                    }

                                    Text(
                                        text = item.title,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = item.body,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp,
                                        color = Color(0xFFCBD5E1)
                                    )
                                    if (item.actionTip.isNotBlank()) {
                                        Text(
                                            text = "Aksi: ${item.actionTip}",
                                            fontSize = 11.5.sp,
                                            color = Color(0xFF7DD3FC)
                                        )
                                    }

                                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val timeLabel = if (item.createdAt > 0L) {
                                            dateFormatter.format(Date(item.createdAt))
                                        } else {
                                            "Cloud"
                                        }
                                        Text(
                                            text = "${item.createdByName} • $timeLabel",
                                            fontSize = 10.5.sp,
                                            color = Color(0xFF94A3B8),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    if (PreparednessEducationNotificationHelper.hasNotificationPermission(context)) {
                                                        PreparednessEducationNotificationHelper.showEducationNotification(
                                                            context = context,
                                                            message = item,
                                                            isTestPreview = true
                                                        )
                                                        Toast.makeText(
                                                            context,
                                                            "Pratinjau notifikasi dikirim ke bilah status.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        pendingPreviewMessage = item
                                                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("btn_cloud_edu_test_${item.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.NotificationsActive,
                                                    contentDescription = "Uji Notifikasi Pesan Ini",
                                                    tint = cyanAccent,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { pendingDeleteMessage = item },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("btn_cloud_edu_delete_${item.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Hapus Pesan Edukasi Cloud",
                                                    tint = Color(0xFFF87171),
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(8.dp)) }
                }
            }
        }
    }
}
