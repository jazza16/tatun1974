package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.OfficerRoles
import com.example.model.CitizenDisasterReport
import com.example.security.UserRole
import com.example.util.GoogleMapsHelper

/**
 * Visualisasi Grafik Batang Tren Bulanan Kategori Bencana
 */
@Composable
internal fun DisasterMonthlyBarChartCard(
    reports: List<CitizenDisasterReport>,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.BarChart,
                        contentDescription = null,
                        tint = Color(0xFF15803D),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Grafik Tren Kategori Bencana Bulanan",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Tahun ${java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF64748B)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val categories = listOf(
                Triple("Banjir", reports.count { it.disasterType.contains("Banjir", true) }, Color(0xFF2563EB)),
                Triple("Badai", reports.count { it.disasterType.contains("Angin", true) || it.disasterType.contains("Badai", true) }, Color(0xFFD97706)),
                Triple("Abrasi", reports.count { it.disasterType.contains("Gelombang", true) || it.disasterType.contains("Abrasi", true) }, Color(0xFF0284C7)),
                Triple("Longsor", reports.count { it.disasterType.contains("Longsor", true) }, Color(0xFFB45309)),
                Triple("Gempa", reports.count { it.disasterType.contains("Gempa", true) }, Color(0xFFDC2626)),
                Triple("Lainnya", reports.count { !it.disasterType.contains("Banjir", true) && !it.disasterType.contains("Angin", true) && !it.disasterType.contains("Gelombang", true) && !it.disasterType.contains("Longsor", true) && !it.disasterType.contains("Gempa", true) }, Color(0xFF64748B))
            )

            val maxCount = (categories.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(90.dp)
                    .padding(horizontal = 8.dp)
            ) {
                val barWidth = 24.dp.toPx()
                val spacing = (size.width - (categories.size * barWidth)) / (categories.size + 1)
                val chartHeight = size.height - 20f

                categories.forEachIndexed { i, (_, count, color) ->
                    val x = spacing + i * (barWidth + spacing)
                    val barHeight = (count.toFloat() / maxCount) * chartHeight
                    val y = size.height - barHeight

                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, y),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                categories.forEach { (name, count, color) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = CircleShape,
                            color = color,
                            modifier = Modifier.size(8.dp)
                        ) {}
                        Text(
                            text = name,
                            fontSize = 11.sp,
                            color = Color(0xFF475569),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Text(
                            text = "$count",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Mini Map Canvas with Pin and Pulsing Radar Circle
 */
@Composable
internal fun MiniMapWithPinCanvas(
    latitude: Double,
    longitude: Double,
    disasterType: String
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pin_radar_anim")
    val pulseRadius by infiniteTransition.animateFloat(
        initialValue = 10f,
        targetValue = 35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_radius"
    )

    Canvas(modifier = Modifier.fillMaxSize()) {
        val centerX = size.width / 2f
        val centerY = size.height / 2f

        val gridStep = 30f
        var gx = 0f
        while (gx <= size.width) {
            drawLine(
                color = Color(0xFF334155).copy(alpha = 0.5f),
                start = Offset(gx, 0f),
                end = Offset(gx, size.height),
                strokeWidth = 1f
            )
            gx += gridStep
        }
        var gy = 0f
        while (gy <= size.height) {
            drawLine(
                color = Color(0xFF334155).copy(alpha = 0.5f),
                start = Offset(0f, gy),
                end = Offset(size.width, gy),
                strokeWidth = 1f
            )
            gy += gridStep
        }

        drawCircle(
            color = Color(0xFFEF4444).copy(alpha = (1f - (pulseRadius / 35f)).coerceIn(0f, 0.7f)),
            radius = pulseRadius,
            center = Offset(centerX, centerY),
            style = Stroke(width = 2f)
        )

        drawCircle(
            color = Color(0xFFDC2626),
            radius = 7f,
            center = Offset(centerX, centerY)
        )
        drawCircle(
            color = Color.White,
            radius = 3f,
            center = Offset(centerX, centerY)
        )
    }
}

/**
 * KPI Metric Card Component
 */
@Composable
internal fun KpiMetricCard(
    title: String,
    count: Int,
    badgeColor: Color,
    bgColor: Color,
    borderColor: Color,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val isDarkHud = (bgColor.red * 0.299f + bgColor.green * 0.587f + bgColor.blue * 0.114f) < 0.35f
    val titleTextColor = if (isDarkHud) Color(0xFFE2E8F0) else Color(0xFF1E293B)
    val subtitleTextColor = if (isDarkHud) Color(0xFF94A3B8) else Color(0xFF64748B)

    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "$count",
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                color = badgeColor,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = title,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = titleTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                fontSize = 9.sp,
                color = subtitleTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Kartu Insiden Petugas Responsif dengan Aksi Validasi & Auto-Pin (Tactical Dark HUD)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OfficerIncidentReportCard(
    report: CitizenDisasterReport,
    isOfficerLoggedIn: Boolean,
    officerName: String,
    officerRole: String = OfficerRoles.PETUGAS_JAGA,
    onInspectMapPin: () -> Unit,
    onUpdateStatus: (String) -> Unit,
    onDeleteReport: (() -> Unit)? = null,
    onOpenNoteEditor: () -> Unit,
    onViewPhoto: (String) -> Unit,
    onMarkHoax: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val canValidate = UserRole.canValidateReports(officerRole)
    val canComplete = UserRole.canCompleteReports(officerRole)
    val canDelete = UserRole.canDeleteReports(officerRole) && onDeleteReport != null

    val normalizedStatus = com.example.model.CitizenReportStatusHelper.normalizeStatus(report.status)
    val statusColor = when (normalizedStatus) {
        com.example.model.CitizenReportStatusHelper.STATUS_HOAX -> Color(0xFFEF4444)
        com.example.model.CitizenReportStatusHelper.STATUS_DIVALIDASI -> Color(0xFF00E676)
        com.example.model.CitizenReportStatusHelper.STATUS_SELESAI -> Color(0xFF38BDF8)
        else -> Color(0xFFFFB300)
    }

    val statusBg = when (normalizedStatus) {
        com.example.model.CitizenReportStatusHelper.STATUS_HOAX -> Color(0xFFEF4444).copy(alpha = 0.16f)
        com.example.model.CitizenReportStatusHelper.STATUS_DIVALIDASI -> Color(0xFF00E676).copy(alpha = 0.14f)
        com.example.model.CitizenReportStatusHelper.STATUS_SELESAI -> Color(0xFF38BDF8).copy(alpha = 0.14f)
        else -> Color(0xFFFFB300).copy(alpha = 0.14f)
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF181C24)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, Color(0xFF2D3748)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("officer_incident_card_${report.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFF0F172A),
                        border = BorderStroke(0.5.dp, Color(0xFF334155)),
                        modifier = Modifier
                            .heightIn(min = 24.dp)
                            .wrapContentWidth()
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text(
                                text = "#${report.id.takeLast(7)}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                color = Color(0xFF4ADE80),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = report.disasterType,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                FlowRow(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = statusBg,
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .heightIn(min = 24.dp)
                            .wrapContentWidth()
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Text(
                                text = normalizedStatus.uppercase(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val isSyncedServer = isReportSyncedWithServer(report)
                    val syncIcon = if (isSyncedServer) Icons.Default.CheckCircle else Icons.Default.Schedule
                    val syncColor = if (isSyncedServer) Color(0xFF00E676) else Color(0xFFFFB300)
                    val syncText = if (isSyncedServer) "Synced" else "Menunggu Sync"

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = syncColor.copy(alpha = 0.12f),
                        border = BorderStroke(0.5.dp, syncColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .heightIn(min = 24.dp)
                            .wrapContentWidth()
                            .testTag("officer_sync_status_badge")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = syncIcon,
                                contentDescription = syncText,
                                tint = syncColor,
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = syncText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = syncColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF262C36),
                        border = BorderStroke(0.5.dp, Color(0xFF334155)),
                        modifier = Modifier
                            .heightIn(min = 24.dp)
                            .wrapContentWidth()
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)) {
                            Text(
                                text = report.district,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFCBD5E1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = Color(0xFFFF5252),
                    modifier = Modifier
                        .size(15.dp)
                        .padding(top = 1.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Column {
                    Text(
                        text = "${report.village}, Kecamatan ${report.district}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFE2E8F0)
                    )
                    if (report.incidentLocation.isNotBlank()) {
                        Text(
                            text = "Patokan: ${report.incidentLocation}",
                            fontSize = 11.sp,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                    Text(
                        text = "Waktu Kejadian: ${report.incidentTime}",
                        fontSize = 11.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
            }

            if (report.casualtiesDead > 0 || report.casualtiesInjured > 0 || report.casualtiesMissing > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF3B1219),
                    border = BorderStroke(1.dp, Color(0xFFFF5252)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = Color(0xFFFF5252),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Korban: ${report.casualtiesDead} Meninggal • ${report.casualtiesInjured} Luka • ${report.casualtiesMissing} Hilang",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFCA5A5)
                        )
                    }
                }
            }

            // Badge & aksi Lampiran Surat / Proposal (untuk laporan institusional / bersurat)
            val hasSuratBlock = com.example.model.CitizenReporterTypes.isInstitutional(report.jenisPelapor) ||
                !report.nomorSurat.isNullOrBlank() ||
                !report.asalInstansi.isNullOrBlank() ||
                !report.dokumenSuratNama.isNullOrBlank() ||
                !report.dokumenSuratUrl.isNullOrBlank()
            if (hasSuratBlock) {
                Spacer(modifier = Modifier.height(8.dp))
                OfficerSuratAttachmentSection(report = report)
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "1. Foto Bukti Kejadian dari Warga (GPS):",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFCBD5E1),
                modifier = Modifier.padding(bottom = 4.dp)
            )
            if (!report.photoUri.isNullOrBlank()) {
                val thumbContext = LocalContext.current
                val resolvedPhotoModel = remember(report.photoUri) {
                    decodeCitizenPhotoModel(report.photoUri)
                }
                val fallbackOfficerBitmap = rememberCitizenReportPhotoBitmap(report.photoUri, report.id)
                var isThumbError by remember(report.photoUri) {
                    mutableStateOf(resolvedPhotoModel == null && fallbackOfficerBitmap == null)
                }
                if (fallbackOfficerBitmap != null && isThumbError) {
                    isThumbError = false
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isThumbError && fallbackOfficerBitmap == null) Color(0xFFE5E7EB) else Color(0xFF0F172A),
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .testTag("officer_report_photo_thumbnail")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(enabled = !isThumbError || fallbackOfficerBitmap != null) { onViewPhoto(report.photoUri) }
                    ) {
                        if (isThumbError && fallbackOfficerBitmap == null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFFE5E7EB))
                                    .testTag("officer_report_photo_error")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BrokenImage,
                                    contentDescription = "Foto tidak dapat dimuat",
                                    tint = Color(0xFF6B7280),
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Foto tidak dapat dimuat",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF374151)
                                )
                            }
                        } else {
                            val activeBitmap = fallbackOfficerBitmap ?: (resolvedPhotoModel as? android.graphics.Bitmap)
                            if (activeBitmap != null) {
                                Image(
                                    bitmap = activeBitmap.asImageBitmap(),
                                    contentDescription = "Foto Bukti Kejadian dari Warga",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                AsyncImage(
                                    model = coil.request.ImageRequest.Builder(thumbContext)
                                        .data(resolvedPhotoModel)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Foto Bukti Kejadian dari Warga",
                                    onSuccess = { isThumbError = false },
                                    onError = {
                                        if (fallbackOfficerBitmap == null) {
                                            isThumbError = true
                                        }
                                    },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Surface(
                                color = Color.Black.copy(alpha = 0.75f),
                                shape = RoundedCornerShape(topStart = 8.dp),
                                modifier = Modifier.align(Alignment.BottomEnd)
                            ) {
                                Text(
                                    text = "🛡️ Foto 1 (Warga GPS) • Ketuk layar penuh",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF86EFAC),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            IconButton(
                                onClick = { onViewPhoto(report.photoUri) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(48.dp)
                                    .testTag("officer_btn_zoom_report_photo")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(Color.Black.copy(alpha = 0.68f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ZoomIn,
                                        contentDescription = "Perbesar Foto Warga Layar Penuh",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF14181F),
                    border = BorderStroke(1.dp, Color(0xFF2D3748)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("officer_placeholder_no_photo")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ImageNotSupported,
                            contentDescription = "Warga tidak melampirkan foto",
                            tint = Color(0xFF64748B),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Warga tidak melampirkan foto",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }

            if (!report.proofPhotoUri.isNullOrBlank()) {
                val proofUri = report.proofPhotoUri
                val proofCacheKey = "${report.id}_TRC_PROOF"
                val thumbContext = LocalContext.current
                val resolvedProofModel = remember(proofUri) {
                    decodeCitizenPhotoModel(proofUri)
                }
                val fallbackProofBitmap = rememberCitizenReportPhotoBitmap(proofUri, proofCacheKey)
                var isProofError by remember(proofUri) {
                    mutableStateOf(resolvedProofModel == null && fallbackProofBitmap == null)
                }
                if (fallbackProofBitmap != null && isProofError) {
                    isProofError = false
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "2. Foto Bukti Tindak Lanjut Petugas TRC (Proof of Work):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4ADE80),
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isProofError && fallbackProofBitmap == null) Color(0xFFE5E7EB) else Color(0xFF0F172A),
                    border = BorderStroke(1.5.dp, Color(0xFF10B981)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .testTag("officer_report_trc_proof_thumbnail")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(enabled = !isProofError || fallbackProofBitmap != null) { onViewPhoto(proofUri) }
                    ) {
                        if (isProofError && fallbackProofBitmap == null) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFFE5E7EB))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BrokenImage,
                                    contentDescription = "Foto bukti TRC tidak dapat dimuat",
                                    tint = Color(0xFF6B7280),
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Foto bukti TRC tidak dapat dimuat",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF374151)
                                )
                            }
                        } else {
                            val activeProofBitmap = fallbackProofBitmap ?: (resolvedProofModel as? android.graphics.Bitmap)
                            if (activeProofBitmap != null) {
                                Image(
                                    bitmap = activeProofBitmap.asImageBitmap(),
                                    contentDescription = "Foto Bukti Tindak Lanjut Petugas TRC",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                AsyncImage(
                                    model = coil.request.ImageRequest.Builder(thumbContext)
                                        .data(resolvedProofModel)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = "Foto Bukti Tindak Lanjut Petugas TRC",
                                    onSuccess = { isProofError = false },
                                    onError = {
                                        if (fallbackProofBitmap == null) {
                                            isProofError = true
                                        }
                                    },
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Surface(
                                color = Color(0xFF064E3B).copy(alpha = 0.88f),
                                shape = RoundedCornerShape(topStart = 8.dp),
                                modifier = Modifier.align(Alignment.BottomEnd)
                            ) {
                                Text(
                                    text = "✅ Foto 2 (Bukti TRC) • Ketuk layar penuh",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFA7F3D0),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            IconButton(
                                onClick = { onViewPhoto(proofUri) },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(48.dp)
                                    .testTag("officer_btn_zoom_trc_proof_photo")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(Color.Black.copy(alpha = 0.68f), CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ZoomIn,
                                        contentDescription = "Perbesar Foto Bukti TRC Layar Penuh",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val hasCitizenPhoto = !report.photoUri.isNullOrBlank()
                val hasProofPhoto = !report.proofPhotoUri.isNullOrBlank()
                val photoSummaryLabel = when {
                    hasCitizenPhoto && hasProofPhoto -> "📷 2 Foto Tersedia (1. Warga GPS & 2. Bukti TRC)"
                    hasCitizenPhoto -> "📷 Foto 1 (Bukti Warga GPS) tersedia"
                    hasProofPhoto -> "📷 Foto 2 (Bukti Tindak Lanjut TRC) tersedia"
                    else -> "Tanpa lampiran foto"
                }
                Text(
                    text = photoSummaryLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (hasCitizenPhoto || hasProofPhoto) Color(0xFF4ADE80) else Color(0xFF94A3B8),
                    modifier = Modifier.align(Alignment.CenterVertically)
                )

                OutlinedButton(
                    onClick = onInspectMapPin,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MyLocation,
                        contentDescription = null,
                        tint = Color(0xFF38BDF8),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Tinjau Peta", fontSize = 11.sp, color = Color(0xFF38BDF8))
                }
            }

            if (report.additionalNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF14241B),
                    border = BorderStroke(1.dp, Color(0xFF22C55E).copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Assignment,
                                contentDescription = null,
                                tint = Color(0xFF4ADE80),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Catatan Tindak Lanjut TRC:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF86EFAC)
                            )
                        }
                        Text(
                            text = report.additionalNotes,
                            fontSize = 11.sp,
                            color = Color(0xFFE2E8F0)
                        )
                    }
                }
            }

            if (report.handledByOfficerName.isNotBlank() || report.handledByOfficerNip.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF141E2E),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Badge,
                            contentDescription = "Petugas Penangan",
                            tint = Color(0xFF38BDF8),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        val handlerText = buildString {
                            append("Petugas Penangan: ")
                            append(report.handledByOfficerName.ifBlank { "Petugas Pusdalops" })
                            if (report.handledByOfficerRole.isNotBlank()) {
                                append(" (${report.handledByOfficerRole})")
                            }
                            if (report.handledByOfficerNip.isNotBlank()) {
                                append(" • NIP ${maskNipLast6(report.handledByOfficerNip)}")
                            }
                        }
                        Text(
                            text = handlerText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFBAE6FD),
                            lineHeight = 15.sp
                        )
                    }
                }
            }

            val hasTrcProofPhoto = com.example.util.ImageUtils.hasVerifiedTrcProofPhoto(
                photoUri = report.photoUri,
                additionalNotes = report.additionalNotes,
                proofPhotoUri = report.proofPhotoUri
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = Color(0xFF2D3748))
            Spacer(modifier = Modifier.height(8.dp))

            if (!report.status.equals("Selesai", ignoreCase = true)) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (hasTrcProofPhoto) Color(0xFF064E3B).copy(alpha = 0.55f) else Color(0xFF451A03).copy(alpha = 0.65f),
                    border = BorderStroke(
                        1.dp,
                        if (hasTrcProofPhoto) Color(0xFF10B981).copy(alpha = 0.6f) else Color(0xFFF59E0B).copy(alpha = 0.6f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (hasTrcProofPhoto) Icons.Default.Verified else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (hasTrcProofPhoto) Color(0xFF34D399) else Color(0xFFFBBF24),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hasTrcProofPhoto) {
                                "Bukti Penanganan TRC (Proof of Work) ber-Watermark GPS telah terunggah. Tombol 'Selesai' aktif."
                            } else {
                                "Validasi Keras SOP TRC: Wajib unggah 'Foto Bukti Penanganan' (ber-Watermark GPS, Waktu & Nama Petugas) sebelum menekan 'Selesai'."
                            },
                            fontSize = 10.sp,
                            lineHeight = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasTrcProofPhoto) Color(0xFFA7F3D0) else Color(0xFFFDE68A)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            val showValidateButton = canValidate && !report.status.equals("Divalidasi", ignoreCase = true)
            val isReportHoax = com.example.model.CitizenReportStatusHelper.isHoax(report.status)
            val isReportResolved = com.example.model.CitizenReportStatusHelper.isResolved(report.status)
            val showMarkHoaxButton = onMarkHoax != null && !isReportHoax && !isReportResolved
            val showOperatorPreSptCrossCheck = isOfficerLoggedIn &&
                UserRole.isOperatorOrFieldStaff(officerRole) &&
                report.sptIssuedAt == null &&
                !isReportHoax &&
                !isReportResolved

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Baris 0 (Khusus Sesi Operator • Pra-SPT): Respon Awal Cross-Check ke Kades/Lurah/Camat
                if (showOperatorPreSptCrossCheck) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF2B1F0A),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_operator_crosscheck_${report.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Respon Awal Operator (Pra-SPT): Konfirmasi kebenaran laporan kepada Kades, Lurah, atau Camat sebelum penerbitan SPT oleh Kalaksa/Delegasi Tugas (identitas pelapor tidak dibagikan).",
                                fontSize = 10.sp,
                                lineHeight = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFFFDE68A)
                            )
                            OutlinedButton(
                                onClick = {
                                    val message = com.example.security.CitizenHoaxBlockManager
                                        .buildPrivacySafeCrossCheckMessage(report)
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_SUBJECT,
                                            "Cross-Check Pembuktian Terbalik BPBD #${report.id.takeLast(8)}"
                                        )
                                        putExtra(Intent.EXTRA_TEXT, message)
                                    }
                                    runCatching {
                                        context.startActivity(
                                            Intent.createChooser(
                                                sendIntent,
                                                "Kirim Cross-Check ke Kades / Lurah / Camat"
                                            )
                                        )
                                    }.onFailure {
                                        Toast.makeText(
                                            context,
                                            "Tidak dapat membuka menu berbagi di perangkat ini.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color(0xFF3D2B0B),
                                    contentColor = Color(0xFFFDE68A)
                                ),
                                border = BorderStroke(1.dp, Color(0xFFFBBF24)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_operator_crosscheck_${report.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Kirim Cross-Check ke Kades, Lurah, atau Camat",
                                    tint = Color(0xFFFBBF24),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Kirim Cross-Check ke Kades/Lurah/Camat",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFDE68A),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Baris 1: Aksi Utama SOP Bukti Penanganan TRC (Full-Width, tepat di bawah info SOP)
                Button(
                    onClick = onOpenNoteEditor,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hasTrcProofPhoto) Color(0xFF0F766E) else Color(0xFFD97706)
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp)
                        .testTag("btn_take_trc_proof_${report.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoCamera,
                        contentDescription = "Ambil Foto Bukti Penanganan TRC",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasTrcProofPhoto) "Bukti TRC & Catatan" else "Ambil Foto Bukti Penanganan",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Baris 2: Progres Status Laporan (Validasi Laporan | Selesai / Buka Kembali)
                if (showValidateButton || canComplete) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showValidateButton) {
                            Button(
                                onClick = { onUpdateStatus("Divalidasi") },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp)
                                    .testTag("btn_validate_report_${report.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Validasi Laporan",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Validasi Laporan",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (canComplete) {
                            if (!report.status.equals("Selesai", ignoreCase = true)) {
                                Button(
                                    onClick = { onUpdateStatus("Selesai") },
                                    enabled = hasTrcProofPhoto,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF2563EB),
                                        disabledContainerColor = Color(0xFF1E293B),
                                        disabledContentColor = Color(0xFF64748B)
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                        .testTag("btn_complete_report_${report.id}")
                                ) {
                                    Icon(
                                        imageVector = if (hasTrcProofPhoto) Icons.Default.CheckCircle else Icons.Default.Lock,
                                        contentDescription = "Tandai Selesai",
                                        tint = if (hasTrcProofPhoto) Color.White else Color(0xFF64748B),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Selesai",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onUpdateStatus("Diproses") },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                ) {
                                    Text(
                                        text = "Buka Kembali",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Baris 3: Operasional Lapangan & Navigasi (Cetak SPT TRC | Rute Lokasi)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val officerRole = com.example.data.local.OfficerAuthManager(context).getOfficerRole()
                            if (!com.example.security.UserRole.canGenerateTrcAssignmentOrder(officerRole)) {
                                android.widget.Toast.makeText(
                                    context,
                                    "Akses Ditolak: Hanya Pejabat Tier 1 & Tier 2 yang berwenang menerbitkan SPT TRC.",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                                return@Button
                            }
                            com.example.data.repository.VolunteerRepository.getInstance(context)
                            val trcRepo = com.example.data.repository.TrcRapidAssessmentRepository.getInstance(context)
                            val roster = trcRepo.loadAllAsnTrcRoster()
                            val volunteers = com.example.util.PersonnelAutoSyncResolver.getCachedOrSeededVolunteers()
                            val deployment = com.example.util.PersonnelAutoSyncResolver.recommendSptDeployment(
                                assignmentType = com.example.data.repository.TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP,
                                disasterType = report.disasterType,
                                district = report.district,
                                notes = "${report.incidentLocation} ${report.village} ${report.additionalNotes}",
                                allAsnRoster = roster,
                                volunteers = volunteers
                            )
                            val (kalaksaName, kalaksaNip) = com.example.util.TrcAssignmentPdfGenerator.resolveKalaksaIdentity(context)
                            val todayStr = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.forLanguageTag("id-ID")).format(java.util.Date())
                            val nowWib = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.forLanguageTag("id-ID")).format(java.util.Date()) + " WIB"
                            val coordText = String.format(java.util.Locale.US, "%.4f, %.4f", report.latitude, report.longitude)
                            val incidentRef = "WARGA-${report.id.takeLast(7)}"
                            val order = com.example.data.repository.TrcAssignmentOrder(
                                orderId = "SPT-${System.currentTimeMillis().toString().takeLast(6)}",
                                letterNumber = com.example.util.TrcAssignmentPdfGenerator.buildOfficialLetterNumber(
                                    sequenceTail = report.id,
                                    assignmentType = com.example.data.repository.TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP
                                ),
                                incidentCode = incidentRef,
                                disasterTitle = report.disasterType,
                                locationDistrict = report.district,
                                locationDetail = "${report.incidentLocation.ifBlank { "Desa ${report.village}" }}, Desa ${report.village} (GPS: $coordText)",
                                startDate = todayStr,
                                endDate = "$todayStr (s.d. selesai)",
                                missionSummary = "Tindak Lanjut & Verifikasi Laporan Warga #${report.id.takeLast(7)} (Pelapor: ${report.reporterName.ifBlank { "Warga" }}) di Desa ${report.village}, Kec. ${report.district}. ${report.additionalNotes}",
                                alertLevel = report.status,
                                assignedPersonnel = deployment.assignedPersonnel,
                                kalaksaName = kalaksaName,
                                kalaksaNip = kalaksaNip,
                                issuedAtWib = nowWib,
                                assignmentType = com.example.data.repository.TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP,
                                assignedVolunteers = deployment.assignedVolunteers,
                                assignmentBasisSummary = deployment.basisSummary
                            )
                            trcRepo.issueAssignmentOrderAuthorized(officerRole, order)
                            val sptNow = System.currentTimeMillis()
                            coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                com.example.data.local.AppDatabase.getInstance(context)
                                    .weatherDao()
                                    .updateSptIssuedAt(report.id, sptNow)
                                if (!com.example.training.SandboxTrainingManager.isSandboxModeActive()) {
                                    runCatching {
                                        com.example.data.local.FirestoreHelper.getFirestoreOrThrow(context).getOrNull()
                                            ?.collection("citizen_disaster_reports")
                                            ?.document(report.id)
                                            ?.set(
                                                mapOf("sptIssuedAt" to sptNow, "updatedAt" to sptNow),
                                                com.google.firebase.firestore.SetOptions.merge()
                                            )
                                    }
                                }
                            }
                            com.example.util.TrcAssignmentPdfGenerator.generateAndDownloadAssignmentPdf(
                                context = context,
                                order = order,
                                launchShareIntent = true
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .testTag("btn_print_citizen_spt_${report.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Assignment,
                            contentDescription = "Cetak SPT Tindak Lanjut Laporan Warga",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Cetak SPT TRC",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            GoogleMapsHelper.openNavigationRoute(
                                context = context,
                                destLat = report.latitude,
                                destLon = report.longitude,
                                destName = "Bencana ${report.disasterType} - ${report.village}"
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .testTag("btn_route_maps_${report.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Navigation,
                            contentDescription = "Rute Google Maps",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Rute Lokasi",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Baris 4: Moderasi & Tindakan Tegas (Tandai Sebagai HOAX | Hapus Laporan)
                if (showMarkHoaxButton || canDelete) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showMarkHoaxButton) {
                            OutlinedButton(
                                onClick = { onMarkHoax?.invoke() },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color(0xFF450A0A),
                                    contentColor = Color(0xFFFCA5A5)
                                ),
                                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp)
                                    .testTag("btn_mark_hoax_report_${report.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Block,
                                    contentDescription = "Tandai Sebagai HOAX",
                                    tint = Color(0xFFF87171),
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Tandai Sebagai HOAX",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (canDelete) {
                            Button(
                                onClick = { onDeleteReport?.invoke() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp)
                                    .testTag("btn_delete_report_${report.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Hapus Laporan",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Hapus Laporan",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (isOfficerLoggedIn) {
                Spacer(modifier = Modifier.height(8.dp))
                val sptReportKeyId = "WARGA-${report.id.takeLast(7)}"
                val sptLetterNo = com.example.util.TrcAssignmentPdfGenerator.buildOfficialLetterNumber(
                    sequenceTail = report.id,
                    assignmentType = com.example.data.repository.TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP
                )
                val sptReportTteSpec = com.example.model.TteDocumentDraftSpec(
                    documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                        com.example.model.TteDocumentCategory.SPT_TRC,
                        sptReportKeyId
                    ),
                    category = com.example.model.TteDocumentCategory.SPT_TRC,
                    nomorSurat = sptLetterNo,
                    docTitle = "SPT TRC • ${report.disasterType} (#${report.id.takeLast(7)})",
                    perihal = "SPT Tindak Lanjut Laporan Warga: ${report.disasterType} (${report.village}, Kec. ${report.district})",
                    pengirimTujuan = "Regu Siaga TRC & Relawan Posko Kec. ${report.district}",
                    generateDraftPdfFile = {
                        com.example.data.repository.VolunteerRepository.getInstance(context)
                        val trcRepo = com.example.data.repository.TrcRapidAssessmentRepository.getInstance(context)
                        val roster = trcRepo.loadAllAsnTrcRoster()
                        val volunteers = com.example.util.PersonnelAutoSyncResolver.getCachedOrSeededVolunteers()
                        val deployment = com.example.util.PersonnelAutoSyncResolver.recommendSptDeployment(
                            assignmentType = com.example.data.repository.TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP,
                            disasterType = report.disasterType,
                            district = report.district,
                            notes = "${report.incidentLocation} ${report.village} ${report.additionalNotes}",
                            allAsnRoster = roster,
                            volunteers = volunteers
                        )
                        val (kalaksaName, kalaksaNip) = com.example.util.TrcAssignmentPdfGenerator.resolveKalaksaIdentity(context)
                        val todayStr = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.forLanguageTag("id-ID")).format(java.util.Date())
                        val nowWib = java.text.SimpleDateFormat("dd MMM yyyy, HH:mm", java.util.Locale.forLanguageTag("id-ID")).format(java.util.Date()) + " WIB"
                        val coordText = String.format(java.util.Locale.US, "%.4f, %.4f", report.latitude, report.longitude)
                        val draftOrder = com.example.data.repository.TrcAssignmentOrder(
                            orderId = "SPT-${report.id.takeLast(6)}",
                            letterNumber = sptLetterNo,
                            incidentCode = sptReportKeyId,
                            disasterTitle = report.disasterType,
                            locationDistrict = report.district,
                            locationDetail = "${report.incidentLocation.ifBlank { "Desa ${report.village}" }}, Desa ${report.village} (GPS: $coordText)",
                            startDate = todayStr,
                            endDate = "$todayStr (s.d. selesai)",
                            missionSummary = "Tindak Lanjut & Verifikasi Laporan Warga #${report.id.takeLast(7)} (Pelapor: ${report.reporterName.ifBlank { "Warga" }}) di Desa ${report.village}, Kec. ${report.district}. ${report.additionalNotes}",
                            alertLevel = report.status,
                            assignedPersonnel = deployment.assignedPersonnel,
                            kalaksaName = kalaksaName,
                            kalaksaNip = kalaksaNip,
                            issuedAtWib = nowWib,
                            assignmentType = com.example.data.repository.TrcStandards.SPT_TYPE_CITIZEN_FOLLOWUP,
                            assignedVolunteers = deployment.assignedVolunteers,
                            assignmentBasisSummary = deployment.basisSummary
                        )
                        val bytes = com.example.util.TrcAssignmentPdfGenerator.buildAssignmentPdfBytes(
                            context = context,
                            order = draftOrder
                        )
                        com.example.model.TteDocumentCategory.writeDraftPdfBytesToTempFile(
                            context = context,
                            safeFileName = "Draft_SPT_TRC_${report.id.takeLast(7)}.pdf",
                            pdfBytes = bytes
                        )
                    }
                )
                UniversalTteActionBar(
                    spec = sptReportTteSpec,
                    darkSurface = true,
                    compact = true
                )
            }
        }
    }
}
