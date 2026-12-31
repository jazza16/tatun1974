package com.example.ui.shift

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppDatabase
import com.example.data.local.OfficerAuthManager
import com.example.data.local.Personnel
import com.example.ui.components.BalancedModalDialog
import com.example.ui.components.StandardFullScreenModalDialog
import com.example.data.shift.PUSShiftsEntity
import com.example.data.shift.ShiftChecklistEntity
import com.example.data.shift.ShiftManager
import com.example.data.shift.ShiftStatus
import com.example.data.shift.ShiftSyncManager
import com.example.data.shift.ShiftType
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

// Palet Tactical Dark HUD
private val HudBg = Color(0xFF0B1220)
private val HudCard = Color(0xFF111C2E)
private val HudCardAlt = Color(0xFF16243B)
private val HudBorder = Color(0xFF1F324D)
private val HudCyan = Color(0xFF22D3EE)
private val HudOrange = Color(0xFFFB923C)
private val HudYellow = Color(0xFFFACC15)
private val HudGreen = Color(0xFF22C55E)
private val HudRed = Color(0xFFEF4444)
private val HudSlate = Color(0xFF475569)
private val HudTextPrimary = Color(0xFFF1F5F9)
private val HudTextSecondary = Color(0xFF94A3B8)

private const val TAB_SHIFT_HARI_INI = "SHIFT_HARI_INI"
private const val TAB_RIWAYAT = "RIWAYAT"

private val WIB_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
private val LOCALE_ID: Locale = Locale.forLanguageTag("id-ID")

// ==================== RBAC HELPERS ====================

private fun isCitizenOrGuest(role: String): Boolean {
    val r = role.trim().lowercase(Locale.ROOT)
    return r.isBlank() || r.contains("warga") || r.contains("tamu") ||
        r.contains("guest") || r.contains("masyarakat") || r.contains("publik")
}

private fun isManagerOrKalaksa(role: String): Boolean {
    val r = role.trim().lowercase(Locale.ROOT)
    return r.contains("manajer") || r.contains("manager") ||
        r.contains("kalaksa") || r.contains("kepala") ||
        r.contains("superadmin") || r.contains("admin")
}

private fun canOperateShift(role: String): Boolean {
    val r = role.trim().lowercase(Locale.ROOT)
    return !isCitizenOrGuest(role) && (
        r.contains("operator") || r.contains("pusdalops") || r.contains("petugas") ||
            r.contains("jaga") || r.contains("trc") || isManagerOrKalaksa(role)
        )
}

private fun isAdminSessionForShift(
    context: Context,
    authManager: OfficerAuthManager,
    officerRole: String
): Boolean {
    val isDemoOrSandbox = com.example.training.SandboxTrainingManager.isSandboxModeActive() ||
        OfficerAuthManager.isDemoSessionActive(context)
    return ShiftManager.isAdminRoleEligibleForShiftRoster(
        isDemoOrSandbox = isDemoOrSandbox,
        isAuthAdminActive = authManager.isAdministratorSessionActive(),
        officerRole = officerRole
    )
}

private fun pickSlotShiftForDay(
    shifts: List<PUSShiftsEntity>,
    slotType: String
): PUSShiftsEntity? = shifts
    .filter { it.shiftType.equals(slotType, ignoreCase = true) }
    .maxWithOrNull(
        compareBy<PUSShiftsEntity> {
            when (it.status) {
                ShiftStatus.AKTIF -> 4
                ShiftStatus.TERJADWAL -> 3
                ShiftStatus.SELESAI -> 2
                else -> 1
            }
        }.thenBy { it.timestamp }
    )

private fun parseTeamPicketCompanions(
    catatanShift: String?,
    officers: List<ShiftOfficerOption>,
    leadNip: String
): List<ShiftOfficerOption> {
    val note = catatanShift?.trim().orEmpty()
    if (!note.contains("Tim Piket:", ignoreCase = true)) return emptyList()
    val teamPart = note.substringAfter("Tim Piket:", "").lineSequence().firstOrNull().orEmpty()
    val normLead = normalizeOfficerNip(leadNip)
    val nipsInParen = Regex("\\(([^)]+)\\)")
        .findAll(teamPart)
        .map { normalizeOfficerNip(it.groupValues[1]) }
        .filter { it.isNotEmpty() && it != normLead }
        .toSet()
    if (nipsInParen.isEmpty()) return emptyList()
    return officers.filter { normalizeOfficerNip(it.nip) in nipsInParen }
}

// ==================== TIME & COUNTDOWN HELPERS ====================

private fun todayBoundsWib(): Pair<Long, Long> {
    val cal = Calendar.getInstance(WIB_ZONE).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val start = cal.timeInMillis
    cal.add(Calendar.DAY_OF_YEAR, 1)
    return start to cal.timeInMillis
}

private data class WeekRotationDay(
    val dayIndex: Int, // 0 = Senin .. 6 = Minggu
    val dayName: String,
    val shortName: String,
    val dateLabel: String,
    val startOfDayMs: Long,
    val endOfDayMs: Long,
    val isToday: Boolean
)

private val WEEK_DAY_NAMES_ID = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")
private val WEEK_DAY_SHORT_ID = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

private fun buildWeekDaysWib(weekOffset: Int = 0): List<WeekRotationDay> {
    val (todayStart, _) = todayBoundsWib()
    val dateFmt = SimpleDateFormat("d MMM", LOCALE_ID).apply { timeZone = WIB_ZONE }
    val cal = Calendar.getInstance(WIB_ZONE).apply {
        timeInMillis = todayStart
        val dow = get(Calendar.DAY_OF_WEEK) // Calendar.SUNDAY = 1, MONDAY = 2 .. SATURDAY = 7
        val daysSinceMonday = if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
        add(Calendar.DAY_OF_YEAR, -daysSinceMonday + (weekOffset * 7))
    }
    return List(7) { index ->
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val end = cal.timeInMillis
        WeekRotationDay(
            dayIndex = index,
            dayName = WEEK_DAY_NAMES_ID[index],
            shortName = WEEK_DAY_SHORT_ID[index],
            dateLabel = dateFmt.format(Date(start)),
            startOfDayMs = start,
            endOfDayMs = end,
            isToday = start == todayStart
        )
    }
}

private fun weekRangeLabelWib(days: List<WeekRotationDay>, weekOffset: Int): String {
    if (days.isEmpty()) return "Minggu Ini"
    val range = "${days.first().dateLabel} – ${days.last().dateLabel}"
    return when {
        weekOffset == 0 -> "Minggu Ini ($range)"
        weekOffset > 0 -> "+$weekOffset Minggu ($range)"
        else -> "$weekOffset Minggu ($range)"
    }
}

private fun shiftTypeHoursLabel(shiftType: String): String = when (shiftType.uppercase(Locale.ROOT)) {
    ShiftType.PAGI -> "07:00-15:00"
    ShiftType.SIANG -> "15:00-23:00"
    ShiftType.MALAM -> "23:00-07:00"
    else -> "--:--"
}

private fun formatTimeHmWib(epochMs: Long): String =
    SimpleDateFormat("HH:mm", LOCALE_ID).apply { timeZone = WIB_ZONE }.format(Date(epochMs))

private fun formatDateWib(epochMs: Long): String =
    SimpleDateFormat("dd MMM yyyy", LOCALE_ID).apply { timeZone = WIB_ZONE }.format(Date(epochMs))

private fun formatMonthKeyWib(epochMs: Long): String =
    SimpleDateFormat("MMMM yyyy", LOCALE_ID).apply { timeZone = WIB_ZONE }.format(Date(epochMs))

/**
 * Helper countdown sisa waktu shift dalam format "Jj Mm Dd" atau "Waktu shift selesai".
 */
fun formatShiftCountdown(jamSelesaiMs: Long, nowMs: Long): String {
    val remainingMs = jamSelesaiMs - nowMs
    if (remainingMs <= 0L) return "Waktu shift selesai"
    val totalSeconds = remainingMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.ROOT, "%02dj %02dm %02dd", hours, minutes, seconds)
}

private data class ShiftOfficerOption(
    val nip: String,
    val name: String,
    val role: String,
    val unit: String = "",
    val isCurrentUser: Boolean = false
)

private fun normalizeOfficerNip(nip: String): String =
    nip.replace(Regex("[^A-Za-z0-9]"), "").uppercase(Locale.ROOT)

private fun currentDefaultShiftTypeWib(): String {
    val hour = Calendar.getInstance(WIB_ZONE).get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 7..14 -> ShiftType.PAGI
        in 15..22 -> ShiftType.SIANG
        else -> ShiftType.MALAM
    }
}

private fun formatTeamPicketNote(companions: List<ShiftOfficerOption>): String? {
    if (companions.isEmpty()) return null
    return "Tim Piket: " + companions.joinToString(", ") { "${it.name} (${it.nip})" }
}

private fun buildSelectableShiftOfficers(
    personnelList: List<Personnel>,
    officerAuthManager: OfficerAuthManager,
    currentNip: String,
    currentName: String,
    currentRole: String
): List<ShiftOfficerOption> {
    val normCurrent = normalizeOfficerNip(currentNip)
    val merged = LinkedHashMap<String, ShiftOfficerOption>()

    fun putIfValid(nipRaw: String, nameRaw: String, roleRaw: String, unitRaw: String) {
        val cleanNip = nipRaw.trim()
        val cleanName = nameRaw.trim()
        if (cleanNip.isEmpty() || cleanName.isEmpty()) return
        val key = normalizeOfficerNip(cleanNip)
        if (key.isEmpty()) return
        val isCurrent = normCurrent.isNotEmpty() && key == normCurrent
        if (!isCurrent && officerAuthManager.isNipDeleted(cleanNip)) return

        val existing = merged[key]
        if (existing == null) {
            merged[key] = ShiftOfficerOption(
                nip = cleanNip,
                name = cleanName,
                role = roleRaw.trim().ifEmpty { "Operator Pusdalops" },
                unit = unitRaw.trim(),
                isCurrentUser = isCurrent
            )
        } else {
            merged[key] = existing.copy(
                name = existing.name.ifBlank { cleanName },
                role = if (existing.role.isBlank() || existing.role == "Operator Pusdalops") {
                    roleRaw.trim().ifEmpty { existing.role }
                } else existing.role,
                unit = existing.unit.ifBlank { unitRaw.trim() },
                isCurrentUser = existing.isCurrentUser || isCurrent
            )
        }
    }

    personnelList.forEach { p ->
        putIfValid(p.nip, p.name, p.role, p.unit)
    }
    runCatching { officerAuthManager.getOfficerRoster() }
        .getOrDefault(emptyList())
        .forEach { profile ->
            putIfValid(profile.nip, profile.fullName, profile.role, profile.unit)
        }
    if (currentNip.isNotBlank()) {
        putIfValid(
            currentNip,
            currentName.ifBlank { "Petugas Pusdalops" },
            currentRole.ifBlank { "Operator Pusdalops" },
            "Pusdalops BPBD Kab. Mukomuko"
        )
    }

    return merged.values.sortedWith(
        compareByDescending<ShiftOfficerOption> { it.isCurrentUser }
            .thenBy { it.name.lowercase(LOCALE_ID) }
    )
}

// ==================== CHECKLIST FORM STATE & WARNING BUILDER ====================

private data class ShiftChecklistFormState(
    val checklistType: String = ShiftManager.CHECKLIST_AWAL,
    val htBerfungsi: Boolean = true,
    val htBateraiPersen: String = "100",
    val kendaraanSiap: Boolean = true,
    val kendaraanBbmPersen: String = "100",
    val sirineBerfungsi: Boolean = true,
    val p3kLengkap: Boolean = true,
    val laptopBerfungsi: Boolean = true,
    val gensetBerfungsi: Boolean = true,
    val pompaAirBerfungsi: Boolean = true,
    val perahuKaretSiap: Boolean = true,
    val logistikStokKritis: String = "0",
    val catatan: String = ""
) {
    fun toEntity(shiftId: String, officerNip: String, officerName: String): ShiftChecklistEntity =
        ShiftChecklistEntity(
            checklistId = UUID.randomUUID().toString(),
            shiftId = shiftId,
            petugasNip = officerNip,
            petugasName = officerName,
            checklistType = checklistType,
            htBerfungsi = htBerfungsi,
            htBateraiPersen = htBateraiPersen.toIntOrNull(),
            kendaraanSiap = kendaraanSiap,
            kendaraanBbmPersen = kendaraanBbmPersen.toIntOrNull(),
            sirineBerfungsi = sirineBerfungsi,
            p3kLengkap = p3kLengkap,
            logistikStokKritis = logistikStokKritis.toIntOrNull(),
            laptopBerfungsi = laptopBerfungsi,
            gensetBerfungsi = gensetBerfungsi,
            pompaAirBerfungsi = pompaAirBerfungsi,
            perahuKaretSiap = perahuKaretSiap,
            catatan = catatan.trim().takeIf { it.isNotEmpty() }
        )
}

/**
 * Helper pembangun daftar peringatan otomatis dari form checklist kesiapan harian.
 */
private fun buildChecklistWarningsPreview(form: ShiftChecklistFormState): List<String> = buildList {
    if (!form.htBerfungsi) add("HT tidak berfungsi")
    val htBat = form.htBateraiPersen.toIntOrNull()
    if (htBat == null) add("Persentase baterai HT belum valid")
    else if (htBat < ShiftManager.MIN_HT_BATTERY_PERCENT) add("Baterai HT rendah (<20%)")

    if (!form.kendaraanSiap) add("Kendaraan tidak siap")
    val bbm = form.kendaraanBbmPersen.toIntOrNull()
    if (bbm == null) add("Persentase BBM kendaraan belum valid")
    else if (bbm < ShiftManager.MIN_VEHICLE_FUEL_PERCENT) add("BBM kendaraan rendah (<25%)")

    if (!form.sirineBerfungsi) add("Sirine tidak berfungsi")
    if (!form.p3kLengkap) add("P3K tidak lengkap")

    val stokKritis = form.logistikStokKritis.toIntOrNull()
    if (stokKritis == null) add("Jumlah stok kritis logistik belum valid")
    else if (stokKritis > 0) add("Ada $stokKritis item logistik stok kritis")

    if (!form.laptopBerfungsi) add("Laptop tidak berfungsi")
    if (!form.gensetBerfungsi) add("Genset tidak berfungsi")
    if (!form.pompaAirBerfungsi) add("Pompa air tidak berfungsi")
    if (!form.perahuKaretSiap) add("Perahu karet tidak siap")
}

private fun parseWarningJson(json: String?): List<String> {
    if (json.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(json)
        List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
    }.getOrDefault(listOf(json))
}

@Composable
fun ShiftPanel(
    officerNip: String,
    officerName: String,
    officerRole: String,
    modifier: Modifier = Modifier
) {
    if (isCitizenOrGuest(officerRole)) {
        ShiftAccessDeniedCard(modifier = modifier)
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val canOperate = remember(officerRole) { canOperateShift(officerRole) }
    val canReset = remember(officerRole) { isManagerOrKalaksa(officerRole) }

    val db = remember(context) { AppDatabase.getDatabase(context) }
    val shiftDao = remember(db) { db.shiftDao() }
    val personnelDao = remember(db) { db.personnelDao() }
    val firestore = remember { com.example.data.local.SipagarFirestore.get() }

    val shiftManager = remember(shiftDao, firestore, context) {
        ShiftManager(
            dao = shiftDao,
            firestore = firestore,
            appContext = context.applicationContext ?: context
        )
    }
    val syncManager = remember(shiftDao, firestore, context) {
        ShiftSyncManager(
            dao = shiftDao,
            firestore = firestore,
            context = context.applicationContext ?: context
        )
    }

    val (todayStart, todayEnd) = remember { todayBoundsWib() }
    var selectedWeekOffset by remember { mutableStateOf(0) }
    val weekDays = remember(selectedWeekOffset, todayStart) { buildWeekDaysWib(selectedWeekOffset) }
    val weekStart = weekDays.first().startOfDayMs
    val weekEnd = weekDays.last().endOfDayMs
    val initialTodayIdx = remember(todayStart) {
        buildWeekDaysWib(0).indexOfFirst { it.isToday }.coerceAtLeast(0)
    }
    var selectedDayIndex by remember { mutableStateOf(initialTodayIdx) }
    val selectedDay = weekDays.getOrElse(selectedDayIndex) { weekDays.first() }

    DisposableEffect(syncManager, context, weekStart, weekEnd) {
        syncManager.observeConnectivityAndSync(context, scope)
        val cloudReg = syncManager.observeTodayShiftsFromFirestore(
            startOfDay = weekStart,
            endOfDay = weekEnd,
            scope = scope
        )
        onDispose {
            cloudReg?.remove()
            syncManager.unregisterConnectivityObserver(context)
        }
    }
    val activeShift by remember(shiftManager) { shiftManager.getActiveShiftFlow() }
        .collectAsStateWithLifecycle(initialValue = null)
    val todayShifts by remember(shiftManager, todayStart, todayEnd) {
        shiftManager.getShiftsByDayFlow(todayStart, todayEnd)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val weekShifts by remember(shiftManager, weekStart, weekEnd) {
        shiftManager.getShiftsByDayFlow(weekStart, weekEnd)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val myHistory by remember(shiftDao, officerNip) {
        shiftDao.getShiftHistoryByPetugasFlow(officerNip)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val personnelList by remember(personnelDao) {
        personnelDao.getAllPersonnel()
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val officerAuthManager = remember(context) { OfficerAuthManager(context) }
    val isAdminSession = remember(context, officerAuthManager, officerRole) {
        isAdminSessionForShift(
            context = context,
            authManager = officerAuthManager,
            officerRole = officerRole
        )
    }
    val selectableOfficers = remember(personnelList, officerAuthManager, officerNip, officerName, officerRole) {
        buildSelectableShiftOfficers(
            personnelList = personnelList,
            officerAuthManager = officerAuthManager,
            currentNip = officerNip,
            currentName = officerName,
            currentRole = officerRole
        )
    }

    // Tick countdown setiap 1 detik saat ada shift aktif
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeShift?.shiftId) {
        while (activeShift != null) {
            nowEpochMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // State UI
    var selectedTab by remember { mutableStateOf(TAB_SHIFT_HARI_INI) }
    var selectedMonthFilter by remember { mutableStateOf("SEMUA") }
    var showStartShiftDialog by remember { mutableStateOf(false) }
    var pendingStartShiftType by remember { mutableStateOf(currentDefaultShiftTypeWib()) }
    var selectedLeadOfficer by remember { mutableStateOf<ShiftOfficerOption?>(null) }
    var hasManualOfficerSelection by remember { mutableStateOf(false) }
    var selectedCompanionOfficers by remember { mutableStateOf<List<ShiftOfficerOption>>(emptyList()) }
    var showOfficerPickerDialog by remember { mutableStateOf(false) }
    var schedulingTargetShiftType by remember { mutableStateOf<String?>(null) }
    var pickerInitialLead by remember { mutableStateOf<ShiftOfficerOption?>(null) }
    var pickerInitialCompanions by remember { mutableStateOf<List<ShiftOfficerOption>>(emptyList()) }
    var showChecklistForm by remember { mutableStateOf(false) }
    var checklistForm by remember { mutableStateOf(ShiftChecklistFormState()) }
    var serahTerimaDialog by remember { mutableStateOf(false) }
    var detailShift by remember { mutableStateOf<PUSShiftsEntity?>(null) }
    var resetTargetShift by remember { mutableStateOf<PUSShiftsEntity?>(null) }
    var showApplyRotationDialog by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(selectableOfficers, officerNip, hasManualOfficerSelection, isAdminSession) {
        if (!isAdminSession || !hasManualOfficerSelection || selectedLeadOfficer == null) {
            selectedLeadOfficer = selectableOfficers.firstOrNull { it.isCurrentUser }
                ?: selectableOfficers.firstOrNull()
            if (!isAdminSession) {
                selectedCompanionOfficers = emptyList()
            }
        }
    }

    val effectiveLeadOfficer = selectedLeadOfficer
        ?: selectableOfficers.firstOrNull { it.isCurrentUser }
        ?: ShiftOfficerOption(
            nip = officerNip,
            name = officerName.ifBlank { "Petugas Pusdalops" },
            role = officerRole.ifBlank { "Operator Pusdalops" },
            isCurrentUser = true
        )

    val todaySlotShifts = remember(todayShifts) {
        listOf(ShiftType.PAGI, ShiftType.SIANG, ShiftType.MALAM).associateWith { slot ->
            pickSlotShiftForDay(todayShifts, slot)
        }
    }
    val todayFilledSlotCount = remember(todaySlotShifts) {
        todaySlotShifts.values.count { it != null && it.status != ShiftStatus.DITUTUP }
    }

    val weekSlotCounts = remember(weekDays, weekShifts) {
        weekDays.associate { day ->
            val dayList = weekShifts.filter { it.tanggal >= day.startOfDayMs && it.tanggal < day.endOfDayMs }
            val filled = listOf(ShiftType.PAGI, ShiftType.SIANG, ShiftType.MALAM).count { slot ->
                val s = pickSlotShiftForDay(dayList, slot)
                s != null && s.status != ShiftStatus.DITUTUP
            }
            day.dayIndex to filled
        }
    }
    val totalWeekFilledSlots = remember(weekSlotCounts) { weekSlotCounts.values.sum() }
    val selectedDayShifts = remember(weekShifts, selectedDay) {
        weekShifts.filter { it.tanggal >= selectedDay.startOfDayMs && it.tanggal < selectedDay.endOfDayMs }
    }
    val selectedDaySlotShifts = remember(selectedDayShifts) {
        listOf(ShiftType.PAGI, ShiftType.SIANG, ShiftType.MALAM).associateWith { slot ->
            pickSlotShiftForDay(selectedDayShifts, slot)
        }
    }
    val selectedDayFilledSlotCount = remember(selectedDaySlotShifts) {
        selectedDaySlotShifts.values.count { it != null && it.status != ShiftStatus.DITUTUP }
    }

    fun openOfficerPickerForSlot(slotType: String?) {
        if (!isAdminSession) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    "Pemilihan dan pengaturan petugas shift hanya diizinkan pada sesi login Admin.",
                    duration = SnackbarDuration.Short
                )
            }
            return
        }
        val existingSlot = slotType?.let { selectedDaySlotShifts[it] }
        if (existingSlot != null && existingSlot.status != ShiftStatus.DITUTUP) {
            val matchedLead = selectableOfficers.firstOrNull {
                normalizeOfficerNip(it.nip) == normalizeOfficerNip(existingSlot.petugasNip)
            } ?: ShiftOfficerOption(
                nip = existingSlot.petugasNip,
                name = existingSlot.petugasName,
                role = existingSlot.petugasRole
            )
            pickerInitialLead = matchedLead
            pickerInitialCompanions = parseTeamPicketCompanions(
                catatanShift = existingSlot.catatanShift,
                officers = selectableOfficers,
                leadNip = matchedLead.nip
            )
        } else {
            pickerInitialLead = effectiveLeadOfficer
            pickerInitialCompanions = selectedCompanionOfficers
        }
        schedulingTargetShiftType = slotType
        showOfficerPickerDialog = true
    }

    val availableMonths = remember(myHistory) {
        listOf("SEMUA") + myHistory.map { formatMonthKeyWib(it.tanggal) }.distinct()
    }
    val filteredHistory = remember(myHistory, selectedMonthFilter) {
        if (selectedMonthFilter == "SEMUA") myHistory
        else myHistory.filter { formatMonthKeyWib(it.tanggal) == selectedMonthFilter }
    }

    val activeWarningsJson by remember(shiftManager, activeShift?.shiftId) {
        val id = activeShift?.shiftId
        if (id != null) shiftManager.getWarningSummaryFlow(id)
        else kotlinx.coroutines.flow.flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    val activeWarnings = remember(activeWarningsJson) { parseWarningJson(activeWarningsJson) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(HudBg)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("shift_panel_list"),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. HEADER
            item(key = "header") {
                ShiftHeaderCard(activeShift = activeShift)
            }

            // 2. KARTU SHIFT AKTIF atau 3. TOMBOL MULAI SHIFT BARU
            item(key = "active_or_start") {
                val active = activeShift
                if (active != null) {
                    ActiveShiftCard(
                        shift = active,
                        nowMs = nowEpochMs,
                        warnings = activeWarnings,
                        canOperate = canOperate,
                        onOpenAwalChecklist = {
                            checklistForm = ShiftChecklistFormState(checklistType = ShiftManager.CHECKLIST_AWAL)
                            showChecklistForm = true
                        },
                        onOpenAkhirChecklist = {
                            checklistForm = ShiftChecklistFormState(checklistType = ShiftManager.CHECKLIST_AKHIR)
                            showChecklistForm = true
                        },
                        onOpenSerahTerima = { serahTerimaDialog = true }
                    )
                } else if (canOperate) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                pendingStartShiftType = currentDefaultShiftTypeWib()
                                showStartShiftDialog = true
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HudOrange,
                                contentColor = Color(0xFF0F172A)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("btn_mulai_shift_baru")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Mulai shift baru",
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "MULAI SHIFT BARU",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            )
                        }

                        ShiftPicketOfficerSelectorCard(
                            leadOfficer = effectiveLeadOfficer,
                            companionOfficers = selectedCompanionOfficers,
                            totalAvailable = selectableOfficers.size,
                            isAdminSession = isAdminSession,
                            onSelectClick = { openOfficerPickerForSlot(null) }
                        )
                    }
                }
            }

            // 4. FORM CHECKLIST KESIAPAN HARIAN (AWAL_SHIFT / AKHIR_SHIFT)
            item(key = "checklist_form") {
                val active = activeShift
                AnimatedVisibility(
                    visible = showChecklistForm && active != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    if (active != null) {
                        ShiftChecklistFormCard(
                            form = checklistForm,
                            onFormChange = { checklistForm = it },
                            saving = isSaving,
                            onCancel = { showChecklistForm = false },
                            onSave = {
                                if (isSaving) return@ShiftChecklistFormCard
                                scope.launch {
                                    isSaving = true
                                    try {
                                        val res = shiftManager.simpanChecklist(
                                            checklistForm.toEntity(
                                                shiftId = active.shiftId,
                                                officerNip = officerNip,
                                                officerName = officerName.ifBlank { "Petugas Pusdalops" }
                                            )
                                        )
                                        res.onSuccess { saved ->
                                            showChecklistForm = false
                                            val msg = if (saved.allChecksPassed) {
                                                "Checklist disimpan — semua item SIAP"
                                            } else {
                                                "Checklist disimpan dengan catatan peringatan"
                                            }
                                            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                                            syncManager.syncPendingToFirestore()
                                        }.onFailure { err ->
                                            snackbarHostState.showSnackbar(
                                                "Gagal menyimpan checklist: ${err.message}",
                                                duration = SnackbarDuration.Long
                                            )
                                        }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } finally {
                                        isSaving = false
                                    }
                                }
                            }
                        )
                    }
                }
            }

            // 5. TAB / CHIP NAVIGASI
            item(key = "tabs") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == TAB_SHIFT_HARI_INI,
                        onClick = { selectedTab = TAB_SHIFT_HARI_INI },
                        label = {
                            Text(
                                text = "Shift Hari Ini ($todayFilledSlotCount/3)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Today,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HudCyan.copy(alpha = 0.2f),
                            selectedLabelColor = HudCyan,
                            selectedLeadingIconColor = HudCyan,
                            containerColor = HudCard,
                            labelColor = HudTextSecondary,
                            iconColor = HudTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedTab == TAB_SHIFT_HARI_INI,
                            borderColor = HudBorder,
                            selectedBorderColor = HudCyan
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("chip_shift_hari_ini")
                    )

                    FilterChip(
                        selected = selectedTab == TAB_RIWAYAT,
                        onClick = { selectedTab = TAB_RIWAYAT },
                        label = {
                            Text(
                                text = "Riwayat Shift Saya",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = HudOrange.copy(alpha = 0.2f),
                            selectedLabelColor = HudOrange,
                            selectedLeadingIconColor = HudOrange,
                            containerColor = HudCard,
                            labelColor = HudTextSecondary,
                            iconColor = HudTextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedTab == TAB_RIWAYAT,
                            borderColor = HudBorder,
                            selectedBorderColor = HudOrange
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("chip_riwayat_shift")
                    )
                }
            }

            // 6. TAB SHIFT HARI INI
            if (selectedTab == TAB_SHIFT_HARI_INI) {
                item(key = "shift_schedule_mode_banner") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isAdminSession) HudCyan.copy(alpha = 0.10f) else HudCard,
                        border = BorderStroke(
                            1.dp,
                            if (isAdminSession) HudCyan.copy(alpha = 0.45f) else HudBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("banner_jadwal_shift_admin")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isAdminSession) Icons.Default.Groups else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (isAdminSession) HudCyan else HudTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isAdminSession) {
                                    "Mode Admin: Atur & pilih petugas untuk ketiga shift (Pagi, Siang, Malam) langsung tanpa menunggu pergantian shift."
                                } else {
                                    "Penjadwalan & pemilihan petugas pada 3 shift hanya dapat diubah dalam sesi login Admin."
                                },
                                color = if (isAdminSession) HudCyan else HudTextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                item(key = "weekly_day_selector") {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = HudCard),
                        border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_rotasi_piket_mingguan")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        tint = HudCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "ROTASI PIKET (SENIN – MINGGU)",
                                            color = HudCyan,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.4.sp
                                        )
                                        Text(
                                            text = weekRangeLabelWib(weekDays, selectedWeekOffset),
                                            color = HudTextSecondary,
                                            fontSize = 9.5.sp
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { selectedWeekOffset -= 1 },
                                        modifier = Modifier.testTag("btn_week_prev")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ChevronLeft,
                                            contentDescription = "Minggu sebelumnya",
                                            tint = HudTextPrimary
                                        )
                                    }
                                    IconButton(
                                        onClick = { selectedWeekOffset += 1 },
                                        modifier = Modifier.testTag("btn_week_next")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = "Minggu berikutnya",
                                            tint = HudTextPrimary
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                weekDays.forEach { day ->
                                    val isSelected = day.dayIndex == selectedDay.dayIndex
                                    val filledCount = weekSlotCounts[day.dayIndex] ?: 0
                                    val chipBorder = when {
                                        isSelected -> HudCyan
                                        day.isToday -> HudOrange.copy(alpha = 0.7f)
                                        else -> HudBorder
                                    }
                                    val chipBg = when {
                                        isSelected -> HudCyan.copy(alpha = 0.22f)
                                        day.isToday -> HudOrange.copy(alpha = 0.08f)
                                        else -> HudBg
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = chipBg,
                                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, chipBorder),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable { selectedDayIndex = day.dayIndex }
                                            .testTag("chip_hari_${day.dayName.lowercase(LOCALE_ID)}")
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (day.isToday) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .background(HudOrange, CircleShape)
                                                    )
                                                }
                                                Text(
                                                    text = day.dayName,
                                                    color = if (isSelected) HudCyan else HudTextPrimary,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    maxLines = 1
                                                )
                                            }
                                            Text(
                                                text = "${day.dateLabel} • $filledCount/3",
                                                color = when {
                                                    filledCount >= 3 -> HudCyan
                                                    isSelected -> HudTextPrimary.copy(alpha = 0.9f)
                                                    else -> HudTextSecondary
                                                },
                                                fontSize = 9.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = buildString {
                                        append("${selectedDay.dayName}, ${selectedDay.dateLabel}")
                                        if (selectedDay.isToday) append(" (Hari Ini)")
                                        append(" • $selectedDayFilledSlotCount/3 shift terisi")
                                    },
                                    color = HudTextPrimary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isAdminSession && totalWeekFilledSlots > 0) {
                                    TextButton(
                                        onClick = { showApplyRotationDialog = true },
                                        enabled = !isSaving,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_terapkan_rotasi_4_minggu")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Repeat,
                                            contentDescription = null,
                                            tint = HudOrange,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Ulangi 4 Mgg",
                                            color = HudOrange,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val shiftSlots = listOf(ShiftType.PAGI, ShiftType.SIANG, ShiftType.MALAM)
                items(items = shiftSlots, key = { "slot_${selectedDay.startOfDayMs}_$it" }) { slotType ->
                    val existing = selectedDaySlotShifts[slotType]
                    if (existing != null && existing.status != ShiftStatus.DITUTUP) {
                        ShiftListItemCard(
                            shift = existing,
                            isAdminSession = isAdminSession,
                            canStartScheduled = canOperate &&
                                selectedDay.isToday &&
                                activeShift == null &&
                                existing.status == ShiftStatus.TERJADWAL,
                            onAssignOfficerClick = { openOfficerPickerForSlot(slotType) },
                            onStartScheduledClick = {
                                pendingStartShiftType = slotType
                                showStartShiftDialog = true
                            },
                            onClick = { detailShift = existing }
                        )
                    } else {
                        EmptyShiftSlotCard(
                            shiftType = slotType,
                            dayLabel = "${selectedDay.dayName}, ${selectedDay.dateLabel}",
                            isAdminSession = isAdminSession,
                            canStart = canOperate && selectedDay.isToday && activeShift == null,
                            onAssignOfficerClick = { openOfficerPickerForSlot(slotType) },
                            onStartClick = {
                                pendingStartShiftType = slotType
                                showStartShiftDialog = true
                            }
                        )
                    }
                }
            } else {
                // 7. TAB RIWAYAT SHIFT SAYA + FILTER BULAN
                item(key = "month_filter") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableMonths.forEach { month ->
                            val isSelected = selectedMonthFilter == month
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedMonthFilter = month },
                                label = { Text(if (month == "SEMUA") "Semua Bulan" else month, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = HudCyan.copy(alpha = 0.2f),
                                    selectedLabelColor = HudCyan,
                                    containerColor = HudCard,
                                    labelColor = HudTextSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = HudBorder,
                                    selectedBorderColor = HudCyan
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }

                if (filteredHistory.isEmpty()) {
                    item(key = "empty_history") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = HudCard),
                            border = BorderStroke(1.dp, HudBorder)
                        ) {
                            Text(
                                text = "Belum ada riwayat shift untuk filter ini.",
                                color = HudTextSecondary,
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp)
                            )
                        }
                    }
                } else {
                    items(items = filteredHistory, key = { it.shiftId }) { item ->
                        ShiftListItemCard(
                            shift = item,
                            onClick = { detailShift = item }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = HudCardAlt,
                contentColor = HudTextPrimary,
                shape = RoundedCornerShape(12.dp),
                actionColor = HudCyan
            )
        }
    }

    // DIALOG PILIH JENIS SHIFT BARU & KONFIRMASI PETUGAS PIKET
    if (showStartShiftDialog) {
        StartShiftDialog(
            initialShiftType = pendingStartShiftType,
            todaySlotShifts = todaySlotShifts,
            defaultLeadOfficer = effectiveLeadOfficer,
            defaultCompanionOfficers = selectedCompanionOfficers,
            canChangeOfficers = isAdminSession,
            onChangeOfficersClick = { currentType ->
                openOfficerPickerForSlot(currentType)
            },
            onDismiss = { showStartShiftDialog = false },
            onConfirmStart = { type, chosenLead, chosenCompanions, fallbackNote ->
                showStartShiftDialog = false
                val teamNote = formatTeamPicketNote(chosenCompanions) ?: fallbackNote
                scope.launch {
                    isSaving = true
                    try {
                        val res = shiftManager.mulaiShift(
                            shiftType = type,
                            tanggal = System.currentTimeMillis(),
                            petugasNip = chosenLead.nip,
                            petugasName = chosenLead.name.ifBlank { "Petugas Pusdalops" },
                            petugasRole = chosenLead.role.ifBlank { officerRole },
                            catatanShift = teamNote
                        )
                        res.onSuccess {
                            checklistForm = ShiftChecklistFormState(checklistType = ShiftManager.CHECKLIST_AWAL)
                            showChecklistForm = true
                            val msg = if (chosenCompanions.isNotEmpty()) {
                                "Shift $type dimulai untuk ${chosenLead.name} (+${chosenCompanions.size} tim)."
                            } else {
                                "Shift $type dimulai untuk ${chosenLead.name}. Silakan lengkapi Checklist Awal Shift."
                            }
                            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                            syncManager.syncPendingToFirestore()
                        }.onFailure { err ->
                            snackbarHostState.showSnackbar(
                                err.message ?: "Gagal memulai shift.",
                                duration = SnackbarDuration.Long
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } finally {
                        isSaving = false
                    }
                }
            }
        )
    }

    // DIALOG PILIH PETUGAS PIKET UTAMA & TIM PIKET TAMBAHAN (KHUSUS SESI LOGIN ADMIN)
    if (showOfficerPickerDialog && isAdminSession) {
        val targetSlot = schedulingTargetShiftType
        SelectShiftOfficersDialog(
            officers = selectableOfficers,
            currentLead = pickerInitialLead ?: effectiveLeadOfficer,
            currentCompanions = pickerInitialCompanions,
            targetShiftType = targetSlot,
            targetDayLabel = "${selectedDay.dayName}, ${selectedDay.dateLabel}",
            onDismiss = {
                showOfficerPickerDialog = false
                schedulingTargetShiftType = null
            },
            onSave = { newLead, newCompanions ->
                showOfficerPickerDialog = false
                schedulingTargetShiftType = null
                if (targetSlot == null) {
                    selectedLeadOfficer = newLead
                    selectedCompanionOfficers = newCompanions
                    hasManualOfficerSelection = true
                } else {
                    val targetDay = selectedDay
                    val teamNote = formatTeamPicketNote(newCompanions)
                    scope.launch {
                        isSaving = true
                        try {
                            val res = shiftManager.aturJadwalPetugasShift(
                                shiftType = targetSlot,
                                tanggal = targetDay.startOfDayMs,
                                petugasNip = newLead.nip,
                                petugasName = newLead.name.ifBlank { "Petugas Pusdalops" },
                                petugasRole = newLead.role.ifBlank { "Operator Pusdalops" },
                                catatanShift = teamNote,
                                isAdminSession = isAdminSession
                            )
                            res.onSuccess {
                                val teamMsg = if (newCompanions.isNotEmpty()) {
                                    " (+${newCompanions.size} tim)"
                                } else ""
                                snackbarHostState.showSnackbar(
                                    "Petugas Shift $targetSlot (${targetDay.dayName}, ${targetDay.dateLabel}) diatur: ${newLead.name}$teamMsg.",
                                    duration = SnackbarDuration.Short
                                )
                                syncManager.syncPendingToFirestore()
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar(
                                    err.message ?: "Gagal mengatur petugas shift $targetSlot.",
                                    duration = SnackbarDuration.Long
                                )
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } finally {
                            isSaving = false
                        }
                    }
                }
            }
        )
    }

    // DIALOG KONFIRMASI TERAPKAN ROTASI PIKET 4 MINGGU KE DEPAN (KHUSUS ADMIN)
    if (showApplyRotationDialog && isAdminSession) {
        AlertDialog(
            onDismissRequest = { showApplyRotationDialog = false },
            containerColor = HudCard,
            title = {
                Text(
                    text = "Terapkan Rotasi Piket 4 Minggu?",
                    color = HudTextPrimary,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
            },
            text = {
                Text(
                    text = "Sebanyak $totalWeekFilledSlots slot petugas dari pola Senin–Minggu (${weekRangeLabelWib(weekDays, selectedWeekOffset)}) akan disalin sebagai jadwal piket berulang untuk 4 minggu ke depan dan disinkronkan ke seluruh perangkat.",
                    color = HudTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showApplyRotationDialog = false
                        val templateSlots = weekDays.flatMap { day ->
                            val dayList = weekShifts.filter { it.tanggal >= day.startOfDayMs && it.tanggal < day.endOfDayMs }
                            listOf(ShiftType.PAGI, ShiftType.SIANG, ShiftType.MALAM).mapNotNull { slot ->
                                val s = pickSlotShiftForDay(dayList, slot)
                                if (s != null && s.status != ShiftStatus.DITUTUP) day to s else null
                            }
                        }
                        if (templateSlots.isEmpty()) return@Button
                        scope.launch {
                            isSaving = true
                            var appliedCount = 0
                            try {
                                for (weekAhead in 1..4) {
                                    for ((day, template) in templateSlots) {
                                        val targetCal = Calendar.getInstance(WIB_ZONE).apply {
                                            timeInMillis = day.startOfDayMs
                                            add(Calendar.DAY_OF_YEAR, weekAhead * 7)
                                        }
                                        val res = shiftManager.aturJadwalPetugasShift(
                                            shiftType = template.shiftType,
                                            tanggal = targetCal.timeInMillis,
                                            petugasNip = template.petugasNip,
                                            petugasName = template.petugasName,
                                            petugasRole = template.petugasRole,
                                            catatanShift = template.catatanShift,
                                            isAdminSession = isAdminSession
                                        )
                                        if (res.isSuccess) appliedCount++
                                    }
                                }
                                syncManager.syncPendingToFirestore()
                                snackbarHostState.showSnackbar(
                                    "Rotasi piket berhasil diterapkan ($appliedCount jadwal untuk 4 minggu ke depan).",
                                    duration = SnackbarDuration.Short
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } finally {
                                isSaving = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HudOrange)
                ) {
                    Text("Terapkan", color = HudBg, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showApplyRotationDialog = false }) {
                    Text("Batal", color = HudTextSecondary)
                }
            }
        )
    }

    // 8. DIALOG SERAH TERIMA SHIFT
    if (serahTerimaDialog && activeShift != null) {
        val active = activeShift!!
        SerahTerimaShiftDialog(
            shift = active,
            personnelList = personnelList,
            currentNip = officerNip,
            saving = isSaving,
            onDismiss = { serahTerimaDialog = false },
            onSubmit = { keNip, keName, catatan ->
                scope.launch {
                    isSaving = true
                    try {
                        val res = shiftManager.serahTerimaShift(
                            shiftId = active.shiftId,
                            keNip = keNip,
                            keName = keName,
                            catatanSerahTerima = catatan
                        )
                        res.onSuccess {
                            serahTerimaDialog = false
                            showChecklistForm = false
                            snackbarHostState.showSnackbar(
                                "Serah terima shift selesai ke $keName.",
                                duration = SnackbarDuration.Short
                            )
                            syncManager.syncPendingToFirestore()
                        }.onFailure { err ->
                            snackbarHostState.showSnackbar(
                                err.message ?: "Gagal serah terima shift.",
                                duration = SnackbarDuration.Long
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } finally {
                        isSaving = false
                    }
                }
            }
        )
    }

    // DIALOG DETAIL SHIFT + CHECKLIST + RESET (RBAC)
    detailShift?.let { selected ->
        val checklists by remember(shiftDao, selected.shiftId) {
            shiftDao.getChecklistsByShiftFlow(selected.shiftId)
        }.collectAsStateWithLifecycle(initialValue = emptyList())

        ShiftDetailDialog(
            shift = selected,
            checklists = checklists,
            canReset = canReset && (selected.status == ShiftStatus.AKTIF || selected.status == ShiftStatus.TERJADWAL),
            onResetClick = {
                detailShift = null
                resetTargetShift = selected
            },
            onDismiss = { detailShift = null }
        )
    }

    // DIALOG KONFIRMASI RESET SHIFT (MANAJER / KALAKSA)
    resetTargetShift?.let { target ->
        AlertDialog(
            onDismissRequest = { resetTargetShift = null },
            containerColor = HudCard,
            titleContentColor = HudTextPrimary,
            textContentColor = HudTextSecondary,
            title = { Text("Reset Shift ${target.shiftType}?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Status shift akan diubah menjadi DITUTUP (jejak audit tetap tersimpan, data tidak dihapus).",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        resetTargetShift = null
                        scope.launch {
                            val res = shiftManager.resetShift(target.shiftId, callerRole = officerRole)
                            res.onSuccess {
                                snackbarHostState.showSnackbar("Shift berhasil ditutup/direset.", duration = SnackbarDuration.Short)
                                syncManager.syncPendingToFirestore()
                            }.onFailure { err ->
                                snackbarHostState.showSnackbar(err.message ?: "Gagal mereset shift.", duration = SnackbarDuration.Long)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = HudRed, contentColor = Color.White),
                    modifier = Modifier.testTag("btn_confirm_reset_shift")
                ) {
                    Text("Reset & Tutup", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { resetTargetShift = null }) {
                    Text("Batal", color = HudTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ShiftHeaderCard(activeShift: PUSShiftsEntity?) {
    val isActive = activeShift != null
    val badgeColor = if (isActive) HudGreen else HudSlate
    val badgeText = if (activeShift != null) {
        "SHIFT AKTIF: ${activeShift.shiftType} — ${shiftTypeHoursLabel(activeShift.shiftType)}"
    } else {
        "TIDAK ADA SHIFT AKTIF"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(Color(0xFF132238), Color(0xFF0D1729))))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "MANAJEMEN SHIFT PUSDALOPS",
                color = HudTextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )
            Text(
                text = "Jadwal Jaga • Serah Terima • Checklist Kesiapan",
                color = HudCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeColor.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, badgeColor)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(badgeColor, CircleShape)
                    )
                    Text(
                        text = badgeText,
                        color = if (isActive) HudGreen else HudTextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveShiftCard(
    shift: PUSShiftsEntity,
    nowMs: Long,
    warnings: List<String>,
    canOperate: Boolean,
    onOpenAwalChecklist: () -> Unit,
    onOpenAkhirChecklist: () -> Unit,
    onOpenSerahTerima: () -> Unit
) {
    val countdownText = remember(shift.jamSelesai, nowMs) {
        formatShiftCountdown(shift.jamSelesai, nowMs)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_shift_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.2.dp, HudGreen.copy(alpha = 0.7f))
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
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = shift.petugasName,
                        color = HudTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "NIP. ${shift.petugasNip} • ${shift.petugasRole}",
                        color = HudTextSecondary,
                        fontSize = 11.sp
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = HudCyan.copy(alpha = 0.16f),
                    border = BorderStroke(0.8.dp, HudCyan.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "${formatTimeHmWib(shift.jamMulai)} → ${formatTimeHmWib(shift.jamSelesai)}",
                        color = HudCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (!shift.catatanShift.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = HudCyan.copy(alpha = 0.10f),
                    border = BorderStroke(0.8.dp, HudCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = "Tim piket",
                            tint = HudCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = shift.catatanShift,
                            color = HudTextPrimary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }
            }

            // KPI sejajar dengan tinggi seragam
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShiftKpiBox(
                    label = "Sisa Shift",
                    value = countdownText,
                    accent = HudOrange,
                    modifier = Modifier.weight(1.3f).fillMaxHeight(),
                    compactValue = true
                )
                ShiftKpiBox(
                    label = "Laporan",
                    value = shift.jumlahLaporanDitangani.toString(),
                    accent = HudCyan,
                    modifier = Modifier.weight(0.85f).fillMaxHeight()
                )
                ShiftKpiBox(
                    label = "SOS",
                    value = shift.jumlahSOSDitangani.toString(),
                    accent = HudRed,
                    modifier = Modifier.weight(0.85f).fillMaxHeight()
                )
            }

            if (warnings.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = HudYellow.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, HudYellow.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Peringatan checklist",
                            tint = HudYellow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Peringatan Awal Shift: ${warnings.joinToString(" • ")}",
                            color = HudYellow,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            if (canOperate) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenAwalChecklist,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HudCyan),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_lihat_checklist")
                    ) {
                        Icon(Icons.Default.Checklist, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Checklist", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    Button(
                        onClick = onOpenSerahTerima,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HudGreen,
                            contentColor = Color(0xFF052E16)
                        ),
                        modifier = Modifier
                            .weight(1.25f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_serah_terima_shift")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Serah Terima Shift", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }

                // 9. TOMBOL CHECKLIST AKHIR SHIFT
                OutlinedButton(
                    onClick = onOpenAkhirChecklist,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, HudOrange.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = HudOrange),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_checklist_akhir_shift")
                ) {
                    Icon(Icons.Default.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("LIHAT CHECKLIST AKHIR SHIFT", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ShiftKpiBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    compactValue: Boolean = false
) {
    Surface(
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(10.dp),
        color = HudBg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = if (compactValue) 12.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = HudTextSecondary,
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ShiftChecklistFormCard(
    form: ShiftChecklistFormState,
    onFormChange: (ShiftChecklistFormState) -> Unit,
    saving: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    val warnings = remember(form) { buildChecklistWarningsPreview(form) }
    val isAwal = form.checklistType == ShiftManager.CHECKLIST_AWAL

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shift_checklist_form_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.2.dp, HudCyan.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isAwal) "CHECKLIST KESIAPAN AWAL SHIFT" else "CHECKLIST KESIAPAN AKHIR SHIFT",
                color = HudCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp
            )

            ChecklistToggleRow("HT Berfungsi", form.htBerfungsi) { onFormChange(form.copy(htBerfungsi = it)) }
            NumericChecklistField(
                label = "Baterai HT (%) — min 20%",
                value = form.htBateraiPersen,
                onValueChange = { raw -> onFormChange(form.copy(htBateraiPersen = raw.filter { it.isDigit() }.take(3))) }
            )

            ChecklistToggleRow("Kendaraan Siap", form.kendaraanSiap) { onFormChange(form.copy(kendaraanSiap = it)) }
            NumericChecklistField(
                label = "BBM Kendaraan (%) — min 25%",
                value = form.kendaraanBbmPersen,
                onValueChange = { raw -> onFormChange(form.copy(kendaraanBbmPersen = raw.filter { it.isDigit() }.take(3))) }
            )

            ChecklistToggleRow("Sirine Berfungsi", form.sirineBerfungsi) { onFormChange(form.copy(sirineBerfungsi = it)) }
            ChecklistToggleRow("P3K Lengkap", form.p3kLengkap) { onFormChange(form.copy(p3kLengkap = it)) }
            ChecklistToggleRow("Laptop Berfungsi", form.laptopBerfungsi) { onFormChange(form.copy(laptopBerfungsi = it)) }
            ChecklistToggleRow("Genset Berfungsi", form.gensetBerfungsi) { onFormChange(form.copy(gensetBerfungsi = it)) }
            ChecklistToggleRow("Pompa Air Berfungsi", form.pompaAirBerfungsi) { onFormChange(form.copy(pompaAirBerfungsi = it)) }
            ChecklistToggleRow("Perahu Karet Siap", form.perahuKaretSiap) { onFormChange(form.copy(perahuKaretSiap = it)) }

            NumericChecklistField(
                label = "Logistik Stok Kritis (jumlah item < 10)",
                value = form.logistikStokKritis,
                onValueChange = { raw -> onFormChange(form.copy(logistikStokKritis = raw.filter { it.isDigit() }.take(4))) }
            )

            OutlinedTextField(
                value = form.catatan,
                onValueChange = { onFormChange(form.copy(catatan = it)) },
                label = { Text("Catatan Kesiapan (Opsional)") },
                minLines = 2,
                maxLines = 4,
                colors = hudTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            // Preview peringatan otomatis
            if (warnings.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = HudOrange.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, HudOrange.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = HudOrange, modifier = Modifier.size(16.dp))
                            Text(
                                text = "PERINGATAN (${warnings.size} item belum lolos):",
                                color = HudOrange,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        warnings.forEach { w ->
                            Text(text = "• $w", color = HudYellow, fontSize = 11.sp)
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = HudGreen.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, HudGreen.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = HudGreen, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Seluruh item checklist memenuhi standar kesiapan.",
                            color = HudGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSave,
                    enabled = !saving,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HudGreen, contentColor = Color(0xFF052E16)),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 50.dp)
                        .testTag("btn_simpan_checklist")
                ) {
                    if (saving) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color(0xFF052E16), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text("SIMPAN CHECKLIST", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }

                Button(
                    onClick = onCancel,
                    enabled = !saving,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HudSlate, contentColor = HudTextPrimary),
                    modifier = Modifier
                        .weight(0.7f)
                        .heightIn(min = 50.dp)
                        .testTag("btn_batal_checklist")
                ) {
                    Text("BATAL", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ChecklistToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = HudBg,
        border = BorderStroke(1.dp, if (checked) HudBorder else HudRed.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = HudTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = HudGreen,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = HudRed.copy(alpha = 0.7f)
                )
            )
        }
    }
}

@Composable
private fun NumericChecklistField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = hudTextFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ShiftListItemCard(
    shift: PUSShiftsEntity,
    isAdminSession: Boolean = false,
    canStartScheduled: Boolean = false,
    onAssignOfficerClick: (() -> Unit)? = null,
    onStartScheduledClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val statusColor = when (shift.status) {
        ShiftStatus.AKTIF -> HudGreen
        ShiftStatus.TERJADWAL -> HudCyan
        ShiftStatus.SELESAI -> HudCyan
        else -> HudSlate
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("shift_card_${shift.shiftId}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = HudOrange.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "SHIFT ${shift.shiftType}",
                                color = HudOrange,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "${formatTimeHmWib(shift.jamMulai)}-${formatTimeHmWib(shift.jamSelesai)}",
                            color = HudCyan,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    Text(
                        text = shift.petugasName,
                        color = HudTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "NIP. ${shift.petugasNip} • ${shift.petugasRole}",
                        color = HudTextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!shift.catatanShift.isNullOrBlank()) {
                        Text(
                            text = shift.catatanShift,
                            color = HudCyan,
                            fontSize = 10.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${formatDateWib(shift.tanggal)} • Laporan: ${shift.jumlahLaporanDitangani} • SOS: ${shift.jumlahSOSDitangani}",
                        color = HudTextSecondary,
                        fontSize = 10.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(0.8.dp, statusColor)
                ) {
                    Text(
                        text = shift.status,
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            val showAssignButton = isAdminSession &&
                onAssignOfficerClick != null &&
                (shift.status == ShiftStatus.TERJADWAL || shift.status == ShiftStatus.AKTIF)
            val showStartButton = canStartScheduled && onStartScheduledClick != null

            if (showAssignButton || showStartButton) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showAssignButton) {
                        OutlinedButton(
                            onClick = onAssignOfficerClick!!,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HudCyan),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_atur_petugas_${shift.shiftType}")
                        ) {
                            Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Ubah Petugas", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                    if (showStartButton) {
                        Button(
                            onClick = onStartScheduledClick!!,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = HudOrange,
                                contentColor = Color(0xFF0F172A)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_mulai_slot_${shift.shiftType}")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mulai Shift", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyShiftSlotCard(
    shiftType: String,
    dayLabel: String? = null,
    isAdminSession: Boolean,
    canStart: Boolean,
    onAssignOfficerClick: () -> Unit,
    onStartClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("empty_shift_card_$shiftType"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard.copy(alpha = 0.65f)),
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SHIFT $shiftType (${shiftTypeHoursLabel(shiftType)})",
                        color = HudTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (!dayLabel.isNullOrBlank()) {
                            "Belum ada petugas jaga tercatat • $dayLabel"
                        } else {
                            "Belum ada petugas jaga tercatat"
                        },
                        color = HudTextSecondary.copy(alpha = 0.7f),
                        fontSize = 10.sp
                    )
                }

                if (!isAdminSession) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = HudBg,
                        border = BorderStroke(0.8.dp, HudBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Khusus sesi login Admin",
                                tint = HudTextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Admin",
                                color = HudTextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            if (isAdminSession || canStart) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isAdminSession) {
                        OutlinedButton(
                            onClick = onAssignOfficerClick,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HudCyan),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_atur_petugas_$shiftType")
                        ) {
                            Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Atur Petugas", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }

                    if (canStart) {
                        OutlinedButton(
                            onClick = onStartClick,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, HudOrange.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = HudOrange),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_mulai_slot_$shiftType")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mulai", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShiftPicketOfficerSelectorCard(
    leadOfficer: ShiftOfficerOption,
    companionOfficers: List<ShiftOfficerOption>,
    totalAvailable: Int,
    isAdminSession: Boolean,
    onSelectClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_pilih_petugas_shift"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, if (isAdminSession) HudCyan.copy(alpha = 0.45f) else HudBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = "Petugas piket terpilih",
                        tint = HudCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "PETUGAS PIKET TERPILIH",
                            color = HudCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = if (isAdminSession) {
                                "$totalAvailable petugas siap dijadwalkan (Sesi Admin)"
                            } else {
                                "Pengaturan petugas khusus sesi login Admin"
                            },
                            color = HudTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                }
                if (isAdminSession) {
                    OutlinedButton(
                        onClick = onSelectClick,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HudCyan),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_pilih_petugas_shift")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Pilih Petugas",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = HudBg,
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.testTag("badge_pilih_petugas_locked")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Khusus sesi login Admin",
                                tint = HudTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Khusus Admin",
                                color = HudTextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = HudBg,
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = leadOfficer.name,
                            color = HudTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = HudOrange.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "UTAMA",
                                color = HudOrange,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                        if (leadOfficer.isCurrentUser) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = HudGreen.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "ANDA",
                                    color = HudGreen,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "NIP. ${leadOfficer.nip} • ${leadOfficer.role}",
                        color = HudTextSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (companionOfficers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Tim Piket Tambahan (${companionOfficers.size})",
                        color = HudTextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        companionOfficers.forEach { companion ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = HudCyan.copy(alpha = 0.14f),
                                border = BorderStroke(0.8.dp, HudCyan.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = companion.name,
                                    color = HudCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
private fun StartShiftDialog(
    initialShiftType: String,
    todaySlotShifts: Map<String, PUSShiftsEntity?>,
    defaultLeadOfficer: ShiftOfficerOption,
    defaultCompanionOfficers: List<ShiftOfficerOption>,
    canChangeOfficers: Boolean,
    onChangeOfficersClick: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirmStart: (
        shiftType: String,
        leadOfficer: ShiftOfficerOption,
        companions: List<ShiftOfficerOption>,
        fallbackCatatan: String?
    ) -> Unit
) {
    var selectedType by remember(initialShiftType) { mutableStateOf(initialShiftType) }
    val scheduledForSelected = todaySlotShifts[selectedType]?.takeIf { it.status == ShiftStatus.TERJADWAL }
    val resolvedLead = remember(scheduledForSelected, defaultLeadOfficer) {
        if (scheduledForSelected != null) {
            ShiftOfficerOption(
                nip = scheduledForSelected.petugasNip,
                name = scheduledForSelected.petugasName,
                role = scheduledForSelected.petugasRole
            )
        } else {
            defaultLeadOfficer
        }
    }
    val resolvedCompanions = remember(scheduledForSelected, defaultCompanionOfficers) {
        if (scheduledForSelected != null) emptyList() else defaultCompanionOfficers
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudCard,
        titleContentColor = HudTextPrimary,
        title = {
            Text(
                text = "Mulai Shift Pusdalops",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "1. Pilih Jenis Shift",
                    color = HudCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                listOf(
                    ShiftType.PAGI to "07:00 - 15:00 WIB",
                    ShiftType.SIANG to "15:00 - 23:00 WIB",
                    ShiftType.MALAM to "23:00 - 07:00 WIB (lintas hari)"
                ).forEach { (type, hours) ->
                    val isSelected = selectedType == type
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedType = type }
                            .testTag("select_shift_$type"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) HudOrange.copy(alpha = 0.14f) else HudBg,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) HudOrange else HudBorder
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "SHIFT $type",
                                    color = if (isSelected) HudOrange else HudTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(hours, color = HudTextSecondary, fontSize = 11.sp)
                            }
                            Icon(
                                imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                contentDescription = if (isSelected) "Terpilih" else null,
                                tint = if (isSelected) HudOrange else HudTextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "2. Petugas Pelaksana Piket",
                    color = HudCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = HudBg,
                    border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (scheduledForSelected != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = HudCyan.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "JADWAL ADMIN • TERJADWAL",
                                    color = HudCyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = resolvedLead.name,
                            color = HudTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "NIP. ${resolvedLead.nip} • ${resolvedLead.role}",
                            color = HudTextSecondary,
                            fontSize = 10.sp
                        )
                        if (scheduledForSelected != null && !scheduledForSelected.catatanShift.isNullOrBlank()) {
                            Text(
                                text = scheduledForSelected.catatanShift,
                                color = HudCyan,
                                fontSize = 10.sp
                            )
                        } else if (resolvedCompanions.isNotEmpty()) {
                            Text(
                                text = "Tim (+${resolvedCompanions.size}): ${resolvedCompanions.joinToString(", ") { it.name }}",
                                color = HudCyan,
                                fontSize = 10.sp
                            )
                        }
                        if (canChangeOfficers) {
                            OutlinedButton(
                                onClick = { onChangeOfficersClick(selectedType) },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = HudCyan),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_ganti_petugas_di_dialog")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ganti / Atur Petugas Shift", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = HudTextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Pemilihan petugas hanya dapat diubah pada sesi login Admin.",
                                    color = HudTextSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmStart(
                        selectedType,
                        resolvedLead,
                        resolvedCompanions,
                        scheduledForSelected?.catatanShift
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = HudOrange,
                    contentColor = Color(0xFF0F172A)
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_confirm_start_shift")
            ) {
                Text("MULAI SHIFT", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Batal", color = HudTextSecondary)
            }
        }
    )
}

@Composable
private fun SelectShiftOfficersDialog(
    officers: List<ShiftOfficerOption>,
    currentLead: ShiftOfficerOption,
    currentCompanions: List<ShiftOfficerOption>,
    targetShiftType: String? = null,
    targetDayLabel: String? = null,
    onDismiss: () -> Unit,
    onSave: (lead: ShiftOfficerOption, companions: List<ShiftOfficerOption>) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var draftLeadNip by remember(currentLead.nip, targetShiftType) { mutableStateOf(currentLead.nip) }
    var draftCompanionNips by remember(currentCompanions, targetShiftType) {
        mutableStateOf(currentCompanions.map { normalizeOfficerNip(it.nip) }.toSet())
    }

    val currentUserOption = remember(officers) { officers.firstOrNull { it.isCurrentUser } }
    val normDraftLead = normalizeOfficerNip(draftLeadNip)

    val filteredOfficers = remember(officers, searchQuery) {
        val q = searchQuery.trim().lowercase(LOCALE_ID)
        if (q.isEmpty()) officers
        else officers.filter {
            it.name.lowercase(LOCALE_ID).contains(q) ||
                it.nip.lowercase(LOCALE_ID).contains(q) ||
                it.role.lowercase(LOCALE_ID).contains(q)
        }
    }

    BalancedModalDialog(
        onDismissRequest = onDismiss,
        horizontalMargin = 14.dp
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
                .testTag("dialog_pilih_petugas_shift"),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = HudCard),
            border = BorderStroke(1.dp, HudCyan.copy(alpha = 0.5f))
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (targetShiftType != null) {
                                "Atur Petugas Shift $targetShiftType"
                            } else {
                                "Pilih Petugas Piket"
                            },
                            color = HudTextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (targetShiftType != null) {
                                val dayPrefix = targetDayLabel?.takeIf { it.isNotBlank() }?.let { "$it • " }.orEmpty()
                                "$dayPrefix${shiftTypeHoursLabel(targetShiftType)} WIB • Khusus Sesi Login Admin"
                            } else {
                                "Ketuk nama untuk petugas utama • centang Tim untuk piket bersama"
                            },
                            color = HudTextSecondary,
                            fontSize = 10.sp
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup pemilihan petugas",
                            tint = HudTextPrimary
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Cari nama, NIP, atau jabatan") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = HudCyan
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Hapus pencarian",
                                    tint = HudTextSecondary
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    colors = hudTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_cari_petugas_shift")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredOfficers.size} petugas • ${draftCompanionNips.size} tim tambahan",
                        color = HudCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (currentUserOption != null) {
                        TextButton(
                            onClick = {
                                draftLeadNip = currentUserOption.nip
                                draftCompanionNips = draftCompanionNips - normalizeOfficerNip(currentUserOption.nip)
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Reset ke Saya",
                                color = HudOrange,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (filteredOfficers.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Petugas tidak ditemukan untuk \"$searchQuery\".",
                            color = HudTextSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(items = filteredOfficers, key = { normalizeOfficerNip(it.nip) }) { officer ->
                            val normKey = normalizeOfficerNip(officer.nip)
                            val isLead = normKey == normDraftLead
                            val isCompanion = !isLead && normKey in draftCompanionNips

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = when {
                                    isLead -> HudOrange.copy(alpha = 0.14f)
                                    isCompanion -> HudCyan.copy(alpha = 0.12f)
                                    else -> HudBg
                                },
                                border = BorderStroke(
                                    width = if (isLead || isCompanion) 1.2.dp else 1.dp,
                                    color = when {
                                        isLead -> HudOrange
                                        isCompanion -> HudCyan.copy(alpha = 0.7f)
                                        else -> HudBorder
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        draftLeadNip = officer.nip
                                        draftCompanionNips = draftCompanionNips - normKey
                                    }
                                    .testTag("pick_officer_${normKey}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isLead) Icons.Default.CheckCircle else Icons.Default.Person,
                                        contentDescription = if (isLead) "Petugas utama terpilih" else null,
                                        tint = if (isLead) HudOrange else HudTextSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = officer.name,
                                                color = HudTextPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (officer.isCurrentUser) {
                                                Surface(
                                                    shape = RoundedCornerShape(4.dp),
                                                    color = HudGreen.copy(alpha = 0.2f)
                                                ) {
                                                    Text(
                                                        text = "ANDA",
                                                        color = HudGreen,
                                                        fontSize = 8.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = "NIP. ${officer.nip}",
                                            color = HudTextSecondary,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace
                                        )
                                        Text(
                                            text = officer.role,
                                            color = HudCyan.copy(alpha = 0.85f),
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (isLead) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = HudOrange.copy(alpha = 0.22f),
                                            border = BorderStroke(0.8.dp, HudOrange),
                                            modifier = Modifier.padding(end = 6.dp)
                                        ) {
                                            Text(
                                                text = "UTAMA",
                                                color = HudOrange,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                            )
                                        }
                                    } else {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Checkbox(
                                                checked = isCompanion,
                                                onCheckedChange = { checked ->
                                                    draftCompanionNips = if (checked) {
                                                        draftCompanionNips + normKey
                                                    } else {
                                                        draftCompanionNips - normKey
                                                    }
                                                },
                                                colors = CheckboxDefaults.colors(
                                                    checkedColor = HudCyan,
                                                    uncheckedColor = HudTextSecondary,
                                                    checkmarkColor = Color(0xFF082F49)
                                                ),
                                                modifier = Modifier.testTag("cb_team_${normKey}")
                                            )
                                            Text(
                                                text = "Tim",
                                                color = if (isCompanion) HudCyan else HudTextSecondary,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HudBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HudTextSecondary),
                        modifier = Modifier
                            .weight(0.8f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("BATAL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val chosenLead = officers.firstOrNull {
                                normalizeOfficerNip(it.nip) == normDraftLead
                            } ?: currentLead
                            val leadNorm = normalizeOfficerNip(chosenLead.nip)
                            val chosenCompanions = officers.filter {
                                val k = normalizeOfficerNip(it.nip)
                                k != leadNorm && k in draftCompanionNips
                            }
                            onSave(chosenLead, chosenCompanions)
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HudCyan,
                            contentColor = Color(0xFF082F49)
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_simpan_pilihan_petugas")
                    ) {
                        Text(
                            text = if (targetShiftType != null) "SIMPAN SHIFT $targetShiftType" else "SIMPAN PILIHAN",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SerahTerimaShiftDialog(
    shift: PUSShiftsEntity,
    personnelList: List<Personnel>,
    currentNip: String,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (keNip: String, keName: String, catatan: String) -> Unit
) {
    val candidates = remember(personnelList, currentNip) {
        personnelList.filter { !it.nip.equals(currentNip, ignoreCase = true) }
    }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var selectedNip by remember { mutableStateOf(candidates.firstOrNull()?.nip.orEmpty()) }
    var selectedName by remember { mutableStateOf(candidates.firstOrNull()?.name.orEmpty()) }
    var catatan by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudCard,
        titleContentColor = HudTextPrimary,
        title = {
            Text("SERAH TERIMA SHIFT", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = HudCyan)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Shift ${shift.shiftType} • ${shift.petugasName}",
                    color = HudTextSecondary,
                    fontSize = 11.sp
                )

                if (candidates.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                    ) {
                        OutlinedTextField(
                            value = if (selectedName.isNotBlank()) "$selectedName ($selectedNip)" else "Pilih petugas...",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Petugas Shift Berikutnya") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                            colors = hudTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false },
                            modifier = Modifier.background(HudCardAlt)
                        ) {
                            candidates.forEach { person ->
                                DropdownMenuItem(
                                    text = {
                                        Text("${person.name} (${person.nip})", color = HudTextPrimary, fontSize = 12.sp)
                                    },
                                    onClick = {
                                        selectedNip = person.nip
                                        selectedName = person.name
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = selectedNip,
                        onValueChange = { selectedNip = it },
                        label = { Text("NIP Petugas Penerima") },
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = selectedName,
                        onValueChange = { selectedName = it },
                        label = { Text("Nama Petugas Penerima") },
                        singleLine = true,
                        colors = hudTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = catatan,
                    onValueChange = {
                        catatan = it
                        errorMsg = null
                    },
                    label = { Text("Catatan Serah Terima (min 10 karakter) *") },
                    placeholder = {
                        Text(
                            "Laporan yang belum ditangani:\nAset yang dipegang:\nKejadian penting selama shift:",
                            color = HudTextSecondary.copy(alpha = 0.7f),
                            fontSize = 11.sp
                        )
                    },
                    minLines = 4,
                    maxLines = 7,
                    colors = hudTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_catatan_serah_terima")
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, color = HudRed, fontSize = 11.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanNip = selectedNip.trim()
                    val cleanName = selectedName.trim()
                    val cleanNote = catatan.trim()
                    when {
                        cleanNip.isEmpty() || cleanName.isEmpty() ->
                            errorMsg = "Pilih/isi petugas shift berikutnya."
                        cleanNote.length < ShiftManager.MIN_HANDOVER_NOTE_LEN ->
                            errorMsg = "Catatan minimal ${ShiftManager.MIN_HANDOVER_NOTE_LEN} karakter."
                        else -> onSubmit(cleanNip, cleanName, cleanNote)
                    }
                },
                enabled = !saving,
                colors = ButtonDefaults.buttonColors(containerColor = HudGreen, contentColor = Color(0xFF052E16)),
                modifier = Modifier.testTag("btn_confirm_serah_terima")
            ) {
                Text("SELESAIKAN & SERAHKAN", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("BATAL", color = HudTextSecondary)
            }
        }
    )
}

@Composable
private fun ShiftDetailDialog(
    shift: PUSShiftsEntity,
    checklists: List<ShiftChecklistEntity>,
    canReset: Boolean,
    onResetClick: () -> Unit,
    onDismiss: () -> Unit
) {
    StandardFullScreenModalDialog(
        onDismissRequest = onDismiss
    ) { adaptiveInsets ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(HudBg)
                .padding(
                    start = adaptiveInsets.leftSafeInset,
                    end = adaptiveInsets.rightSafeInset,
                    top = adaptiveInsets.topBarInset,
                    bottom = adaptiveInsets.effectiveBottomInset + 16.dp
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DETAIL SHIFT ${shift.shiftType}", color = HudOrange, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        Text(shift.petugasName, color = HudTextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup detail shift", tint = HudTextPrimary)
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = HudCard),
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ShiftMetaRow("Status", shift.status)
                        ShiftMetaRow("NIP / Peran", "${shift.petugasNip} • ${shift.petugasRole}")
                        ShiftMetaRow("Tanggal", formatDateWib(shift.tanggal))
                        ShiftMetaRow("Jadwal", "${formatTimeHmWib(shift.jamMulai)} → ${formatTimeHmWib(shift.jamSelesai)} WIB")
                        ShiftMetaRow("Laporan / SOS", "${shift.jumlahLaporanDitangani} laporan • ${shift.jumlahSOSDitangani} SOS")
                        if (!shift.catatanShift.isNullOrBlank()) ShiftMetaRow("Catatan Shift", shift.catatanShift)
                        if (shift.isSerahTerimaDone) {
                            HorizontalDivider(color = HudBorder)
                            ShiftMetaRow("Diserahkan Ke", "${shift.serahTerimaKeName ?: "-"} (${shift.serahTerimaKeNip ?: "-"})")
                            ShiftMetaRow("Catatan Serah Terima", shift.catatanSerahTerima ?: "-")
                        }
                    }
                }

                Text(
                    text = "CHECKLIST KESIAPAN (${checklists.size})",
                    color = HudCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                if (checklists.isEmpty()) {
                    Text("Belum ada checklist tercatat untuk shift ini.", color = HudTextSecondary, fontSize = 12.sp)
                } else {
                    checklists.forEach { c ->
                        val warnList = parseWarningJson(c.warningList)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = HudCard),
                            border = BorderStroke(1.dp, if (c.allChecksPassed) HudGreen.copy(alpha = 0.6f) else HudYellow.copy(alpha = 0.6f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${c.checklistType} • ${if (c.allChecksPassed) "LOLOS SEMUA" else "ADA PERINGATAN"}",
                                    color = if (c.allChecksPassed) HudGreen else HudYellow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "HT Bat: ${c.htBateraiPersen ?: "-"}% • BBM: ${c.kendaraanBbmPersen ?: "-"}% • Stok Kritis: ${c.logistikStokKritis ?: "-"}",
                                    color = HudTextSecondary,
                                    fontSize = 11.sp
                                )
                                if (warnList.isNotEmpty()) {
                                    warnList.forEach { w ->
                                        Text("• $w", color = HudYellow, fontSize = 11.sp)
                                    }
                                }
                                if (!c.catatan.isNullOrBlank()) {
                                    Text("Catatan: ${c.catatan}", color = HudTextPrimary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                if (canReset) {
                    OutlinedButton(
                        onClick = onResetClick,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HudRed),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = HudRed),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_reset_shift_detail")
                    ) {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESET / TUTUP SHIFT (Manajer/Kalaksa)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShiftMetaRow(label: String, value: String) {
    Column {
        Text(label.uppercase(Locale.ROOT), color = HudTextSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Text(value, color = HudTextPrimary, fontSize = 12.sp)
    }
}

@Composable
private fun ShiftAccessDeniedCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = HudCard),
        border = BorderStroke(1.dp, HudRed.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Lock, contentDescription = "Akses ditolak", tint = HudRed, modifier = Modifier.size(30.dp))
            Text("Akses Petugas Pusdalops Diperlukan", color = HudTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                "Modul Manajemen Shift hanya tersedia untuk petugas resmi BPBD.",
                color = HudTextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun hudTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = HudTextPrimary,
    unfocusedTextColor = HudTextPrimary,
    focusedBorderColor = HudCyan,
    unfocusedBorderColor = HudBorder,
    focusedLabelColor = HudCyan,
    unfocusedLabelColor = HudTextSecondary,
    cursorColor = HudCyan,
    focusedContainerColor = HudBg,
    unfocusedContainerColor = HudBg
)
