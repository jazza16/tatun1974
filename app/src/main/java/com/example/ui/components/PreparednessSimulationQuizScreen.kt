package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.InteractiveDisasterScenario
import com.example.model.PreparednessAudienceRole
import com.example.model.PreparednessQuizProgressStore
import com.example.model.PreparednessSimulationCatalog
import com.example.model.SimulationOption
import com.example.ui.theme.OrangePrimary

private enum class PreparednessModuleView {
    LOBBY,
    SCENARIO_ACTIVE,
    SCENARIO_RESULT,
    QUIZ_ACTIVE,
    QUIZ_RESULT
}

/**
 * Kartu Akses Cepat Modul Simulasi & Kuis Kesiapsiagaan Interaktif Masyarakat (Strictly Additive).
 * Dapat disisipkan di Tab Peta & SOP Evakuasi maupun di Layar SOP Evakuasi Mandiri tanpa mengubah elemen lain.
 */
@Composable
fun PreparednessSimulationEntryCard(
    currentDistrictName: String,
    isDark: Boolean = false,
    onOpenSimulationQuiz: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val progress = remember(context) { PreparednessQuizProgressStore.loadSnapshot(context) }
    val districtProfile = remember(currentDistrictName) {
        PreparednessSimulationCatalog.resolveDistrictProfile(currentDistrictName)
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDark) Color(0xFF0F2320) else Color(0xFFECFDF5)
        ),
        border = BorderStroke(1.2.dp, if (isDark) Color(0xFF10B981) else Color(0xFF34D399)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_entry_preparedness_sim_quiz")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF059669),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = "Simulasi & Kuis Kesiapsiagaan",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Simulasi & Kuis Kesiapsiagaan Interaktif",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDark) Color(0xFFA7F3D0) else Color(0xFF065F46)
                    )
                    Text(
                        text = "Masyarakat, Pelajar (SPAB) & Perangkat Desa • 15 Kecamatan",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                    )
                }
            }

            Text(
                text = "Latih pengambilan keputusan cepat menghadapi ancaman utama Kec. ${districtProfile.districtName} (${districtProfile.primaryHazards.joinToString(", ")}) secara interaktif & 100% offline.",
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = if (isDark) Color(0xFFD1FAE5) else Color(0xFF064E3B)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDark) Color(0xFF064E3B) else Color.White,
                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Text(
                            text = "Predikat Anda",
                            fontSize = 9.5.sp,
                            color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                        )
                        Text(
                            text = progress.readinessTitle,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) Color.White else Color(0xFF065F46),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDark) Color(0xFF064E3B) else Color.White,
                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Text(
                            text = "Capaian Latihan",
                            fontSize = 9.5.sp,
                            color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                        )
                        Text(
                            text = "${progress.completedScenarioIds.size}/${PreparednessSimulationCatalog.interactiveScenarios.size} Skenario • Kuis ${progress.bestOverallQuizScore}%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) Color.White else Color(0xFF065F46),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Button(
                onClick = onOpenSimulationQuiz,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_open_preparedness_sim_quiz")
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Mulai Simulasi dan Kuis Kesiapsiagaan",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Mulai Simulasi & Kuis Kesiapsiagaan",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }
        }
    }
}

/**
 * Layar Penuh Modul Simulasi & Kuis Kesiapsiagaan Interaktif Masyarakat (15 Kecamatan Kab. Mukomuko).
 * Mendukung 3 Jalur Peran (Masyarakat Umum, Pelajar/SPAB, Perangkat Desa/Destana) & 100% Offline.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PreparednessSimulationQuizScreen(
    initialDistrictName: String,
    onBackClick: () -> Unit,
    onCall117: () -> Unit = {}
) {
    val context = LocalContext.current
    val adaptiveInsets = rememberAdaptiveSystemBarInsets()

    var currentView by remember { mutableStateOf(PreparednessModuleView.LOBBY) }
    var selectedRole by remember { mutableStateOf(PreparednessAudienceRole.MASYARAKAT) }
    var selectedDistrictName by remember(initialDistrictName) {
        mutableStateOf(PreparednessSimulationCatalog.resolveDistrictProfile(initialDistrictName).districtName)
    }
    var showDistrictMenu by remember { mutableStateOf(false) }
    var progressSnapshot by remember { mutableStateOf(PreparednessQuizProgressStore.loadSnapshot(context)) }

    // State Simulasi Skenario Berjenjang
    var activeScenario by remember { mutableStateOf<InteractiveDisasterScenario?>(null) }
    var activeStageIndex by remember { mutableIntStateOf(0) }
    var selectedScenarioOption by remember { mutableStateOf<SimulationOption?>(null) }
    var scenarioTotalPoints by remember { mutableIntStateOf(0) }
    var scenarioBestChoicesCount by remember { mutableIntStateOf(0) }

    // State Kuis Cepat Kesiapsiagaan
    val roleQuestions = remember(selectedRole) {
        PreparednessSimulationCatalog.questionsForRole(selectedRole)
    }
    var quizIndex by remember { mutableIntStateOf(0) }
    var selectedQuizOptionIndex by remember { mutableStateOf<Int?>(null) }
    var quizCorrectCount by remember { mutableIntStateOf(0) }

    val activeDistrictProfile = remember(selectedDistrictName) {
        PreparednessSimulationCatalog.resolveDistrictProfile(selectedDistrictName)
    }
    val roleScenarios = remember(selectedRole) {
        PreparednessSimulationCatalog.scenariosForRole(selectedRole)
    }

    val handleBackNavigation: () -> Unit = {
        when (currentView) {
            PreparednessModuleView.LOBBY -> onBackClick()
            else -> {
                currentView = PreparednessModuleView.LOBBY
                selectedScenarioOption = null
                selectedQuizOptionIndex = null
            }
        }
    }
    BackHandler(onBack = handleBackNavigation)

    fun shareReadinessSummary(title: String, scorePercent: Int, detail: String) {
        val shareText = buildString {
            appendLine("🏅 $title — SIPAGAR KITA BPBD Kabupaten Mukomuko")
            appendLine("• Peran Latihan: ${selectedRole.title}")
            appendLine("• Wilayah: Kec. ${activeDistrictProfile.districtName} (${activeDistrictProfile.zoneLabel})")
            appendLine("• Skor Kesiapsiagaan: $scorePercent% ($detail)")
            appendLine("• Predikat: ${progressSnapshot.readinessTitle}")
            appendLine()
            append("Mari latih kesiapsiagaan keluarga, sekolah (SPAB), dan desa (Destana) menuju Mukomuko Tangguh Bencana! Call Center BPBD: 117.")
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Hasil Latihan Kesiapsiagaan SIPAGAR KITA")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Bagikan Hasil Latihan Kesiapsiagaan"))
        }.onFailure {
            Toast.makeText(context, "Tidak dapat membuka menu berbagi.", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier
            .fillMaxSize()
            .testTag("preparedness_simulation_quiz_screen"),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(top = adaptiveInsets.topBarInset),
                title = {
                    Column {
                        Text(
                            text = when (currentView) {
                                PreparednessModuleView.LOBBY -> "Simulasi & Kuis Kesiapsiagaan"
                                PreparednessModuleView.SCENARIO_ACTIVE -> "Simulasi Skenario Interaktif"
                                PreparednessModuleView.SCENARIO_RESULT -> "Evaluasi Simulasi"
                                PreparednessModuleView.QUIZ_ACTIVE -> "Kuis Kesiapsiagaan"
                                PreparednessModuleView.QUIZ_RESULT -> "Hasil Kuis Kesiapsiagaan"
                            },
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "BPBD Kab. Mukomuko • 15 Kecamatan • 100% Offline",
                            fontSize = 10.5.sp,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = handleBackNavigation,
                        modifier = Modifier.testTag("btn_back_preparedness_sim_quiz")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF047857))
            )
        }
    ) { innerPadding ->
        when (currentView) {
            PreparednessModuleView.LOBBY -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 14.dp,
                        end = 16.dp,
                        bottom = 24.dp + adaptiveInsets.effectiveBottomInset
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Hero Ringkasan Kesiapsiagaan & Pemilih 15 Kecamatan
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF065F46), Color(0xFF047857), Color(0xFF0F766E))
                                        )
                                    )
                                    .padding(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.EmojiEvents,
                                                contentDescription = "Predikat Siaga",
                                                tint = Color(0xFFFDE047),
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = progressSnapshot.readinessTitle,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = Color.White.copy(alpha = 0.18f)
                                        ) {
                                            Text(
                                                text = "${progressSnapshot.totalDrillsCompleted}x Latihan",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    // Pemilih Wilayah dari 15 Kecamatan Mukomuko
                                    Box {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.White.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { showDistrictMenu = true }
                                                .testTag("selector_sim_district_15")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.LocationOn,
                                                    contentDescription = "Pilih Kecamatan",
                                                    tint = Color(0xFFFDE047),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Kec. ${activeDistrictProfile.districtName} • ${activeDistrictProfile.zoneLabel}",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White
                                                    )
                                                    Text(
                                                        text = "Ancaman Utama: ${activeDistrictProfile.primaryHazards.joinToString(" • ")}",
                                                        fontSize = 10.sp,
                                                        color = Color(0xFFD1FAE5)
                                                    )
                                                    Text(
                                                        text = "Acuan Titik Aman: ${activeDistrictProfile.keyShelterHint}",
                                                        fontSize = 9.8.sp,
                                                        color = Color(0xFFA7F3D0)
                                                    )
                                                }
                                                Text(
                                                    text = "Ganti ▾",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFFFDE047)
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = showDistrictMenu,
                                            onDismissRequest = { showDistrictMenu = false }
                                        ) {
                                            PreparednessSimulationCatalog.all15DistrictProfiles.forEach { profile ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Column {
                                                            Text(
                                                                text = "Kec. ${profile.districtName}",
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                            Text(
                                                                text = "${profile.zoneLabel} (${profile.primaryHazards.firstOrNull().orEmpty()})",
                                                                fontSize = 10.sp,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    },
                                                    onClick = {
                                                        selectedDistrictName = profile.districtName
                                                        showDistrictMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Pilih Jalur Peran (Masyarakat / Pelajar SPAB / Perangkat Desa Destana)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "1. Pilih Jalur Peran Edukasi:",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PreparednessAudienceRole.entries.forEach { role ->
                                    FilterChip(
                                        selected = selectedRole == role,
                                        onClick = { selectedRole = role },
                                        label = {
                                            Text(
                                                text = role.shortLabel,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        },
                                        modifier = Modifier.testTag("chip_role_${role.id}")
                                    )
                                }
                            }
                            Text(
                                text = selectedRole.subtitle,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 15.sp
                            )
                        }
                    }

                    // 3. Kartu Kuis Cepat Kesiapsiagaan (8 Soal Adaptif)
                    item {
                        val roleBestScore = progressSnapshot.bestQuizScoreByRole[selectedRole.id] ?: 0
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(1.dp, OrangePrimary.copy(alpha = 0.55f)),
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
                                        imageVector = Icons.Default.Quiz,
                                        contentDescription = "Kuis Cepat Kesiapsiagaan",
                                        tint = OrangePrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Kuis Kesiapsiagaan • ${selectedRole.shortLabel}",
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${roleQuestions.size} Soal Interaktif + Pembahasan SOP BPBD • Skor Terbaik: $roleBestScore%",
                                            fontSize = 10.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        quizIndex = 0
                                        selectedQuizOptionIndex = null
                                        quizCorrectCount = 0
                                        currentView = PreparednessModuleView.QUIZ_ACTIVE
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = OrangePrimary),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_start_preparedness_quiz")
                                ) {
                                    Text(
                                        text = "Mulai Kuis (${roleQuestions.size} Soal)",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // 4. Daftar Skenario Simulasi Interaktif Berjenjang
                    item {
                        Text(
                            text = "2. Simulasi Skenario Darurat Berjenjang:",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    items(roleScenarios, key = { it.id }) { scenario ->
                        val isCompleted = scenario.id in progressSnapshot.completedScenarioIds
                        val isRecommended = selectedRole in scenario.targetRoles
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.dp,
                                if (isCompleted) Color(0xFF10B981) else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isRecommended) Color(0xFFDCFCE7) else MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = "${scenario.hazardType} • ${scenario.durationLabel}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isRecommended) Color(0xFF166534) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (isCompleted) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Selesai",
                                                tint = Color(0xFF059669),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = "Selesai",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF059669)
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = scenario.title,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = scenario.briefing,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Acuan: ${scenario.legalSopRef}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF047857)
                                )

                                OutlinedButton(
                                    onClick = {
                                        activeScenario = scenario
                                        activeStageIndex = 0
                                        selectedScenarioOption = null
                                        scenarioTotalPoints = 0
                                        scenarioBestChoicesCount = 0
                                        currentView = PreparednessModuleView.SCENARIO_ACTIVE
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, Color(0xFF059669)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_start_scenario_${scenario.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Jalankan Simulasi",
                                        tint = Color(0xFF059669),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isCompleted) "Ulangi Simulasi Skenario" else "Jalankan Simulasi Skenario",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF059669)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            PreparednessModuleView.SCENARIO_ACTIVE -> {
                val scenario = activeScenario
                if (scenario != null && activeStageIndex in scenario.stages.indices) {
                    val stage = scenario.stages[activeStageIndex]
                    val progressFraction = (activeStageIndex + 1).toFloat() / scenario.stages.size.toFloat()

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(innerPadding),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 14.dp,
                            end = 16.dp,
                            bottom = 24.dp + adaptiveInsets.effectiveBottomInset
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Tahap ${stage.stageNumber} dari ${scenario.stages.size}",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF047857)
                                    )
                                    Text(
                                        text = "Kec. ${activeDistrictProfile.districtName} • Skor: $scenarioTotalPoints",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    color = Color(0xFF059669),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }

                        item {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F172A)),
                                border = BorderStroke(1.dp, Color(0xFF334155)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFD97706)
                                    ) {
                                        Text(
                                            text = stage.timeMarker,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = scenario.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF94A3B8)
                                    )
                                    Text(
                                        text = stage.situation,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        lineHeight = 20.sp
                                    )
                                }
                            }
                        }

                        items(stage.options, key = { it.id }) { option ->
                            val isChosen = selectedScenarioOption?.id == option.id
                            val isLocked = selectedScenarioOption != null
                            val borderColor = when {
                                !isLocked -> MaterialTheme.colorScheme.outlineVariant
                                isChosen && option.isBestAction -> Color(0xFF16A34A)
                                isChosen && !option.isBestAction -> Color(0xFFDC2626)
                                option.isBestAction -> Color(0xFF16A34A).copy(alpha = 0.75f)
                                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            }
                            val cardBg = when {
                                !isLocked -> MaterialTheme.colorScheme.surface
                                isChosen && option.isBestAction -> Color(0xFFDCFCE7)
                                isChosen && !option.isBestAction -> Color(0xFFFEE2E2)
                                option.isBestAction -> Color(0xFFF0FDF4)
                                else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cardBg,
                                border = BorderStroke(if (isChosen || (isLocked && option.isBestAction)) 1.5.dp else 1.dp, borderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 54.dp)
                                    .clickable(enabled = !isLocked) {
                                        selectedScenarioOption = option
                                        scenarioTotalPoints += option.points
                                        if (option.isBestAction) scenarioBestChoicesCount += 1
                                    }
                                    .testTag("sim_option_${option.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (isLocked) {
                                        Icon(
                                            imageVector = if (option.isBestAction) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                            contentDescription = null,
                                            tint = if (option.isBestAction) Color(0xFF15803D) else Color(0xFFDC2626),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = Color(0xFF059669),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = option.label,
                                        fontSize = 12.5.sp,
                                        lineHeight = 17.5.sp,
                                        fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isLocked && (isChosen || option.isBestAction)) Color(0xFF0F172A) else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        selectedScenarioOption?.let { chosen ->
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (chosen.isBestAction) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (chosen.isBestAction) Color(0xFF10B981) else Color(0xFFEF4444)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${chosen.feedbackTitle} (+${chosen.points} Poin)",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (chosen.isBestAction) Color(0xFF065F46) else Color(0xFF991B1B)
                                        )
                                        Text(
                                            text = chosen.feedbackExplanation,
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.5.sp,
                                            color = if (chosen.isBestAction) Color(0xFF064E3B) else Color(0xFF7F1D1D)
                                        )
                                        Button(
                                            onClick = {
                                                if (activeStageIndex + 1 < scenario.stages.size) {
                                                    activeStageIndex += 1
                                                    selectedScenarioOption = null
                                                } else {
                                                    progressSnapshot = PreparednessQuizProgressStore.recordScenarioCompleted(
                                                        context,
                                                        scenario.id
                                                    )
                                                    currentView = PreparednessModuleView.SCENARIO_RESULT
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_next_scenario_stage")
                                        ) {
                                            Text(
                                                text = if (activeStageIndex + 1 < scenario.stages.size) "Lanjut Tahap Berikutnya" else "Lihat Evaluasi Simulasi",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = null,
                                                tint = Color.White,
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

            PreparednessModuleView.SCENARIO_RESULT -> {
                val scenario = activeScenario
                val scorePercent = scenarioTotalPoints.coerceIn(0, 100)
                val gradeLabel = when {
                    scorePercent >= 85 -> "Sangat Tangguh • Keputusan Tepat & Selamat"
                    scorePercent >= 60 -> "Cukup Siaga • Perlu Pemantapan SOP"
                    else -> "Perlu Latihan Ulang • Pelajari SOP Evakuasi"
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF065F46)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = "Simulasi Selesai",
                                    tint = Color(0xFFFDE047),
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "Simulasi Selesai!",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "$scorePercent / 100 Poin",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFDE047)
                                )
                                Text(
                                    text = gradeLabel,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFD1FAE5)
                                )
                                Text(
                                    text = "Keputusan Optimal: $scenarioBestChoicesCount dari ${scenario?.stages?.size ?: 3} tahap • Kec. ${activeDistrictProfile.districtName}",
                                    fontSize = 11.sp,
                                    color = Color(0xFFA7F3D0)
                                )
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = {
                                shareReadinessSummary(
                                    title = "Simulasi ${scenario?.hazardType ?: "Kesiapsiagaan"}",
                                    scorePercent = scorePercent,
                                    detail = "$scenarioBestChoicesCount/${scenario?.stages?.size ?: 3} Keputusan Optimal"
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = OrangePrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_share_scenario_result")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Bagikan Hasil Simulasi",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Bagikan Hasil Latihan ke Keluarga / Grup",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    activeStageIndex = 0
                                    selectedScenarioOption = null
                                    scenarioTotalPoints = 0
                                    scenarioBestChoicesCount = 0
                                    currentView = PreparednessModuleView.SCENARIO_ACTIVE
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ulangi", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { currentView = PreparednessModuleView.LOBBY },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Kembali ke Daftar", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }
            }

            PreparednessModuleView.QUIZ_ACTIVE -> {
                if (quizIndex in roleQuestions.indices) {
                    val q = roleQuestions[quizIndex]
                    val progressFraction = (quizIndex + 1).toFloat() / roleQuestions.size.toFloat()
                    val isAnswered = selectedQuizOptionIndex != null

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .padding(innerPadding),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            top = 14.dp,
                            end = 16.dp,
                            bottom = 24.dp + adaptiveInsets.effectiveBottomInset
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Soal ${quizIndex + 1} / ${roleQuestions.size} • ${q.hazardTag}",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = OrangePrimary
                                    )
                                    Text(
                                        text = "Benar: $quizCorrectCount",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF059669)
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    color = OrangePrimary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }

                        item {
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
                                    Text(
                                        text = "Jalur: ${selectedRole.title} • Kec. ${activeDistrictProfile.districtName}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF047857)
                                    )
                                    Text(
                                        text = q.question,
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 21.sp
                                    )
                                }
                            }
                        }

                        q.options.forEachIndexed { idx, optText ->
                            item(key = "${q.id}_$idx") {
                                val isChosen = selectedQuizOptionIndex == idx
                                val isCorrect = idx == q.correctIndex
                                val bgColor = when {
                                    !isAnswered -> MaterialTheme.colorScheme.surface
                                    isCorrect -> Color(0xFFDCFCE7)
                                    isChosen -> Color(0xFFFEE2E2)
                                    else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
                                }
                                val borderColor = when {
                                    !isAnswered -> MaterialTheme.colorScheme.outlineVariant
                                    isCorrect -> Color(0xFF16A34A)
                                    isChosen -> Color(0xFFDC2626)
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                }
                                val optionLetter = ('A' + idx).toString()

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = bgColor,
                                    border = BorderStroke(if (isAnswered && (isCorrect || isChosen)) 1.5.dp else 1.dp, borderColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .clickable(enabled = !isAnswered) {
                                            selectedQuizOptionIndex = idx
                                            if (idx == q.correctIndex) quizCorrectCount += 1
                                        }
                                        .testTag("quiz_option_$idx")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = when {
                                                !isAnswered -> OrangePrimary.copy(alpha = 0.14f)
                                                isCorrect -> Color(0xFF16A34A)
                                                isChosen -> Color(0xFFDC2626)
                                                else -> MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = optionLetter,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isAnswered && (isCorrect || isChosen)) Color.White else OrangePrimary
                                                )
                                            }
                                        }
                                        Text(
                                            text = optText,
                                            fontSize = 12.5.sp,
                                            lineHeight = 17.5.sp,
                                            fontWeight = if (isChosen || (isAnswered && isCorrect)) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isAnswered && (isCorrect || isChosen)) Color(0xFF0F172A) else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }

                        if (isAnswered) {
                            val answeredCorrectly = selectedQuizOptionIndex == q.correctIndex
                            item {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (answeredCorrectly) Color(0xFFECFDF5) else Color(0xFFFEF2F2),
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (answeredCorrectly) Color(0xFF10B981) else Color(0xFFEF4444)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (answeredCorrectly) "Jawaban Benar!" else "Kurang Tepat — Simak SOP Resmi:",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (answeredCorrectly) Color(0xFF065F46) else Color(0xFF991B1B)
                                        )
                                        Text(
                                            text = q.explanation,
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.5.sp,
                                            color = if (answeredCorrectly) Color(0xFF064E3B) else Color(0xFF7F1D1D)
                                        )
                                        Text(
                                            text = "Rujukan: ${q.sopReference}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF047857)
                                        )
                                        Button(
                                            onClick = {
                                                if (quizIndex + 1 < roleQuestions.size) {
                                                    quizIndex += 1
                                                    selectedQuizOptionIndex = null
                                                } else {
                                                    val pct = ((quizCorrectCount * 100f) / roleQuestions.size.coerceAtLeast(1)).toInt()
                                                    progressSnapshot = PreparednessQuizProgressStore.recordQuizScore(
                                                        context,
                                                        selectedRole.id,
                                                        pct
                                                    )
                                                    currentView = PreparednessModuleView.QUIZ_RESULT
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_next_quiz_question")
                                        ) {
                                            Text(
                                                text = if (quizIndex + 1 < roleQuestions.size) "Soal Berikutnya" else "Lihat Skor Akhir",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            PreparednessModuleView.QUIZ_RESULT -> {
                val totalQ = roleQuestions.size.coerceAtLeast(1)
                val scorePercent = ((quizCorrectCount * 100f) / totalQ).toInt()
                val summaryStatus = when {
                    scorePercent >= 80 -> "Lulus Predikat Tangguh Bencana!"
                    scorePercent >= 60 -> "Cukup Baik — Terus Tingkatkan Kesiapsiagaan"
                    else -> "Yuk Ulangi Kuis & Pelajari SOP Evakuasi"
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF065F46)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = "Hasil Kuis",
                                    tint = Color(0xFFFDE047),
                                    modifier = Modifier.size(46.dp)
                                )
                                Text(
                                    text = "Skor Kuis Kesiapsiagaan",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFD1FAE5)
                                )
                                Text(
                                    text = "$scorePercent%",
                                    fontSize = 34.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFDE047)
                                )
                                Text(
                                    text = summaryStatus,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Benar $quizCorrectCount dari $totalQ soal • Jalur ${selectedRole.title} • Kec. ${activeDistrictProfile.districtName}",
                                    fontSize = 11.sp,
                                    color = Color(0xFFA7F3D0)
                                )
                            }
                        }
                    }

                    item {
                        Button(
                            onClick = {
                                shareReadinessSummary(
                                    title = "Kuis Kesiapsiagaan Bencana",
                                    scorePercent = scorePercent,
                                    detail = "Benar $quizCorrectCount/$totalQ Soal"
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = OrangePrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_share_quiz_result")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Bagikan Hasil Kuis",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Bagikan Sertifikat Skor Kesiapsiagaan",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    quizIndex = 0
                                    selectedQuizOptionIndex = null
                                    quizCorrectCount = 0
                                    currentView = PreparednessModuleView.QUIZ_ACTIVE
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ulangi Kuis", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { currentView = PreparednessModuleView.LOBBY },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Kembali ke Menu", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }

                    item {
                        OutlinedButton(
                            onClick = onCall117,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Simpan & Ingat: Darurat Hubungi Call Center 117 BPBD",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
