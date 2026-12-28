package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.NikAidDistributionRecord
import com.example.util.MukomukoNikValidator
import com.example.util.NikRegionStatus
import com.example.util.NikValidationResult

private val NikValidGreen = Color(0xFF16A34A)
private val NikValidGreenBg = Color(0xFF052E16)
private val NikAlertRed = Color(0xFFDC2626)
private val NikAlertRedBg = Color(0xFF450A0A)
private val NikWarnAmber = Color(0xFFF59E0B)
private val NikWarnAmberBg = Color(0xFF451A03)
private val NikNeutralBg = Color(0xFF0F172A)

/**
 * Panel verifikasi real-time kode wilayah NIK Kemendagri 170601–170615 (15 Kecamatan Kab. Mukomuko)
 * beserta pengaman ketat KTP luar daerah (tolak default atau izin bersyarat wajib audit domisili).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NikKemendagriLiveStatusPanel(
    nikInput: String,
    validation: NikValidationResult,
    allowNonMukomukoOverride: Boolean,
    onAllowNonMukomukoChange: (Boolean) -> Unit,
    selectedVerifierRole: String,
    onSelectVerifierRole: (String) -> Unit,
    domicileReason: String,
    onDomicileReasonChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (validation.status) {
        NikRegionStatus.INCOMPLETE -> {
            val previewHint = buildIncompleteNikHint(nikInput)
            val isBadMukomukoPrefix = nikInput.length >= 6 &&
                nikInput.startsWith(MukomukoNikValidator.MUKOMUKO_PREFIX_4) &&
                MukomukoNikValidator.getMukomukoDistrictName(nikInput.take(6)) == null
            val isOutsidePrefix = nikInput.length >= 4 &&
                !nikInput.startsWith(MukomukoNikValidator.MUKOMUKO_PREFIX_4)

            val borderColor = when {
                isBadMukomukoPrefix -> NikAlertRed.copy(alpha = 0.8f)
                isOutsidePrefix -> NikWarnAmber.copy(alpha = 0.7f)
                else -> Color(0xFF334155)
            }
            val textColor = when {
                isBadMukomukoPrefix -> Color(0xFFFCA5A5)
                isOutsidePrefix -> Color(0xFFFDE68A)
                else -> Color(0xFF94A3B8)
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = NikNeutralBg,
                border = BorderStroke(1.dp, borderColor),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("panel_nik_incomplete_hint")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isBadMukomukoPrefix || isOutsidePrefix) Icons.Default.Warning else Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = previewHint,
                        fontSize = 11.sp,
                        color = textColor,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        NikRegionStatus.VALID_MUKOMUKO -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = NikValidGreenBg,
                border = BorderStroke(1.5.dp, NikValidGreen),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("panel_nik_mukomuko_verified")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = "KTP Mukomuko Terverifikasi",
                            tint = Color(0xFF4ADE80),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "KTP KAB. MUKOMUKO TERVERIFIKASI (${validation.regionCode6})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF86EFAC)
                        )
                    }
                    Text(
                        text = validation.regionSummaryLabel,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        validation.gender?.let { gender ->
                            NikMetaBadge(
                                text = gender,
                                bgColor = Color(0xFF14532D),
                                textColor = Color(0xFFBBF7D0)
                            )
                        }
                        validation.birthDateLabel?.let { dob ->
                            NikMetaBadge(
                                text = "Lahir (NIK): $dob",
                                bgColor = Color(0xFF14532D),
                                textColor = Color(0xFFBBF7D0)
                            )
                        }
                        NikMetaBadge(
                            text = "Kode Kemendagri • Siap API PKS Disdukcapil",
                            bgColor = Color(0xFF0F172A),
                            textColor = Color(0xFF7DD3FC)
                        )
                    }
                }
            }
        }

        NikRegionStatus.INVALID_STRUCTURE -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = NikAlertRedBg,
                border = BorderStroke(1.5.dp, NikAlertRed),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("panel_nik_invalid_structure")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Struktur NIK Tidak Valid",
                        tint = Color(0xFFFCA5A5),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "STRUKTUR NIK KEMENDAGRI TIDAK VALID",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFCA5A5)
                        )
                        Text(
                            text = validation.errorMessage
                                ?: "Periksa kembali 16 digit NIK sesuai KTP-el / KK asli.",
                            fontSize = 11.sp,
                            color = Color.White,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }

        NikRegionStatus.VALID_OUTSIDE_MUKOMUKO -> {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = NikWarnAmberBg,
                border = BorderStroke(1.5.dp, NikWarnAmber),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("panel_nik_outside_mukomuko")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = "Peringatan KTP Luar Daerah",
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "PENGAMAN KTP LUAR KAB. MUKOMUKO (NON-1706)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFDE68A)
                        )
                    }
                    Text(
                        text = "${validation.regionSummaryLabel} • ${validation.gender.orEmpty()} (${validation.birthDateLabel.orEmpty()}). Secara default sistem MENOLAK distribusi di luar KTP Kab. Mukomuko (170601–170615).",
                        fontSize = 11.sp,
                        color = Color.White,
                        lineHeight = 15.sp
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF1E293B),
                        border = BorderStroke(
                            1.dp,
                            if (allowNonMukomukoOverride) NikWarnAmber else Color(0xFF475569)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Izinkan Bantuan Bersyarat (Audit Domisili)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "Khusus warga berdomisili / korban terdampak di Mukomuko (UU 24/2007)",
                                    fontSize = 10.sp,
                                    color = Color(0xFFCBD5E1),
                                    lineHeight = 13.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = allowNonMukomukoOverride,
                                onCheckedChange = onAllowNonMukomukoChange,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = NikWarnAmber
                                ),
                                modifier = Modifier.testTag("switch_allow_non_mukomuko_nik")
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = allowNonMukomukoOverride,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Pilih Dasar Verifikasi Wilayah (Wajib):",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFDE68A)
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                MukomukoNikValidator.NON_MUKOMUKO_VERIFIER_OPTIONS.forEachIndexed { idx, option ->
                                    val selected = selectedVerifierRole == option
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectVerifierRole(option) },
                                        label = {
                                            Text(
                                                text = option,
                                                fontSize = 10.5.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = NikWarnAmber,
                                            selectedLabelColor = Color(0xFF0F172A),
                                            containerColor = Color(0xFF1E293B),
                                            labelColor = Color(0xFFE2E8F0)
                                        ),
                                        modifier = Modifier.testTag("chip_domicile_verifier_$idx")
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = domicileReason,
                                onValueChange = onDomicileReasonChange,
                                label = {
                                    Text(
                                        "Alamat Domisili Mukomuko & Nama Verifikator (Wajib min. 10 karakter)",
                                        fontSize = 10.5.sp
                                    )
                                },
                                placeholder = {
                                    Text(
                                        "Contoh: Domisili Desa Koto Jaya RT 02, dikonfirmasi Kades setempat",
                                        fontSize = 11.sp,
                                        color = Color(0xFF64748B)
                                    )
                                },
                                supportingText = {
                                    val len = domicileReason.trim().length
                                    Text(
                                        text = if (len >= 10) "✓ Siap dicatat di Berita Acara & Log Audit ($len karakter)"
                                        else "Minimal 10 karakter untuk jejak audit BPK/Inspektorat ($len/10)",
                                        fontSize = 10.sp,
                                        color = if (len >= 10) Color(0xFF86EFAC) else Color(0xFFFDE68A)
                                    )
                                },
                                minLines = 2,
                                maxLines = 3,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedLabelColor = Color(0xFFFBBF24),
                                    unfocusedLabelColor = Color(0xFFFDE68A),
                                    focusedBorderColor = NikWarnAmber,
                                    unfocusedBorderColor = Color(0xFF92400E)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_non_mukomuko_domicile_reason")
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Lencana status verifikasi wilayah Kemendagri untuk setiap baris Log Audit Distribusi Bantuan.
 */
@Composable
fun NikRegionAuditBadge(
    record: NikAidDistributionRecord,
    modifier: Modifier = Modifier
) {
    val labelText = record.originRegionLabel.ifBlank {
        if (record.isEmergencyInitialAction) {
            record.beneficiaryVillageOrAddress.ifBlank { "Wilayah Terdampak Mukomuko" }
        } else if (record.isMukomukoNik) {
            "Kab. Mukomuko (${record.originRegionCode.ifBlank { record.recipientNik.take(6) }})"
        } else {
            "KTP Luar Daerah (${record.originRegionCode.ifBlank { record.recipientNik.take(6) }})"
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (record.isEmergencyInitialAction) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = NikWarnAmberBg,
                border = BorderStroke(1.dp, NikWarnAmber.copy(alpha = 0.85f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Tindakan Awal Darurat (Non-Scan e-KTP) • ${record.recipientCountPersons} Jiwa • ${record.beneficiaryVillageOrAddress.ifBlank { labelText }}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFDE68A)
                    )
                }
            }

            if (record.isUnregisteredEmergencyItem) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color(0xFF172554),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.7f))
                ) {
                    Text(
                        text = "Item Non-Register • ${record.unregisteredItemSource.ifBlank { "Pengadaan Darurat" }}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFBAE6FD),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (record.emergencyUrgencyReason.isNotBlank()) {
                Text(
                    text = "Alasan Mendesak: ${record.emergencyUrgencyReason}",
                    fontSize = 10.5.sp,
                    color = Color(0xFFFED7AA),
                    lineHeight = 14.sp
                )
            }
        } else {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (record.isMukomukoNik) NikValidGreenBg else NikWarnAmberBg,
                border = BorderStroke(
                    1.dp,
                    if (record.isMukomukoNik) NikValidGreen.copy(alpha = 0.7f) else NikWarnAmber.copy(alpha = 0.8f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (record.isMukomukoNik) Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = null,
                        tint = if (record.isMukomukoNik) Color(0xFF4ADE80) else Color(0xFFFBBF24),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (record.isMukomukoNik) {
                            "KTP Mukomuko • $labelText"
                        } else {
                            "KTP Luar Daerah (Bersyarat) • $labelText"
                        },
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (record.isMukomukoNik) Color(0xFF86EFAC) else Color(0xFFFDE68A)
                    )
                }
            }
        }

        if (record.isVerifiedByKtpScan) {
            val scanSourceText = when (record.ktpScanSource) {
                "SCAN_FOTO_EKTP" -> "Terkunci Scan Foto e-KTP (Anti-Manual)"
                else -> "Terkunci Scan Kamera e-KTP (Anti-Manual)"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = scanSourceText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF7DD3FC)
                )
            }
        }

        if (!record.isEmergencyInitialAction && !record.isMukomukoNik && record.nonMukomukoDomicileReason.isNotBlank()) {
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = "Audit Domisili [${record.domicileVerifierRole.ifBlank { "Verifikasi Posko" }}]: ${record.nonMukomukoDomicileReason}",
                fontSize = 10.5.sp,
                color = Color(0xFFFDE68A),
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun NikMetaBadge(
    text: String,
    bgColor: Color,
    textColor: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

private fun buildIncompleteNikHint(nikInput: String): String {
    if (nikInput.isEmpty()) {
        return "Validasi otomatis kode wilayah Kab. Mukomuko (170601–170615 • 15 Kecamatan) & pengaman KTP luar daerah."
    }
    if (nikInput.length >= 6 && nikInput.startsWith(MukomukoNikValidator.MUKOMUKO_PREFIX_4)) {
        val code6 = nikInput.take(6)
        val kec = MukomukoNikValidator.getMukomukoDistrictName(code6)
        return if (kec != null) {
            "Terdeteksi: Kec. $kec, Kab. Mukomuko ($code6) • Lengkapi ${nikInput.length}/16 digit."
        } else {
            "Kode '$code6' bukan kecamatan resmi Mukomuko! Rentang resmi hanya 170601–170615 (${nikInput.length}/16 digit)."
        }
    }
    if (nikInput.length >= 4 && !nikInput.startsWith(MukomukoNikValidator.MUKOMUKO_PREFIX_4)) {
        return "Prefix '${nikInput.take(4)}' terdeteksi di luar Kab. Mukomuko (1706) • Lengkapi ${nikInput.length}/16 digit untuk verifikasi pengaman KTP luar daerah."
    }
    return "Progres NIK: ${nikInput.length}/16 digit • Standar KTP Kab. Mukomuko diawali 170601–170615."
}
