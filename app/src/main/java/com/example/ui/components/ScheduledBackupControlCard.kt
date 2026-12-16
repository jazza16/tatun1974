package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.backup.BackupScheduleConfig
import com.example.data.backup.ScheduledBackupFrequency
import com.example.data.backup.ScheduledBackupLogEntry
import com.example.data.backup.ScheduledFirestoreBackupManager
import com.example.service.ScheduledBackupScheduler
import com.example.ui.theme.OrangePrimary
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel Admin Tier 1 untuk mengontrol Backup Otomatis Terjadwal (Mingguan & Bulanan)
 * dari Cloud Firestore (database bernama SIPAGAR KITA) ke Google Cloud Storage Bucket.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ScheduledBackupControlCard(
    onRequestProtectedAction: (String, () -> Unit) -> Unit = { _, onApproved -> onApproved() },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(ScheduledFirestoreBackupManager.loadLocalConfig(context)) }
    var recentLogs by remember { mutableStateOf<List<ScheduledBackupLogEntry>>(emptyList()) }
    var isRunningClientBackup by remember { mutableStateOf(false) }
    var isTriggeringCloudFunction by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val refreshState: () -> Unit = {
        scope.launch {
            ScheduledFirestoreBackupManager.syncScheduleConfigFromCloud(context)
                .onSuccess { synced -> config = synced }
            recentLogs = ScheduledFirestoreBackupManager.fetchRecentBackupLogs(context, limitCount = 5)
        }
    }

    LaunchedEffect(Unit) {
        refreshState()
    }

    val anyScheduleActive = config.weeklyEnabled || config.monthlyEnabled
    val isGoogleSignedIn = Firebase.auth.currentUser != null

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
        border = BorderStroke(1.dp, Color(0xFF1E293B)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_scheduled_firestore_backup")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = (if (anyScheduleActive) Color(0xFF10B981) else Color(0xFF64748B)).copy(alpha = 0.2f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Backup,
                                contentDescription = "Backup Terjadwal Firestore ke Cloud Storage",
                                tint = if (anyScheduleActive) Color(0xFF34D399) else Color(0xFF94A3B8),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Backup Otomatis Terjadwal Firestore",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Cloud Functions (asia-southeast2) + WorkManager -> Cloud Storage",
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (anyScheduleActive) Color(0xFF059669) else Color(0xFF475569),
                    modifier = Modifier.wrapContentWidth()
                ) {
                    Text(
                        text = if (anyScheduleActive) "TERJADWAL" else "NONAKTIF",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Metadata Bucket & Named DB Info
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, Color(0xFF334155)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Target Bucket: gs://${config.bucketName}/scheduled_firestore_backups/",
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF38BDF8),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Named DB: ${config.databaseId}",
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFCBD5E1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isGoogleSignedIn) {
                        Text(
                            text = "Catatan: Login Google Sign-In diperlukan untuk unggah arsip Cloud Storage dari perangkat.",
                            fontSize = 10.5.sp,
                            color = Color(0xFFFBBF24)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Switch 1: Backup Mingguan
            ScheduleToggleRow(
                title = "Jadwal Mingguan (Minggu 02:00 WIB)",
                subtitle = "Cloud Scheduler Cron '0 2 * * 0' + WorkManager 7 Hari • Terakhir: ${formatBackupTimestamp(config.lastWeeklyBackupAt)}",
                checked = config.weeklyEnabled,
                testTag = "switch_weekly_scheduled_backup",
                onCheckedChange = { newVal ->
                    scope.launch {
                        ScheduledFirestoreBackupManager.updateScheduleSettings(
                            context = context,
                            weeklyEnabled = newVal,
                            monthlyEnabled = config.monthlyEnabled,
                            clientAutoSyncEnabled = config.clientAutoSyncEnabled
                        ).onSuccess { nextCfg ->
                            config = nextCfg
                            ScheduledBackupScheduler.schedulePeriodicBackups(context, replaceExisting = true)
                            Toast.makeText(
                                context,
                                if (newVal) "Backup otomatis mingguan diaktifkan." else "Backup mingguan dijeda.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }.onFailure { err ->
                            Toast.makeText(context, err.localizedMessage ?: "Gagal memperbarui jadwal.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )

            HorizontalDivider(color = Color(0xFF1E293B), modifier = Modifier.padding(vertical = 4.dp))

            // Switch 2: Backup Bulanan
            ScheduleToggleRow(
                title = "Jadwal Bulanan (Tanggal 1 pukul 03:00 WIB)",
                subtitle = "Cloud Scheduler Cron '0 3 1 * *' + WorkManager Bulanan • Terakhir: ${formatBackupTimestamp(config.lastMonthlyBackupAt)}",
                checked = config.monthlyEnabled,
                testTag = "switch_monthly_scheduled_backup",
                onCheckedChange = { newVal ->
                    scope.launch {
                        ScheduledFirestoreBackupManager.updateScheduleSettings(
                            context = context,
                            weeklyEnabled = config.weeklyEnabled,
                            monthlyEnabled = newVal,
                            clientAutoSyncEnabled = config.clientAutoSyncEnabled
                        ).onSuccess { nextCfg ->
                            config = nextCfg
                            ScheduledBackupScheduler.schedulePeriodicBackups(context, replaceExisting = true)
                            Toast.makeText(
                                context,
                                if (newVal) "Backup otomatis bulanan diaktifkan." else "Backup bulanan dijeda.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }.onFailure { err ->
                            Toast.makeText(context, err.localizedMessage ?: "Gagal memperbarui jadwal.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Action Buttons (min 48.dp touch target)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        onRequestProtectedAction("Ekspor Backup Firestore ke Cloud Storage") {
                            isRunningClientBackup = true
                            statusMessage = null
                            scope.launch {
                                val res = ScheduledFirestoreBackupManager.executeClientBackupToCloudStorage(
                                    context = context,
                                    frequency = ScheduledBackupFrequency.MANUAL,
                                    mode = "CLIENT_MANUAL_STORAGE"
                                )
                                isRunningClientBackup = false
                                res.onSuccess { log ->
                                    config = ScheduledFirestoreBackupManager.loadLocalConfig(context)
                                    recentLogs = listOf(log) + recentLogs.filterNot { it.backupId == log.backupId }.take(4)
                                    statusMessage = "Berhasil mengarsipkan ${log.documentCount} dokumen (${log.sizeBytes / 1024} KB) ke ${log.storagePath}"
                                    Toast.makeText(context, "Backup ke Cloud Storage berhasil!", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    statusMessage = "Gagal: ${err.localizedMessage ?: err.javaClass.simpleName}"
                                    Toast.makeText(context, err.localizedMessage ?: "Backup gagal.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    enabled = !isRunningClientBackup && !isTriggeringCloudFunction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OrangePrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_run_backup_now")
                ) {
                    if (isRunningClientBackup) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mengarsipkan...", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Backup Sekarang", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                OutlinedButton(
                    onClick = {
                        onRequestProtectedAction("Pemicu Cloud Function Ekspor Terjadwal") {
                            isTriggeringCloudFunction = true
                            statusMessage = null
                            scope.launch {
                                val res = ScheduledFirestoreBackupManager.triggerCloudFunctionBackup(
                                    context = context,
                                    frequency = ScheduledBackupFrequency.MANUAL
                                )
                                isTriggeringCloudFunction = false
                                res.onSuccess { msg ->
                                    config = ScheduledFirestoreBackupManager.loadLocalConfig(context)
                                    statusMessage = msg
                                    Toast.makeText(context, "Cloud Function ekspor berhasil dipicu.", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    statusMessage = err.localizedMessage ?: "Cloud Function gagal dihubungi."
                                    Toast.makeText(context, statusMessage, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    enabled = !isRunningClientBackup && !isTriggeringCloudFunction,
                    border = BorderStroke(1.dp, Color(0xFF38BDF8)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_trigger_cloud_function_backup")
                ) {
                    if (isTriggeringCloudFunction) {
                        CircularProgressIndicator(
                            color = Color(0xFF38BDF8),
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Memicu...", fontSize = 11.5.sp, color = Color(0xFF38BDF8))
                    } else {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Uji Cloud Function",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF38BDF8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (!statusMessage.isNullOrBlank() || config.lastBackupDetail.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF172554).copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, Color(0xFF1D4ED8).copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = Color(0xFF60A5FA),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = statusMessage ?: config.lastBackupDetail,
                            fontSize = 11.sp,
                            color = Color(0xFFDBEAFE),
                            lineHeight = 15.sp
                        )
                    }
                }
            }

            if (recentLogs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Riwayat Backup Cloud Storage Terbaru (${recentLogs.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFCBD5E1)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    recentLogs.take(3).forEach { log ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF1E293B).copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "${log.frequency} • ${log.documentCount} dok (${(log.sizeBytes / 1024L).coerceAtLeast(1L)} KB)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = log.storagePath,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFF94A3B8),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = formatBackupTimestamp(log.createdAt),
                                    fontSize = 10.sp,
                                    color = Color(0xFF34D399)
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
private fun ScheduleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Text(
                text = subtitle,
                fontSize = 10.5.sp,
                color = Color(0xFF94A3B8),
                lineHeight = 14.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF10B981),
                uncheckedThumbColor = Color(0xFFCBD5E1),
                uncheckedTrackColor = Color(0xFF334155)
            ),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(testTag)
        )
    }
}

private fun formatBackupTimestamp(millis: Long): String {
    if (millis <= 0L) return "Belum ada"
    return try {
        SimpleDateFormat("dd MMM yy HH:mm", Locale("id", "ID")).format(Date(millis))
    } catch (_: Exception) {
        "Tercatat"
    }
}
