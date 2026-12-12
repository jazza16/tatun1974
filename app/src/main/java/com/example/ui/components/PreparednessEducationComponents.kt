package com.example.ui.components

import android.Manifest
import android.content.Intent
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.PreparednessEducationRepository
import com.example.model.PreparednessBuiltInBank
import com.example.model.PreparednessCategory
import com.example.model.PreparednessEducationMessage
import com.example.service.PreparednessEducationScheduler
import com.example.util.PreparednessEducationNotificationHelper

/**
 * Kartu Edukasi Kesiapsiagaan Acak untuk Masyarakat (Mode Warga — tanpa login).
 *
 * Menampilkan pesan kesiapsiagaan berbeda pada setiap siklus acak anti-pengulangan,
 * menggabungkan 36 pesan bawaan offline dengan pesan kurasi terbaru Pusdalops via Cloud,
 * serta memberi kendali penuh kepada warga atas notifikasi berkala (ON/OFF & frekuensi 1/2/3 hari).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreparednessEducationCitizenCard(
    onOpenEvacuationGuide: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = remember(context) { PreparednessEducationRepository.getInstance(context) }
    val currentMessage by repository.currentFeaturedMessage.collectAsStateWithLifecycle()
    val cloudMessages by repository.cloudMessages.collectAsStateWithLifecycle()
    val notifPrefs by repository.notificationPrefs.collectAsStateWithLifecycle()

    val activeCloudCount = remember(cloudMessages) { cloudMessages.count { it.isActive } }
    val totalActivePool = PreparednessBuiltInBank.MESSAGES.size + activeCloudCount
    val category = currentMessage.categoryEnum
    val accentColor = Color(category.badgeColorHex)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val sent = PreparednessEducationNotificationHelper.showEducationNotification(
                context = context,
                message = currentMessage,
                isTestPreview = true
            )
            if (sent) {
                Toast.makeText(
                    context,
                    "Notifikasi edukasi kesiapsiagaan dikirim ke bilah status.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } else {
            Toast.makeText(
                context,
                "Izin notifikasi belum diaktifkan. Aktifkan di Pengaturan perangkat agar pesan kesiapsiagaan tampil.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_preparedness_education_citizen"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Sumber Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.TipsAndUpdates,
                            contentDescription = "Ikon Edukasi Kesiapsiagaan",
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Edukasi Kesiapsiagaan Acak",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$totalActivePool materi siaga • ${if (activeCloudCount > 0) "$activeCloudCount dari Cloud Pusdalops" else "Siap Offline & Cloud"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (currentMessage.isCloudCurated) {
                        Color(0xFF0EA5E9).copy(alpha = 0.14f)
                    } else {
                        accentColor.copy(alpha = 0.12f)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (currentMessage.isCloudCurated) {
                                Icons.Default.CloudDone
                            } else {
                                Icons.Default.AutoAwesome
                            },
                            contentDescription = "Sumber Materi Kesiapsiagaan",
                            tint = if (currentMessage.isCloudCurated) Color(0xFF0284C7) else accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (currentMessage.isCloudCurated) "Cloud Pusdalops" else "Bank Siaga",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (currentMessage.isCloudCurated) Color(0xFF0284C7) else accentColor
                        )
                    }
                }
            }

            // Konten Pesan Kesiapsiagaan Saat Ini
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = "${category.emoji} ${category.label.uppercase()}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor
                        )
                    }

                    Text(
                        text = currentMessage.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("text_preparedness_current_title")
                    )

                    Text(
                        text = "\"${currentMessage.body}\"",
                        style = MaterialTheme.typography.bodyMedium,
                        fontStyle = FontStyle.Italic,
                        lineHeight = 21.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                        modifier = Modifier.testTag("text_preparedness_current_body")
                    )

                    if (currentMessage.actionTip.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Aksi:",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = currentMessage.actionTip,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            // Tombol Aksi Cepat (Acak Pesan, Bagikan, Uji Notifikasi, Panduan)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { repository.pickNextNonRepeatingMessage(recordAsDelivered = false) },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_preparedness_next_tip")
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = "Acak pesan kesiapsiagaan lain",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Acak Pesan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Pesan Kesiapsiagaan — SIPAGAR KITA")
                            putExtra(
                                Intent.EXTRA_TEXT,
                                PreparednessEducationNotificationHelper.buildShareableMessageText(currentMessage)
                            )
                        }
                        context.startActivity(
                            Intent.createChooser(shareIntent, "Bagikan Pesan Kesiapsiagaan")
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_preparedness_share_tip")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Bagikan pesan kesiapsiagaan",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bagikan", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = {
                        if (PreparednessEducationNotificationHelper.hasNotificationPermission(context)) {
                            val sent = PreparednessEducationNotificationHelper.showEducationNotification(
                                context = context,
                                message = currentMessage,
                                isTestPreview = true
                            )
                            Toast.makeText(
                                context,
                                if (sent) {
                                    "Notifikasi edukasi kesiapsiagaan dikirim ke bilah status."
                                } else {
                                    "Tidak dapat menampilkan notifikasi pada perangkat ini."
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_preparedness_test_notif")
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = "Uji notifikasi edukasi kesiapsiagaan",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Uji Notifikasi", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                TextButton(
                    onClick = onOpenEvacuationGuide,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_preparedness_open_guide")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = "Buka Panduan Evakuasi",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Panduan", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Pengaturan Notifikasi Berkala Warga
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (notifPrefs.enabled) {
                            Icons.Default.NotificationsActive
                        } else {
                            Icons.Default.NotificationsOff
                        },
                        contentDescription = "Status Notifikasi Edukasi Berkala",
                        tint = if (notifPrefs.enabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Notifikasi Edukasi Berkala",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Aktif 08.00–20.00 WIB • Otomatis jeda saat Tanggap Darurat",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = notifPrefs.enabled,
                    onCheckedChange = { enabled ->
                        repository.saveNotificationPrefs(notifPrefs.copy(enabled = enabled))
                        if (enabled) {
                            PreparednessEducationScheduler.schedulePeriodic(context, replaceExisting = true)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !PreparednessEducationNotificationHelper.hasNotificationPermission(context)
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    },
                    modifier = Modifier.testTag("switch_preparedness_edu_enabled")
                )
            }

            if (notifPrefs.enabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Frekuensi:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(1 to "Tiap Hari", 2 to "Tiap 2 Hari", 3 to "Tiap 3 Hari").forEach { (days, label) ->
                        val selected = notifPrefs.intervalDays == days
                        FilterChip(
                            selected = selected,
                            onClick = {
                                repository.saveNotificationPrefs(notifPrefs.copy(intervalDays = days))
                                PreparednessEducationScheduler.schedulePeriodic(context, replaceExisting = true)
                            },
                            label = { Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor.copy(alpha = 0.16f),
                                selectedLabelColor = accentColor
                            ),
                            modifier = Modifier.testTag("chip_preparedness_interval_$days")
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dialog Pembaca Pesan Edukasi Kesiapsiagaan Penuh yang terbuka saat warga mengetuk
 * notifikasi edukasi dari bilah notifikasi Android.
 */
@Composable
fun PreparednessMessageReaderDialog(
    message: PreparednessEducationMessage,
    onNextRandom: () -> Unit,
    onOpenEvacuationGuide: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val category = message.categoryEnum
    val accentColor = Color(category.badgeColorHex)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("dialog_preparedness_message_reader"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accentColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "${category.emoji} ${category.label}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor
                        )
                    }
                    if (message.isCloudCurated) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF0EA5E9).copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Cloud Pusdalops",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0284C7)
                            )
                        }
                    }
                }

                Text(
                    text = message.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = "\"${message.body}\"",
                    style = MaterialTheme.typography.bodyLarge,
                    fontStyle = FontStyle.Italic,
                    lineHeight = 24.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                )

                if (message.actionTip.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Langkah Kesiapsiagaan Sekarang",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = message.actionTip,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Text(
                    text = "Disampaikan oleh: ${message.createdByName.ifBlank { "Pusdalops-PB BPBD Kabupaten Mukomuko" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Pesan Kesiapsiagaan — SIPAGAR KITA")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    PreparednessEducationNotificationHelper.buildShareableMessageText(message)
                                )
                            }
                            context.startActivity(
                                Intent.createChooser(shareIntent, "Bagikan Pesan Kesiapsiagaan")
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_reader_share_preparedness")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Bagikan", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan", fontSize = 12.sp)
                    }
                    Button(
                        onClick = onNextRandom,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_reader_next_preparedness")
                    ) {
                        Icon(Icons.Default.Shuffle, contentDescription = "Pesan lainnya", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pesan Lain", fontSize = 12.sp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenEvacuationGuide()
                        },
                        modifier = Modifier.testTag("btn_reader_open_guide")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = "Panduan Evakuasi",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka Panduan Evakuasi", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("btn_reader_close_preparedness")
                    ) {
                        Text("Tutup", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
