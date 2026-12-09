package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ContextualSopContent
import com.example.model.SopContextualCatalog
import com.example.model.SopModuleKey

private val SopAccentOrange = Color(0xFFEA580C)
private val SopAccentBlue = Color(0xFF0284C7)

/**
 * Reusable ModalBottomSheet untuk menampilkan In-App SOP & Panduan Kontekstual.
 * Mendukung teks panjang dengan verticalScroll agar tidak terpotong di layar kecil,
 * dilengkapi format poin bernomor yang rapi dan tombol "Mengerti" di bagian bawah.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SopBottomSheet(
    judul: String,
    isiSop: List<String>,
    onDismiss: () -> Unit,
    subJudulPeran: String = "",
    nomorSop: String = "",
    catatanPenting: String? = null,
    isDark: Boolean = isSystemInDarkTheme()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (isDark) Color(0xFF0F172A) else Color(0xFFFFFFFF)
    val cardBg = if (isDark) Color(0xFF1E293B) else Color(0xFFF8FAFC)
    val cardBorder = if (isDark) Color(0xFF334155) else Color(0xFFE2E8F0)
    val primaryText = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val secondaryText = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    val badgeBg = if (isDark) Color(0xFF1E3A5F) else Color(0xFFE0F2FE)
    val badgeText = if (isDark) Color(0xFF38BDF8) else Color(0xFF0369A1)
    val noteBg = if (isDark) Color(0xFF2B1D0E) else Color(0xFFFFF7ED)
    val noteBorder = if (isDark) Color(0xFFEA580C).copy(alpha = 0.55f) else Color(0xFFFDBA74)
    val noteText = if (isDark) Color(0xFFFED7AA) else Color(0xFF9A3412)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        contentColor = primaryText,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        modifier = Modifier.testTag("sop_contextual_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            // 1. Header SOP
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SopAccentOrange.copy(alpha = if (isDark) 0.22f else 0.12f),
                    border = BorderStroke(1.dp, SopAccentOrange.copy(alpha = 0.45f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.MenuBook,
                            contentDescription = "Ikon Panduan SOP",
                            tint = SopAccentOrange,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    if (nomorSop.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeBg
                        ) {
                            Text(
                                text = nomorSop,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = judul,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText,
                        lineHeight = 21.sp,
                        modifier = Modifier.testTag("sop_sheet_title")
                    )
                    if (subJudulPeran.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subJudulPeran,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = secondaryText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = cardBorder)
            Spacer(modifier = Modifier.height(14.dp))

            // 2. Konten Poin SOP yang dapat di-scroll dengan leluasa
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                isiSop.forEachIndexed { index, poin ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SopAccentBlue,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${index + 1}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Text(
                                text = poin,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                color = primaryText,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (!catatanPenting.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = noteBg,
                        border = BorderStroke(1.dp, noteBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.GppMaybe,
                                contentDescription = "Catatan Penting SOP",
                                tint = SopAccentOrange,
                                modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Catatan Kepatuhan",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SopAccentOrange
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = catatanPenting,
                                    fontSize = 12.5.sp,
                                    lineHeight = 18.sp,
                                    color = noteText
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 3. Tombol "Mengerti" di bagian bawah (min 48dp touch target)
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SopAccentOrange,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_sop_mengerti")
            ) {
                Text(
                    text = "Mengerti",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

/**
 * Overload praktis menerima langsung objek [ContextualSopContent].
 */
@Composable
fun SopBottomSheet(
    content: ContextualSopContent,
    onDismiss: () -> Unit,
    isDark: Boolean = isSystemInDarkTheme()
) {
    SopBottomSheet(
        judul = content.judul,
        isiSop = content.poinSop,
        onDismiss = onDismiss,
        subJudulPeran = content.subJudulPeran,
        nomorSop = content.nomorSop,
        catatanPenting = content.catatanPenting,
        isDark = isDark
    )
}

/**
 * Tombol pemicu ikon Info (Icons.Outlined.Info) yang siap dipasang pada AppBar atau Header
 * setiap modul utama. Saat diklik, otomatis membuka [SopBottomSheet] sesuai [moduleKey].
 */
@Composable
fun ContextualSopInfoButton(
    moduleKey: SopModuleKey,
    modifier: Modifier = Modifier,
    iconTint: Color = Color.White,
    containerColor: Color = Color.Transparent,
    buttonSize: Dp = 48.dp,
    iconSize: Dp = 22.dp,
    isDark: Boolean = isSystemInDarkTheme()
) {
    val sopContent = remember(moduleKey) { SopContextualCatalog.get(moduleKey) }
    var showSopSheet by remember(moduleKey) { mutableStateOf(false) }

    if (containerColor != Color.Transparent) {
        Surface(
            shape = CircleShape,
            color = containerColor,
            modifier = modifier.size(buttonSize)
        ) {
            IconButton(
                onClick = { showSopSheet = true },
                modifier = Modifier
                    .size(buttonSize)
                    .testTag("btn_sop_info_${moduleKey.tag}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "Panduan SOP: ${sopContent.judul}",
                    tint = iconTint,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    } else {
        IconButton(
            onClick = { showSopSheet = true },
            modifier = modifier
                .size(buttonSize)
                .testTag("btn_sop_info_${moduleKey.tag}")
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "Panduan SOP: ${sopContent.judul}",
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }
    }

    if (showSopSheet) {
        SopBottomSheet(
            content = sopContent,
            onDismiss = { showSopSheet = false },
            isDark = isDark
        )
    }
}
