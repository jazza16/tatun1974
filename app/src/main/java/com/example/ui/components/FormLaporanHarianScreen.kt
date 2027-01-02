package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppDatabase
import com.example.data.local.DistribusiLogistikEntity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LaporanHarian
import com.example.data.repository.CrossModuleOpsAggregator
import com.example.model.CrossModuleOpsFormatter
import com.example.model.CrossModuleOpsSnapshot
import com.example.data.local.LogKomunikasi
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.data.repository.WeatherRepository
import com.example.model.MukomukoDistricts
import com.example.model.WeatherCodeHelper
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ZoomIn
import androidx.activity.result.PickVisualMediaRequest
import com.example.R
import com.example.data.api.CitizenSuratStorageHelper
import com.example.ui.form.CitizenReportPhotoThumbnail
import com.example.util.InstitutionalDailyReportAttachmentHelper
import com.example.util.OfficialDailyTelemetryFormatter
import com.example.util.PdfGenerator
import com.example.util.SessionManager
import com.example.ui.form.CitizenIncomingReportsModalBottomSheet
import com.example.ui.form.CitizenIncomingReportsProvider
import com.example.ui.form.DariWargaHeaderCard
import com.example.ui.form.IncomingCitizenReportItem
import com.example.ui.theme.OrangeOnPrimary
import com.example.ui.theme.OrangePrimary
import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Komponen Jetpack Compose Form Laporan Harian Pusdalops BPBD Mukomuko
 * Mengimplementasikan arsitektur layout multi-tahap (ViewPager/Tab) sesuai blueprint XML.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormLaporanHarianScreen(
    database: AppDatabase,
    onClose: () -> Unit,
    onSavedSuccess: (Int) -> Unit = {},
    currentDistrict: com.example.model.District = MukomukoDistricts.list.first(),
    capSyncResult: com.example.data.api.BmkgNowcastingCapSyncResult? = null,
    hydroAnomalySnapshot: com.example.data.api.HydrometeorologyAnomalySnapshot? = null,
    tmaObservations: List<com.example.data.repository.TmaObservationRecord> = emptyList(),
    latestEarthquake: com.example.model.BmkgEarthquake? = null,
    onOpenEOfficeWorkspace: (() -> Unit)? = null,
    initialHotspotDraft: HotspotFollowUpDraft? = null,
    initialJarvisPrefill: com.example.service.JarvisDailyReportPrefill? = null,
    modifier: Modifier = Modifier
) {
    val guardContext = LocalContext.current
    val guardOfficerAuth = remember { com.example.data.local.OfficerAuthManager(guardContext) }
    val isOfficerSessionActive = guardOfficerAuth.isOfficerLoggedIn()
    if (!isOfficerSessionActive) {
        InternalModuleLockedScreen(
            moduleTitle = "Form Laporan Harian",
            testTag = "form_laporan_screen_locked",
            onClose = onClose,
            modifier = modifier
        )
        return
    }
    val activeOfficerRole = remember(isOfficerSessionActive) {
        guardOfficerAuth.getRawStoredRoleFromPrefs().ifBlank { guardOfficerAuth.getOfficerRole() }
    }
    val canAccessOfficialReleaseTab = remember(isOfficerSessionActive, activeOfficerRole) {
        isOfficerSessionActive &&
            com.example.security.UserRole.canAccessOfficialReleaseAndLeadershipReport(activeOfficerRole)
    }
    val isDemoOrSandboxGuard = remember(isOfficerSessionActive) {
        guardOfficerAuth.isDemoSession() ||
            com.example.training.SandboxTrainingManager.isSandboxModeActive()
    }
    val isAdminAuditSessionGuard = remember(isOfficerSessionActive, isDemoOrSandboxGuard) {
        !isDemoOrSandboxGuard && guardOfficerAuth.isAdministratorSessionActive()
    }
    val isMasterAdminGuard = remember(isOfficerSessionActive, isDemoOrSandboxGuard) {
        !isDemoOrSandboxGuard && guardOfficerAuth.isAdminLoggedIn()
    }
    val canRequestTte = remember(
        isOfficerSessionActive,
        activeOfficerRole,
        isAdminAuditSessionGuard,
        isMasterAdminGuard
    ) {
        isOfficerSessionActive &&
            com.example.security.UserRole.canRequestTteForDocument(
                role = activeOfficerRole,
                category = com.example.model.TteDocumentCategory.LAPORAN_HARIAN,
                isAdminSessionActive = isAdminAuditSessionGuard,
                isMasterAdminLoggedIn = isMasterAdminGuard
            )
    }
    val scope = rememberCoroutineScope()
    var showMonthlyArchiveDialog by remember { mutableStateOf(false) }
    var activeWorkspaceMode by remember { mutableIntStateOf(0) } // 0 = Laporan Harian (4 Tahap), 1 = Rilis & Laporan Pimpinan
    var currentStep by remember { mutableIntStateOf(0) }
    val stepTitles = listOf(
        "1. Kejadian",
        "2. Dampak & Korban",
        "3. Upaya & Kondisi",
        "4. Administrasi & Log"
    )

    androidx.activity.compose.BackHandler(enabled = activeWorkspaceMode == 1) {
        activeWorkspaceMode = 0
    }

    val todayFormatted = remember {
        SimpleDateFormat("dd MMMM yyyy", Locale("id", "ID")).format(Date())
    }
    val timeFormatted = remember {
        SimpleDateFormat("HH:mm 'WIB'", Locale.getDefault()).format(Date())
    }

    // --- State Step 1: Data Kejadian (Default Bersih / Mode Kondusif, Autofill Hotspot BMKG, atau Draf Jarvis Standby) ---
    val initialDistrictName = remember(currentDistrict, initialHotspotDraft, initialJarvisPrefill) {
        initialJarvisPrefill?.selectedKecamatans?.firstOrNull()?.ifBlank { null }
            ?: initialHotspotDraft?.primaryDistrictName?.ifBlank { null }
            ?: currentDistrict.name.ifBlank { "Kota Mukomuko" }
    }
    val initialMatchedDistrict = remember(initialDistrictName) {
        MukomukoDistricts.list.firstOrNull { it.name.equals(initialDistrictName, ignoreCase = true) }
            ?: MukomukoDistricts.list.first()
    }
    val hasActivePrefillDraft = initialHotspotDraft != null || initialJarvisPrefill != null
    var tanggalLaporan by remember { mutableStateOf(todayFormatted) }
    var jenisBencana by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(
            initialJarvisPrefill?.jenisBencana?.ifBlank { null }
                ?: initialHotspotDraft?.disasterTypeDailyForm
                ?: "Tidak Ada Bencana (Kondusif)"
        )
    }
    var lastNonKondusifDisasterType by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(
            initialJarvisPrefill?.jenisBencana?.ifBlank { null }
                ?: initialHotspotDraft?.disasterTypeDailyForm
                ?: "Banjir Luapan Sungai"
        )
    }
    val isKondusifMode = jenisBencana.contains("Kondusif", ignoreCase = true) ||
        jenisBencana.contains("Tidak Ada", ignoreCase = true)
    var tanggalKejadian by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(
            when {
                initialJarvisPrefill != null -> initialJarvisPrefill.tanggalKejadian.ifBlank { todayFormatted }
                initialHotspotDraft != null -> todayFormatted
                else -> "-"
            }
        )
    }
    var waktuKejadian by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(
            when {
                initialJarvisPrefill != null -> initialJarvisPrefill.waktuKejadian.ifBlank { timeFormatted }
                initialHotspotDraft != null -> timeFormatted
                else -> "-"
            }
        )
    }
    var kedalaman by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(if (hasActivePrefillDraft) "" else "-")
    }
    val initialSelectedDistricts = remember(
        initialHotspotDraft?.requestId,
        initialJarvisPrefill?.draftId,
        initialDistrictName
    ) {
        val matchedFromJarvis = initialJarvisPrefill?.let { j ->
            j.selectedKecamatans.takeIf { it.isNotEmpty() }
                ?: MukomukoDistricts.extractMatchingDistricts(j.lokasi)
                    .map { it.name }
                    .takeIf { it.isNotEmpty() }
        }
        val matchedFromDraft = MukomukoDistricts
            .extractMatchingDistricts(initialHotspotDraft?.dominantSubDistrictsText)
            .map { it.name }
            .takeIf { it.isNotEmpty() }
        matchedFromJarvis ?: matchedFromDraft ?: listOf(initialDistrictName)
    }
    var selectedKecamatans by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(initialSelectedDistricts)
    }
    val primarySelectedKecamatan = selectedKecamatans.firstOrNull().orEmpty().ifBlank { initialDistrictName }
    val selectedKecamatanSummary = selectedKecamatans.joinToString(", ")

    fun formatSelectedDistrictsLokasi(
        districtNames: List<String>,
        kondusifMode: Boolean
    ): String {
        val resolvedDistricts = districtNames.mapNotNull { name ->
            MukomukoDistricts.list.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
        }.distinctBy { it.id }
        val targets = resolvedDistricts.ifEmpty { listOf(initialMatchedDistrict) }
        return when {
            kondusifMode && targets.size == 1 -> "Kab. Mukomuko (Kec. ${targets.first().name})"
            kondusifMode -> "Kab. Mukomuko (Kec. ${targets.joinToString(", ") { it.name }})"
            targets.size == 1 -> "Kecamatan ${targets.first().name}, ${targets.first().landmark}"
            else -> "Kecamatan ${targets.joinToString(", ") { it.name }}"
        }
    }

    val initialLokasiValue = when {
        initialJarvisPrefill != null -> initialJarvisPrefill.lokasi.ifBlank {
            formatSelectedDistrictsLokasi(initialSelectedDistricts, kondusifMode = false)
        }
        initialHotspotDraft != null -> "Kec. ${initialHotspotDraft.dominantSubDistrictsText}, Kab. Mukomuko"
        else -> formatSelectedDistrictsLokasi(initialSelectedDistricts, kondusifMode = true)
    }
    var lokasi by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(initialLokasiValue)
    }
    var lastAutoLokasi by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(initialLokasiValue)
    }
    val initialKoordinatValue = when {
        initialJarvisPrefill != null && !(
            initialJarvisPrefill.jenisBencana.contains("Kondusif", ignoreCase = true) ||
                initialJarvisPrefill.jenisBencana.contains("Tidak Ada", ignoreCase = true)
            ) -> "${initialMatchedDistrict.latitude}, ${initialMatchedDistrict.longitude}"
        initialHotspotDraft != null -> "${initialMatchedDistrict.latitude}, ${initialMatchedDistrict.longitude}"
        else -> "-"
    }
    var koordinat by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(initialKoordinatValue)
    }
    var lastAutoKoordinat by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(initialKoordinatValue)
    }
    var cuacaSaatKejadian by remember { mutableStateOf("Data cuaca tidak tersedia") }
    var kondisiCuaca by remember { mutableStateOf("Data cuaca tidak tersedia") }

    // Ambil cuaca terkini otomatis saat satu atau beberapa Kecamatan dipilih dari modul cuaca 15 Kecamatan
    val weatherRepository = remember { WeatherRepository(database.weatherDao()) }
    LaunchedEffect(selectedKecamatans) {
        val districts = selectedKecamatans.mapNotNull { name ->
            MukomukoDistricts.list.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
        }.distinctBy { it.id }
        val weatherText = if (districts.isEmpty()) {
            "Data cuaca tidak tersedia"
        } else {
            withContext(Dispatchers.IO) {
                val fetched = districts.mapNotNull { district ->
                    try {
                        val cached = database.weatherDao().getCachedWeather(district.id)
                        if (cached != null) {
                            cached.temperature.roundToInt() to
                                WeatherCodeHelper.getWeatherInfo(cached.weatherCode).conditionText
                        } else {
                            val report = weatherRepository.fetchWeatherReport(district)
                            report.current.temperature.roundToInt() to
                                WeatherCodeHelper.getWeatherInfo(report.current.weatherCode).conditionText
                        }
                    } catch (_: Exception) {
                        null
                    }
                }
                when {
                    fetched.isEmpty() -> "Data cuaca tidak tersedia"
                    fetched.size == 1 -> {
                        val (tempInt, condition) = fetched.first()
                        "${tempInt}°C, $condition"
                    }
                    else -> {
                        val minTemp = fetched.minOf { it.first }
                        val maxTemp = fetched.maxOf { it.first }
                        val dominantCondition = fetched
                            .groupingBy { it.second }
                            .eachCount()
                            .maxByOrNull { it.value }
                            ?.key
                            ?: fetched.first().second
                        val tempLabel = if (minTemp == maxTemp) {
                            "${minTemp}°C"
                        } else {
                            "${minTemp}°C–${maxTemp}°C"
                        }
                        "$tempLabel, $dominantCondition (${fetched.size} Kec.)"
                    }
                }
            }
        }
        cuacaSaatKejadian = weatherText
        kondisiCuaca = weatherText
    }

    // --- State Step 2: Dampak & Korban ---
    var cakupanDampak by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(
            initialJarvisPrefill?.cakupanDampak?.ifBlank { null }
                ?: initialHotspotDraft?.descriptionText
                ?: "Seluruh 15 Kecamatan Kabupaten Mukomuko dalam keadaan aman dan terkendali"
        )
    }
    var korbanLuka by remember(initialJarvisPrefill?.draftId) {
        mutableIntStateOf(initialJarvisPrefill?.korbanLuka ?: 0)
    }
    var korbanMeninggal by remember(initialJarvisPrefill?.draftId) {
        mutableIntStateOf(initialJarvisPrefill?.korbanMeninggal ?: 0)
    }
    var kerusakan by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(
            when {
                initialJarvisPrefill != null -> initialJarvisPrefill.kerusakan.ifBlank { "-" }
                initialHotspotDraft != null -> ""
                else -> "Nihil kerusakan fasilitas maupun infrastruktur"
            }
        )
    }
    var penyebab by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(
            when {
                initialJarvisPrefill != null -> initialJarvisPrefill.penyebab.ifBlank { "-" }
                initialHotspotDraft != null -> "Indikasi titik panas satelit BMKG / Sipongi pada kawasan rawan Karhutla"
                else -> "-"
            }
        )
    }

    // --- State Step 3: Upaya & Kondisi + Bukti Tindak Lanjut TRC (Proof of Work) ---
    var upayaDilakukan by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(
            when {
                initialJarvisPrefill != null -> initialJarvisPrefill.upayaDilakukan.ifBlank {
                    "Pusdalops-PB BPBD Kab. Mukomuko menerima laporan dan melakukan tindak lanjut verifikasi."
                }
                initialHotspotDraft != null -> "Pusdalops-PB menindaklanjuti rilis titik panas BMKG / Sipongi dan berkoordinasi dengan Tim TRC, Damkar, serta Camat ${initialHotspotDraft.primaryDistrictName} untuk verifikasi lapangan (ground check)."
                else -> "Pusdalops-PB BPBD Mukomuko melaksanakan pemantauan rutin cuaca, piket siaga 24 jam, dan komunikasi radio VHF seluruh kecamatan"
            }
        )
    }
    var kondisiMutakhir by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(
            when {
                initialJarvisPrefill != null -> initialJarvisPrefill.kondisiMutakhir.ifBlank {
                    "Dalam pemantauan Pusdalops-PB BPBD Kabupaten Mukomuko."
                }
                initialHotspotDraft != null -> "Dalam pemantauan aktif dan tindak lanjut verifikasi darat (${initialHotspotDraft.hotspotCount} titik panas di Kec. ${initialHotspotDraft.dominantSubDistrictsText})."
                else -> "Situasi wilayah Kabupaten Mukomuko terpantau aman, kondusif, dan terkendali"
            }
        )
    }
    var sumberInformasi by remember(initialHotspotDraft?.requestId, initialJarvisPrefill?.draftId) {
        mutableStateOf(
            when {
                initialJarvisPrefill != null -> initialJarvisPrefill.sumberInformasi.ifBlank {
                    "Grup WA Resmi BPBD"
                }
                initialHotspotDraft != null -> "Rilis Resmi Hotspot BMKG / Sipongi (${initialHotspotDraft.bulletinCode})"
                else -> "Pantauan Pusdalops-PB BPBD Mukomuko & Stasiun BMKG"
            }
        )
    }
    var fotoBuktiTrcUri by remember { mutableStateOf("") }
    var catatanTindakLanjutTrc by remember(initialJarvisPrefill?.draftId) {
        mutableStateOf(initialJarvisPrefill?.catatanTindakLanjutTrc.orEmpty())
    }

    // --- State Step 4: Administrasi & Log Komunikasi ---
    val context = LocalContext.current
    val officerAuthManager = remember { com.example.data.local.OfficerAuthManager(context) }
    val session = remember { SessionManager(context) }
    val initialVerifiedUser = remember { session.authenticateToken() }
    var tanggalSurat by remember { mutableStateOf(SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())) }
    var tanggalTerima by remember { mutableStateOf(SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date())) }
    var operatorName by remember { mutableStateOf(initialVerifiedUser.name) }
    var operatorNip by remember { mutableStateOf(initialVerifiedUser.nip) }
    var stationId by remember { mutableStateOf(initialVerifiedUser.stationId) }

    // --- State Sumber Data Resmi & Kalibrasi Telemetri (CAP BMKG • Anomali 30 Hari • TMA • Gempa Lokal Mukomuko) ---
    fun buildOfficialTelemetryBundleFor(targetDistrictName: String): OfficialDailyTelemetryFormatter.DailyTelemetryBundle {
        val resolvedDistrict = MukomukoDistricts.list.firstOrNull {
            it.name.equals(targetDistrictName.trim(), ignoreCase = true)
        } ?: currentDistrict
        val resolvedCap = capSyncResult ?: runCatching {
            com.example.data.api.BmkgNowcastingCapService.getCachedResult(context)
        }.getOrNull()
        val resolvedHydro = hydroAnomalySnapshot ?: runCatching {
            com.example.data.api.HydrometeorologyAnomalyService.getCachedSnapshot(context, resolvedDistrict)
        }.getOrNull()
        val resolvedTma = if (tmaObservations.isNotEmpty()) {
            tmaObservations
        } else {
            runCatching {
                com.example.data.repository.TmaMonitoringRepository.getObservations(context)
            }.getOrDefault(emptyList())
        }
        return OfficialDailyTelemetryFormatter.buildTelemetryBundle(
            district = resolvedDistrict,
            capSyncResult = resolvedCap,
            hydroAnomalySnapshot = resolvedHydro,
            tmaObservations = resolvedTma,
            latestEarthquake = latestEarthquake
        )
    }

    val initialTelemetryBundle = remember { buildOfficialTelemetryBundleFor(primarySelectedKecamatan) }
    var referensiCapBmkg by remember { mutableStateOf(initialTelemetryBundle.referensiCapBmkg) }
    var ringkasanAnomali30Hari by remember { mutableStateOf(initialTelemetryBundle.ringkasanAnomali30Hari) }
    var ringkasanTmaSungai by remember { mutableStateOf(initialTelemetryBundle.ringkasanTmaSungai) }
    var referensiGempaBmkg by remember { mutableStateOf(initialTelemetryBundle.referensiGempaBmkg) }
    var statusKalibrasiData by remember { mutableStateOf(initialTelemetryBundle.statusKalibrasiDefault) }
    var waktuSinkronDataResmi by remember { mutableStateOf(initialTelemetryBundle.waktuSinkronDataResmi) }
    var hasUserEditedTelemetry by remember { mutableStateOf(false) }

    LaunchedEffect(capSyncResult, hydroAnomalySnapshot, tmaObservations, latestEarthquake, primarySelectedKecamatan) {
        if (!hasUserEditedTelemetry) {
            val freshBundle = buildOfficialTelemetryBundleFor(primarySelectedKecamatan)
            referensiCapBmkg = freshBundle.referensiCapBmkg
            ringkasanAnomali30Hari = freshBundle.ringkasanAnomali30Hari
            ringkasanTmaSungai = freshBundle.ringkasanTmaSungai
            referensiGempaBmkg = freshBundle.referensiGempaBmkg
            statusKalibrasiData = freshBundle.statusKalibrasiDefault
            waktuSinkronDataResmi = freshBundle.waktuSinkronDataResmi
        }
    }

    LaunchedEffect(Unit) {
        session.namaPetugasFlow.collect {
            val verified = session.authenticateToken()
            operatorName = verified.name
            operatorNip = verified.nip
            stationId = verified.stationId
        }
    }

    // Temporary list for Log Komunikasi (Relasi One-to-Many) — kosong bersih, atau terisi otomatis saat Tindak Lanjut Hotspot Sipongi
    val logsList = remember(initialHotspotDraft?.requestId) {
        mutableStateListOf<LogKomunikasi>().apply {
            if (initialHotspotDraft != null) {
                add(
                    LogKomunikasi(
                        id = 0,
                        laporanId = 0,
                        waktu = timeFormatted,
                        stationIdFrom = "Pusdalops-PB (Sipongi BMKG)",
                        stationIdTo = "TRC & Camat Kec. ${initialHotspotDraft.primaryDistrictName}",
                        subjek = initialHotspotDraft.descriptionText,
                        operatorNama = initialVerifiedUser.name,
                        operatorNip = initialVerifiedUser.nip
                    )
                )
            }
        }
    }

    // Temporary list for Distribusi Logistik / Aset Bantuan (Relasi One-to-Many)
    val logistikList = remember {
        mutableStateListOf<DistribusiLogistikEntity>()
    }

    var isAddingLogDialog by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var saveSuccessDialog by remember { mutableStateOf(false) }
    var savedId by remember { mutableIntStateOf(0) }
    var pendingPdfBytesToSave by remember { mutableStateOf<ByteArray?>(null) }

    // --- State Daftar Laporan Warga ("DARI WARGA") ---
    var incomingCitizenReports by remember { mutableStateOf<List<IncomingCitizenReportItem>>(emptyList()) }
    var isLoadingCitizenReports by remember { mutableStateOf(false) }
    var showDariWargaModalSheet by remember { mutableStateOf(false) }
    var attachedCitizenReport by remember { mutableStateOf<IncomingCitizenReportItem?>(null) }
    val isSandboxModeActive by com.example.training.SandboxTrainingManager.isSandboxEnabled.collectAsState()
    val sandboxReportsSnapshot by com.example.training.SandboxTrainingManager.sandboxReports.collectAsState()
    val unreadCitizenCount = remember(incomingCitizenReports) {
        incomingCitizenReports.count { it.isUnreadOrUnprocessed }
    }
    var sameDayInstitutionalDocs by remember {
        mutableStateOf<List<InstitutionalDailyReportAttachmentHelper.SameDayInstitutionalSurat>>(emptyList())
    }

    val crossModuleSnapshot by remember(context) {
        CrossModuleOpsAggregator.observeSnapshot(context)
    }.collectAsStateWithLifecycle(initialValue = CrossModuleOpsSnapshot())
    var autoMergedCrossModuleOnce by remember { mutableStateOf(false) }

    LaunchedEffect(crossModuleSnapshot.hasActiveEventOrData, isKondusifMode) {
        if (!autoMergedCrossModuleOnce && !isKondusifMode && crossModuleSnapshot.hasActiveEventOrData) {
            if (!upayaDilakukan.contains(CrossModuleOpsFormatter.SYNC_MARKER)) {
                upayaDilakukan = CrossModuleOpsFormatter.mergeIntoUpayaDilakukan(upayaDilakukan, crossModuleSnapshot)
                autoMergedCrossModuleOnce = true
            }
        }
    }

    LaunchedEffect(isSandboxModeActive, sandboxReportsSnapshot) {
        isLoadingCitizenReports = true
        incomingCitizenReports = CitizenIncomingReportsProvider.loadIncomingCitizenReports(
            context = context,
            database = database
        )
        isLoadingCitizenReports = false
    }

    LaunchedEffect(tanggalLaporan, isSandboxModeActive, sandboxReportsSnapshot) {
        sameDayInstitutionalDocs = InstitutionalDailyReportAttachmentHelper
            .loadSameDayInstitutionalSuratForDate(
                context = context,
                tanggalLaporan
            )
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        val bytes = pendingPdfBytesToSave
        if (result.resultCode == Activity.RESULT_OK && uri != null && bytes != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(bytes)
                    outputStream.flush()
                } ?: throw IllegalStateException("OutputStream null")
                Toast.makeText(context, "Laporan berhasil disimpan", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Gagal menyimpan laporan", Toast.LENGTH_SHORT).show()
            }
        } else if (result.resultCode != Activity.RESULT_CANCELED) {
            Toast.makeText(context, "Gagal menyimpan laporan", Toast.LENGTH_SHORT).show()
        }
        pendingPdfBytesToSave = null
    }

    val pickTrcProofPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            scope.launch(Dispatchers.IO) {
                val persisted = runCatching {
                    val bmp = com.example.util.ImageUtils.decodePhotoSourceToBitmap(pickedUri.toString(), context)
                    if (bmp != null) {
                        com.example.util.ImageUtils.saveBitmapToPersistentReportFile(
                            context = context,
                            bitmap = bmp
                        )
                    } else null
                }.getOrNull() ?: pickedUri.toString()
                withContext(Dispatchers.Main) {
                    fotoBuktiTrcUri = persisted
                    com.example.util.ImageUtils.lastSelectedTrcProofPhotoUri = persisted
                    Toast.makeText(
                        context,
                        "Foto Bukti Tindak Lanjut TRC berhasil dilampirkan untuk PDF Halaman 2.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    fun buildCurrentLaporan(): LaporanHarian {
        // Ambil namaOperator dan idStasiun langsung dari user yang terverifikasi di token/sesi (bukan dari state input UI)
        val verifiedUser = session.authenticateToken()
        val safeCuaca = cuacaSaatKejadian.ifBlank { "Data cuaca tidak tersedia" }
        return LaporanHarian(
            id = savedId,
            tanggalLaporan = tanggalLaporan,
            jenisBencana = jenisBencana,
            tanggalKejadian = tanggalKejadian,
            waktuKejadian = waktuKejadian,
            kedalaman = kedalaman,
            lokasi = lokasi,
            koordinat = koordinat,
            cakupanDampak = cakupanDampak,
            kondisiCuaca = safeCuaca,
            cuacaSaatKejadian = safeCuaca,
            upayaDilakukan = upayaDilakukan,
            kondisiMutakhir = kondisiMutakhir,
            korbanLuka = korbanLuka,
            korbanMeninggal = korbanMeninggal,
            kerusakan = kerusakan,
            penyebab = penyebab,
            sumberInformasi = sumberInformasi,
            tanggalSurat = tanggalSurat,
            tanggalTerima = tanggalTerima,
            operatorName = verifiedUser.name,
            stationId = verifiedUser.stationId,
            fotoBuktiTrcUri = fotoBuktiTrcUri,
            catatanTindakLanjutTrc = catatanTindakLanjutTrc,
            referensiCapBmkg = referensiCapBmkg,
            ringkasanAnomali30Hari = ringkasanAnomali30Hari,
            ringkasanTmaSungai = ringkasanTmaSungai,
            referensiGempaBmkg = referensiGempaBmkg,
            statusKalibrasiData = statusKalibrasiData,
            waktuSinkronDataResmi = waktuSinkronDataResmi
        ).also {
            it.fotoDokumentasiUri = attachedCitizenReport?.photoUrl.orEmpty()
        }
    }

    fun savePdfToDevice() {
        val currentLaporan = buildCurrentLaporan()
        val currentLogs = logsList.toList()
        val currentLogistik = logistikList.toList()
        val cleanDate = tanggalKejadian
            .replace("/", "-")
            .replace(" ", "_")
            .ifBlank { SimpleDateFormat("dd-MM-yyyy", Locale.getDefault()).format(Date()) }
        val defaultFileName = "Laporan_BPBD_$cleanDate.pdf"

        scope.launch {
            try {
                val pdfBytes = PdfGenerator.generateLaporanPdfBytes(
                    context = context,
                    laporan = currentLaporan,
                    listLog = currentLogs,
                    listLogistik = currentLogistik
                )
                pendingPdfBytesToSave = pdfBytes
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_TITLE, defaultFileName)
                }
                savePdfLauncher.launch(intent)
            } catch (_: Exception) {
                Toast.makeText(context, "Gagal menyimpan laporan", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val commonDisasterTypes = listOf(
        "Gempa Bumi Tektonik",
        "Banjir Luapan Sungai",
        "Gelombang Pasang / Rob",
        "Cuaca Ekstrem / Badai",
        "Tanah Longsor",
        "Kebakaran Hutan & Lahan"
    )

    val weatherOptions = listOf("Cerah", "Cerah Berawan", "Berawan", "Hujan Ringan", "Hujan Lebat", "Angin Kencang")
    val adaptiveInsets = rememberAdaptiveSystemBarInsets()

    com.example.ui.theme.MyApplicationTheme(darkTheme = false) {
        val formBaseScheme = MaterialTheme.colorScheme
        MaterialTheme(
            colorScheme = formBaseScheme.copy(
                background = Color(0xFFF5F7FA),
                surface = Color.White,
                onBackground = Color(0xFF0F172A),
                onSurface = Color(0xFF0F172A),
                onSurfaceVariant = Color(0xFF334155),
                outline = Color(0xFF94A3B8),
                outlineVariant = Color(0xFFCBD5E1)
            )
        ) {
    if (showMonthlyArchiveDialog) {
        MonthlyDailyReportArchiveDialog(
            onDismiss = { showMonthlyArchiveDialog = false }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier
            .fillMaxSize()
            .testTag("form_laporan_harian_screen"),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(top = adaptiveInsets.topBarInset),
                title = {
                    Text(
                        text = "Form Laporan Harian",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("btn_close_form")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup",
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showMonthlyArchiveDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_form_harian_monthly_archive")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderCopy,
                            contentDescription = "Folder Arsip Bulanan & Cetak Audit",
                            tint = Color.White
                        )
                    }
                    ContextualSopInfoButton(
                        moduleKey = com.example.model.SopModuleKey.LAPORAN_HARIAN,
                        iconTint = Color.White,
                        buttonSize = 40.dp,
                        iconSize = 22.dp
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF1976D2)
                )
            )
        },
        bottomBar = {
            if (activeWorkspaceMode == 0) {
                // Tombol Navigasi Bawah dengan Safe Area Adaptif agar tidak tertutup navigation bar / area gestur HP
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    shadowElevation = 8.dp
                ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = adaptiveInsets.effectiveBottomInset)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentStep > 0) {
                        OutlinedButton(
                            onClick = { currentStep -= 1 },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .padding(end = 8.dp)
                                .testTag("btnSebelumnya"),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Kembali",
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f).padding(end = 8.dp))
                    }

                    Button(
                        onClick = {
                            val isKondusif = jenisBencana.contains("Kondusif", ignoreCase = true) ||
                                jenisBencana.contains("Tidak Ada", ignoreCase = true)
                            val coordValidation = com.example.util.CoordinateValidator.validateKoordinatString(
                                koordinat = koordinat,
                                allowKondusifDash = isKondusif
                            )
                            if (coordValidation.isFailure) {
                                val errMsg = coordValidation.exceptionOrNull()?.message
                                    ?: com.example.util.CoordinateValidator.ERROR_INVALID_RANGE
                                Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
                                currentStep = 0
                                return@Button
                            }

                            if (currentStep < 3) {
                                currentStep += 1
                            } else {
                                // Jika lolos validasi koordinat, simpan ke Room Database (atau ke Sandbox saat Mode Latihan)
                                // BENAR: Ambil namaOperator & idStasiun dari user yang terverifikasi di token sesi (bukan dari UI state)
                                isSaving = true
                                scope.launch(Dispatchers.IO) {
                                    val verifiedUser = session.authenticateToken()
                                    val namaOperator = verifiedUser.name
                                    val idStasiun = verifiedUser.stationId
                                    val safeCuaca = cuacaSaatKejadian.ifBlank { "Data cuaca tidak tersedia" }
                                    val newLaporan = LaporanHarian(
                                        tanggalLaporan = tanggalLaporan,
                                        jenisBencana = jenisBencana,
                                        tanggalKejadian = tanggalKejadian,
                                        waktuKejadian = waktuKejadian,
                                        kedalaman = kedalaman,
                                        lokasi = lokasi,
                                        koordinat = koordinat,
                                        cakupanDampak = cakupanDampak,
                                        kondisiCuaca = safeCuaca,
                                        cuacaSaatKejadian = safeCuaca,
                                        upayaDilakukan = upayaDilakukan,
                                        kondisiMutakhir = kondisiMutakhir,
                                        korbanLuka = korbanLuka,
                                        korbanMeninggal = korbanMeninggal,
                                        kerusakan = kerusakan,
                                        penyebab = penyebab,
                                        sumberInformasi = sumberInformasi,
                                        tanggalSurat = tanggalSurat,
                                        tanggalTerima = tanggalTerima,
                                        operatorName = namaOperator,
                                        stationId = idStasiun,
                                        fotoBuktiTrcUri = fotoBuktiTrcUri,
                                        catatanTindakLanjutTrc = catatanTindakLanjutTrc,
                                        referensiCapBmkg = referensiCapBmkg,
                                        ringkasanAnomali30Hari = ringkasanAnomali30Hari,
                                        ringkasanTmaSungai = ringkasanTmaSungai,
                                        referensiGempaBmkg = referensiGempaBmkg,
                                        statusKalibrasiData = statusKalibrasiData,
                                        waktuSinkronDataResmi = waktuSinkronDataResmi
                                    ).also {
                                        it.fotoDokumentasiUri = attachedCitizenReport?.photoUrl.orEmpty()
                                    }
                                    val insertedLaporanId = if (com.example.training.SandboxTrainingManager.isSandboxModeActive()) {
                                        com.example.training.SandboxTrainingManager.recordSandboxDailyReportSaved(newLaporan)
                                    } else {
                                        val id = database.laporanHarianDao().insertLaporan(newLaporan).toInt()
                                        // Insert associated communication logs with verified operator identity
                                        val logEntities = logsList.map {
                                            it.copy(
                                                id = 0,
                                                laporanId = id,
                                                operatorName = namaOperator
                                            )
                                        }
                                        if (logEntities.isNotEmpty()) {
                                            database.laporanHarianDao().insertLogKomunikasiList(logEntities)
                                        }

                                        // Insert associated logistics distribution items
                                        val logistikEntities = logistikList.map {
                                            it.copy(id = 0, laporanId = id)
                                        }
                                        if (logistikEntities.isNotEmpty()) {
                                            database.laporanHarianDao().insertLogistikList(logistikEntities)
                                        }
                                        id
                                    }

                                    // Otomatis ajukan TTE 4 Kolom Pejabat sekaligus saat laporan harian disimpan oleh Operator Pusdalops atau Sesi Admin Audit (jika bukan mode latihan)
                                    var tteAutoSubmitSucceeded = false
                                    if (!com.example.training.SandboxTrainingManager.isSandboxModeActive() && canRequestTte) {
                                        runCatching {
                                            val autoSpec = PdfGenerator.buildLaporanTteDraftSpec(
                                                context = context,
                                                laporan = newLaporan.copy(id = insertedLaporanId),
                                                listLog = logsList.toList(),
                                                listLogistik = logistikList.toList(),
                                                explicitDistrict = selectedKecamatanSummary
                                            )
                                            com.example.ui.components.autoSubmitTteSpecIfNeeded(context, autoSpec)
                                        }.getOrNull()?.onSuccess {
                                            tteAutoSubmitSucceeded = true
                                        }
                                    }

                                    // Jika berasal dari draf Jarvis Standby: ubah status ke PENDING_RELAY dan sinkronkan memakai WithVersion (appVersionCode >= 37)
                                    if (!com.example.training.SandboxTrainingManager.isSandboxModeActive() && initialJarvisPrefill != null) {
                                        runCatching {
                                            com.example.service.JarvisStandbyManager.markPendingRelayAndSyncWithVersion(
                                                context = context,
                                                database = database,
                                                draftId = initialJarvisPrefill.draftId,
                                                laporan = newLaporan.copy(id = insertedLaporanId),
                                                selectedDistrictsSummary = selectedKecamatanSummary,
                                                tteAutoSubmitSucceeded = tteAutoSubmitSucceeded
                                            )
                                        }
                                    }

                                    withContext(Dispatchers.Main) {
                                        isSaving = false
                                        savedId = insertedLaporanId
                                        saveSuccessDialog = true
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .padding(start = 8.dp)
                            .testTag("btnSelanjutnya"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (currentStep == 3 && !isSandboxModeActive) Color(0xFF15803D) else Color(0xFFFF9800)
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (currentStep == 3) {
                                when {
                                    isSandboxModeActive -> "Simpan (Latihan)"
                                    canRequestTte -> "Simpan & Ajukan TTE"
                                    else -> "Simpan Laporan"
                                }
                            } else {
                                "Selanjutnya"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = if (currentStep == 3) Icons.Default.Save else Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .background(Color(0xFFF5F5F5))
        ) {
            SandboxTrainingCompactNoticeBanner(
                screenContextLabel = "Form Laporan Harian",
                onInjectDrillClick = {
                    com.example.training.SandboxTrainingManager.injectSimulatedCitizenReport(
                        context = context,
                        triggerRealtimeAlertBanner = false
                    )
                    Toast.makeText(
                        context,
                        "Laporan simulasi baru ditambahkan! Klik tombol 'DARI WARGA' untuk menarik data.",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )

            // Mode Switcher Terpadu: Hanya tampil untuk Tier 1, Tier 2, dan Tier 3 khusus Operator Pusdalops
            // Disembunyikan total untuk Tier 3 lainnya (Piket/Jaga, Logistik, TRC, Posko, DaLA)
            if (canAccessOfficialReleaseTab) {
                Surface(
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("form_laporan_mode_switcher")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isDailySelected = activeWorkspaceMode == 0
                        val isReleaseSelected = activeWorkspaceMode == 1

                        Surface(
                            onClick = { activeWorkspaceMode = 0 },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isDailySelected) Color(0xFF1976D2) else Color(0xFFF1F5F9),
                            border = BorderStroke(
                                1.dp,
                                if (isDailySelected) Color(0xFF1565C0) else Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("tab_mode_laporan_harian")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Laporan Harian",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDailySelected) Color.White else Color(0xFF334155),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            onClick = { activeWorkspaceMode = 1 },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isReleaseSelected) Color(0xFF1E40AF) else Color(0xFFF1F5F9),
                            border = BorderStroke(
                                1.dp,
                                if (isReleaseSelected) Color(0xFF1D4ED8) else Color(0xFFCBD5E1)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("tab_mode_rilis_pimpinan")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Rilis & Laporan Pimpinan",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isReleaseSelected) Color.White else Color(0xFF334155),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (activeWorkspaceMode == 1 && canAccessOfficialReleaseTab) {
                // Mode 2: Form Kop Resmi BPBD (Rilis Resmi & Laporan Berjenjang Pimpinan) — 100% Data Nyata
                val resolvedDistrict = remember(primarySelectedKecamatan, currentDistrict) {
                    MukomukoDistricts.list.firstOrNull {
                        it.name.equals(primarySelectedKecamatan.trim(), ignoreCase = true)
                    } ?: currentDistrict
                }
                val resolvedCapSync = remember(capSyncResult) {
                    capSyncResult ?: runCatching {
                        com.example.data.api.BmkgNowcastingCapService.getCachedResult(context)
                    }.getOrNull()
                }
                val resolvedHydroSnapshot = remember(hydroAnomalySnapshot, resolvedDistrict) {
                    hydroAnomalySnapshot ?: runCatching {
                        com.example.data.api.HydrometeorologyAnomalyService.getCachedSnapshot(context, resolvedDistrict)
                    }.getOrNull()
                }
                val resolvedTmaObservations = remember(tmaObservations) {
                    if (tmaObservations.isNotEmpty()) {
                        tmaObservations
                    } else {
                        runCatching {
                            com.example.data.repository.TmaMonitoringRepository.getObservations(context)
                        }.getOrDefault(emptyList())
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OfficialBpbdReleaseAccessCard(
                        currentDistrict = resolvedDistrict,
                        capSyncResult = resolvedCapSync,
                        hydroAnomalySnapshot = resolvedHydroSnapshot,
                        tmaObservations = resolvedTmaObservations,
                        latestEarthquake = latestEarthquake,
                        onRequestOfficerLogin = {},
                        onOpenEOfficeWorkspace = onOpenEOfficeWorkspace
                    )

                    Spacer(modifier = Modifier.height(adaptiveInsets.effectiveBottomInset + 16.dp))
                }
            } else {
                // Mode 1: Tab Menu TabLayout Form Laporan Harian (4 Tahap)
                ScrollableTabRow(
                    selectedTabIndex = currentStep,
                    containerColor = Color.White,
                    contentColor = Color(0xFFFF9800),
                    edgePadding = 12.dp,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            Modifier.tabIndicatorOffset(tabPositions[currentStep]),
                            color = Color(0xFFFF9800),
                            height = 3.dp
                        )
                    }
                ) {
                    stepTitles.forEachIndexed { index, title ->
                        Tab(
                            selected = currentStep == index,
                            onClick = { currentStep = index },
                            text = {
                                Text(
                                    text = title,
                                    fontSize = 12.sp,
                                    fontWeight = if (currentStep == index) FontWeight.Bold else FontWeight.Medium,
                                    color = if (currentStep == index) Color(0xFFFF9800) else Color(0xFF757575),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }

                if (initialJarvisPrefill != null) {
                    Surface(
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("banner_jarvis_prefill_verification")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Draf Jarvis Standby: ${initialJarvisPrefill.draftTitle}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E)
                            )
                            if (initialJarvisPrefill.uncertainFields.isNotEmpty()) {
                                Text(
                                    text = "Field perlu verifikasi: ${initialJarvisPrefill.uncertainFields.joinToString(", ")}",
                                    fontSize = 11.sp,
                                    color = Color(0xFFB45309)
                                )
                            }
                            if (initialJarvisPrefill.warnings.isNotEmpty()) {
                                Text(
                                    text = "Peringatan: ${initialJarvisPrefill.warnings.joinToString(" • ")}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF9A3412)
                                )
                            }
                        }
                    }
                }

                // Body Form Container
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                ) {
                when (currentStep) {
                    0 -> Step1DataKejadian(
                        officerName = "${operatorName.ifBlank { "HITATUN ARAZAK" }} (NIP. ${operatorNip.ifBlank { "197401282006041006" }})",
                        unreadCitizenCount = unreadCitizenCount,
                        attachedCitizenReport = attachedCitizenReport,
                        sameDayInstitutionalDocs = sameDayInstitutionalDocs,
                        onRefreshSameDayInstitutionalDocs = {
                            scope.launch {
                                sameDayInstitutionalDocs = InstitutionalDailyReportAttachmentHelper
                                    .loadSameDayInstitutionalSuratForDate(context, tanggalLaporan)
                            }
                        },
                        onClearAttachedCitizenReport = {
                            if (attachedCitizenReport?.proofPhotoUrl == fotoBuktiTrcUri) {
                                fotoBuktiTrcUri = ""
                                com.example.util.ImageUtils.lastSelectedTrcProofPhotoUri = null
                            }
                            attachedCitizenReport = null
                            com.example.util.ImageUtils.lastSelectedCitizenReportPhotoUri = null
                        },
                        onOpenDariWargaModal = {
                            showDariWargaModalSheet = true
                            scope.launch {
                                isLoadingCitizenReports = true
                                incomingCitizenReports = CitizenIncomingReportsProvider.loadIncomingCitizenReports(
                                    context = context,
                                    database = database
                                )
                                isLoadingCitizenReports = false
                            }
                        },
                        onTarikLaporanKemarin = {
                            scope.launch(Dispatchers.IO) {
                                val laporanKemarin = if (com.example.training.SandboxTrainingManager.isSandboxModeActive()) {
                                    com.example.training.SandboxTrainingManager.sandboxDailyReports.value.firstOrNull()
                                } else {
                                    database.laporanHarianDao().getLaporanTerakhir()
                                }
                                withContext(Dispatchers.Main) {
                                    if (laporanKemarin != null) {
                                        jenisBencana = laporanKemarin.jenisBencana.ifBlank { jenisBencana }
                                        tanggalKejadian = laporanKemarin.tanggalKejadian.ifBlank { tanggalKejadian }
                                        waktuKejadian = laporanKemarin.waktuKejadian.ifBlank { waktuKejadian }
                                        kedalaman = laporanKemarin.kedalaman.ifBlank { kedalaman }
                                        lokasi = laporanKemarin.lokasiBencana.ifBlank { lokasi }
                                        koordinat = laporanKemarin.koordinat.ifBlank { koordinat }
                                        cakupanDampak = laporanKemarin.cakupanDampak.ifBlank { cakupanDampak }
                                        upayaDilakukan = laporanKemarin.upayaDilakukan.ifBlank { upayaDilakukan }
                                        kondisiMutakhir = laporanKemarin.kondisiMutakhir.ifBlank { kondisiMutakhir }
                                        kerusakan = laporanKemarin.kerusakan.ifBlank { kerusakan }
                                        penyebab = laporanKemarin.penyebab.ifBlank { penyebab }
                                        sumberInformasi = laporanKemarin.sumberInformasi.ifBlank { sumberInformasi }
                                        if (laporanKemarin.fotoBuktiTrcUri.isNotBlank()) {
                                            fotoBuktiTrcUri = laporanKemarin.fotoBuktiTrcUri
                                            com.example.util.ImageUtils.lastSelectedTrcProofPhotoUri = laporanKemarin.fotoBuktiTrcUri
                                        }
                                        if (laporanKemarin.catatanTindakLanjutTrc.isNotBlank()) {
                                            catatanTindakLanjutTrc = laporanKemarin.catatanTindakLanjutTrc
                                        }
                                        if (laporanKemarin.referensiCapBmkg.isNotBlank()) {
                                            referensiCapBmkg = laporanKemarin.referensiCapBmkg
                                            hasUserEditedTelemetry = true
                                        }
                                        if (laporanKemarin.ringkasanAnomali30Hari.isNotBlank()) {
                                            ringkasanAnomali30Hari = laporanKemarin.ringkasanAnomali30Hari
                                            hasUserEditedTelemetry = true
                                        }
                                        if (laporanKemarin.ringkasanTmaSungai.isNotBlank()) {
                                            ringkasanTmaSungai = laporanKemarin.ringkasanTmaSungai
                                            hasUserEditedTelemetry = true
                                        }
                                        if (laporanKemarin.referensiGempaBmkg.isNotBlank()) {
                                            referensiGempaBmkg = laporanKemarin.referensiGempaBmkg
                                            hasUserEditedTelemetry = true
                                        }
                                        if (laporanKemarin.statusKalibrasiData.isNotBlank()) {
                                            statusKalibrasiData = laporanKemarin.statusKalibrasiData
                                        }
                                        if (laporanKemarin.waktuSinkronDataResmi.isNotBlank()) {
                                            waktuSinkronDataResmi = laporanKemarin.waktuSinkronDataResmi
                                        }
                                        val matchedDists = MukomukoDistricts
                                            .extractMatchingDistricts(laporanKemarin.lokasiBencana)
                                            .map { it.name }
                                        if (matchedDists.isNotEmpty()) {
                                            selectedKecamatans = matchedDists
                                            lastAutoLokasi = laporanKemarin.lokasiBencana.ifBlank { lokasi }
                                            lastAutoKoordinat = laporanKemarin.koordinat.ifBlank { koordinat }
                                        }
                                        Toast.makeText(
                                            context,
                                            "Data kejadian sebelumnya berhasil dimuat.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Belum ada data laporan sebelumnya.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        },
                        tanggalLaporan = tanggalLaporan,
                        onTanggalLaporanChange = { tanggalLaporan = it },
                        isKondusifMode = isKondusifMode,
                        onToggleKondusifMode = { enableKondusif ->
                            if (enableKondusif) {
                                if (!jenisBencana.contains("Kondusif", ignoreCase = true) &&
                                    !jenisBencana.contains("Tidak Ada", ignoreCase = true) &&
                                    jenisBencana.isNotBlank()
                                ) {
                                    lastNonKondusifDisasterType = jenisBencana
                                }
                                jenisBencana = "Tidak Ada Bencana (Kondusif)"
                                selectedKecamatans = listOf("Kota Mukomuko")
                                tanggalKejadian = "-"
                                waktuKejadian = "-"
                                val autoKondusifLokasi = "Kab. Mukomuko (Kec. Kota Mukomuko)"
                                lokasi = autoKondusifLokasi
                                lastAutoLokasi = autoKondusifLokasi
                                koordinat = "-"
                                lastAutoKoordinat = "-"
                                kedalaman = "-"
                                cakupanDampak = "Seluruh 15 Kecamatan Kabupaten Mukomuko dalam keadaan aman dan terkendali"
                                korbanMeninggal = 0
                                korbanLuka = 0
                                upayaDilakukan = "Pusdalops-PB BPBD Mukomuko melaksanakan pemantauan rutin cuaca, piket siaga 24 jam, dan komunikasi radio VHF seluruh kecamatan"
                                kondisiMutakhir = "Situasi wilayah Kabupaten Mukomuko terpantau aman, kondusif, dan terkendali"
                                kerusakan = "Nihil kerusakan fasilitas maupun infrastruktur"
                                penyebab = "-"
                                sumberInformasi = "Pantauan Pusdalops-PB BPBD Mukomuko & Stasiun BMKG"
                                statusKalibrasiData = OfficialDailyTelemetryFormatter.CALIBRATION_STATUS_OPTIONS.last()
                                Toast.makeText(context, "Mode Kondusif (Nihil Kejadian) Aktif", Toast.LENGTH_SHORT).show()
                            } else {
                                jenisBencana = lastNonKondusifDisasterType.ifBlank { "Banjir Luapan Sungai" }
                                tanggalKejadian = todayFormatted
                                waktuKejadian = timeFormatted
                                val dist = MukomukoDistricts.list.firstOrNull {
                                    it.name.equals(primarySelectedKecamatan, ignoreCase = true)
                                } ?: MukomukoDistricts.list.first()
                                val autoLokasi = formatSelectedDistrictsLokasi(selectedKecamatans, kondusifMode = false)
                                val autoCoord = "${dist.latitude}, ${dist.longitude}"
                                lokasi = autoLokasi
                                lastAutoLokasi = autoLokasi
                                koordinat = autoCoord
                                lastAutoKoordinat = autoCoord
                                kedalaman = ""
                                cakupanDampak = ""
                                upayaDilakukan = ""
                                kondisiMutakhir = ""
                                kerusakan = ""
                                penyebab = ""
                                sumberInformasi = ""
                                statusKalibrasiData = buildOfficialTelemetryBundleFor(primarySelectedKecamatan).statusKalibrasiDefault
                                Toast.makeText(context, "Mode Kejadian Bencana Aktif", Toast.LENGTH_SHORT).show()
                            }
                        },
                        jenisBencana = jenisBencana,
                        onJenisBencanaChange = { selectedType ->
                            val wasKondusif = isKondusifMode
                            jenisBencana = selectedType
                            if (!selectedType.contains("Kondusif", ignoreCase = true) &&
                                !selectedType.contains("Tidak Ada", ignoreCase = true)
                            ) {
                                lastNonKondusifDisasterType = selectedType
                                if (wasKondusif) {
                                    tanggalKejadian = todayFormatted
                                    waktuKejadian = timeFormatted
                                    val dist = MukomukoDistricts.list.firstOrNull {
                                        it.name.equals(primarySelectedKecamatan, ignoreCase = true)
                                    } ?: MukomukoDistricts.list.first()
                                    val autoLokasi = formatSelectedDistrictsLokasi(selectedKecamatans, kondusifMode = false)
                                    val autoCoord = "${dist.latitude}, ${dist.longitude}"
                                    koordinat = autoCoord
                                    lastAutoKoordinat = autoCoord
                                    lokasi = autoLokasi
                                    lastAutoLokasi = autoLokasi
                                    kedalaman = ""
                                    cakupanDampak = ""
                                    upayaDilakukan = ""
                                    kondisiMutakhir = ""
                                    kerusakan = ""
                                    penyebab = ""
                                    sumberInformasi = ""
                                    statusKalibrasiData = buildOfficialTelemetryBundleFor(primarySelectedKecamatan).statusKalibrasiDefault
                                } else {
                                    if (tanggalKejadian == "-") tanggalKejadian = todayFormatted
                                    if (waktuKejadian == "-") waktuKejadian = timeFormatted
                                    if (koordinat == "-") {
                                        val dist = MukomukoDistricts.list.firstOrNull {
                                            it.name.equals(primarySelectedKecamatan, ignoreCase = true)
                                        } ?: MukomukoDistricts.list.first()
                                        val autoLokasi = formatSelectedDistrictsLokasi(selectedKecamatans, kondusifMode = false)
                                        val autoCoord = "${dist.latitude}, ${dist.longitude}"
                                        koordinat = autoCoord
                                        lastAutoKoordinat = autoCoord
                                        lokasi = autoLokasi
                                        lastAutoLokasi = autoLokasi
                                    }
                                    if (kedalaman == "-") kedalaman = ""
                                }
                            }
                        },
                        commonDisasterTypes = commonDisasterTypes,
                        tanggalKejadian = tanggalKejadian,
                        onTanggalKejadianChange = { tanggalKejadian = it },
                        waktuKejadian = waktuKejadian,
                        onWaktuKejadianChange = { waktuKejadian = it },
                        kedalaman = kedalaman,
                        onKedalamanChange = { kedalaman = it },
                        selectedKecamatans = selectedKecamatans,
                        onToggleKecamatan = { kec ->
                            val matchedDist = MukomukoDistricts.list.firstOrNull {
                                it.name.equals(kec.trim(), ignoreCase = true)
                            }
                            if (matchedDist != null) {
                                val isAlreadySelected = selectedKecamatans.any {
                                    it.equals(matchedDist.name, ignoreCase = true)
                                }
                                val updatedSelection = if (isAlreadySelected) {
                                    if (selectedKecamatans.size > 1) {
                                        selectedKecamatans.filterNot {
                                            it.equals(matchedDist.name, ignoreCase = true)
                                        }
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Minimal 1 kecamatan harus dipilih.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        selectedKecamatans
                                    }
                                } else {
                                    selectedKecamatans + matchedDist.name
                                }
                                if (updatedSelection != selectedKecamatans) {
                                    selectedKecamatans = updatedSelection
                                    val newAutoLokasi = formatSelectedDistrictsLokasi(
                                        districtNames = updatedSelection,
                                        kondusifMode = isKondusifMode
                                    )
                                    val existingInLokasi = MukomukoDistricts.extractMatchingDistricts(lokasi)
                                        .any { it.id == matchedDist.id }
                                    if (lokasi == lastAutoLokasi || lokasi.isBlank()) {
                                        lokasi = newAutoLokasi
                                        lastAutoLokasi = newAutoLokasi
                                    } else if (!isAlreadySelected && !existingInLokasi) {
                                        lokasi = "${lokasi.trimEnd(',', ' ')}, ${matchedDist.name}"
                                        lastAutoLokasi = lokasi
                                    } else {
                                        lastAutoLokasi = newAutoLokasi
                                    }
                                    if (!isKondusifMode) {
                                        val primaryDist = updatedSelection.firstNotNullOfOrNull { name ->
                                            MukomukoDistricts.list.firstOrNull {
                                                it.name.equals(name, ignoreCase = true)
                                            }
                                        } ?: matchedDist
                                        val newAutoCoord = "${primaryDist.latitude}, ${primaryDist.longitude}"
                                        if (koordinat.isBlank() || koordinat == "-" || koordinat == lastAutoKoordinat) {
                                            koordinat = newAutoCoord
                                            lastAutoKoordinat = newAutoCoord
                                        }
                                    }
                                }
                            }
                        },
                        lokasi = lokasi,
                        onLokasiChange = { lokasi = it },
                        koordinat = koordinat,
                        onKoordinatChange = { koordinat = it },
                        cuacaSaatKejadian = cuacaSaatKejadian,
                        cakupanDampak = cakupanDampak,
                        onCakupanDampakChange = { cakupanDampak = it },
                        upayaDilakukan = upayaDilakukan,
                        onUpayaDilakukanChange = { upayaDilakukan = it },
                        kondisiMutakhir = kondisiMutakhir,
                        onKondisiMutakhirChange = { kondisiMutakhir = it },
                        kerusakan = kerusakan,
                        onKerusakanChange = { kerusakan = it },
                        penyebab = penyebab,
                        onPenyebabChange = { penyebab = it },
                        sumberInformasi = sumberInformasi,
                        onSumberInformasiChange = { sumberInformasi = it }
                    )
                    1 -> Step2DampakDanKorban(
                        cakupanDampak = cakupanDampak,
                        onCakupanDampakChange = { cakupanDampak = it },
                        korbanMeninggal = korbanMeninggal,
                        onKorbanMeninggalChange = { korbanMeninggal = it },
                        korbanLuka = korbanLuka,
                        onKorbanLukaChange = { korbanLuka = it },
                        kerusakan = kerusakan,
                        onKerusakanChange = { kerusakan = it },
                        penyebab = penyebab,
                        onPenyebabChange = { penyebab = it }
                    )
                    2 -> Step3UpayaDanKondisi(
                        upayaDilakukan = upayaDilakukan,
                        onUpayaDilakukanChange = { upayaDilakukan = it },
                        kondisiMutakhir = kondisiMutakhir,
                        onKondisiMutakhirChange = { kondisiMutakhir = it },
                        sumberInformasi = sumberInformasi,
                        onSumberInformasiChange = { sumberInformasi = it },
                        referensiCapBmkg = referensiCapBmkg,
                        onReferensiCapBmkgChange = {
                            referensiCapBmkg = it
                            hasUserEditedTelemetry = true
                        },
                        ringkasanAnomali30Hari = ringkasanAnomali30Hari,
                        onRingkasanAnomali30HariChange = {
                            ringkasanAnomali30Hari = it
                            hasUserEditedTelemetry = true
                        },
                        ringkasanTmaSungai = ringkasanTmaSungai,
                        onRingkasanTmaSungaiChange = {
                            ringkasanTmaSungai = it
                            hasUserEditedTelemetry = true
                        },
                        referensiGempaBmkg = referensiGempaBmkg,
                        onReferensiGempaBmkgChange = {
                            referensiGempaBmkg = it
                            hasUserEditedTelemetry = true
                        },
                        statusKalibrasiData = statusKalibrasiData,
                        onStatusKalibrasiDataChange = {
                            statusKalibrasiData = it
                            hasUserEditedTelemetry = true
                        },
                        waktuSinkronDataResmi = waktuSinkronDataResmi,
                        onPullLiveOfficialTelemetry = {
                            val freshBundle = buildOfficialTelemetryBundleFor(primarySelectedKecamatan)
                            referensiCapBmkg = freshBundle.referensiCapBmkg
                            ringkasanAnomali30Hari = freshBundle.ringkasanAnomali30Hari
                            ringkasanTmaSungai = freshBundle.ringkasanTmaSungai
                            referensiGempaBmkg = freshBundle.referensiGempaBmkg
                            statusKalibrasiData = freshBundle.statusKalibrasiDefault
                            waktuSinkronDataResmi = freshBundle.waktuSinkronDataResmi
                            hasUserEditedTelemetry = false
                            Toast.makeText(
                                context,
                                "Data resmi CAP BMKG, Anomali 30 Hari, TMA & Gempa Lokal Mukomuko diperbarui.",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        fotoBuktiTrcUri = fotoBuktiTrcUri,
                        onPickTrcProofPhoto = {
                            pickTrcProofPhotoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onClearTrcProofPhoto = {
                            fotoBuktiTrcUri = ""
                            com.example.util.ImageUtils.lastSelectedTrcProofPhotoUri = null
                        },
                        catatanTindakLanjutTrc = catatanTindakLanjutTrc,
                        onCatatanTindakLanjutTrcChange = { catatanTindakLanjutTrc = it },
                        crossModuleSnapshot = crossModuleSnapshot,
                        onMergeCrossModuleIntoReport = {
                            upayaDilakukan = CrossModuleOpsFormatter.mergeIntoUpayaDilakukan(
                                upayaDilakukan,
                                crossModuleSnapshot
                            )
                            Toast.makeText(
                                context,
                                "Sajian lintas modul diperbarui (BTT & DSP dikecualikan).",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                    3 -> Step4AdministrasiDanKomunikasi(
                        tanggalSurat = tanggalSurat,
                        onTanggalSuratChange = { tanggalSurat = it },
                        tanggalTerima = tanggalTerima,
                        onTanggalTerimaChange = { tanggalTerima = it },
                        operatorName = operatorName,
                        onOperatorNameChange = { operatorName = it },
                        stationId = stationId,
                        onStationIdChange = { stationId = it },
                        logsList = logsList,
                        onAddLogClick = { isAddingLogDialog = true },
                        onDeleteLog = { logsList.remove(it) },
                        logistikList = logistikList,
                        onAddLogistik = { logistikList.add(it) },
                        onDeleteLogistik = { logistikList.remove(it) },
                        onCetakPdfClick = {
                            val currentLaporan = buildCurrentLaporan()
                            if (canRequestTte) {
                                val spec = PdfGenerator.buildLaporanTteDraftSpec(
                                    context = context,
                                    laporan = currentLaporan,
                                    listLog = logsList.toList(),
                                    listLogistik = logistikList.toList(),
                                    explicitDistrict = selectedKecamatanSummary
                                )
                                scope.launch(Dispatchers.IO) {
                                    com.example.ui.components.autoSubmitTteSpecIfNeeded(context, spec)
                                }
                            }
                            PdfGenerator.cetakLaporanKePdf(
                                context = context,
                                laporan = currentLaporan,
                                listLog = logsList.toList(),
                                listLogistik = logistikList.toList()
                            )
                        },
                        onSimpanPdfClick = {
                            if (canRequestTte) {
                                val currentLaporan = buildCurrentLaporan()
                                val spec = PdfGenerator.buildLaporanTteDraftSpec(
                                    context = context,
                                    laporan = currentLaporan,
                                    listLog = logsList.toList(),
                                    listLogistik = logistikList.toList(),
                                    explicitDistrict = selectedKecamatanSummary
                                )
                                scope.launch(Dispatchers.IO) {
                                    com.example.ui.components.autoSubmitTteSpecIfNeeded(context, spec)
                                }
                            }
                            savePdfToDevice()
                        },
                        canRequestTte = canRequestTte,
                        laporanTteSpec = PdfGenerator.buildLaporanTteDraftSpec(
                            context = context,
                            laporan = buildCurrentLaporan(),
                            listLog = logsList.toList(),
                            listLogistik = logistikList.toList(),
                            explicitDistrict = selectedKecamatanSummary
                        ),
                        tanggalLaporan = tanggalLaporan,
                        sameDayInstitutionalDocs = sameDayInstitutionalDocs,
                        onRefreshSameDayInstitutionalDocs = {
                            scope.launch {
                                sameDayInstitutionalDocs = InstitutionalDailyReportAttachmentHelper
                                    .loadSameDayInstitutionalSuratForDate(context, tanggalLaporan)
                            }
                        },
                        fieldDocReportId = com.example.data.fielddoc.FieldDocPdfAppendixHelper
                            .resolveReportKey(savedId, tanggalLaporan),
                        fieldDocIncidentId = jenisBencana.ifBlank { selectedKecamatanSummary }.ifBlank { "INCIDENT_AKTIF" },
                        officerNip = operatorNip,
                        officerRole = activeOfficerRole
                    )
                }
                }
            }
        }
    }

    // Modal Tambah Log Komunikasi
    if (isAddingLogDialog) {
        DialogTambahLogKomunikasi(
            onDismiss = { isAddingLogDialog = false },
            onAddLog = { log ->
                logsList.add(log)
                isAddingLogDialog = false
            }
        )
    }

    // Modal Bottom Sheet Daftar Laporan Warga Masuk ("DARI WARGA")
    if (showDariWargaModalSheet) {
        CitizenIncomingReportsModalBottomSheet(
            reports = incomingCitizenReports,
            isLoading = isLoadingCitizenReports,
            onDismiss = { showDariWargaModalSheet = false },
            onRefresh = {
                scope.launch {
                    isLoadingCitizenReports = true
                    incomingCitizenReports = CitizenIncomingReportsProvider.loadIncomingCitizenReports(
                        context = context,
                        database = database
                    )
                    isLoadingCitizenReports = false
                }
            },
            onUseReportData = { selectedItem: IncomingCitizenReportItem ->
                showDariWargaModalSheet = false
                attachedCitizenReport = selectedItem.copy(
                    isUnreadOrUnprocessed = false,
                    status = "Sudah Dipakai"
                )
                com.example.util.ImageUtils.lastSelectedCitizenReportPhotoUri = selectedItem.photoUrl
                com.example.util.ImageUtils.lastSelectedTrcProofPhotoUri = selectedItem.proofPhotoUrl
                if (!selectedItem.proofPhotoUrl.isNullOrBlank()) {
                    fotoBuktiTrcUri = selectedItem.proofPhotoUrl
                }
                if (selectedItem.trcFollowUpNotes.isNotBlank()) {
                    catatanTindakLanjutTrc = selectedItem.trcFollowUpNotes
                }

                // Autofill Kolom-kolom di "Informasi Dasar Kejadian" & Dampak
                jenisBencana = selectedItem.disasterType
                if (selectedItem.dateText.isNotBlank()) {
                    tanggalKejadian = selectedItem.dateText
                }
                if (selectedItem.timeText.isNotBlank()) {
                    waktuKejadian = selectedItem.timeText
                }
                val matchedKecamatans = MukomukoDistricts.extractMatchingDistricts(
                    "${selectedItem.district}, ${selectedItem.locationDetail}"
                ).map { it.name }
                if (matchedKecamatans.isNotEmpty()) {
                    selectedKecamatans = matchedKecamatans
                }
                val citizenFormattedLokasi = selectedItem.fullFormattedLocation()
                lokasi = citizenFormattedLokasi
                lastAutoLokasi = citizenFormattedLokasi
                if (selectedItem.coordinates.isNotBlank()) {
                    koordinat = selectedItem.coordinates
                    lastAutoKoordinat = selectedItem.coordinates
                }
                cakupanDampak = com.example.util.CakupanDampakFormatter.formatStructured(
                    lokasiKejadian = selectedItem.fullFormattedLocation(),
                    deskripsiKejadian = selectedItem.description
                )
                kondisiMutakhir = selectedItem.description
                sumberInformasi = "Laporan Warga (${selectedItem.reporterName} - ${selectedItem.reporterPhone})"
                korbanMeninggal = selectedItem.casualtiesDead
                korbanLuka = selectedItem.casualtiesInjured

                scope.launch {
                    CitizenIncomingReportsProvider.markReportAsUsedByOfficer(
                        context = context,
                        database = database,
                        report = selectedItem
                    )
                    incomingCitizenReports = CitizenIncomingReportsProvider.loadIncomingCitizenReports(
                        context = context,
                        database = database
                    )
                }

                Toast.makeText(
                    context,
                    "Data laporan warga (${selectedItem.disasterType} - ${selectedItem.reporterName}) berhasil diisi ke formulir!",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // Success Dialog
    if (saveSuccessDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                saveSuccessDialog = false
                onSavedSuccess(savedId)
                onClose()
            },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Laporan Harian Tersimpan", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Laporan harian berhasil disimpan ke Room Database lokal Pusdalops dengan ID #$savedId, beserta ${logsList.size} log komunikasi dan ${logistikList.size} item distribusi logistik.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                    )
                    val savedLaporanSpec = PdfGenerator.buildLaporanTteDraftSpec(
                        context = context,
                        laporan = buildCurrentLaporan(),
                        listLog = logsList.toList(),
                        listLogistik = logistikList.toList(),
                        explicitDistrict = selectedKecamatanSummary
                    )
                    UniversalTteActionBar(
                        spec = savedLaporanSpec,
                        darkSurface = false,
                        compact = true
                    )
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            val currentLaporan = buildCurrentLaporan()
                            PdfGenerator.cetakLaporanKePdf(
                                context = context,
                                laporan = currentLaporan,
                                listLog = logsList.toList(),
                                listLogistik = logistikList.toList()
                            )
                        }
                    ) {
                        Text("Cetak PDF", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = { savePdfToDevice() }
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Simpan PDF", fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        saveSuccessDialog = false
                        onSavedSuccess(savedId)
                        onClose()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                ) {
                    Text("OK", color = Color.White)
                }
            }
        )
    }
        }
    }
}

// ==========================================
// Sub-Komponen Form Setiap Tahapan
// ==========================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step1DataKejadian(
    officerName: String,
    unreadCitizenCount: Int,
    attachedCitizenReport: IncomingCitizenReportItem?,
    sameDayInstitutionalDocs: List<InstitutionalDailyReportAttachmentHelper.SameDayInstitutionalSurat> = emptyList(),
    onRefreshSameDayInstitutionalDocs: () -> Unit = {},
    onClearAttachedCitizenReport: () -> Unit,
    onOpenDariWargaModal: () -> Unit,
    onTarikLaporanKemarin: () -> Unit,
    tanggalLaporan: String,
    onTanggalLaporanChange: (String) -> Unit,
    isKondusifMode: Boolean,
    onToggleKondusifMode: (Boolean) -> Unit,
    jenisBencana: String,
    onJenisBencanaChange: (String) -> Unit,
    commonDisasterTypes: List<String>,
    tanggalKejadian: String,
    onTanggalKejadianChange: (String) -> Unit,
    waktuKejadian: String,
    onWaktuKejadianChange: (String) -> Unit,
    kedalaman: String,
    onKedalamanChange: (String) -> Unit,
    selectedKecamatans: List<String>,
    onToggleKecamatan: (String) -> Unit,
    lokasi: String,
    onLokasiChange: (String) -> Unit,
    koordinat: String,
    onKoordinatChange: (String) -> Unit,
    cuacaSaatKejadian: String,
    cakupanDampak: String,
    onCakupanDampakChange: (String) -> Unit,
    upayaDilakukan: String,
    onUpayaDilakukanChange: (String) -> Unit,
    kondisiMutakhir: String,
    onKondisiMutakhirChange: (String) -> Unit,
    kerusakan: String,
    onKerusakanChange: (String) -> Unit,
    penyebab: String,
    onPenyebabChange: (String) -> Unit,
    sumberInformasi: String,
    onSumberInformasiChange: (String) -> Unit
) {
    val keyboardActions = rememberFormKeyboardActions()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // KARTU 1: INFO PETUGAS & TOMBOL "DARI WARGA" DENGAN BADGE NOTIFIKASI MERAH
        DariWargaHeaderCard(
            officerName = officerName,
            unreadCitizenCount = unreadCitizenCount,
            attachedCitizenReport = attachedCitizenReport,
            onOpenDariWargaSheet = onOpenDariWargaModal,
            onUpdateKejadianKemarin = onTarikLaporanKemarin,
            onClearAttachedCitizenReport = onClearAttachedCitizenReport
        )

        if (sameDayInstitutionalDocs.isNotEmpty()) {
            SameDayInstitutionalSuratAttachmentCard(
                docs = sameDayInstitutionalDocs,
                tanggalLaporan = tanggalLaporan,
                onRefresh = onRefreshSameDayInstitutionalDocs
            )
        }

        // KARTU 2: SLIDE PENGALIH KEADAAN LAPORAN HARIAN (KEJADIAN BENCANA / KONDUSIF NIHIL)
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (isKondusifMode) Color(0xFFECFDF5) else Color(0xFFFFF7ED)
            ),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(
                1.2.dp,
                if (isKondusifMode) Color(0xFF34D399) else Color(0xFFFDBA74)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_mode_keadaan_switch")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleKondusifMode(!isKondusifMode) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (isKondusifMode) {
                            "Keadaan: KONDUSIF (Nihil Kejadian)"
                        } else {
                            "Keadaan: ADA KEJADIAN BENCANA"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isKondusifMode) Color(0xFF065F46) else Color(0xFF9A3412)
                    )
                    Text(
                        text = if (isKondusifMode) {
                            "Otomatis terisi aman & terkendali. Geser ke kiri untuk mencatat kejadian bencana."
                        } else {
                            "Geser ke kanan untuk beralih ke Mode Kondusif (Nihil Kejadian Harian)."
                        },
                        fontSize = 11.sp,
                        color = Color(0xFF334155),
                        lineHeight = 15.sp
                    )
                }
                Switch(
                    checked = isKondusifMode,
                    onCheckedChange = onToggleKondusifMode,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = Color(0xFF16A34A),
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = Color(0xFFEA580C),
                        uncheckedBorderColor = Color(0xFFC2410C)
                    ),
                    modifier = Modifier.testTag("switch_kondusif_mode")
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = "Informasi Dasar Kejadian", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1976D2))

                OutlinedTextField(
                    value = tanggalLaporan,
                    onValueChange = onTanggalLaporanChange,
                    label = { Text("Tanggal Laporan") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    singleLine = true
                )

                Text(text = "Jenis Bencana:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF334155))
                if (isKondusifMode) {
                    Surface(
                        color = Color(0xFFDCFCE7),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF86EFAC)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tidak Ada Bencana (Kondusif) — Pilih jenis bencana di bawah jika ingin beralih ke Mode Kejadian",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF065F46),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            lineHeight = 15.sp
                        )
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    commonDisasterTypes.chunked(2).forEach { rowTypes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowTypes.forEach { type ->
                                val isSelected = jenisBencana == type
                                Surface(
                                    onClick = { onJenisBencanaChange(type) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) Color(0xFFEA580C) else Color(0xFFF8FAFC),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) Color(0xFFC2410C) else Color(0xFFCBD5E1)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 42.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = type,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else Color(0xFF0F172A),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (rowTypes.size < 2) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactOutlinedTextField(
                        value = tanggalKejadian,
                        onValueChange = onTanggalKejadianChange,
                        label = "Tanggal",
                        modifier = Modifier.weight(1f)
                    )
                    CompactOutlinedTextField(
                        value = waktuKejadian,
                        onValueChange = onWaktuKejadianChange,
                        label = "Waktu",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pilih Kecamatan (Multi-Pilihan • 15 Kec.):",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF334155),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Surface(
                        color = if (selectedKecamatans.size > 1) Color(0xFFE0F2FE) else Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selectedKecamatans.size > 1) Color(0xFF0284C7) else Color(0xFFCBD5E1)
                        )
                    ) {
                        Text(
                            text = "${selectedKecamatans.size} dipilih",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedKecamatans.size > 1) Color(0xFF0369A1) else Color(0xFF475569),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("badge_jumlah_kecamatan_dipilih")
                        )
                    }
                }
                if (selectedKecamatans.size > 1) {
                    Text(
                        text = "Wilayah terdampak (${selectedKecamatans.size} Kec.): ${selectedKecamatans.joinToString(", ")}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF0369A1),
                        lineHeight = 15.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("summary_kecamatan_terpilih")
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grid_15_kecamatan_mukomuko"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MukomukoDistricts.list.chunked(3).forEach { rowDistricts ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowDistricts.forEach { dist ->
                                val isSelected = selectedKecamatans.any {
                                    it.equals(dist.name, ignoreCase = true)
                                }
                                Surface(
                                    onClick = { onToggleKecamatan(dist.name) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) Color(0xFF0284C7) else Color(0xFFF8FAFC),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) Color(0xFF0369A1) else Color(0xFFCBD5E1)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("chip_kecamatan_${dist.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                                    ) {
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Dipilih",
                                                tint = Color.White,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                        }
                                        Text(
                                            text = dist.name,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) Color.White else Color(0xFF0F172A),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowDistricts.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = lokasi,
                    onValueChange = onLokasiChange,
                    label = { Text("Detail Lokasi Kejadian (Kecamatan / Desa)") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding()
                        .testTag("input_detail_lokasi_kejadian"),
                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFFDC2626)) }
                )

                val isKondusif = jenisBencana.contains("Kondusif", ignoreCase = true) ||
                    jenisBencana.contains("Tidak Ada", ignoreCase = true)
                val koordinatError = remember(koordinat, isKondusif) {
                    com.example.util.CoordinateValidator.validateKoordinatString(
                        koordinat = koordinat,
                        allowKondusifDash = isKondusif
                    ).exceptionOrNull()?.message
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = koordinat,
                        onValueChange = onKoordinatChange,
                        isError = koordinatError != null,
                        supportingText = if (koordinatError != null) {
                            { Text(text = koordinatError, fontSize = 10.sp) }
                        } else null,
                        label = { Text("Koordinat GPS") },
                        keyboardOptions = formNextKeyboardOptions(),
                        keyboardActions = keyboardActions,
                        modifier = Modifier
                            .weight(1f)
                            .formScrollPadding()
                            .testTag("input_koordinat_gps"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = kedalaman,
                        onValueChange = onKedalamanChange,
                        label = { Text("Kedalaman") },
                        keyboardOptions = formNextKeyboardOptions(),
                        keyboardActions = keyboardActions,
                        modifier = Modifier
                            .weight(0.7f)
                            .formScrollPadding(),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = cuacaSaatKejadian.ifBlank { "Data cuaca tidak tersedia" },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kondisi Cuaca Saat Kejadian (Read-Only Otomatis)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF0F9FF),
                        unfocusedContainerColor = Color(0xFFF0F9FF),
                        focusedBorderColor = Color(0xFF0284C7),
                        unfocusedBorderColor = Color(0xFF7DD3FC)
                    )
                )

                OutlinedTextField(
                    value = cakupanDampak,
                    onValueChange = onCakupanDampakChange,
                    label = { Text("Cakupan Dampak (1. Lokasi Kejadian & 2. Deskripsi Bencana)") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    minLines = 3
                )

                OutlinedTextField(
                    value = upayaDilakukan,
                    onValueChange = onUpayaDilakukanChange,
                    label = { Text("Upaya Dilakukan (Penanganan BPBD / TRC)") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    minLines = 2
                )

                OutlinedTextField(
                    value = kondisiMutakhir,
                    onValueChange = onKondisiMutakhirChange,
                    label = { Text("Kondisi Mutakhir Lapangan") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    minLines = 2
                )

                OutlinedTextField(
                    value = kerusakan,
                    onValueChange = onKerusakanChange,
                    label = { Text("Kerusakan (Rumah / Fasilitas / Infrastruktur)") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    minLines = 2
                )

                OutlinedTextField(
                    value = penyebab,
                    onValueChange = onPenyebabChange,
                    label = { Text("Penyebab Terjadinya Bencana") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    minLines = 2
                )

                OutlinedTextField(
                    value = sumberInformasi,
                    onValueChange = onSumberInformasiChange,
                    label = { Text("Sumber Informasi") },
                    keyboardOptions = formDoneKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    singleLine = true
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val colors = OutlinedTextFieldDefaults.colors()
    val keyboardActions = rememberFormKeyboardActions()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .formScrollPadding(),
        singleLine = true,
        keyboardOptions = formNextKeyboardOptions(),
        keyboardActions = keyboardActions,
        textStyle = TextStyle(
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF1E293B)
        ),
        interactionSource = interactionSource,
        decorationBox = { innerTextField ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = value,
                innerTextField = innerTextField,
                enabled = true,
                singleLine = true,
                visualTransformation = VisualTransformation.None,
                interactionSource = interactionSource,
                label = {
                    Text(
                        text = label,
                        fontSize = 11.sp
                    )
                },
                colors = colors,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                container = {
                    OutlinedTextFieldDefaults.Container(
                        enabled = true,
                        isError = false,
                        interactionSource = interactionSource,
                        colors = colors
                    )
                }
            )
        }
    )
}

@Composable
private fun Step2DampakDanKorban(
    cakupanDampak: String,
    onCakupanDampakChange: (String) -> Unit,
    korbanMeninggal: Int,
    onKorbanMeninggalChange: (Int) -> Unit,
    korbanLuka: Int,
    onKorbanLukaChange: (Int) -> Unit,
    kerusakan: String,
    onKerusakanChange: (String) -> Unit,
    penyebab: String,
    onPenyebabChange: (String) -> Unit
) {
    val keyboardActions = rememberFormKeyboardActions()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = "Cakupan Dampak & Korban Jiwa", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))

                val parsedImpact = remember(cakupanDampak) {
                    com.example.util.CakupanDampakFormatter.parse(cakupanDampak)
                }

                Text(
                    text = "Dipisahkan ke 2 baris terstruktur pada formulir & hasil cetak PDF:",
                    fontSize = 11.sp,
                    color = Color(0xFF475569)
                )

                OutlinedTextField(
                    value = parsedImpact.lokasiKejadian,
                    onValueChange = { newLokasi ->
                        onCakupanDampakChange(
                            com.example.util.CakupanDampakFormatter.formatStructured(
                                lokasiKejadian = newLokasi,
                                deskripsiKejadian = parsedImpact.deskripsiKejadian
                            )
                        )
                    },
                    label = { Text("1. Lokasi Kejadian (Wilayah / Desa Terdampak)") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding()
                        .testTag("input_step2_cakupan_lokasi"),
                    minLines = 2
                )

                OutlinedTextField(
                    value = parsedImpact.deskripsiKejadian,
                    onValueChange = { newDeskripsi ->
                        onCakupanDampakChange(
                            com.example.util.CakupanDampakFormatter.formatStructured(
                                lokasiKejadian = parsedImpact.lokasiKejadian,
                                deskripsiKejadian = newDeskripsi
                            )
                        )
                    },
                    label = { Text("2. Deskripsi Kejadian / Bencana Lainnya") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding()
                        .testTag("input_step2_cakupan_deskripsi"),
                    minLines = 3
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Korban Meninggal",
                                fontSize = 11.sp,
                                color = Color(0xFF991B1B),
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { if (korbanMeninggal > 0) onKorbanMeninggalChange(korbanMeninggal - 1) }) {
                                    Text("-", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF991B1B))
                                }
                                Text("$korbanMeninggal", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626), maxLines = 1, softWrap = false)
                                IconButton(onClick = { onKorbanMeninggalChange(korbanMeninggal + 1) }) {
                                    Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF991B1B))
                                }
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Korban Luka-Luka",
                                fontSize = 11.sp,
                                color = Color(0xFF92400E),
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { if (korbanLuka > 0) onKorbanLukaChange(korbanLuka - 1) }) {
                                    Text("-", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                                }
                                Text("$korbanLuka", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD97706), maxLines = 1, softWrap = false)
                                IconButton(onClick = { onKorbanLukaChange(korbanLuka + 1) }) {
                                    Text("+", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = kerusakan,
                    onValueChange = onKerusakanChange,
                    label = { Text("Kerusakan Fasilitas / Rumah / Infrastruktur") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    minLines = 3
                )

                OutlinedTextField(
                    value = penyebab,
                    onValueChange = onPenyebabChange,
                    label = { Text("Penyebab Terjadinya Bencana") },
                    keyboardOptions = formDoneKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    minLines = 2
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step3UpayaDanKondisi(
    upayaDilakukan: String,
    onUpayaDilakukanChange: (String) -> Unit,
    kondisiMutakhir: String,
    onKondisiMutakhirChange: (String) -> Unit,
    sumberInformasi: String,
    onSumberInformasiChange: (String) -> Unit,
    referensiCapBmkg: String = OfficialDailyTelemetryFormatter.NIHIL_CAP_BMKG,
    onReferensiCapBmkgChange: (String) -> Unit = {},
    ringkasanAnomali30Hari: String = OfficialDailyTelemetryFormatter.NIHIL_ANOMALI_30_HARI,
    onRingkasanAnomali30HariChange: (String) -> Unit = {},
    ringkasanTmaSungai: String = OfficialDailyTelemetryFormatter.NIHIL_TMA_SUNGAI,
    onRingkasanTmaSungaiChange: (String) -> Unit = {},
    referensiGempaBmkg: String = OfficialDailyTelemetryFormatter.NIHIL_GEMPA_MUKOMUKO,
    onReferensiGempaBmkgChange: (String) -> Unit = {},
    statusKalibrasiData: String = OfficialDailyTelemetryFormatter.CALIBRATION_STATUS_OPTIONS.last(),
    onStatusKalibrasiDataChange: (String) -> Unit = {},
    waktuSinkronDataResmi: String = "",
    onPullLiveOfficialTelemetry: () -> Unit = {},
    fotoBuktiTrcUri: String = "",
    onPickTrcProofPhoto: () -> Unit = {},
    onClearTrcProofPhoto: () -> Unit = {},
    catatanTindakLanjutTrc: String = "",
    onCatatanTindakLanjutTrcChange: (String) -> Unit = {},
    crossModuleSnapshot: CrossModuleOpsSnapshot = CrossModuleOpsSnapshot(),
    onMergeCrossModuleIntoReport: () -> Unit = {}
) {
    val keyboardActions = rememberFormKeyboardActions()
    var showZoomProofDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = "Upaya Penanganan & Kondisi Terkini", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16A34A))

                OutlinedTextField(
                    value = upayaDilakukan,
                    onValueChange = onUpayaDilakukanChange,
                    label = { Text("Upaya Penanganan BPBD / TNI / Polri / Warga") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    minLines = 4
                )

                OutlinedTextField(
                    value = kondisiMutakhir,
                    onValueChange = onKondisiMutakhirChange,
                    label = { Text("Kondisi Mutakhir Lapangan") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    minLines = 3
                )

                OutlinedTextField(
                    value = sumberInformasi,
                    onValueChange = onSumberInformasiChange,
                    label = { Text("Sumber Informasi Awal") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    singleLine = true
                )
            }
        }

        CrossModuleDailyBriefingCard(
            snapshot = crossModuleSnapshot,
            isMergedIntoReport = upayaDilakukan.contains(CrossModuleOpsFormatter.SYNC_MARKER),
            onMergeIntoNarrative = onMergeCrossModuleIntoReport
        )

        // Kolom Khusus: Integrasi Sumber Data Resmi & Kalibrasi Telemetri
        // (CAP XML BMKG, Anomali Hidrometeorologi 30 Hari, TMA Sungai Nyata, & Gempa BMKG WRS Khusus Lokal Kab. Mukomuko)
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_official_telemetry_calibration")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = Color(0xFF1D4ED8),
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sumber Data Resmi & Kalibrasi Telemetri",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E3A8A)
                        )
                        Text(
                            text = "CAP BMKG • Anomali 30 Hari • TMA Sungai • Gempa Lokal Kab. Mukomuko. Tercatat terstruktur di arsip & PDF untuk kalibrasi data kebencanaan.",
                            fontSize = 11.sp,
                            color = Color(0xFF475569),
                            lineHeight = 15.sp
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = Color(0xFFEFF6FF),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFFDBEAFE)),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        Text(
                            text = "Sinkron: ${waktuSinkronDataResmi.ifBlank { "-" }}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1D4ED8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onPullLiveOfficialTelemetry,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF2563EB)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_pull_live_official_telemetry")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Tarik Data Resmi Live",
                            tint = Color(0xFF1D4ED8),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tarik Data Live",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D4ED8)
                        )
                    }
                }

                OutlinedTextField(
                    value = referensiCapBmkg,
                    onValueChange = onReferensiCapBmkgChange,
                    label = { Text("Input / Referensi Peringatan Dini CAP BMKG") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding()
                        .testTag("input_referensi_cap_bmkg"),
                    minLines = 2
                )

                OutlinedTextField(
                    value = ringkasanAnomali30Hari,
                    onValueChange = onRingkasanAnomali30HariChange,
                    label = { Text("Anomali Hidrometeorologi 30 Hari") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding()
                        .testTag("input_ringkasan_anomali_30hari"),
                    minLines = 2
                )

                OutlinedTextField(
                    value = ringkasanTmaSungai,
                    onValueChange = onRingkasanTmaSungaiChange,
                    label = { Text("Catatan TMA Sungai Nyata") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding()
                        .testTag("input_ringkasan_tma_sungai"),
                    minLines = 2
                )

                OutlinedTextField(
                    value = referensiGempaBmkg,
                    onValueChange = onReferensiGempaBmkgChange,
                    label = { Text("Referensi Gempa BMKG WRS (Lokal Kab. Mukomuko)") },
                    supportingText = {
                        Text(
                            text = "Hanya memuat event gempa lokal khusus wilayah Kabupaten Mukomuko. Otomatis menampilkan keterangan Nihil jika tidak ada kejadian.",
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding()
                        .testTag("input_referensi_gempa_mukomuko"),
                    minLines = 2
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Status Kalibrasi Lapangan vs Data Resmi",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E293B)
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OfficialDailyTelemetryFormatter.CALIBRATION_STATUS_OPTIONS.forEachIndexed { idx, option ->
                            val isSelected = statusKalibrasiData == option
                            FilterChip(
                                selected = isSelected,
                                onClick = { onStatusKalibrasiDataChange(option) },
                                label = {
                                    Text(
                                        text = option,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                leadingIcon = if (isSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFDBEAFE),
                                    selectedLabelColor = Color(0xFF1E3A8A),
                                    selectedLeadingIconColor = Color(0xFF1D4ED8)
                                ),
                                modifier = Modifier.testTag("chip_kalibrasi_$idx")
                            )
                        }
                    }
                }
            }
        }

        // Kolom Khusus: Foto Bukti Tindak Lanjut Petugas TRC (Proof of Work) & Catatan Lapangan
        // Tercetak pada kolom terpisah di PDF Halaman 2 agar Foto Satelit & Foto GPS Warga di Hal. 1 tetap utuh & tidak tergencet
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, Color(0xFF99F6E4)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_trc_proof_of_work_section")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = Color(0xFF0F766E),
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Bukti Tindak Lanjut Petugas TRC (Proof of Work)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F766E)
                        )
                        Text(
                            text = "Dicetak pada blok kolom tersendiri di PDF Halaman 2 agar Foto Satelit & Foto GPS Warga di Halaman 1 tetap proporsional.",
                            fontSize = 11.sp,
                            color = Color(0xFF475569),
                            lineHeight = 15.sp
                        )
                    }
                }

                if (fotoBuktiTrcUri.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(196.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.5.dp, Color(0xFF14B8A6), RoundedCornerShape(10.dp))
                            .clickable { showZoomProofDialog = true }
                            .testTag("preview_trc_proof_photo")
                    ) {
                        CitizenReportPhotoThumbnail(
                            photoUrl = fotoBuktiTrcUri,
                            fallbackDrawableRes = R.drawable.img_mukomuko_disaster_wallpaper,
                            contentDescription = "Foto bukti tindak lanjut petugas TRC",
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            color = Color(0xFF0F766E).copy(alpha = 0.88f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        ) {
                            Text(
                                text = "Foto Proof of Work TRC (PDF Hal. 2)",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = Color.Black.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ZoomIn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Perbesar",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onPickTrcProofPhoto,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("btn_ganti_foto_proof_trc"),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ganti Foto", fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = onClearTrcProofPhoto,
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .testTag("btn_hapus_foto_proof_trc"),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626))
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Hapus foto bukti TRC",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Hapus", fontSize = 12.sp, maxLines = 1, softWrap = false)
                        }
                    }
                } else {
                    Surface(
                        color = Color(0xFFF0FDFA),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = null,
                                tint = Color(0xFF0F766E),
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Belum ada Foto Proof of Work TRC terlampir",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF134E4A)
                            )
                            Text(
                                text = "Otomatis terisi saat memilih laporan warga yang sudah ditindaklanjuti TRC, atau pilih foto bukti penanganan lapangan secara manual.",
                                fontSize = 11.sp,
                                color = Color(0xFF475569),
                                lineHeight = 15.sp
                            )
                            Button(
                                onClick = onPickTrcProofPhoto,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .testTag("btn_pilih_foto_proof_trc")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pilih Foto Bukti TRC",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = catatanTindakLanjutTrc,
                    onValueChange = onCatatanTindakLanjutTrcChange,
                    label = { Text("Catatan Tindak Lanjut Petugas di Lapangan (TRC)") },
                    placeholder = {
                        Text(
                            "Tuliskan hasil verifikasi lapangan, penanganan darurat, evakuasi, atau rekomendasi lanjutan dari personel TRC...",
                            fontSize = 12.sp
                        )
                    },
                    keyboardOptions = formDoneKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding()
                        .testTag("input_catatan_tindak_lanjut_trc"),
                    minLines = 3
                )
            }
        }
    }

    if (showZoomProofDialog && fotoBuktiTrcUri.isNotBlank()) {
        BalancedModalDialog(
            onDismissRequest = { showZoomProofDialog = false },
            horizontalMargin = 16.dp,
            extraVerticalMargin = 14.dp
        ) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Foto Bukti Tindak Lanjut TRC",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F766E)
                        )
                        IconButton(onClick = { showZoomProofDialog = false }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup Pratinjau Foto TRC"
                            )
                        }
                    }
                    CitizenReportPhotoThumbnail(
                        photoUrl = fotoBuktiTrcUri,
                        fallbackDrawableRes = R.drawable.img_mukomuko_disaster_wallpaper,
                        contentDescription = "Foto penuh bukti tindak lanjut TRC",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    if (catatanTindakLanjutTrc.isNotBlank()) {
                        Text(
                            text = catatanTindakLanjutTrc,
                            fontSize = 12.sp,
                            color = Color(0xFF334155),
                            lineHeight = 17.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Step4AdministrasiDanKomunikasi(
    tanggalSurat: String,
    onTanggalSuratChange: (String) -> Unit,
    tanggalTerima: String,
    onTanggalTerimaChange: (String) -> Unit,
    operatorName: String,
    onOperatorNameChange: (String) -> Unit,
    stationId: String,
    onStationIdChange: (String) -> Unit,
    logsList: List<LogKomunikasi>,
    onAddLogClick: () -> Unit,
    onDeleteLog: (LogKomunikasi) -> Unit,
    logistikList: List<DistribusiLogistikEntity> = emptyList(),
    onAddLogistik: (DistribusiLogistikEntity) -> Unit = {},
    onDeleteLogistik: (DistribusiLogistikEntity) -> Unit = {},
    onCetakPdfClick: () -> Unit = {},
    onSimpanPdfClick: () -> Unit = {},
    canRequestTte: Boolean = false,
    laporanTteSpec: com.example.model.TteDocumentDraftSpec? = null,
    tanggalLaporan: String = "",
    sameDayInstitutionalDocs: List<InstitutionalDailyReportAttachmentHelper.SameDayInstitutionalSurat> = emptyList(),
    onRefreshSameDayInstitutionalDocs: () -> Unit = {},
    fieldDocReportId: String = "",
    fieldDocIncidentId: String = "INCIDENT_AKTIF",
    officerNip: String = "",
    officerRole: String = "Operator"
) {
    val keyboardActions = rememberFormKeyboardActions()
    var namaBarangInput by remember { mutableStateOf("") }
    var jumlahInput by remember { mutableStateOf("") }
    var satuanInput by remember { mutableStateOf("") }
    var keteranganInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = "Administrasi Stasiun & Operator", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0284C7))

                Surface(
                    color = Color(0xFFEFF6FF),
                    shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Acuan Perka BNPB No. 15/2012 (Bab II.C.3–4, Bab VI & Lampiran I–IV): " +
                            "Operator menyusun Log Book, SMS Berita, Laporan Harian/Khusus serta mengajukan QR TTE (Blok Operator Hal. 1); " +
                            "Supervisor memeriksa & menandatangani Blok Supervisor (Hal. 2).",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = Color(0xFF1E3A8A),
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tanggalSurat,
                        onValueChange = onTanggalSuratChange,
                        label = { Text("Tanggal Surat") },
                        keyboardOptions = formNextKeyboardOptions(),
                        keyboardActions = keyboardActions,
                        modifier = Modifier
                            .weight(1f)
                            .formScrollPadding(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = tanggalTerima,
                        onValueChange = onTanggalTerimaChange,
                        label = { Text("Tanggal Terima") },
                        keyboardOptions = formNextKeyboardOptions(),
                        keyboardActions = keyboardActions,
                        modifier = Modifier
                            .weight(1f)
                            .formScrollPadding(),
                        singleLine = true
                    )
                }

                val resolvedOperatorProfile = remember(operatorName) {
                    com.example.data.local.OfficialAsnBpbdPersonnel.resolveCanonicalPersonnel(operatorName)
                }
                val displayOperatorWithNip = if (resolvedOperatorProfile.nip.isNotBlank() && resolvedOperatorProfile.nip != "-") {
                    "${resolvedOperatorProfile.name} (NIP. ${resolvedOperatorProfile.nip})"
                } else {
                    operatorName
                }
                OutlinedTextField(
                    value = displayOperatorWithNip,
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text("Nama & NIP Operator Pusdalops") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Terkunci otomatis dari sesi login",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF3F4F6),
                        unfocusedContainerColor = Color(0xFFF3F4F6),
                        disabledContainerColor = Color(0xFFF3F4F6),
                        disabledTextColor = Color(0xFF374151),
                        disabledLabelColor = Color(0xFF6B7280),
                        disabledBorderColor = Color(0xFFD1D5DB),
                        disabledTrailingIconColor = Color(0xFF9CA3AF)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_operator_pusdalops"),
                    singleLine = true
                )

                OutlinedTextField(
                    value = stationId,
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text("ID Stasiun / Pos Komando") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Terkunci otomatis dari sesi stasiun",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF3F4F6),
                        unfocusedContainerColor = Color(0xFFF3F4F6),
                        disabledContainerColor = Color(0xFFF3F4F6),
                        disabledTextColor = Color(0xFF374151),
                        disabledLabelColor = Color(0xFF6B7280),
                        disabledBorderColor = Color(0xFFD1D5DB),
                        disabledTrailingIconColor = Color(0xFF9CA3AF)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_station_id"),
                    singleLine = true
                )
            }
        }

        // Seksi Distribusi Logistik / Aset Bantuan (Form Dinamis)
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Distribusi Logistik / Aset Bantuan",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF047857)
                )
                Text(
                    text = "Daftar bantuan darurat yang terikat dengan ID Laporan (${logistikList.size} item)",
                    fontSize = 11.sp,
                    color = Color(0xFF6B7280)
                )

                OutlinedTextField(
                    value = namaBarangInput,
                    onValueChange = { namaBarangInput = it },
                    label = { Text("Nama Barang (cth: Tenda Gulung, Beras, Air Mineral)") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    singleLine = true
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = jumlahInput,
                        onValueChange = { jumlahInput = it },
                        label = { Text("Jumlah") },
                        keyboardOptions = formNextKeyboardOptions(),
                        keyboardActions = keyboardActions,
                        modifier = Modifier
                            .weight(1f)
                            .formScrollPadding(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = satuanInput,
                        onValueChange = { satuanInput = it },
                        label = { Text("Satuan (Unit/Karung/Dus)") },
                        keyboardOptions = formNextKeyboardOptions(),
                        keyboardActions = keyboardActions,
                        modifier = Modifier
                            .weight(1f)
                            .formScrollPadding(),
                        singleLine = true
                    )
                }

                OutlinedTextField(
                    value = keteranganInput,
                    onValueChange = { keteranganInput = it },
                    label = { Text("Keterangan (cth: Diserahkan ke Kecamatan X)") },
                    keyboardOptions = formDoneKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    singleLine = true
                )

                Button(
                    onClick = {
                        if (namaBarangInput.isNotBlank()) {
                            onAddLogistik(
                                DistribusiLogistikEntity(
                                    namaBarang = namaBarangInput.trim(),
                                    jumlah = jumlahInput.trim().ifBlank { "1" },
                                    satuan = satuanInput.trim().ifBlank { "Unit" },
                                    keterangan = keteranganInput.trim().ifBlank { "-" }
                                )
                            )
                            namaBarangInput = ""
                            jumlahInput = ""
                            satuanInput = ""
                            keteranganInput = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Barang Logistik", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                if (logistikList.isNotEmpty()) {
                    logistikList.forEachIndexed { idx, item ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFECFDF5)),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFA7F3D0))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}. ${item.namaBarang} (${item.jumlah} ${item.satuan})",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color(0xFF065F46)
                                    )
                                    Text(
                                        text = "Keterangan: ${item.keterangan}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF334155)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteLogistik(item) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Hapus Barang",
                                        tint = Color(0xFFDC2626),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Seksi Log Komunikasi (One-to-Many)
        Card(
            colors = CardDefaults.cardColors(containerColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Log Komunikasi Kedaruratan",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD97706)
                        )
                        Text(
                            text = "Relasi One-to-Many (${logsList.size} Riwayat)",
                            fontSize = 11.sp,
                            color = Color(0xFF6B7280)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onAddLogClick,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9800)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Tambah Log",
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (logsList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF9FAFB), RoundedCornerShape(8.dp))
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Belum ada log komunikasi ditambahkan. Tekan tombol Tambah Log.", fontSize = 11.sp, color = Color.Gray)
                    }
                } else {
                    logsList.forEachIndexed { idx, log ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                            shape = RoundedCornerShape(8.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFDE68A))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${log.waktuKomunikasi} • ${log.saluran}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = Color(0xFFB45309),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onDeleteLog(log) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(
                                    text = "Tujuan: ${log.pihakDihubungi}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF1E293B)
                                )
                                Text(
                                    text = "Subjek: \"${log.pesan}\"",
                                    fontSize = 11.sp,
                                    color = Color(0xFF334155),
                                    lineHeight = 16.sp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Petugas: ${log.operatorNama} (NIP: ${log.operatorNip})",
                                    fontSize = 11.sp,
                                    color = Color(0xFF047857),
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                SameDayInstitutionalSuratAttachmentCard(
                    docs = sameDayInstitutionalDocs,
                    tanggalLaporan = tanggalLaporan,
                    onRefresh = onRefreshSameDayInstitutionalDocs
                )

                if (fieldDocReportId.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    com.example.ui.fielddoc.FieldDocDailyReportAttachmentSection(
                        reportId = fieldDocReportId,
                        incidentId = fieldDocIncidentId,
                        officerNip = officerNip,
                        officerName = operatorName,
                        officerRole = officerRole,
                        fallbackReportId = com.example.data.fielddoc.FieldDocPdfAppendixHelper
                            .resolveReportKey(0, tanggalLaporan)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCetakPdfClick,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_cetak_pdf"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (canRequestTte) "Cetak PDF + TTE" else "Cetak PDF",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    }
                    Button(
                        onClick = onSimpanPdfClick,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_simpan_pdf"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF047857)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = "Simpan PDF",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (canRequestTte) "Simpan PDF + TTE" else "Simpan PDF",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    }
                }

                laporanTteSpec?.let { spec ->
                    Spacer(modifier = Modifier.height(10.dp))
                    UniversalTteActionBar(
                        spec = spec,
                        darkSurface = false,
                        compact = true
                    )
                }
            }
        }
    }
}

@Composable
private fun SameDayInstitutionalSuratAttachmentCard(
    docs: List<InstitutionalDailyReportAttachmentHelper.SameDayInstitutionalSurat>,
    tanggalLaporan: String,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val dateHint = tanggalLaporan.trim().ifBlank { "hari ini" }
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDFA)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF5EEAD4)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_same_day_institutional_surat")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = null,
                        tint = Color(0xFF0F766E),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Lampiran Otomatis Pemdes / Lurah / Camat",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F766E)
                    )
                }
                Surface(
                    color = if (docs.isNotEmpty()) Color(0xFF0F766E) else Color(0xFF64748B),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = "${docs.size} Dokumen",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("btn_refresh_same_day_surat")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Muat Ulang Lampiran Pemdes Lurah Camat",
                        tint = Color(0xFF0F766E),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = "Laporan dari Pemdes, Kelurahan (Lurah), dan Kecamatan (Camat) dikecualikan dari batas SLA 25 menit dan dokumennya yang masuk pada $dateHint otomatis dilampirkan ke Laporan Harian & PDF.",
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = Color(0xFF134E4A)
            )

            if (docs.isEmpty()) {
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFFCCFBF1)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada dokumen surat dari Pemdes, Lurah, atau Camat yang masuk pada tanggal $dateHint.",
                        fontSize = 11.sp,
                        color = Color(0xFF475569),
                        modifier = Modifier.padding(10.dp)
                    )
                }
            } else {
                docs.forEach { doc ->
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF99F6E4)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("item_same_day_surat_${doc.reportId}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = doc.senderSummary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "No: ${doc.nomorSurat} • ${doc.perihalSurat}",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF334155),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sizeText = doc.fileSizeBytes?.takeIf { it > 0L }?.let { bytes ->
                                    val kb = (bytes / 1024L).coerceAtLeast(1L)
                                    " ($kb KB)"
                                }.orEmpty()
                                Text(
                                    text = "${doc.fileName}$sizeText • ${doc.submittedDateFormatted}",
                                    fontSize = 10.sp,
                                    color = Color(0xFF0F766E),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    CitizenSuratStorageHelper.openAttachment(
                                        context = context,
                                        reportId = doc.reportId,
                                        url = doc.remoteUrl,
                                        fileName = doc.fileName,
                                        mimeType = doc.mimeType
                                    )
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_open_same_day_surat_${doc.reportId}"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFF0F766E))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.OpenInNew,
                                    contentDescription = "Buka Dokumen",
                                    tint = Color(0xFF0F766E),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Buka",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0F766E)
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
private fun DialogTambahLogKomunikasi(
    onDismiss: () -> Unit,
    onAddLog: (LogKomunikasi) -> Unit
) {
    val context = LocalContext.current
    val keyboardActions = rememberFormKeyboardActions()
    val officerAuthManager = remember { com.example.data.local.OfficerAuthManager(context) }
    val session = remember { SessionManager(context) }
    var waktu by remember {
        mutableStateOf(SimpleDateFormat("HH:mm 'WIB'", Locale.getDefault()).format(Date()))
    }
    var saluran by remember { mutableStateOf("Radio VHF Ch.1") }
    var pihakDihubungi by remember { mutableStateOf("Kalaksa BPBD Mukomuko") }
    var pesan by remember { mutableStateOf("") }
    var arahanTindakan by remember { mutableStateOf("") }
    var operatorLog by remember {
        mutableStateOf(officerAuthManager.getOfficerName().ifBlank { session.getNamaPetugas() })
    }

    val saluranList = listOf(
        "Radio VHF Ch.1",
        "Radio SSB",
        "Call Center 117",
        "WhatsApp Siaga",
        "Telepon Satelit",
        "InaTEWS / BMKG",
        "Media / Faksimili"
    )

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "Tambah Log Komunikasi", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1976D2))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = waktu,
                    onValueChange = { waktu = it },
                    label = { Text("Waktu Komunikasi") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    singleLine = true
                )

                Text(text = "Saluran Komunikasi:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(saluranList) { s ->
                        FilterChip(
                            selected = saluran == s,
                            onClick = { saluran = s },
                            label = { Text(s, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFFF9800),
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = pihakDihubungi,
                    onValueChange = { pihakDihubungi = it },
                    label = { Text("Pihak yang Dihubungi / Menerima") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = pesan,
                    onValueChange = { pesan = it },
                    label = { Text("Isi Pesan Koordinasi") },
                    keyboardOptions = formNextKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    minLines = 2
                )

                OutlinedTextField(
                    value = arahanTindakan,
                    onValueChange = { arahanTindakan = it },
                    label = { Text("Arahan / Tindakan Hasil Komunikasi") },
                    keyboardOptions = formDoneKeyboardOptions(),
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .formScrollPadding(),
                    minLines = 2
                )

                OutlinedTextField(
                    value = operatorLog,
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text("Nama Operator") },
                    trailingIcon = {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Terkunci otomatis dari sesi login",
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0xFFF3F4F6),
                        unfocusedContainerColor = Color(0xFFF3F4F6),
                        disabledContainerColor = Color(0xFFF3F4F6),
                        disabledTextColor = Color(0xFF374151),
                        disabledLabelColor = Color(0xFF6B7280),
                        disabledBorderColor = Color(0xFFD1D5DB),
                        disabledTrailingIconColor = Color(0xFF9CA3AF)
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pesan.isNotBlank()) {
                        val verifiedUser = session.authenticateToken()
                        onAddLog(
                            LogKomunikasi(
                                id = 0,
                                laporanId = 0,
                                waktu = waktu,
                                stationIdFrom = saluran,
                                stationIdTo = pihakDihubungi,
                                subjek = pesan,
                                operatorNama = verifiedUser.name,
                                operatorNip = verifiedUser.nip
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9800))
            ) {
                Text("Simpan Log", color = Color.White)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
