package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.MukomukoVolunteerPoskoCatalog
import com.example.data.local.VolunteerEntity
import com.example.data.local.VolunteerPrivacyHelper
import com.example.data.local.VolunteerSkills

/**
 * TAB 2: REGISTRASI RELAWAN (Form Input Offline-First SQLite + Validasi NIK Anti Data Ganda)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VolunteerRegistrationTabContent(
    context: Context,
    existingVolunteers: List<VolunteerEntity>,
    isOnline: Boolean,
    unsyncedLocalCount: Int,
    onDuplicateNikDetected: (String) -> Unit,
    onSubmitRegistration: (
        fullName: String,
        nik: String,
        phone: String,
        organization: String,
        skills: List<String>,
        district: String,
        selfieUri: String?,
        certUri: String?
    ) -> Unit,
    bottomContentPadding: Dp = 64.dp
) {
    var fullName by rememberSaveable { mutableStateOf("") }
    var nik by rememberSaveable { mutableStateOf("") }
    var phoneNumber by rememberSaveable { mutableStateOf("") }
    var organization by rememberSaveable { mutableStateOf("Relawan Individu") }
    var homeDistrict by rememberSaveable { mutableStateOf("Kota Mukomuko") }
    var districtDropdownExpanded by remember { mutableStateOf(false) }

    val selectedSkills = remember {
        mutableStateListOf(VolunteerSkills.SAR)
    }

    var selfiePhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var certificatePhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Cek secara reaktif apakah NIK (16 digit) sudah terdaftar di database / dummy data
    val isDuplicateNikInDb = remember(nik, existingVolunteers) {
        val cleaned = nik.trim()
        cleaned.length == 16 && existingVolunteers.any { it.nik.equals(cleaned, ignoreCase = true) }
    }

    val selfiePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selfiePhotoPath = copyVolunteerPhotoToInternalStorage(context, uri, "selfie")
        }
    }

    val certificatePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            certificatePhotoPath = copyVolunteerPhotoToInternalStorage(context, uri, "cert")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("volunteer_registration_form"),
        contentPadding = PaddingValues(start = 12.dp, top = 10.dp, end = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Banner Jaminan Offline-First SQLite & Primary Key NIK
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isOnline) Color(0xFFECFDF5) else Color(0xFFFFFBEB),
                border = BorderStroke(
                    1.dp,
                    if (isOnline) Color(0xFF10B981) else Color(0xFFF59E0B)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                        contentDescription = null,
                        tint = if (isOnline) Color(0xFF059669) else Color(0xFFD97706),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Validasi NIK Primary Key (Anti Data Ganda) + Offline SQLite",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isOnline) Color(0xFF065F46) else Color(0xFF92400E)
                        )
                        Text(
                            text = "NIK 16 digit berfungsi sebagai Primary Key di SQLite & Cloud Firestore. Pendaftaran NIK ganda otomatis ditolak." +
                                if (unsyncedLocalCount > 0) " ($unsyncedLocalCount antrean lokal siap sinkron)" else "",
                            fontSize = 10.sp,
                            color = if (isOnline) Color(0xFF047857) else Color(0xFFB45309),
                            lineHeight = 14.sp
                        )
                    }
                }
            }
        }

        // Card Form Input Utama
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Formulir Registrasi Relawan Kebencanaan",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "Data NIK (Primary Key) & No. HP Anda dilindungi penyamaran privasi publik. ID Perangkat Anda otomatis ditautkan saat mendaftar sehingga dokumen SPT pribadi hanya dapat diakses dari perangkat ini atau oleh Admin Pusdalops BPBD.",
                            fontSize = 10.5.sp,
                            color = Color(0xFF64748B),
                            lineHeight = 14.sp
                        )
                    }

                    HorizontalDivider(color = Color(0xFFE2E8F0))

                    // 1. Nama Lengkap
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = {
                            fullName = it
                            validationError = null
                        },
                        label = { Text("Nama Lengkap Relawan *") },
                        placeholder = { Text("Contoh: Ahmad Fauzi Pratama") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_volunteer_name")
                    )

                    // 2. NIK (Wajib 16 Digit - Primary Key - Anti Data Ganda)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = nik,
                            onValueChange = { input ->
                                val digitsOnly = input.filter { it.isDigit() }.take(16)
                                nik = digitsOnly
                                if (digitsOnly.length == 16 &&
                                    existingVolunteers.any { it.nik.equals(digitsOnly, ignoreCase = true) }
                                ) {
                                    validationError = VolunteerPrivacyHelper.DUPLICATE_NIK_ALERT_MESSAGE
                                    onDuplicateNikDetected(VolunteerPrivacyHelper.DUPLICATE_NIK_ALERT_MESSAGE)
                                } else {
                                    validationError = null
                                }
                            },
                            isError = isDuplicateNikInDb,
                            label = { Text("NIK (16 Digit - Primary Key Wajib) *") },
                            placeholder = { Text("Masukkan 16 Digit NIK KTP") },
                            supportingText = {
                                if (isDuplicateNikInDb) {
                                    Text(
                                        text = VolunteerPrivacyHelper.DUPLICATE_NIK_ALERT_MESSAGE,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFDC2626)
                                    )
                                } else {
                                    Text(
                                        text = "Terkumpul: ${nik.length}/16 digit • Primary Key Anti Data Ganda • Samaran Publik: ${VolunteerPrivacyHelper.maskNik(nik.ifBlank { "1706000000000000" }, false)}",
                                        fontSize = 10.sp
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_volunteer_nik")
                        )

                        // Tombol bantu uji cepat Validasi Anti Data Ganda
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Uji Validasi Anti Data Ganda:",
                                fontSize = 10.sp,
                                color = Color(0xFF64748B),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Coba NIK Terdaftar (1706011408910001)",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFEA580C),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .clickable {
                                        nik = "1706011408910001"
                                        validationError = VolunteerPrivacyHelper.DUPLICATE_NIK_ALERT_MESSAGE
                                        onDuplicateNikDetected(VolunteerPrivacyHelper.DUPLICATE_NIK_ALERT_MESSAGE)
                                    }
                                    .testTag("btn_test_duplicate_nik")
                            )
                        }
                    }

                    // 3. No. HP / WhatsApp
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { input ->
                            phoneNumber = input.filter { it.isDigit() || it == '+' || it == '-' }.take(16)
                            validationError = null
                        },
                        label = { Text("No. HP / WhatsApp Darurat *") },
                        placeholder = { Text("Contoh: 081278901234") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_volunteer_phone")
                    )

                    // 4. Asal Organisasi / Komunitas
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val isRegisteredPresetOrg = MukomukoVolunteerPoskoCatalog.ORGANIZATION_PRESETS.any {
                            it.equals(organization.trim(), ignoreCase = true)
                        }
                        OutlinedTextField(
                            value = organization,
                            onValueChange = { organization = it },
                            label = { Text("Asal Organisasi / Komunitas *") },
                            placeholder = {
                                Text("Relawan Individu, YAKI INDONESIA, KPS Selagan-Manjunto, FPL (Forum Peduli Lingkungan), PMI, Tagana, dll")
                            },
                            supportingText = {
                                Text(
                                    text = if (isRegisteredPresetOrg) {
                                        "✓ Organisasi / Komunitas Terdaftar di BPBD Kabupaten Mukomuko"
                                    } else {
                                        "Pilih organisasi/komunitas terdaftar di BPBD Mukomuko atau ketik nama komunitas Anda."
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = if (isRegisteredPresetOrg) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isRegisteredPresetOrg) Color(0xFF15803D) else Color(0xFF64748B)
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_volunteer_organization")
                        )

                        Text(
                            text = "Pilihan Cepat Organisasi / Komunitas (Terdaftar di BPBD Mukomuko):",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF475569)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            MukomukoVolunteerPoskoCatalog.ORGANIZATION_PRESETS.forEach { presetOrg ->
                                val selected = organization.equals(presetOrg, ignoreCase = true)
                                FilterChip(
                                    selected = selected,
                                    onClick = { organization = presetOrg },
                                    label = {
                                        Text(
                                            text = presetOrg,
                                            fontSize = 10.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFF0F172A),
                                        selectedLabelColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("chip_org_$presetOrg")
                                )
                            }
                        }
                    }

                    // 5. Kecamatan Domisili / Posko Terdekat
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Kecamatan Domisili / Posko Terdekat:",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { districtDropdownExpanded = true },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Kecamatan $homeDistrict",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = Color(0xFFEA580C)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = districtDropdownExpanded,
                                onDismissRequest = { districtDropdownExpanded = false }
                            ) {
                                MukomukoVolunteerPoskoCatalog.POSKO_LIST.forEach { posko ->
                                    DropdownMenuItem(
                                        text = { Text("${posko.districtName} (${posko.poskoName})", fontSize = 12.sp) },
                                        onClick = {
                                            homeDistrict = posko.districtName
                                            districtDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 6. Pilihan Keahlian (Multi-Select Chips)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Pilihan Keahlian (Multi-select chips - Pilih minimal 1) *",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            VolunteerSkills.ALL_SKILLS.forEach { skill ->
                                val isSelected = selectedSkills.contains(skill)
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) {
                                            selectedSkills.remove(skill)
                                        } else {
                                            selectedSkills.add(skill)
                                        }
                                        validationError = null
                                    },
                                    label = {
                                        Text(
                                            text = skill,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = Color(0xFFEA580C),
                                        selectedLabelColor = Color.White,
                                        selectedLeadingIconColor = Color.White
                                    ),
                                    modifier = Modifier.testTag("chip_skill_$skill")
                                )
                            }
                        }
                    }

                    // 7. Upload Foto Diri & Sertifikat Keahlian (Jika Ada)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Lampiran Dokumen Identitas & Sertifikasi",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VolunteerPhotoUploadCard(
                                title = "Foto Diri Relawan",
                                subtitle = "Wajib / Identitas",
                                photoPath = selfiePhotoPath,
                                onPickPhoto = {
                                    selfiePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onClearPhoto = { selfiePhotoPath = null },
                                testTag = "btn_upload_volunteer_selfie",
                                modifier = Modifier.weight(1f)
                            )

                            VolunteerPhotoUploadCard(
                                title = "Sertifikat Keahlian",
                                subtitle = "Opsional (Jika Ada)",
                                photoPath = certificatePhotoPath,
                                onPickPhoto = {
                                    certificatePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onClearPhoto = { certificatePhotoPath = null },
                                testTag = "btn_upload_volunteer_certificate",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Pesan Validasi Error
                    AnimatedVisibility(visible = !validationError.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, Color(0xFFF87171)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("banner_registration_validation_error")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = Color(0xFFDC2626),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = validationError.orEmpty(),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB91C1C)
                                )
                            }
                        }
                    }

                    // 8. Tombol "Kirim Pendaftaran"
                    Button(
                        onClick = {
                            val cleanedNik = nik.trim()
                            when {
                                cleanedNik.length != 16 || !cleanedNik.all { it.isDigit() } -> {
                                    validationError = "NIK wajib diisi tepat 16 digit angka sesuai KTP."
                                }
                                existingVolunteers.any { it.nik.equals(cleanedNik, ignoreCase = true) } -> {
                                    validationError = VolunteerPrivacyHelper.DUPLICATE_NIK_ALERT_MESSAGE
                                    onDuplicateNikDetected(VolunteerPrivacyHelper.DUPLICATE_NIK_ALERT_MESSAGE)
                                }
                                fullName.trim().length < 3 -> {
                                    validationError = "Nama Lengkap wajib diisi minimal 3 karakter."
                                }
                                phoneNumber.trim().length < 8 -> {
                                    validationError = "Nomor HP / WhatsApp darurat wajib diisi."
                                }
                                selectedSkills.isEmpty() -> {
                                    validationError = "Pilih minimal 1 Keahlian penanganan bencana."
                                }
                                else -> {
                                    onSubmitRegistration(
                                        fullName.trim(),
                                        cleanedNik,
                                        phoneNumber.trim(),
                                        organization.trim().ifBlank { "Relawan Individu" },
                                        selectedSkills.toList(),
                                        homeDistrict,
                                        selfiePhotoPath,
                                        certificatePhotoPath
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_submit_volunteer_registration")
                    ) {
                        Icon(
                            imageVector = Icons.Default.HowToReg,
                            contentDescription = null,
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Kirim Pendaftaran",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VolunteerPhotoUploadCard(
    title: String,
    subtitle: String,
    photoPath: String?,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(
            1.dp,
            if (photoPath != null) Color(0xFF15803D) else Color(0xFFCBD5E1)
        ),
        modifier = modifier
            .clickable { onPickPhoto() }
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!photoPath.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                ) {
                    AsyncImage(
                        model = photoPath,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    IconButton(
                        onClick = onClearPhoto,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(24.dp)
                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Hapus Foto",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFE2E8F0).copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddAPhoto,
                            contentDescription = null,
                            tint = Color(0xFF475569),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Pilih Foto",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF334155),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (photoPath != null) "Lampiran Siap ✓" else subtitle,
                fontSize = 9.5.sp,
                color = if (photoPath != null) Color(0xFF15803D) else Color(0xFF64748B),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
