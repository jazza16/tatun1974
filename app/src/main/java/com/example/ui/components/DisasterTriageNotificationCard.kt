package com.example.ui.components

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.District
import com.example.ui.theme.OrangeOnPrimary
import com.example.ui.theme.OrangePrimary
import com.example.util.DisasterTriageLevel
import com.example.util.DisasterTriageNotificationManager
import com.example.util.DisasterTriageSignal
import com.example.util.TriageNotificationSettings

/**
 * Kartu Pengaturan & Pantauan Langsung Notifikasi Siaga Bencana Berbasis Triase Pewarnaan
 * (Hijau Aman, Kuning Waspada, Oranye Siaga, Merah Awas) untuk seluruh fitur SIPAGAR KITA.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisasterTriageNotificationCard(
    currentDistrict: District,
    settings: TriageNotificationSettings,
    activeSignals: List<DisasterTriageSignal>,
    onUpdateSettings: (TriageNotificationSettings) -> Unit,
    onTestTriageNotification: (Context, DisasterTriageLevel) -> Unit,
    onNavigateToTab: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingTestLevel by remember { mutableStateOf<DisasterTriageLevel?>(null) }
    var pendingReportTestIsOfficer by remember { mutableStateOf<Boolean?>(null) }

    val dispatchCitizenReportTest: () -> Unit = {
        val sampleReport = com.example.model.CitizenDisasterReport(
            id = "LAP-TES-WARGA-${System.currentTimeMillis() % 10000}",
            disasterType = "Banjir & Luapan Sungai",
            incidentTime = "Baru saja",
            incidentLocation = "Sekitar Jembatan Utama Kec. ${currentDistrict.name}",
            district = currentDistrict.name,
            village = "Desa Pusat ${currentDistrict.name}",
            latitude = currentDistrict.latitude,
            longitude = currentDistrict.longitude,
            isGpsVerified = true,
            reporterName = "Warga Pelapor",
            reporterPhone = "0812000000",
            additionalNotes = "Debit air naik ke badan jalan, mohon warga sekitar waspada.",
            status = "Diproses"
        )
        com.example.data.sync.OfficerPushNotificationHelper.ensureNotificationChannels(context)
        val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val channelBlocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.getNotificationChannel(com.example.data.sync.OfficerPushNotificationHelper.CITIZEN_ALERT_CHANNEL_ID)
                ?.importance == NotificationManager.IMPORTANCE_NONE
        } else {
            false
        }
        val posted = com.example.data.sync.OfficerPushNotificationHelper.notifyCitizenPublicForNewReport(
            context = context,
            report = sampleReport,
            bypassDuplicateCheck = true
        )
        val feedback = when {
            !notificationsEnabled -> "Izin notifikasi HP nonaktif. Aktifkan notifikasi SIPAGAR KITA di Pengaturan HP."
            channelBlocked -> "Saluran notifikasi Porsi Warga diblokir di Pengaturan Sistem HP."
            posted -> "Notifikasi Uji Coba (Porsi Warga) dikirim! Cek panel notifikasi atas."
            else -> "Gagal mengirim notifikasi uji coba (Porsi Warga)."
        }
        Toast.makeText(context, feedback, Toast.LENGTH_SHORT).show()
    }

    val dispatchOfficerReportTest: () -> Unit = {
        val sampleReport = com.example.model.CitizenDisasterReport(
            id = "LAP-TES-TRC-${System.currentTimeMillis() % 10000}",
            disasterType = "Banjir Bandang & Longsor",
            incidentTime = "Baru saja",
            incidentLocation = "Jalur Lintas Kec. ${currentDistrict.name}",
            district = currentDistrict.name,
            village = "Desa Rawang ${currentDistrict.name}",
            latitude = currentDistrict.latitude,
            longitude = currentDistrict.longitude,
            isGpsVerified = true,
            casualtiesInjured = 2,
            photoUri = "https://sipagarkita.mukomukokab.go.id/sample.jpg",
            reporterName = "Warga Siaga",
            reporterPhone = "081277889900",
            additionalNotes = "Akses jalan tertutup material longsor & genangan.",
            status = "Diproses"
        )
        com.example.data.sync.OfficerPushNotificationHelper.ensureNotificationChannels(context)
        val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val channelBlocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.getNotificationChannel(com.example.data.sync.OfficerPushNotificationHelper.OFFICER_ALERT_CHANNEL_ID)
                ?.importance == NotificationManager.IMPORTANCE_NONE
        } else {
            false
        }
        val posted = com.example.data.sync.OfficerPushNotificationHelper.notifyOfficerStandbyForNewReport(
            context = context,
            report = sampleReport,
            includeCitizenSection = false,
            bypassDuplicateCheck = true
        )
        val feedback = when {
            !notificationsEnabled -> "Izin notifikasi HP nonaktif. Aktifkan notifikasi SIPAGAR KITA di Pengaturan HP."
            channelBlocked -> "Saluran notifikasi Porsi Petugas/TRC diblokir di Pengaturan Sistem HP."
            posted -> "Notifikasi Uji Coba (Porsi Petugas/TRC) & sirene dipicu! Cek panel notifikasi atas."
            else -> "Gagal mengirim notifikasi uji coba (Porsi Petugas/TRC)."
        }
        Toast.makeText(context, feedback, Toast.LENGTH_SHORT).show()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onUpdateSettings(settings.copy(isEnabled = true))
            pendingTestLevel?.let { lvl ->
                onTestTriageNotification(context, lvl)
                pendingTestLevel = null
            }
            pendingReportTestIsOfficer?.let { isOfficerPortion ->
                pendingReportTestIsOfficer = null
                if (isOfficerPortion) dispatchOfficerReportTest() else dispatchCitizenReportTest()
            }
        } else {
            pendingTestLevel = null
            pendingReportTestIsOfficer = null
            Toast.makeText(
                context,
                "Izin notifikasi diperlukan agar uji coba peringatan & laporan dapat tampil di HP.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val highestSignal = remember(activeSignals) {
        activeSignals.maxByOrNull { it.level.priorityScore }
    }
    val headerAccentColor = Color(highestSignal?.level?.colorHex ?: DisasterTriageLevel.ORANYE_SIAGA.colorHex)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("disaster_triage_notification_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, headerAccentColor.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(headerAccentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Notifikasi Triase Siaga Bencana",
                            tint = headerAccentColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notifikasi Triase Siaga Bencana",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Aktif di ${currentDistrict.name} • Notifikasi gempa khusus lokal & dirasakan di Provinsi Bengkulu",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                SipagarSliderSwitch(
                    checked = settings.isEnabled,
                    onCheckedChange = { checked ->
                        if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !DisasterTriageNotificationManager.hasNotificationPermission(context)
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onUpdateSettings(settings.copy(isEnabled = checked))
                        }
                    },
                    checkedThumbColor = headerAccentColor,
                    modifier = Modifier.testTag("switch_triage_notification_master")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Indikator Pemantauan Latar Belakang 24 Jam (Pemisahan Alur Mode Warga vs Mode Petugas)
            val isOfficerSessionActive = com.example.data.sync.OfficerPushNotificationHelper.isDeviceLoggedInAsOfficer(context)
            val effectivePortion = remember(settings.rolePortion, isOfficerSessionActive) {
                DisasterTriageNotificationManager.resolveEffectiveRolePortion(context, settings)
            }
            Surface(
                color = Color(0xFF16A34A).copy(alpha = 0.10f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.40f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("background_24h_monitoring_badge")
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF16A34A))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isOfficerSessionActive) {
                                "Alur Notifikasi Mode Petugas Resmi Aktif (24 Jam)"
                            } else {
                                "Alur Notifikasi Mode Warga Aktif • Khusus Peringatan Dini Resmi"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF15803D)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isOfficerSessionActive) {
                            "Menerima peringatan dini bencana resmi (Cuaca/CAP BMKG, Gempa/Tsunami WRS, Maritim/Rob, Karhutla) sekaligus notifikasi real-time & alarm singkat laporan warga masuk untuk respon cepat TRC/Pusdalops."
                        } else {
                            "Ponsel Anda hanya menerima peringatan dini bencana resmi (Cuaca Ekstrem BMKG, Gempa/Tsunami WRS, Maritim/Rob, Karhutla). Notifikasi panjang & alarm laporan warga masuk dinonaktifkan agar tidak mengganggu."
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Pilihan Porsi Kegunaan Notifikasi (Mode Warga vs Mode Petugas Tanpa Login)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, headerAccentColor.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Porsi Kegunaan Notifikasi (Tanpa Harus Login):",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Pilih porsi informasi yang ditampilkan pada notifikasi HP Anda:",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val roleOptions = listOf(
                            com.example.util.NotificationRolePortion.AUTO_DETECT to "🔄 Otomatis",
                            com.example.util.NotificationRolePortion.CITIZEN_PUBLIC to "👥 Mode Warga (Publik)",
                            com.example.util.NotificationRolePortion.OFFICER_OPERATIONAL to "🛡️ Mode Petugas / TRC",
                            com.example.util.NotificationRolePortion.DUAL_COMBINED to "⚡ Gabungan (Warga + TRC)"
                        )
                        roleOptions.forEach { (portion, chipLabel) ->
                            val isSelected = settings.rolePortion == portion
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    onUpdateSettings(settings.copy(rolePortion = portion))
                                },
                                label = {
                                    Text(
                                        text = chipLabel,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = OrangePrimary.copy(alpha = 0.16f),
                                    selectedLabelColor = OrangePrimary,
                                    selectedLeadingIconColor = OrangePrimary
                                ),
                                modifier = Modifier.testTag("chip_triage_role_${portion.code.lowercase()}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Aktif: ${effectivePortion.badgeHeader} — ${effectivePortion.description}",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 4-Color Triage Standard Strip
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Standar Triase Pewarnaan Notifikasi:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TriageLegendPill("Hijau • Aman (Hening)", Color(DisasterTriageLevel.HIJAU_AMAN.colorHex))
                        TriageLegendPill("Kuning • Waspada (Kondisional 2 Jam)", Color(DisasterTriageLevel.KUNING_WASPADA.colorHex))
                        TriageLegendPill("Oranye • Siaga (Kondisional 2 Jam)", Color(DisasterTriageLevel.ORANYE_SIAGA.colorHex))
                        TriageLegendPill("Merah • Awas (Segera)", Color(DisasterTriageLevel.MERAH_AWAS.colorHex))
                    }
                }
            }

            // Live Module Triage Indicators
            if (activeSignals.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Status Triase Modul Terpantau Saat Ini:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeSignals.forEach { signal ->
                        val chipColor = Color(signal.level.colorHex)
                        Surface(
                            color = chipColor.copy(alpha = 0.13f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, chipColor.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clickable { onNavigateToTab(signal.resolvedTargetTab) }
                                .testTag("triage_status_chip_${signal.source.key}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(chipColor)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${signal.source.displayName}: ${signal.level.code}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = chipColor
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            Spacer(modifier = Modifier.height(12.dp))

            // Threshold Selection
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = OrangePrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Ambang Minimum Pemicu Notifikasi:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val thresholdOptions = listOf(
                    DisasterTriageLevel.KUNING_WASPADA to "🟡 Kuning (Waspada+)",
                    DisasterTriageLevel.ORANYE_SIAGA to "🟠 Oranye (Siaga+)",
                    DisasterTriageLevel.MERAH_AWAS to "🔴 Merah (Awas)"
                )
                thresholdOptions.forEach { (level, label) ->
                    val isSelected = settings.minimumLevel == level
                    val levelColor = Color(level.colorHex)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onUpdateSettings(settings.copy(minimumLevel = level))
                        },
                        label = {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        leadingIcon = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = levelColor.copy(alpha = 0.18f),
                            selectedLabelColor = levelColor,
                            selectedLeadingIconColor = levelColor
                        ),
                        modifier = Modifier.testTag("chip_triage_threshold_${level.code.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Lokasi Peringatan Relevan (Kecamatan terpilih vs Seluruh 15 Kecamatan)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Lokasi Peringatan Relevan",
                            tint = headerAccentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lokasi Peringatan Relevan",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (settings.onlySelectedDistrict) {
                                    "Khusus wilayah ${currentDistrict.name}"
                                } else {
                                    "Seluruh 15 Kecamatan di Kab. Mukomuko"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    SipagarSliderSwitch(
                        checked = settings.onlySelectedDistrict,
                        onCheckedChange = {
                            onUpdateSettings(settings.copy(onlySelectedDistrict = it))
                        },
                        checkedThumbColor = headerAccentColor,
                        modifier = Modifier.testTag("switch_district_relevance")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mode Kondisional Anti-Spam (Jeda 2 Jam • Fokus Nowcasting BMKG & Anomali Cuaca/Hidrometeorologi)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fokus Anti-Spam Kuning & Oranye (Jeda 2 Jam)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (settings.focusNowcastingAndHydroAnomalyForKuningOranye) {
                                "Kondisional (min. jeda 2 jam) khusus Nowcasting BMKG & Monitor Anomali Cuaca/Hidrometeorologi. Status Merah & Gempa Bengkulu tetap langsung tayang."
                            } else {
                                "Seluruh modul dapat mengirim Kuning/Oranye dengan jarak jeda minimal 2 jam per peringatan."
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))
                    SipagarSliderSwitch(
                        checked = settings.focusNowcastingAndHydroAnomalyForKuningOranye,
                        onCheckedChange = {
                            onUpdateSettings(
                                settings.copy(focusNowcastingAndHydroAnomalyForKuningOranye = it)
                            )
                        },
                        checkedThumbColor = headerAccentColor,
                        modifier = Modifier.testTag("switch_focus_nowcasting_hydro_anti_spam")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Preview / Test Buttons per Triage Color
            Text(
                text = "Uji Coba Notifikasi Ancaman & Kejadian per Warna Triase:",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val testLevels = listOf(
                    DisasterTriageLevel.KUNING_WASPADA to "Tes Kuning",
                    DisasterTriageLevel.ORANYE_SIAGA to "Tes Oranye",
                    DisasterTriageLevel.MERAH_AWAS to "Tes Merah"
                )
                testLevels.forEach { (level, label) ->
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !DisasterTriageNotificationManager.hasNotificationPermission(context)
                            ) {
                                pendingTestLevel = level
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onTestTriageNotification(context, level)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_test_triage_${level.code.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(level.colorHex),
                            contentColor = OrangeOnPrimary
                        )
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            if (isOfficerSessionActive) {
                Text(
                    text = "Uji Coba Notifikasi Laporan Warga Masuk (Khusus Sesi Petugas Resmi):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !DisasterTriageNotificationManager.hasNotificationPermission(context)
                        ) {
                            pendingReportTestIsOfficer = true
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            dispatchOfficerReportTest()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_test_report_officer_portion"),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFB91C1C),
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = "Tes Notifikasi Laporan Masuk (Porsi Petugas/TRC)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("citizen_report_notif_disabled_notice")
                ) {
                    Text(
                        text = "Info Mode Warga: Pemberitahuan panjang & bunyi sirene laporan warga masuk dinonaktifkan agar tidak mengganggu ponsel warga. Notifikasi laporan masuk hanya aktif pada ponsel Petugas Resmi yang login.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TriageLegendPill(
    text: String,
    color: Color
) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}
