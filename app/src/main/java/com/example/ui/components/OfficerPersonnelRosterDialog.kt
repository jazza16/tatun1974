package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.OfficerAuthManager
import com.example.data.local.OfficerCredentialEntity
import com.example.data.local.OfficerProfile
import com.example.data.local.OfficerRoles
import com.example.data.local.OfficialAsnBpbdPersonnel
import com.example.data.local.Personnel
import com.example.data.repository.PersonnelRepository
import com.example.data.repository.SmartOfficerAuthRepository
import com.example.model.Perka15PusdalopsStandard
import com.example.security.AdminAccessSecurityManager
import com.example.security.DeviceSecuritySession
import com.example.ui.theme.OrangePrimary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun OfficerPersonnelRosterDialog(
    officerBadgeId: String,
    rosterList: List<OfficerProfile>,
    dbPersonnelList: List<Personnel>,
    revokedNipsInSession: Set<String>,
    securitySessionsList: List<DeviceSecuritySession>,
    officerAuthManager: OfficerAuthManager,
    personnelRepository: PersonnelRepository,
    smartOfficerAuthRepo: SmartOfficerAuthRepository,
    coroutineScope: CoroutineScope,
    onRosterListUpdated: (List<OfficerProfile>) -> Unit,
    onTokenRevoked: () -> Unit,
    onRequestDeleteOfficer: (OfficerProfile) -> Unit,
    onRequestRestoreOfficer: (OfficerProfile) -> Unit,
    onRequestResetRosterConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val currentToken = AdminAccessSecurityManager.getActiveTokenForOfficer(officerBadgeId)
    if (currentToken == null) {
        LaunchedEffect(Unit) {
            onTokenRevoked()
            onDismiss()
            Toast.makeText(
                context,
                "Token akses sementara telah kedaluwarsa. Silakan verifikasi ulang ke server.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    var rosterMode by remember { mutableStateOf(0) } // 0 = Daftar, 1 = Input Baru, 2 = Edit
    var selectedRoleTab by remember { mutableStateOf("Semua") }
    var rosterSearchQuery by remember { mutableStateOf("") }

    // Form Input Personil Baru State
    var inputFullName by remember { mutableStateOf("") }
    var inputNip by remember { mutableStateOf("") }
    var inputInitialPin by remember { mutableStateOf("") }
    var inputRole by remember { mutableStateOf(OfficerRoles.PETUGAS_JAGA) }
    var inputShift by remember { mutableStateOf("Shift Siaga 24 Jam") }
    var inputUnit by remember { mutableStateOf("Pusdalops BPBD Kab. Mukomuko") }
    var inputPhone by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var isSavingPersonnel by remember { mutableStateOf(false) }

    // Form Edit Personil State
    var editOriginalNip by remember { mutableStateOf("") }
    var editOfficerId by remember { mutableStateOf("") }
    var editRoomId by remember { mutableStateOf<Long?>(null) }
    var editFullName by remember { mutableStateOf("") }
    var editNip by remember { mutableStateOf("") }
    var editCustomPin by remember { mutableStateOf("") }
    var editRole by remember { mutableStateOf(OfficerRoles.PETUGAS_JAGA) }
    var editShift by remember { mutableStateOf("Shift Siaga 24 Jam") }
    var editUnit by remember { mutableStateOf("Pusdalops BPBD Kab. Mukomuko") }
    var editPhone by remember { mutableStateOf("") }
    var editError by remember { mutableStateOf<String?>(null) }
    var isSavingEdit by remember { mutableStateOf(false) }
    var isSavingPermanentRoster by remember { mutableStateOf(false) }

    val cleanPreviewNip = inputNip.trim().replace(Regex("[\\s\\-]+"), "")
    val autoGeneratedPinPreview = remember(cleanPreviewNip) {
        if (cleanPreviewNip.length < 4) {
            "-"
        } else {
            val rawLastSix = cleanPreviewNip.takeLast(6)
            if (rawLastSix.length in 4..6 && rawLastSix.all { it.isDigit() }) {
                rawLastSix
            } else {
                OfficerCredentialEntity.generateInitialPinForNip(cleanPreviewNip)
            }
        }
    }

    val openEditForProfile: (OfficerProfile) -> Unit = { off ->
        val cleanOffNip = off.nip.trim().replace(Regex("[\\s\\-]+"), "")
        val matchInDb = dbPersonnelList.firstOrNull {
            it.nip.trim().replace(Regex("[\\s\\-]+"), "").equals(cleanOffNip, ignoreCase = true)
        }
        editOriginalNip = cleanOffNip
        editOfficerId = off.id
        editRoomId = matchInDb?.id
        editFullName = matchInDb?.name ?: off.fullName
        editNip = matchInDb?.nip ?: off.nip
        editRole = matchInDb?.role ?: off.role
        editUnit = matchInDb?.unit ?: off.unit
        editShift = matchInDb?.shift ?: off.shift
        editPhone = matchInDb?.phone ?: off.phone
        editCustomPin = ""
        editError = null
        rosterMode = 2
    }

    val submitManualPersonnel: () -> Unit = {
        if (!isSavingPersonnel) {
            val validationError = personnelRepository.validatePersonnelInput(inputFullName, inputNip)
            if (validationError != null) {
                formError = validationError
            } else {
                isSavingPersonnel = true
                coroutineScope.launch {
                    val regRes = smartOfficerAuthRepo.registerOrUpdateManualOfficer(
                        fullName = inputFullName.trim(),
                        nip = inputNip.trim(),
                        role = inputRole,
                        unit = inputUnit.trim(),
                        shift = inputShift.trim(),
                        phone = inputPhone.trim(),
                        customInitialPin = inputInitialPin.trim().ifBlank { null }
                    )
                    isSavingPersonnel = false
                    regRes.fold(
                        onSuccess = { regInfo ->
                            onRosterListUpdated(
                                withContext(Dispatchers.IO) { officerAuthManager.getOfficerRoster() }
                            )
                            rosterMode = 0
                            formError = null
                            val savedName = regInfo.profile.fullName
                            val savedNip = regInfo.profile.nip
                            val effectivePin = regInfo.effectiveInitialPin
                            inputFullName = ""
                            inputNip = ""
                            inputInitialPin = ""
                            inputPhone = ""
                            val syncLabel = if (regInfo.isCloudCredentialSynced) "tersinkron Cloud" else "tersimpan lokal"
                            Toast.makeText(
                                context,
                                "Petugas '$savedName' (NIP: $savedNip) berhasil didaftarkan ($syncLabel)! PIN Login: $effectivePin",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        onFailure = { err ->
                            formError = err.message ?: "Gagal mendaftarkan personil."
                        }
                    )
                }
            }
        }
    }

    val submitEditPersonnel: () -> Unit = {
        if (!isSavingEdit) {
            val validationError = personnelRepository.validatePersonnelInput(editFullName, editNip)
            val trimmedCustomPin = editCustomPin.trim()
            val cleanTargetNip = editNip.trim().replace(Regex("[\\s\\-]+"), "")
            val defaultNipPin = OfficerCredentialEntity.generateInitialPinForNip(cleanTargetNip)
            val pinError = when {
                trimmedCustomPin.isBlank() -> null
                trimmedCustomPin.length < 4 -> "PIN khusus baru minimal 4 digit/karakter."
                SmartOfficerAuthRepository.FORBIDDEN_DEFAULT_PINS.any { it.equals(trimmedCustomPin, ignoreCase = true) } ->
                    "PIN khusus tidak boleh menggunakan PIN default umum (117 / TRC2026 / dsb)."
                trimmedCustomPin.equals(defaultNipPin, ignoreCase = true) ||
                    trimmedCustomPin.equals(cleanTargetNip.takeLast(6), ignoreCase = true) ->
                    "PIN petugas dilarang dikembalikan ke 6 digit terakhir NIP (PIN default)."
                else -> null
            }
            if (validationError != null) {
                editError = validationError
            } else if (pinError != null) {
                editError = pinError
            } else {
                isSavingEdit = true
                coroutineScope.launch {
                    val regRes = smartOfficerAuthRepo.registerOrUpdateManualOfficer(
                        fullName = editFullName.trim(),
                        nip = editNip.trim(),
                        role = editRole.trim(),
                        unit = editUnit.trim(),
                        shift = editShift.trim(),
                        phone = editPhone.trim(),
                        customInitialPin = editCustomPin.trim().ifBlank { null },
                        existingId = editOfficerId.ifBlank { "officer_${editOriginalNip.trim()}" },
                        previousNip = editOriginalNip.trim().ifBlank { null },
                        existingRoomId = editRoomId
                    )
                    isSavingEdit = false
                    regRes.fold(
                        onSuccess = { regInfo ->
                            onRosterListUpdated(
                                withContext(Dispatchers.IO) { officerAuthManager.getOfficerRoster() }
                            )
                            rosterMode = 0
                            editError = null
                            val syncLabel = if (regInfo.isCloudCredentialSynced) "tersinkron Cloud" else "tersimpan lokal"
                            Toast.makeText(
                                context,
                                "Data personil '${regInfo.profile.fullName}' berhasil diperbarui ($syncLabel).",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onFailure = { err ->
                            editError = err.message ?: "Gagal memperbarui data personil."
                        }
                    )
                }
            }
        }
    }

    BalancedModalDialog(
        onDismissRequest = {
            if (rosterMode != 0) {
                rosterMode = 0
                formError = null
                editError = null
            } else {
                onDismiss()
            }
        },
        horizontalMargin = 14.dp,
        extraVerticalMargin = 14.dp
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = when (rosterMode) {
                            1 -> Color(0xFFCCFBF1)
                            2 -> Color(0xFFFFEDD5)
                            else -> Color(0xFFEFF6FF)
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = when (rosterMode) {
                                    1 -> Icons.Default.PersonAdd
                                    2 -> Icons.Default.Edit
                                    else -> Icons.Default.Badge
                                },
                                contentDescription = null,
                                tint = when (rosterMode) {
                                    1 -> Color(0xFF0F766E)
                                    2 -> OrangePrimary
                                    else -> Color(0xFF2563EB)
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Text(
                        text = when (rosterMode) {
                            1 -> "Input Personil Pusdalops Baru"
                            2 -> "Edit Data Personil BPBD"
                            else -> "Direktori Personil Pusdalops & TRC"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup Direktori Personil",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    when (rosterMode) {
                        0 -> RosterDirectoryListContent(
                            officerBadgeId = officerBadgeId,
                            rosterList = rosterList,
                            selectedRoleTab = selectedRoleTab,
                            rosterSearchQuery = rosterSearchQuery,
                            revokedNipsInSession = revokedNipsInSession,
                            securitySessionsList = securitySessionsList,
                            isSavingPermanentRoster = isSavingPermanentRoster,
                            officerAuthManager = officerAuthManager,
                            smartOfficerAuthRepo = smartOfficerAuthRepo,
                            coroutineScope = coroutineScope,
                            onSelectedRoleTabChange = { selectedRoleTab = it },
                            onRosterSearchQueryChange = { rosterSearchQuery = it },
                            onAddClick = {
                                rosterMode = 1
                                formError = null
                            },
                            onTokenRevoked = {
                                onTokenRevoked()
                                onDismiss()
                            },
                            onRosterListUpdated = onRosterListUpdated,
                            onEditOfficer = openEditForProfile,
                            onDeleteOfficer = onRequestDeleteOfficer,
                            onRestoreOfficer = onRequestRestoreOfficer,
                            onResetRosterConfirm = onRequestResetRosterConfirm,
                            onSavingPermanentChange = { isSavingPermanentRoster = it }
                        )
                        1 -> RosterAddPersonnelForm(
                            inputFullName = inputFullName,
                            inputNip = inputNip,
                            inputInitialPin = inputInitialPin,
                            inputRole = inputRole,
                            inputShift = inputShift,
                            inputUnit = inputUnit,
                            inputPhone = inputPhone,
                            cleanPreviewNip = cleanPreviewNip,
                            autoGeneratedPinPreview = autoGeneratedPinPreview,
                            formError = formError,
                            onFullNameChange = { inputFullName = it; formError = null },
                            onNipChange = { inputNip = it; formError = null },
                            onInitialPinChange = { inputInitialPin = it; formError = null },
                            onRoleChange = { inputRole = it },
                            onShiftChange = { inputShift = it },
                            onUnitChange = { inputUnit = it },
                            onPhoneChange = { inputPhone = it }
                        )
                        else -> RosterEditPersonnelForm(
                            editFullName = editFullName,
                            editNip = editNip,
                            editCustomPin = editCustomPin,
                            editRole = editRole,
                            editShift = editShift,
                            editUnit = editUnit,
                            editPhone = editPhone,
                            editError = editError,
                            onFullNameChange = { editFullName = it; editError = null },
                            onNipChange = { editNip = it; editError = null },
                            onCustomPinChange = { editCustomPin = it; editError = null },
                            onRoleChange = { editRole = it; editError = null },
                            onShiftChange = { editShift = it },
                            onUnitChange = { editUnit = it },
                            onPhoneChange = { editPhone = it }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(10.dp))

                RosterDialogFooter(
                    rosterMode = rosterMode,
                    isSavingPersonnel = isSavingPersonnel,
                    isSavingEdit = isSavingEdit,
                    onBackToList = {
                        rosterMode = 0
                        formError = null
                        editError = null
                    },
                    onSubmitAdd = submitManualPersonnel,
                    onSubmitEdit = submitEditPersonnel,
                    onDismiss = onDismiss
                )
            }
        }
    }
}

@Composable
private fun RosterDirectoryListContent(
    officerBadgeId: String,
    rosterList: List<OfficerProfile>,
    selectedRoleTab: String,
    rosterSearchQuery: String,
    revokedNipsInSession: Set<String>,
    securitySessionsList: List<DeviceSecuritySession>,
    isSavingPermanentRoster: Boolean,
    officerAuthManager: OfficerAuthManager,
    smartOfficerAuthRepo: SmartOfficerAuthRepository,
    coroutineScope: CoroutineScope,
    onSelectedRoleTabChange: (String) -> Unit,
    onRosterSearchQueryChange: (String) -> Unit,
    onAddClick: () -> Unit,
    onTokenRevoked: () -> Unit,
    onRosterListUpdated: (List<OfficerProfile>) -> Unit,
    onEditOfficer: (OfficerProfile) -> Unit,
    onDeleteOfficer: (OfficerProfile) -> Unit,
    onRestoreOfficer: (OfficerProfile) -> Unit,
    onResetRosterConfirm: () -> Unit,
    onSavingPermanentChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val rosterKeyboardActions = rememberFormKeyboardActions()
    var showArchivedAsnExpanded by remember { mutableStateOf(false) }
    var restoringSingleNip by remember { mutableStateOf<String?>(null) }
    val deletedDefaultAsns = remember(rosterList) {
        officerAuthManager.getDeletedDefaultAsnProfiles()
    }
    val filteredList = remember(rosterList, selectedRoleTab, rosterSearchQuery) {
        rosterList.filter { off ->
            val matchesRole = when (selectedRoleTab) {
                "Semua" -> true
                "Pengawas" -> off.role.contains("Pengawas", ignoreCase = true)
                OfficerRoles.IC -> OfficerRoles.isIcRole(off.role)
                OfficerRoles.SKPDB -> OfficerRoles.isSkpdbRole(off.role)
                "Sekretaris" -> off.role.contains("Sekretaris", ignoreCase = true)
                "Kabid KL" -> off.role.contains("Kabid KL", ignoreCase = true)
                "Kabid RR" -> off.role.contains("Kabid RR", ignoreCase = true)
                "Manajer" -> off.role.contains("Manajer", ignoreCase = true)
                "Supervisor" -> off.role.contains("Supervisor", ignoreCase = true)
                OfficerRoles.OPERATOR -> off.role.contains("Operator", ignoreCase = true)
                OfficerRoles.PETUGAS_JAGA -> off.role.contains("Piket", ignoreCase = true) || off.role.contains("Jaga", ignoreCase = true)
                OfficerRoles.PETUGAS_LAPANGAN -> off.role.contains("Lapangan", ignoreCase = true) || off.role.contains("Logistik", ignoreCase = true) || off.role.contains("TRC", ignoreCase = true)
                else -> off.role.contains(selectedRoleTab, ignoreCase = true)
            }
            val matchesSearch = if (rosterSearchQuery.isBlank()) true else {
                val q = rosterSearchQuery.trim().lowercase()
                off.fullName.lowercase().contains(q) ||
                    off.nip.lowercase().contains(q) ||
                    off.unit.lowercase().contains(q) ||
                    off.role.lowercase().contains(q)
            }
            matchesRole && matchesSearch
        }.sortedWith(
            compareBy<OfficerProfile> { OfficerRoles.getRoleRank(it.role) }
                .thenBy { it.fullName }
        )
    }

    val validTokenBanner = AdminAccessSecurityManager.getActiveTokenForOfficer(officerBadgeId)
    if (validTokenBanner != null) {
        val remMin = (validTokenBanner.remainingSeconds() / 60L).coerceAtLeast(0L)
        val remSec = validTokenBanner.remainingSeconds() % 60L
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFF0FDF4),
            border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("banner_admin_temp_token")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Token Sementara Aktif • Sisa ${remMin}m ${remSec}d",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF15803D),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Kunci Sesi",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFDC2626),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .clickable {
                            AdminAccessSecurityManager.revokeToken()
                            onTokenRevoked()
                            Toast.makeText(context, "Token akses sementara dikunci.", Toast.LENGTH_SHORT).show()
                        }
                        .testTag("btn_revoke_admin_token")
                )
            }
        }
    }

    Text(
        text = "Daftar resmi nama personil ASN & TRC BPBD Kabupaten Mukomuko yang bertugas sebagai Operator, Petugas Jaga, dan Personil Lapangan di Pusdalops.",
        fontSize = 11.5.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        lineHeight = 16.sp
    )

    Spacer(modifier = Modifier.height(10.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = rosterSearchQuery,
            onValueChange = onRosterSearchQueryChange,
            placeholder = {
                Text(
                    text = "Cari nama/NIP personil...",
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = if (rosterSearchQuery.isNotEmpty()) {
                {
                    IconButton(
                        onClick = { onRosterSearchQueryChange("") },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Hapus Pencarian",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            } else null,
            singleLine = true,
            keyboardOptions = formDoneKeyboardOptions(),
            keyboardActions = rosterKeyboardActions,
            textStyle = TextStyle(fontSize = 12.sp),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
        )

        Button(
            onClick = onAddClick,
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.heightIn(min = 50.dp)
        ) {
            Icon(
                imageVector = Icons.Default.PersonAdd,
                contentDescription = "Tambah Petugas",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "+ Input",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        val roleTabs = listOf(
            "Semua" to "Semua (${rosterList.size})",
            "Pengawas" to "Pengawas (${rosterList.count { it.role.contains("Pengawas", ignoreCase = true) }})",
            OfficerRoles.IC to "IC (${rosterList.count { OfficerRoles.isIcRole(it.role) }})",
            OfficerRoles.SKPDB to "SKPDB (${rosterList.count { OfficerRoles.isSkpdbRole(it.role) }})",
            "Sekretaris" to "Sekretaris (${rosterList.count { it.role.contains("Sekretaris", ignoreCase = true) }})",
            "Kabid KL" to "Kabid KL (${rosterList.count { it.role.contains("Kabid KL", ignoreCase = true) }})",
            "Kabid RR" to "Kabid RR (${rosterList.count { it.role.contains("Kabid RR", ignoreCase = true) }})",
            "Manajer" to "Manajer Pusdalops (${rosterList.count { it.role.contains("Manajer", ignoreCase = true) }})",
            "Supervisor" to "Supervisor (${rosterList.count { it.role.contains("Supervisor", ignoreCase = true) }})",
            OfficerRoles.OPERATOR to "Operator (${rosterList.count { it.role.contains("Operator", ignoreCase = true) }})",
            OfficerRoles.PETUGAS_JAGA to "Piket (${rosterList.count { it.role.contains("Piket", ignoreCase = true) || it.role.contains("Jaga", ignoreCase = true) }})",
            OfficerRoles.PETUGAS_LAPANGAN to "Staff Logistik (${rosterList.count { it.role.contains("Lapangan", ignoreCase = true) || it.role.contains("Logistik", ignoreCase = true) || it.role.contains("TRC", ignoreCase = true) }})"
        )
        items(roleTabs) { (roleKey, label) ->
            val isSelected = selectedRoleTab == roleKey
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) Color(0xFF2563EB) else Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, if (isSelected) Color(0xFF1D4ED8) else Color(0xFFCBD5E1)),
                modifier = Modifier.clickable { onSelectedRoleTabChange(roleKey) }
            ) {
                Text(
                    text = label,
                    fontSize = 11.5.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) Color.White else Color(0xFF475569),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    if (deletedDefaultAsns.isNotEmpty()) {
        DeletedDefaultAsnArchiveCard(
            deletedDefaultAsns = deletedDefaultAsns,
            showArchivedAsnExpanded = showArchivedAsnExpanded,
            isSavingPermanentRoster = isSavingPermanentRoster,
            restoringSingleNip = restoringSingleNip,
            smartOfficerAuthRepo = smartOfficerAuthRepo,
            coroutineScope = coroutineScope,
            onToggleExpanded = { showArchivedAsnExpanded = !showArchivedAsnExpanded },
            onSavingPermanentChange = onSavingPermanentChange,
            onRestoringSingleNipChange = { restoringSingleNip = it },
            onRosterRestored = { restored ->
                onRosterListUpdated(restored)
                showArchivedAsnExpanded = false
            },
            onRestoreAndEdit = { deletedAsn, updatedRoster ->
                onRosterListUpdated(updatedRoster)
                onEditOfficer(deletedAsn)
            }
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (filteredList.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (rosterList.isEmpty()) {
                        Text(
                            text = "Belum Ada Personil Terdaftar",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = Color(0xFF334155)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Daftar personil Room Database masih bersih. Tekan tombol '+ Input' di atas untuk mendaftarkan Operator, Piket Siaga, Staff Logistik, atau Manajer Pusdalops PB.",
                            fontSize = 11.5.sp,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center,
                            lineHeight = 16.sp
                        )
                    } else {
                        Text(
                            text = "Tidak Ada Personil yang Cocok",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = Color(0xFF334155)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tidak ditemukan personil pada filter/pencarian ini dari total ${rosterList.size} personil terdaftar.",
                            fontSize = 11.5.sp,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                onSelectedRoleTabChange("Semua")
                                onRosterSearchQueryChange("")
                            },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Tampilkan Semua (${rosterList.size})",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        } else {
            filteredList.forEach { off ->
                val isCurrentlyRevokedOrBlocked = remember(off.nip, revokedNipsInSession, securitySessionsList) {
                    val cleanTarget = off.nip.trim().lowercase()
                    revokedNipsInSession.contains(cleanTarget) ||
                        securitySessionsList.any {
                            it.officerNip.trim().equals(cleanTarget, ignoreCase = true) && !it.accessGranted
                        }
                }
                RosterPersonnelCard(
                    off = off,
                    isCurrentlyRevokedOrBlocked = isCurrentlyRevokedOrBlocked,
                    onEdit = { onEditOfficer(off) },
                    onDelete = { onDeleteOfficer(off) },
                    onRestore = { onRestoreOfficer(off) }
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Button(
        onClick = {
            if (!isSavingPermanentRoster) {
                onSavingPermanentChange(true)
                coroutineScope.launch {
                    val saveRes = smartOfficerAuthRepo.saveAndSyncCurrentRosterPermanently(rosterList)
                    onSavingPermanentChange(false)
                    saveRes.fold(
                        onSuccess = { (savedList, cloudSynced) ->
                            onRosterListUpdated(savedList)
                            val syncText = if (cloudSynced) "Lokal & Cloud Firestore" else "Database Lokal"
                            Toast.makeText(
                                context,
                                "Daftar ${savedList.size} personil berhasil dikunci & disimpan permanen ($syncText). Siap diedit kapan saja.",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        onFailure = { err ->
                            Toast.makeText(
                                context,
                                err.message ?: "Gagal menyimpan daftar personil.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    )
                }
            }
        },
        enabled = !isSavingPermanentRoster && rosterList.isNotEmpty(),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .testTag("btn_save_permanent_current_roster")
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isSavingPermanentRoster) {
                "Menyimpan & Menyinkronkan..."
            } else {
                "Simpan Permanen & Sinkronkan Daftar (${rosterList.size} Personil)"
            },
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 15.sp
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedButton(
        onClick = onResetRosterConfirm,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .testTag("btn_reset_default_roster")
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = null,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Pulihkan Daftar Default ASN BPBD (Maintenance)",
            fontSize = 11.5.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun DeletedDefaultAsnArchiveCard(
    deletedDefaultAsns: List<OfficerProfile>,
    showArchivedAsnExpanded: Boolean,
    isSavingPermanentRoster: Boolean,
    restoringSingleNip: String?,
    smartOfficerAuthRepo: SmartOfficerAuthRepository,
    coroutineScope: CoroutineScope,
    onToggleExpanded: () -> Unit,
    onSavingPermanentChange: (Boolean) -> Unit,
    onRestoringSingleNipChange: (String?) -> Unit,
    onRosterRestored: (List<OfficerProfile>) -> Unit,
    onRestoreAndEdit: (OfficerProfile, List<OfficerProfile>) -> Unit
) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFEFF6FF),
        border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .testTag("card_deleted_asn_archive")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = Color(0xFF1D4ED8),
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${deletedDefaultAsns.size} Akun ASN Resmi Sebelumnya Dihapus",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1E3A8A)
                    )
                    Text(
                        text = "Pulihkan & simpan permanen ke database Lokal & Cloud agar siap diedit kembali.",
                        fontSize = 10.5.sp,
                        color = Color(0xFF1E40AF),
                        lineHeight = 14.sp
                    )
                }
                OutlinedButton(
                    onClick = onToggleExpanded,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 32.dp)
                ) {
                    Text(
                        text = if (showArchivedAsnExpanded) "Tutup" else "Lihat (${deletedDefaultAsns.size})",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D4ED8)
                    )
                }
            }

            Button(
                onClick = {
                    if (!isSavingPermanentRoster) {
                        onSavingPermanentChange(true)
                        coroutineScope.launch {
                            val res = smartOfficerAuthRepo.restoreDefaultAsnRosterPermanently(
                                preserveExistingEdits = true
                            )
                            onSavingPermanentChange(false)
                            res.fold(
                                onSuccess = { (restored, cloudSynced) ->
                                    onRosterRestored(restored)
                                    val syncInfo = if (cloudSynced) "Lokal & Cloud Firestore" else "Lokal"
                                    Toast.makeText(
                                        context,
                                        "Seluruh ${restored.size} ASN berhasil dipulihkan & disimpan permanen ($syncInfo).",
                                        Toast.LENGTH_LONG
                                    ).show()
                                },
                                onFailure = { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Gagal memulihkan daftar ASN.",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            )
                        }
                    }
                },
                enabled = !isSavingPermanentRoster,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 38.dp)
                    .testTag("btn_restore_save_all_deleted_asn")
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isSavingPermanentRoster) {
                        "Menyimpan Permanen ke Lokal & Cloud..."
                    } else {
                        "Pulihkan & Simpan Permanen Semua (${deletedDefaultAsns.size} ASN)"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (showArchivedAsnExpanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    deletedDefaultAsns.forEach { deletedAsn ->
                        val isThisRestoring = restoringSingleNip == deletedAsn.nip
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFDBEAFE)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = deletedAsn.fullName,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A)
                                    )
                                    Text(
                                        text = "NIP: ${deletedAsn.nip} • ${deletedAsn.role}",
                                        fontSize = 10.sp,
                                        color = Color(0xFF475569)
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (restoringSingleNip == null) {
                                            onRestoringSingleNipChange(deletedAsn.nip)
                                            coroutineScope.launch {
                                                val res = smartOfficerAuthRepo.restoreSingleDeletedAsnPermanently(deletedAsn)
                                                onRestoringSingleNipChange(null)
                                                res.fold(
                                                    onSuccess = { (updatedRoster, _) ->
                                                        onRestoreAndEdit(deletedAsn, updatedRoster)
                                                        Toast.makeText(
                                                            context,
                                                            "ASN '${deletedAsn.fullName}' dipulihkan. Silakan edit & simpan.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    },
                                                    onFailure = { err ->
                                                        Toast.makeText(
                                                            context,
                                                            err.message ?: "Gagal memulihkan ASN.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                )
                                            }
                                        }
                                    },
                                    enabled = !isThisRestoring && !isSavingPermanentRoster,
                                    shape = RoundedCornerShape(6.dp),
                                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 30.dp)
                                ) {
                                    Text(
                                        text = "Pulihkan & Edit",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF0284C7)
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (restoringSingleNip == null) {
                                            onRestoringSingleNipChange(deletedAsn.nip)
                                            coroutineScope.launch {
                                                val res = smartOfficerAuthRepo.restoreSingleDeletedAsnPermanently(deletedAsn)
                                                onRestoringSingleNipChange(null)
                                                res.fold(
                                                    onSuccess = { (updatedRoster, cloudSynced) ->
                                                        onRosterRestored(updatedRoster)
                                                        val syncLabel = if (cloudSynced) "Lokal & Cloud" else "Lokal"
                                                        Toast.makeText(
                                                            context,
                                                            "'${deletedAsn.fullName}' berhasil dipulihkan & disimpan permanen ($syncLabel).",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    },
                                                    onFailure = { err ->
                                                        Toast.makeText(
                                                            context,
                                                            err.message ?: "Gagal memulihkan ASN.",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                )
                                            }
                                        }
                                    },
                                    enabled = !isThisRestoring && !isSavingPermanentRoster,
                                    shape = RoundedCornerShape(6.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 30.dp)
                                ) {
                                    Text(
                                        text = if (isThisRestoring) "..." else "Simpan",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RosterPersonnelCard(
    off: OfficerProfile,
    isCurrentlyRevokedOrBlocked: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit
) {
    val (roleBg, roleColor) = OfficialAsnBpbdPersonnel.getRoleBadgeColor(off.role)
    val roleBorder = roleColor.copy(alpha = 0.35f)
    val roleIcon = when {
        OfficerRoles.isIcRole(off.role) -> Icons.Default.MilitaryTech
        OfficerRoles.isSkpdbRole(off.role) -> Icons.Default.Security
        off.role.contains("Pengawas", ignoreCase = true) || off.role.contains("Kalaksa", ignoreCase = true) -> Icons.Default.AdminPanelSettings
        off.role.contains("Sekretaris", ignoreCase = true) -> Icons.Default.AdminPanelSettings
        off.role.contains("Supervisor", ignoreCase = true) || off.role.contains("Kabid", ignoreCase = true) -> Icons.Default.Shield
        off.role.contains("Koord", ignoreCase = true) || off.role.contains("Administrasi", ignoreCase = true) -> Icons.Default.Badge
        off.role.contains("Manajer", ignoreCase = true) -> Icons.Default.AdminPanelSettings
        off.role.contains("Operator", ignoreCase = true) -> Icons.Default.HeadsetMic
        off.role.contains("Logistik", ignoreCase = true) || off.role.contains("TRC", ignoreCase = true) -> Icons.Default.DirectionsCar
        else -> Icons.Default.Badge
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = roleBg,
                    border = BorderStroke(1.dp, roleBorder),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = roleIcon,
                            contentDescription = null,
                            tint = roleColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = off.fullName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    val nipLabel = if (off.nip.startsWith("TRC", ignoreCase = true)) "Reg TRC" else "NIP"
                    Text(
                        text = "$nipLabel: ${off.nip}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF334155)
                    )
                    Text(
                        text = "${off.unit} • ${off.shift}",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 3.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = roleBg,
                            border = BorderStroke(0.8.dp, roleBorder)
                        ) {
                            Text(
                                text = off.role.uppercase(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = roleColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false
                            )
                        }
                        if (off.phone.isNotBlank()) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "📞 ${off.phone}",
                                fontSize = 11.sp,
                                color = Color(0xFF475569)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("edit_officer_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit Personil",
                        tint = Color(0xFF0284C7),
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("delete_officer_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Hapus Personil",
                        tint = Color(0xFFDC2626),
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onRestore,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isCurrentlyRevokedOrBlocked) Color(0xFFFEF2F2) else Color(0xFFF0FDF4),
                    contentColor = if (isCurrentlyRevokedOrBlocked) Color(0xFFDC2626) else Color(0xFF15803D)
                ),
                border = BorderStroke(1.dp, if (isCurrentlyRevokedOrBlocked) Color(0xFFFCA5A5) else Color(0xFF86EFAC)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp)
                    .testTag("restore_access_officer_btn_${off.nip}")
            ) {
                Icon(
                    imageVector = Icons.Default.VerifiedUser,
                    contentDescription = "Pulihkan Akses & Reset Sesi",
                    tint = if (isCurrentlyRevokedOrBlocked) Color(0xFFDC2626) else Color(0xFF15803D),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isCurrentlyRevokedOrBlocked) {
                        "Akses Dicabut/Diblokir • Pulihkan Akses & Reset Sesi"
                    } else {
                        "Pulihkan Akses & Reset Sesi"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 14.5.sp
                )
            }
        }
    }
}

@Composable
private fun RosterAddPersonnelForm(
    inputFullName: String,
    inputNip: String,
    inputInitialPin: String,
    inputRole: String,
    inputShift: String,
    inputUnit: String,
    inputPhone: String,
    cleanPreviewNip: String,
    autoGeneratedPinPreview: String,
    formError: String?,
    onFullNameChange: (String) -> Unit,
    onNipChange: (String) -> Unit,
    onInitialPinChange: (String) -> Unit,
    onRoleChange: (String) -> Unit,
    onShiftChange: (String) -> Unit,
    onUnitChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit
) {
    val rosterKeyboardActions = rememberFormKeyboardActions()
    Text(
        text = "Input data personil baru Pusdalops BPBD Kabupaten Mukomuko ke Room Database lokal. Wajib mengisi Nama Lengkap dan NIP ASN atau No. Registrasi TRC.",
        fontSize = 11.5.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        lineHeight = 16.sp
    )

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedTextField(
        value = inputFullName,
        onValueChange = onFullNameChange,
        label = { Text("Nama Petugas & Gelar *", fontSize = 11.sp) },
        placeholder = { Text("Contoh: Ramdani Pratama, S.T.", fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = formNextKeyboardOptions(),
        keyboardActions = rosterKeyboardActions,
        modifier = Modifier
            .fillMaxWidth()
            .formScrollPadding()
            .testTag("personnel_input_name")
    )

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedTextField(
        value = inputNip,
        onValueChange = onNipChange,
        label = { Text("NIP Pegawai ASN / No. Reg TRC *", fontSize = 11.sp) },
        placeholder = { Text("Contoh: 19850101 201001 1 001 atau 123412", fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = formNextKeyboardOptions(),
        keyboardActions = rosterKeyboardActions,
        modifier = Modifier
            .fillMaxWidth()
            .formScrollPadding()
            .testTag("personnel_input_nip")
    )

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedTextField(
        value = inputInitialPin,
        onValueChange = onInitialPinChange,
        label = { Text("PIN Login Awal (Opsional - Otomatis 6 Digit Terakhir NIP)", fontSize = 11.sp) },
        placeholder = {
            Text(
                text = if (autoGeneratedPinPreview != "-") {
                    "Otomatis: $autoGeneratedPinPreview (atau ketik PIN khusus min. 4 digit)"
                } else {
                    "Kosongkan agar otomatis 6 digit terakhir NIP"
                },
                fontSize = 11.sp
            )
        },
        singleLine = true,
        keyboardOptions = formNextKeyboardOptions(),
        keyboardActions = rosterKeyboardActions,
        modifier = Modifier
            .fillMaxWidth()
            .formScrollPadding()
            .testTag("personnel_input_initial_pin")
    )

    if (cleanPreviewNip.length >= 4) {
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0xFFF0FDF4),
            border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "🔑 Kredensial Login Petugas: Nama '${inputFullName.trim().ifBlank { "..." }}' atau NIP '$cleanPreviewNip' • PIN Login: ${inputInitialPin.trim().ifBlank { autoGeneratedPinPreview }}",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF166534),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))

    Text(
        text = "Penugasan Kedinasan di Pusdalops:",
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )

    Spacer(modifier = Modifier.height(6.dp))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val roleChoices = remember {
            listOf(
                Triple(OfficerRoles.PENGAWAS, "🏛️ Pengawas BPBD", "Pimpinan pengawasan siaga & koordinasi komando kebijakan bencana"),
                Triple(OfficerRoles.IC, "🚨 IC • Incident Commander (Tanggap Darurat)", "Penugasan komandan penanganan darurat saat status Tanggap Darurat aktif"),
                Triple(OfficerRoles.SKPDB, "🛡️ SKPDB (Tanggap Darurat)", "Penugasan Tim Sistem Komando Penanganan Darurat Bencana (Operasi, Perencanaan, Logistik, Admin)"),
                Triple(OfficerRoles.SEKRETARIS, "📑 Sekretaris", "Koordinasi kesekretariatan, administrasi umum, & tata kelola BPBD"),
                Triple(OfficerRoles.KABID_KL, "🚨 Kabid KL", "Kepala Bidang Kedaruratan dan Logistik penanggulangan bencana"),
                Triple(OfficerRoles.KABID_RR, "🏗️ Kabid RR", "Kepala Bidang Rehabilitasi dan Rekonstruksi pasca bencana"),
                Triple(OfficerRoles.MANAJER, "⭐ Manajer Pusdalops PB", "Kendali operasional, persetujuan laporan ke Kalaksa, & aktivasi Posko TD (Bab II.C.2)"),
                Triple(OfficerRoles.SUPERVISOR, "🛡️ Supervisor BPBD", "Pimpinan regu 4 Operator, evaluasi/penandatangan Laporan Harian Hal. 2 & serah terima piket (Bab II.C.3)"),
                Triple(OfficerRoles.KOORD_ADMINISTRASI, "📋 Koord. Administrasi", "Administrasi umum, SDM, keuangan, & jadwal piket 24/7 (3 shift normal / 2 darurat) (Bab II.C.2)"),
                Triple(OfficerRoles.OPERATOR, "🎧 Operator Pusdalops", "Pantau EWS/BMKG ke Log Book, cross-check, peta/DB, rawat TIK, siapkan Laporan & ajukan QR TTE (Bab II.C.4)"),
                Triple(OfficerRoles.PETUGAS_JAGA, "🛡️ Petugas Jaga Siaga / Piket", "Piket Posko Tanggap Darurat Bencana 24 Jam"),
                Triple(OfficerRoles.PETUGAS_LAPANGAN, "🚜 Staff Logistik / TRC", "Tim Reaksi Cepat evakuasi, penanganan lapangan & logistik")
            )
        }
        roleChoices.forEach { (roleVal, roleTitle, roleDesc) ->
            val isSelected = inputRole == roleVal
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) Color(0xFFEFF6FF) else Color(0xFFF8FAFC),
                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) Color(0xFF2563EB) else Color(0xFFE2E8F0)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onRoleChange(roleVal) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = roleTitle,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Color(0xFF1D4ED8) else Color(0xFF1E293B)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = roleDesc,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                    if (isSelected) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = "Preset Shift Baku (Perka BNPB 15/2012 Bab V.B: 3 Shift Normal / 2 Shift Darurat):",
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFF475569)
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(Perka15PusdalopsStandard.SHIFT_PRESETS_NORMAL_AND_EMERGENCY) { presetShift ->
            val isShiftSelected = inputShift.equals(presetShift, ignoreCase = true)
            FilterChip(
                selected = isShiftSelected,
                onClick = { onShiftChange(presetShift) },
                label = { Text(presetShift, fontSize = 10.5.sp) }
            )
        }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = inputShift,
            onValueChange = onShiftChange,
            label = { Text("Regu / Shift", fontSize = 11.sp) },
            singleLine = true,
            keyboardOptions = formNextKeyboardOptions(),
            keyboardActions = rosterKeyboardActions,
            modifier = Modifier
                .weight(1f)
                .formScrollPadding()
        )
        OutlinedTextField(
            value = inputUnit,
            onValueChange = onUnitChange,
            label = { Text("Unit / Satuan", fontSize = 11.sp) },
            singleLine = true,
            keyboardOptions = formNextKeyboardOptions(),
            keyboardActions = rosterKeyboardActions,
            modifier = Modifier
                .weight(1f)
                .formScrollPadding()
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedTextField(
        value = inputPhone,
        onValueChange = onPhoneChange,
        label = { Text("No. Kontak / Radio HT (Opsional)", fontSize = 11.sp) },
        placeholder = { Text("Contoh: 0812-3456-7890 / Ch-117", fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = formDoneKeyboardOptions(),
        keyboardActions = rosterKeyboardActions,
        modifier = Modifier
            .fillMaxWidth()
            .formScrollPadding()
    )

    if (formError != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = formError,
            color = Color(0xFFDC2626),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun RosterEditPersonnelForm(
    editFullName: String,
    editNip: String,
    editCustomPin: String,
    editRole: String,
    editShift: String,
    editUnit: String,
    editPhone: String,
    editError: String?,
    onFullNameChange: (String) -> Unit,
    onNipChange: (String) -> Unit,
    onCustomPinChange: (String) -> Unit,
    onRoleChange: (String) -> Unit,
    onShiftChange: (String) -> Unit,
    onUnitChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit
) {
    val rosterKeyboardActions = rememberFormKeyboardActions()
    Text(
        text = "Perbarui nama, NIP/No. Reg TRC, jabatan, unit, shift, kontak, atau tetapkan PIN khusus baru. Kosongkan kolom PIN agar PIN pribadi petugas tetap aman dan tidak berubah.",
        fontSize = 11.5.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        lineHeight = 16.sp
    )

    Spacer(modifier = Modifier.height(10.dp))

    OutlinedTextField(
        value = editFullName,
        onValueChange = onFullNameChange,
        label = { Text("Nama Lengkap & Gelar *", fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = formNextKeyboardOptions(),
        keyboardActions = rosterKeyboardActions,
        modifier = Modifier
            .fillMaxWidth()
            .formScrollPadding()
            .testTag("input_edit_personnel_name")
    )

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedTextField(
        value = editNip,
        onValueChange = onNipChange,
        label = { Text("NIP Pegawai ASN / No. Reg TRC *", fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = formNextKeyboardOptions(),
        keyboardActions = rosterKeyboardActions,
        modifier = Modifier
            .fillMaxWidth()
            .formScrollPadding()
            .testTag("input_edit_personnel_nip")
    )

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedTextField(
        value = editCustomPin,
        onValueChange = onCustomPinChange,
        label = { Text("PIN Khusus Baru (Opsional)", fontSize = 11.sp) },
        placeholder = { Text("Kosongkan agar PIN petugas tetap aman (tidak berubah)", fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = formNextKeyboardOptions(),
        keyboardActions = rosterKeyboardActions,
        modifier = Modifier
            .fillMaxWidth()
            .formScrollPadding()
            .testTag("input_edit_personnel_pin")
    )

    Spacer(modifier = Modifier.height(10.dp))

    Text(
        text = "Jabatan / Penugasan Kedinasan:",
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )

    Spacer(modifier = Modifier.height(6.dp))

    val editRolePresets = remember {
        listOf(
            OfficerRoles.PENGAWAS,
            OfficerRoles.IC,
            OfficerRoles.SKPDB,
            OfficerRoles.SEKRETARIS,
            OfficerRoles.KABID_KL,
            OfficerRoles.KABID_RR,
            OfficerRoles.MANAJER,
            OfficerRoles.SUPERVISOR,
            OfficerRoles.KOORD_ADMINISTRASI,
            OfficerRoles.OPERATOR,
            OfficerRoles.PETUGAS_JAGA,
            OfficerRoles.PETUGAS_LAPANGAN
        )
    }
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(editRolePresets) { preset ->
            val selected = editRole.equals(preset, ignoreCase = true)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (selected) OrangePrimary else Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, if (selected) OrangePrimary else Color(0xFFCBD5E1)),
                modifier = Modifier.clickable { onRoleChange(preset) }
            ) {
                Text(
                    text = preset,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) Color.White else Color(0xFF334155),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedTextField(
        value = editRole,
        onValueChange = onRoleChange,
        label = { Text("Jabatan / Peran", fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = formNextKeyboardOptions(),
        keyboardActions = rosterKeyboardActions,
        modifier = Modifier
            .fillMaxWidth()
            .formScrollPadding()
            .testTag("input_edit_personnel_role")
    )

    Spacer(modifier = Modifier.height(8.dp))

    Text(
        text = "Preset Shift Baku (Perka BNPB 15/2012 Bab V.B):",
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color(0xFF475569)
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(Perka15PusdalopsStandard.SHIFT_PRESETS_NORMAL_AND_EMERGENCY) { presetShift ->
            val isShiftSelected = editShift.equals(presetShift, ignoreCase = true)
            FilterChip(
                selected = isShiftSelected,
                onClick = { onShiftChange(presetShift) },
                label = { Text(presetShift, fontSize = 10.5.sp) }
            )
        }
    }

    Spacer(modifier = Modifier.height(6.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = editShift,
            onValueChange = onShiftChange,
            label = { Text("Regu / Shift", fontSize = 11.sp) },
            singleLine = true,
            keyboardOptions = formNextKeyboardOptions(),
            keyboardActions = rosterKeyboardActions,
            modifier = Modifier
                .weight(1f)
                .formScrollPadding()
                .testTag("input_edit_personnel_shift")
        )
        OutlinedTextField(
            value = editUnit,
            onValueChange = onUnitChange,
            label = { Text("Unit / Satuan", fontSize = 11.sp) },
            singleLine = true,
            keyboardOptions = formNextKeyboardOptions(),
            keyboardActions = rosterKeyboardActions,
            modifier = Modifier
                .weight(1f)
                .formScrollPadding()
                .testTag("input_edit_personnel_unit")
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    OutlinedTextField(
        value = editPhone,
        onValueChange = onPhoneChange,
        label = { Text("Nomor HP / WhatsApp / Radio HT", fontSize = 11.sp) },
        singleLine = true,
        keyboardOptions = formDoneKeyboardOptions(),
        keyboardActions = rosterKeyboardActions,
        modifier = Modifier
            .fillMaxWidth()
            .formScrollPadding()
            .testTag("input_edit_personnel_phone")
    )

    if (editError != null) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = editError,
            color = Color(0xFFDC2626),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun RosterDialogFooter(
    rosterMode: Int,
    isSavingPersonnel: Boolean,
    isSavingEdit: Boolean,
    onBackToList: () -> Unit,
    onSubmitAdd: () -> Unit,
    onSubmitEdit: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (rosterMode) {
            1 -> {
                OutlinedButton(
                    onClick = onBackToList,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                ) {
                    Text(
                        text = "Kembali ke Daftar",
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onSubmitAdd,
                    enabled = !isSavingPersonnel,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                    modifier = Modifier
                        .weight(1.15f)
                        .heightIn(min = 44.dp)
                        .testTag("btn_save_manual_personnel")
                ) {
                    Text(
                        text = if (isSavingPersonnel) "Menyimpan..." else "Simpan Personil",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            2 -> {
                OutlinedButton(
                    onClick = onBackToList,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                ) {
                    Text(
                        text = "Batal",
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = onSubmitEdit,
                    enabled = !isSavingEdit,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = OrangePrimary),
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 44.dp)
                        .testTag("btn_save_edit_personnel")
                ) {
                    Text(
                        text = if (isSavingEdit) "Menyimpan..." else "Simpan Perubahan",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            else -> {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text("Selesai", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
