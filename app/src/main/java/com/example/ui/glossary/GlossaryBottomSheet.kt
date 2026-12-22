package com.example.ui.glossary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.glossary.GlossaryAudiens
import com.example.data.glossary.GlossaryEntry
import com.example.data.glossary.GlossaryKategori
import com.example.data.glossary.GlossaryRegistry

// Palet Tactical Dark HUD khusus modul Glosarium
internal val GlossaryHudBg = Color(0xFF0B1220)
internal val GlossaryHudCard = Color(0xFF111C2E)
internal val GlossaryHudQuoteBg = Color(0xFF0D1728)
internal val GlossaryHudBorder = Color(0xFF24344D)
internal val GlossaryHudCyan = Color(0xFF38BDF8)
internal val GlossaryHudOrange = Color(0xFFF97316)
internal val GlossaryHudYellow = Color(0xFFFFC400)
internal val GlossaryHudSoftRed = Color(0xFFFB7185)
internal val GlossaryHudGreen = Color(0xFF22C55E)
internal val GlossaryHudPurple = Color(0xFFA855F7)
internal val GlossaryHudMuted = Color(0xFFCBD5E1)
internal val GlossaryHudSubtle = Color(0xFF94A3B8)

internal fun glossaryCategoryColor(kategori: String): Color = when (kategori.uppercase()) {
    GlossaryKategori.TEKNIS, "TEKNIS_APLIKASI" -> GlossaryHudCyan
    GlossaryKategori.KEBENCANAAN -> GlossaryHudOrange
    GlossaryKategori.INSTANSI -> GlossaryHudYellow
    GlossaryKategori.KEMANUSIAAN -> GlossaryHudSoftRed
    GlossaryKategori.DATA -> GlossaryHudGreen
    GlossaryKategori.HUKUM -> GlossaryHudPurple
    else -> GlossaryHudYellow
}

internal fun glossaryCategoryDisplayLabel(kategori: String): String = when (kategori.uppercase()) {
    GlossaryKategori.TEKNIS, "TEKNIS_APLIKASI" -> "TEKNIS_APLIKASI"
    else -> kategori.uppercase()
}

/**
 * ModalBottomSheet detail istilah Glosarium SIPAGAR KITA (Tactical Dark HUD, offline-first).
 * Menampilkan header istilah + badge kategori/audiens, definisi panjang, contoh (italic quote),
 * acuan regulasi, chip "Lihat Juga" tervalidasi terhadap [GlossaryRegistry.all], dan tombol Tutup.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GlossaryBottomSheet(
    entry: GlossaryEntry,
    onDismiss: () -> Unit,
    onEntryClick: (GlossaryEntry) -> Unit = {},
    modifier: Modifier = Modifier,
    onSelectRelated: ((GlossaryEntry) -> Unit)? = null
) {
    var currentEntry by remember(entry.id) { mutableStateOf(entry) }
    val validRelated = remember(currentEntry.id) {
        currentEntry.terkait
            .distinct()
            .mapNotNull { relatedId -> GlossaryRegistry.all[relatedId.trim().uppercase()] }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val categoryColor = glossaryCategoryColor(currentEntry.kategori)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GlossaryHudBg,
        contentColor = Color.White,
        modifier = modifier.testTag("sheet_glossary_${currentEntry.id.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: judul 18sp bold + tombol tutup
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = categoryColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, categoryColor.copy(alpha = 0.55f)),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = "Ikon istilah glosarium",
                            tint = categoryColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = currentEntry.istilah,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 23.sp
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GlossaryBadge(
                            text = glossaryCategoryDisplayLabel(currentEntry.kategori),
                            accent = categoryColor
                        )
                        currentEntry.audiens.forEach { aud ->
                            GlossaryBadge(
                                text = GlossaryAudiens.label(aud).uppercase(),
                                accent = GlossaryHudSubtle,
                                filled = false
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("btn_glossary_sheet_close_icon")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Tutup detail istilah",
                        tint = GlossaryHudSubtle
                    )
                }
            }

            // Divider tipis
            HorizontalDivider(thickness = 0.8.dp, color = GlossaryHudBorder)

            // Definisi panjang (14sp)
            Text(
                text = currentEntry.definisiPanjang,
                color = Color(0xFFE2E8F0),
                fontSize = 14.sp,
                lineHeight = 21.sp
            )

            // Contoh (opsional — quote italic berlatar gelap)
            if (!currentEntry.contoh.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Contoh",
                        color = GlossaryHudCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = GlossaryHudQuoteBg,
                        border = BorderStroke(0.8.dp, GlossaryHudBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .fillMaxHeight()
                                    .background(GlossaryHudCyan.copy(alpha = 0.8f))
                            )
                            Text(
                                text = "\"${currentEntry.contoh.orEmpty()}\"",
                                color = GlossaryHudMuted,
                                fontSize = 13.sp,
                                fontStyle = FontStyle.Italic,
                                lineHeight = 19.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            // Acuan Regulasi (opsional — tag abu-abu)
            if (!currentEntry.acuan.isNullOrBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Acuan Regulasi",
                        color = GlossaryHudSubtle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF1B273B),
                        border = BorderStroke(0.8.dp, Color(0xFF475569))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Gavel,
                                contentDescription = "Acuan regulasi",
                                tint = GlossaryHudSubtle,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = currentEntry.acuan.orEmpty(),
                                color = Color(0xFFE2E8F0),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Lihat Juga (hanya ID valid yang benar-benar ada di GlossaryRegistry)
            if (validRelated.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Link,
                            contentDescription = null,
                            tint = GlossaryHudYellow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Lihat Juga",
                            color = GlossaryHudYellow,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        validRelated.forEach { related ->
                            val relColor = glossaryCategoryColor(related.kategori)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = GlossaryHudCard,
                                border = BorderStroke(1.dp, relColor.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        currentEntry = related
                                        onEntryClick(related)
                                        onSelectRelated?.invoke(related)
                                    }
                                    .testTag("chip_glossary_related_${related.id.lowercase()}")
                            ) {
                                Text(
                                    text = related.istilah,
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.8.dp, color = GlossaryHudBorder)

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GlossaryHudOrange,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_glossary_sheet_close")
            ) {
                Text(
                    text = "Tutup",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
internal fun GlossaryBadge(
    text: String,
    accent: Color,
    filled: Boolean = true
) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = if (filled) accent.copy(alpha = 0.16f) else GlossaryHudCard,
        border = BorderStroke(0.7.dp, accent.copy(alpha = if (filled) 0.55f else 0.4f))
    ) {
        Text(
            text = text,
            color = if (filled) accent else GlossaryHudMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
