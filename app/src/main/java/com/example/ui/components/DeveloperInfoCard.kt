package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.OrangePrimary
import com.example.ui.theme.WeatherGoodGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated Developer Information Card displaying profile, contributions,
 * contacts (email jazzakallah@gmail.com & Telegram @takajuekgue),
 * and sideload testing / Google Play Protect guidance.
 */
@Composable
fun DeveloperInfoCard(
    modifier: Modifier = Modifier,
    developerName: String = "tathoenz_arazak",
    developerRole: String = "Lead Software Engineer & System Architect",
    organization: String = "Aplikasi ini tidak untuk Kompetisi atau Portofolio Pribadi.",
    developerEmail: String = "jazzakallah@gmail.com",
    developerTelegram: String = "@takajuikgue",
    isDark: Boolean = false,
    isAdministratorSession: Boolean? = null
) {
    val context = LocalContext.current
    val isAdminActive = isAdministratorSession ?: remember {
        com.example.data.local.OfficerAuthManager(context).isAdministratorSessionActive()
    }
    var isPlayProtectGuideExpanded by remember { mutableStateOf(false) }
    var showTechnicalDocDialog by remember { mutableStateOf(false) }
    var showKeynoteDocDialog by remember { mutableStateOf(false) }
    var showSopOperasionalDialog by remember { mutableStateOf(false) }
    var showRegionalReplicationDialog by remember { mutableStateOf(false) }
    var showExecutiveSummaryDialog by remember { mutableStateOf(false) }
    var showIadiWorkingPaperDialog by remember { mutableStateOf(false) }
    var isExportingIadiPdf by remember { mutableStateOf(false) }
    val iadiScope = rememberCoroutineScope()

    if (showTechnicalDocDialog && isAdminActive) {
        val auth = remember(context) { com.example.data.local.OfficerAuthManager(context) }
        com.example.util.TechnicalArchitecturePdfExporter.TechnicalArchitecturePreviewDialog(
            officerName = auth.getOfficerName().ifBlank { "Administrator Pusdalops-PB" },
            officerNip = auth.getSavedNip().ifBlank { "ADMIN-TI-BPBD" },
            onDismiss = { showTechnicalDocDialog = false }
        )
    }

    if (showKeynoteDocDialog && isAdminActive) {
        com.example.util.TechnicalArchitecturePdfExporter.KeynoteLaunchingPreviewDialog(
            onDismiss = { showKeynoteDocDialog = false }
        )
    }

    if (showSopOperasionalDialog && isAdminActive) {
        val auth = remember(context) { com.example.data.local.OfficerAuthManager(context) }
        com.example.util.SopOperasionalSipagarPdfExporter.SopOperasionalPreviewDialog(
            officerName = auth.getOfficerName().ifBlank { "Administrator Pusdalops-PB" },
            officerNip = auth.getSavedNip().ifBlank { "ADMIN-TI-BPBD" },
            onDismiss = { showSopOperasionalDialog = false }
        )
    }

    if (showRegionalReplicationDialog && isAdminActive) {
        val auth = remember(context) { com.example.data.local.OfficerAuthManager(context) }
        com.example.util.RegionalReplicationNotePdfExporter.RegionalReplicationPreviewDialog(
            officerName = auth.getOfficerName().ifBlank { "Administrator Pusdalops-PB" },
            officerNip = auth.getSavedNip().ifBlank { "ADMIN-TI-BPBD" },
            onDismiss = { showRegionalReplicationDialog = false }
        )
    }

    if (showExecutiveSummaryDialog && isAdminActive) {
        val auth = remember(context) { com.example.data.local.OfficerAuthManager(context) }
        com.example.util.ExecutiveSummaryPresentationPdfExporter.ExecutiveSummaryPreviewDialog(
            officerName = auth.getOfficerName().ifBlank { "Administrator Pusdalops-PB" },
            officerNip = auth.getSavedNip().ifBlank { "ADMIN-TI-BPBD" },
            onDismiss = { showExecutiveSummaryDialog = false }
        )
    }

    if (showIadiWorkingPaperDialog && isAdminActive) {
        com.example.util.IadiWorkingPaperPdfExporter.IadiWorkingPaperPreviewDialog(
            onDismiss = { showIadiWorkingPaperDialog = false }
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("developer_info_column_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header Row: Section Category & Verified Badge directly underneath title
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(OrangePrimary, Color(0xFFC2410C))
                            ),
                            RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Terminal,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Informasi Pengembang Aplikasi",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) Color(0xFFFFEDD5) else Color(0xFF7C2D12)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = WeatherGoodGreen.copy(alpha = 0.15f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "Verified",
                                    tint = WeatherGoodGreen,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Terverifikasi",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WeatherGoodGreen
                                )
                            }
                        }
                        Text(
                            text = "Profil Kreator & Arsitek Sistem",
                            fontSize = 11.sp,
                            color = if (isDark) Color(0xFFFDBA74) else Color(0xFF9A3412),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Main Developer Profile Card Box
            Surface(
                color = if (isDark) Color(0xFF2B1C14) else Color(0xFFFFF7ED),
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isDark) Color(0xFF452B1E) else Color(0xFFFFEDD5)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Avatar with Developer Photo (replaces TA Monogram, retains exact 50.dp CircleShape)
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF8C8575))
                                .border(2.dp, OrangePrimary.copy(alpha = 0.65f), CircleShape)
                                .testTag("developer_avatar_circle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_developer_tathoenz),
                                contentDescription = "Foto Pengembang $developerName",
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .testTag("developer_profile_photo")
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = developerName,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isDark) Color(0xFFFFF7ED) else Color(0xFF7C2D12),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = OrangePrimary,
                                    shape = RoundedCornerShape(4.dp),
                                    modifier = Modifier.wrapContentWidth(unbounded = false)
                                ) {
                                    Text(
                                        text = "Lead Dev",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = developerRole,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDark) Color(0xFFFDBA74) else Color(0xFF9A3412),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    androidx.compose.material3.HorizontalDivider(
                        thickness = 0.8.dp,
                        color = if (isDark) Color(0xFF452B1E) else Color(0xFFFED7AA)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = organization,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        softWrap = true,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("developer_organization_single_line_note")
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tech Stack & Contributions Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TechPill(icon = Icons.Default.Code, label = "Kotlin 2.0 & Compose", isDark = isDark, modifier = Modifier.weight(1f))
                TechPill(icon = Icons.Default.Security, label = "WRS-NTWC BMKG", isDark = isDark, modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Official Contributors Section
            Surface(
                color = if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = OrangePrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Kontributor Aplikasi:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFFFDBA74) else Color(0xFF9A3412)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val contributors = listOf(
                        "M@mi",
                        "Afid_Reborn",
                        "Ran_NAM",
                        "Jz_Apochu",
                        "Erhy",
                        "Ande_@inun",
                        "maz_Mei",
                        "Erick P",
                        "Bg-Fir",
                        "Manda_apak",
                        "Rigan",
                        "David",
                        "Noky D Luffy",
                        "zrovi",
                        "qynthan"
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        contributors.chunked(3).forEach { rowGroup ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                rowGroup.forEach { name ->
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isDark) Color(0xFF334155) else Color(0xFFFFFFFF),
                                        border = androidx.compose.foundation.BorderStroke(
                                            0.8.dp,
                                            if (isDark) Color(0xFF475569) else Color(0xFFE2E8F0)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(3.5.dp)
                                                    .clip(CircleShape)
                                                    .background(OrangePrimary)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = name,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF1E293B),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                repeat(3 - rowGroup.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Contact Logos Only: Email and Telegram (alamat & nickname disembunyikan dari UI)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kontak Resmi Pengembang:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDark) Color(0xFFFDBA74) else Color(0xFF9A3412),
                    modifier = Modifier.padding(vertical = 2.dp)
                )
                Text(
                    text = "Ketuk logo untuk menghubungi",
                    fontSize = 10.sp,
                    color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF64748B)
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDark) Color(0xFF261911) else Color(0xFFFFFBEB),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isDark) Color(0xFF452B1E) else Color(0xFFFDE68A)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            try {
                                val intent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:$developerEmail")
                                }
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    "Tidak ditemukan aplikasi email pada perangkat ini.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .testTag("btn_dev_contact_email")
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEA4335)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Email,
                                contentDescription = "Hubungi Pengembang via Email",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDark) Color(0xFF0F2238) else Color(0xFFF0F9FF),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isDark) Color(0xFF1E4068) else Color(0xFFBAE6FD)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            try {
                                val tgUser = developerTelegram.removePrefix("@")
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/$tgUser"))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    "Tidak dapat membuka Telegram pada perangkat ini.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .testTag("btn_dev_contact_telegram")
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF229ED9)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Hubungi Pengembang via Telegram",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Dedication & Message Box
            Surface(
                color = if (isDark) Color(0xFF1A1F2C) else Color(0xFFF8FAFC),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Handshake,
                        contentDescription = null,
                        tint = OrangePrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Aplikasi ini bukan sekadar barisan kode dan desain. Ia adalah wujud ikhtiar kecil, berangkat dari sebuah keterbatasan, yang didedikasikan untuk memastikan bahwa di saat bencana datang, tak ada satu pun warga Mukomuko yang tertinggal tanpa informasi. Karena satu nyawa yang terselamatkan, adalah segalanya. Dengan harapan teknologi ini menjadi jembatan bagi masyarakat dengan pemerintah, agar alarm peringatan dini dapat berbunyi lebih cepat daripada guncangan dan gelombang.",
                        fontSize = 11.5.sp,
                        fontStyle = FontStyle.Italic,
                        color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569),
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (isAdminActive) {
                AdminMasterPrdSection(isDark = isDark)

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    color = if (isDark) Color(0xFF0F172A) else Color(0xFFF1F5F9),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isDark) Color(0xFF334155) else Color(0xFFCBD5E1)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "6 Dokumen Pribadi Developer & Working Paper (Khusus Sesi Login Admin) — Terpisah dari Naskah Dinas BPBD.",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDark) Color(0xFF94A3B8) else Color(0xFF334155),
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Dokumen Referensi SOP Sistem SIPAGAR KITA (Bab 1 - Bab 5 PDF • Dokumen Pribadi Developer)
                Surface(
                    color = if (isDark) Color(0xFF23190D) else Color(0xFFFFFBEB),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.2.dp,
                        if (isDark) Color(0xFFD97706) else Color(0xFFF59E0B)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .testTag("developer_admin_sop_operasional_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Build,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "1–3. Dokumen Teknis, Keynote & Referensi SOP (Bab 1–5 • Dev)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) Color(0xFFFDE68A) else Color(0xFF92400E)
                                )
                                Text(
                                    text = "${com.example.util.SopOperasionalSipagarPdfExporter.DOCUMENT_NUMBER} • Polos Non-Dinas • TTE: ARSITEK SISTEM",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
                                )
                            }
                        }

                        Text(
                            text = "Mencakup 5 Bab Lengkap (Tersinkron Lintas Modul v${com.example.BuildConfig.VERSION_NAME}): (Bab 1) Pendahuluan, Trilogi Kebijakan & Arsitektur Native Kotlin/Compose + Room v22 + Firebase, (Bab 2) SOP Warga, TRC Proof of Work GPS, Pusdalops, SKPDB/Four-Eyes, Logistik FEFO, 15 Tab Komando TRC (Mesh Offline, Aset QR, Surveilans KLB Posko, Shelter, Klaster OPD, Rehabilitasi, Donasi CSR, Transparansi Non-PII, EWS IoT, Zonasi GeoJSON, Alat Berat & Routing Dinamis), & Mode Sandbox, (Bab 3) Troubleshooting termasuk Error 8032 Mesh & Scan e-KTP, (Bab 4) Backup Firestore, GitHub & .JKS, serta (Bab 5) Pemeliharaan & Rilis.",
                            fontSize = 10.5.sp,
                            lineHeight = 15.sp,
                            color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showTechnicalDocDialog = true },
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF16A34A)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .testTag("btn_admin_card_open_technical_doc")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "1. Dokumen Teknis & Alur (PDF)",
                                    tint = Color(0xFF16A34A),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "1. Teknis & Alur",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) Color(0xFF86EFAC) else Color(0xFF166534),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = { showKeynoteDocDialog = true },
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF0284C7)),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .testTag("btn_admin_card_open_keynote_doc")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "2. Keynote Launching (PDF)",
                                    tint = Color(0xFF0284C7),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "2. Keynote Launching",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) Color(0xFF7DD3FC) else Color(0xFF075985),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showSopOperasionalDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFD97706)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("btn_admin_preview_sop_operasional")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "Buka Pratinjau SOP PDF",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "3. Baca & Cetak SOP",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val auth = com.example.data.local.OfficerAuthManager(context)
                                    com.example.util.SopOperasionalSipagarPdfExporter.exportSopToPdf(
                                        context = context,
                                        officerName = auth.getOfficerName().ifBlank { "Administrator Pusdalops-PB" },
                                        officerNip = auth.getSavedNip().ifBlank { "ADMIN-TI-BPBD" },
                                        preferDirectView = true
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("btn_admin_direct_download_sop_pdf")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "Unduh Langsung PDF SOP",
                                    tint = if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Unduh PDF SOP",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color(0xFFFDE68A) else Color(0xFF92400E),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        val sopAuth = remember { com.example.data.local.OfficerAuthManager(context) }
                        val sopSpec = com.example.model.TteDocumentDraftSpec(
                            documentKey = com.example.model.TteDocumentCategory.buildStableKey(
                                com.example.model.TteDocumentCategory.SOP_OPERASIONAL,
                                "BPBD_MUKOMUKO_V1"
                            ),
                            category = com.example.model.TteDocumentCategory.SOP_OPERASIONAL,
                            nomorSurat = com.example.util.SopOperasionalSipagarPdfExporter.DOCUMENT_NUMBER,
                            docTitle = "Referensi SOP Sistem SIPAGAR KITA (Dev)",
                            perihal = "Dokumen Referensi Teknis SOP Penggunaan & Pemeliharaan Sistem dari Arsitek Sistem untuk Pemerintah/BPBD",
                            pengirimTujuan = "Dari: ARSITEK SISTEM (Pengembang Mandiri) • Kepada: Pemerintah Daerah / BPBD",
                            isDeveloperPersonalDocument = true,
                            generateDraftPdfFile = {
                                val bytes = com.example.util.SopOperasionalSipagarPdfExporter.generateSopPdfBytes(
                                    context = context,
                                    officerName = sopAuth.getOfficerName().ifBlank { com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME },
                                    officerNip = sopAuth.getSavedNip().ifBlank { "DEV-ARSITEK-SISTEM" }
                                )
                                com.example.model.TteDocumentCategory.writeDraftPdfBytesToTempFile(
                                    context = context,
                                    safeFileName = "Draft_SOP_Operasional_SIPAGAR_KITA.pdf",
                                    pdfBytes = bytes
                                )
                            }
                        )
                        UniversalTteActionBar(
                            spec = sopSpec,
                            darkSurface = isDark,
                            compact = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Catatan Arsitektur & Blueprint Replikasi Regional (Kab/Kota Lain) — HANYA MUNCUL SAAT SESI LOGIN ADMINISTRATOR AKTIF
                Surface(
                    color = if (isDark) Color(0xFF0E2220) else Color(0xFFF0FDFA),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.2.dp,
                        if (isDark) Color(0xFF14B8A6) else Color(0xFF0D9488)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .testTag("developer_admin_regional_replication_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "4. Proposal Penawaran Kerja Sama Mandiri & Catatan Replikasi",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) Color(0xFF99F6E4) else Color(0xFF115E59)
                                )
                                Text(
                                    text = "${com.example.util.RegionalReplicationNotePdfExporter.DOCUMENT_NUMBER} • Penawaran Pengembang Mandiri (ARSITEK SISTEM)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E)
                                )
                            }
                        }

                        Text(
                            text = "Proposal Penawaran Kerja Sama Mandiri dari Pengembang (ARSITEK SISTEM) kepada Pemerintah Daerah / BPBD lain: pemisahan tegas kepentingan Dev vs Dinas BPBD, cetak biru konfigurasi White-Label (RegionalConfig & flag non-pesisir), kedaulatan Cloud Firebase/SPBE Pemda tujuan, serta skema 6 tahap implementasi.",
                            fontSize = 10.5.sp,
                            lineHeight = 15.sp,
                            color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showRegionalReplicationDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0F766E)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("btn_admin_preview_regional_note")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "Baca Proposal Kerja Sama Mandiri PDF",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "4. Proposal Kerja Sama",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val auth = com.example.data.local.OfficerAuthManager(context)
                                    com.example.util.RegionalReplicationNotePdfExporter.exportNoteToPdf(
                                        context = context,
                                        officerName = auth.getOfficerName().ifBlank { com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME },
                                        officerNip = auth.getSavedNip().ifBlank { "DEV-ARSITEK-SISTEM" },
                                        preferDirectView = true
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("btn_admin_direct_download_regional_note")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "Unduh Langsung PDF Proposal Kerja Sama Mandiri",
                                    tint = if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Unduh PDF Proposal",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color(0xFF99F6E4) else Color(0xFF115E59),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Naskah Ringkas Presentasi Pimpinan (v2.0.0) — HANYA MUNCUL SAAT SESI LOGIN ADMINISTRATOR AKTIF
                Surface(
                    color = if (isDark) Color(0xFF1A1432) else Color(0xFFF5F3FF),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.2.dp,
                        if (isDark) Color(0xFF8B5CF6) else Color(0xFF7C3AED)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .testTag("developer_admin_executive_summary_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "5. Naskah Ringkas Presentasi Pimpinan (Dokumen Developer)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) Color(0xFFDDD6FE) else Color(0xFF4C1D95)
                                )
                                Text(
                                    text = "${com.example.util.ExecutiveSummaryPresentationPdfExporter.DOCUMENT_NUMBER} • Pribadi Developer (ARSITEK SISTEM) ke Pimpinan",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
                                )
                            }
                        }

                        Text(
                            text = "Naskah presentasi eksekutif ringkas oleh Pengembang Mandiri (ARSITEK SISTEM) untuk paparan kepada Pimpinan Daerah & Kepala Pelaksana BPBD: mencakup seluruh fitur hingga v${com.example.BuildConfig.VERSION_NAME} serta penegasan batas peran Developer vs kewenangan Dinas BPBD.",
                            fontSize = 10.5.sp,
                            lineHeight = 15.sp,
                            color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showExecutiveSummaryDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF6D28D9)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("btn_admin_preview_executive_summary")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "Baca Naskah Ringkas Presentasi PDF",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "5. Baca Naskah Ringkas",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val auth = com.example.data.local.OfficerAuthManager(context)
                                    com.example.util.ExecutiveSummaryPresentationPdfExporter.exportExecutiveSummaryToPdf(
                                        context = context,
                                        officerName = auth.getOfficerName().ifBlank { com.example.model.TteDocumentCategory.DEVELOPER_PERSONAL_NAME },
                                        officerNip = auth.getSavedNip().ifBlank { "DEV-ARSITEK-SISTEM" },
                                        preferDirectView = true
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .testTag("btn_admin_direct_download_executive_summary")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "Unduh Langsung PDF Naskah Ringkas",
                                    tint = if (isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Unduh PDF Ringkas",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color(0xFFEDE9FE) else Color(0xFF4C1D95),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Working Paper IADI v1.0 (WP/IADI/001/2026) — HANYA MUNCUL SAAT SESI LOGIN ADMINISTRATOR AKTIF
                Surface(
                    color = if (isDark) Color(0xFF0C1D24) else Color(0xFFF0FDFA),
                    shape = RoundedCornerShape(14.dp),
                    border = androidx.compose.foundation.BorderStroke(
                        1.2.dp,
                        if (isDark) Color(0xFF14B8A6) else Color(0xFF0D9488)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .testTag("developer_admin_iadi_working_paper_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "6. Working Paper IADI v1.0 (PDF)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDark) Color(0xFF99F6E4) else Color(0xFF115E59)
                                )
                                Text(
                                    text = "${com.example.util.IadiWorkingPaperPdfExporter.DOCUMENT_NUMBER} • Draft Konsultasi Terbatas • 20 Des 2026",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E)
                                )
                            }
                        }

                        Text(
                            text = "Indeks Aksi Dini Inklusif (Inclusive Early Action Index): kerangka 5 dimensi & 20 sub-indikator lengkap dengan bukti empiris SIPAGAR KITA, penyelarasan Sendai/EW4All/Sphere/UU PDP, peta jalan adopsi nasional 12 bulan, Daftar Pustaka, serta Lampiran A–C siap cetak A4.",
                            fontSize = 10.5.sp,
                            lineHeight = 15.sp,
                            color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showIadiWorkingPaperDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0D9488)
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_admin_preview_iadi_working_paper")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PictureAsPdf,
                                    contentDescription = "Baca Pratinjau Working Paper IADI PDF",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "6. Baca PDF IADI",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                enabled = !isExportingIadiPdf,
                                onClick = {
                                    isExportingIadiPdf = true
                                    iadiScope.launch {
                                        val saved = try {
                                            withContext(Dispatchers.IO) {
                                                com.example.util.IadiWorkingPaperPdfExporter.generateAndSavePdf(context)
                                            }
                                        } catch (e: Exception) {
                                            Toast.makeText(
                                                context,
                                                "Gagal membuat PDF Working Paper IADI: ${e.localizedMessage}",
                                                Toast.LENGTH_LONG
                                            ).show()
                                            null
                                        }
                                        if (saved != null) {
                                            com.example.util.IadiWorkingPaperPdfExporter.openOrShareSavedPdf(
                                                context = context,
                                                result = saved,
                                                preferDirectView = true
                                            )
                                        }
                                        isExportingIadiPdf = false
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_admin_direct_download_iadi_pdf")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "Unduh Langsung PDF Working Paper IADI",
                                    tint = if (isDark) Color(0xFF5EEAD4) else Color(0xFF0F766E),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isExportingIadiPdf) "Memproses..." else "Unduh PDF IADI",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDark) Color(0xFF99F6E4) else Color(0xFF115E59),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            // Sideload Testing & Google Play Protect Guide (Expandable)
            Surface(
                color = if (isDark) Color(0xFF231C13) else Color(0xFFFEF3C7).copy(alpha = 0.6f),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isDark) Color(0xFF452B1E) else Color(0xFFFDE68A)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { isPlayProtectGuideExpanded = !isPlayProtectGuideExpanded }
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = OrangePrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Panduan Sideload & Pengujian APK",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFFFFEDD5) else Color(0xFF92400E)
                            )
                        }
                        Icon(
                            imageVector = if (isPlayProtectGuideExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = OrangePrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AnimatedVisibility(visible = isPlayProtectGuideExpanded) {
                        Column(modifier = Modifier.padding(top = 8.dp)) {
                            Text(
                                text = "Saat menguji APK sideload di perangkat Android di luar Google Play Store, Google Play Protect memunculkan dialog 'Aplikasi tidak dikenal' karena belum melalui Google Play Console.",
                                fontSize = 11.sp,
                                color = if (isDark) Color(0xFFE2D6CF) else Color(0xFF78350F),
                                lineHeight = 14.sp
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Langkah pengujian sideload:\n" +
                                        "1. Pada dialog Play Protect saat instalasi: ketuk 'Detail selengkapnya' (More details) lalu pilih 'Tetap instal' (Install anyway).\n" +
                                        "2. Untuk menonaktifkan pemindaian Play Protect selama pengujian developer di perangkat uji: Buka Google Play Store > Profil > Play Protect > Ikon Roda Gigi (Pengaturan) > Matikan 'Pindai aplikasi dengan Play Protect'.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isDark) Color(0xFFCBD5E1) else Color(0xFF451A03),
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TechPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable { onClick() } else Modifier
        ),
        color = if (isDark) Color(0xFF261911) else Color(0xFFFFFBEB),
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(
            0.8.dp,
            if (isDark) Color(0xFF452B1E) else Color(0xFFFDE68A)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = OrangePrimary,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = if (isDark) Color(0xFFFFEDD5) else Color(0xFF7C2D12),
                maxLines = 1
            )
        }
    }
}
