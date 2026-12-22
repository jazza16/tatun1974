package com.example.ui.glossary

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.glossary.GlossaryAudiens
import com.example.data.glossary.GlossaryEntry
import com.example.data.glossary.GlossaryKategori
import com.example.data.glossary.GlossaryProvider
import com.example.data.glossary.GlossaryRegistry

private val categoryOrder: List<String> = listOf(
    GlossaryKategori.TEKNIS,
    GlossaryKategori.KEBENCANAAN,
    GlossaryKategori.INSTANSI,
    GlossaryKategori.KEMANUSIAAN,
    GlossaryKategori.DATA,
    GlossaryKategori.HUKUM
)

/**
 * Layar penuh Glosarium SIPAGAR KITA (Tactical Dark HUD, 100% offline-first).
 * Mendukung pencarian reaktif in-memory, filter kategori & audiens, sticky header per kategori
 * saat kategori = SEMUA, empty state dengan tombol Reset Filter, serta detail [GlossaryBottomSheet].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlossaryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialQuery: String = "",
    initialKategori: String = GlossaryKategori.SEMUA,
    initialAudiens: String = GlossaryAudiens.SEMUA,
    initialEntryId: String? = null
) {
    BackHandler { onBack() }

    var searchQuery by rememberSaveable { mutableStateOf(initialQuery) }
    var selectedKategori by rememberSaveable { mutableStateOf(initialKategori) }
    var selectedAudiens by rememberSaveable { mutableStateOf(initialAudiens) }
    var selectedEntry by remember {
        mutableStateOf(initialEntryId?.let { GlossaryProvider.get(it) })
    }

    val allEntries = remember { GlossaryRegistry.all.values.toList() }

    val filteredEntries by remember(searchQuery, selectedKategori, selectedAudiens, allEntries) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            allEntries
                .filter { entry ->
                    val matchSearch = q.isEmpty() ||
                        entry.istilah.lowercase().contains(q) ||
                        entry.definisiSingkat.lowercase().contains(q) ||
                        entry.definisiPanjang.lowercase().contains(q)
                    val matchKategori = selectedKategori == GlossaryKategori.SEMUA ||
                        entry.kategori.equals(selectedKategori, ignoreCase = true) ||
                        (selectedKategori == "TEKNIS_APLIKASI" && entry.kategori == GlossaryKategori.TEKNIS)
                    val matchAudiens = selectedAudiens == GlossaryAudiens.SEMUA ||
                        entry.audiens.any { it.equals(selectedAudiens, ignoreCase = true) }
                    matchSearch && matchKategori && matchAudiens
                }
                .sortedBy { it.istilah.lowercase() }
        }
    }

    val groupedByCategory by remember(filteredEntries, selectedKategori) {
        derivedStateOf {
            if (selectedKategori != GlossaryKategori.SEMUA) {
                emptyList()
            } else {
                categoryOrder.mapNotNull { cat ->
                    val items = filteredEntries.filter { it.kategori.equals(cat, ignoreCase = true) }
                    if (items.isNotEmpty()) cat to items else null
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GlossaryHudBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("screen_glossary"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("btn_glossary_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Kembali dari Glosarium",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "GLOSARIUM SIPAGAR KITA",
                        color = GlossaryHudYellow,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "Daftar Istilah — Untuk Petugas, Lintas Sektor, dan Masyarakat",
                        color = GlossaryHudMuted,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = GlossaryHudOrange.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, GlossaryHudOrange.copy(alpha = 0.5f)),
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.MenuBook,
                            contentDescription = null,
                            tint = GlossaryHudOrange,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Offline",
                            color = Color(0xFFFED7AA),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = "Cari istilah...",
                        color = GlossaryHudSubtle,
                        fontSize = 13.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Cari istilah",
                        tint = GlossaryHudCyan
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("btn_glossary_clear_search")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Hapus pencarian",
                                tint = GlossaryHudSubtle
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = GlossaryHudCard,
                    unfocusedContainerColor = GlossaryHudCard,
                    focusedBorderColor = GlossaryHudCyan,
                    unfocusedBorderColor = GlossaryHudBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = GlossaryHudYellow
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("input_glossary_search")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Filter chips KATEGORI
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlossaryKategori.all.forEach { kategori ->
                    val isSelected = selectedKategori == kategori
                    val accent = if (kategori == GlossaryKategori.SEMUA) {
                        GlossaryHudYellow
                    } else {
                        glossaryCategoryColor(kategori)
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedKategori = kategori },
                        label = {
                            Text(
                                text = if (kategori == GlossaryKategori.SEMUA) {
                                    "SEMUA"
                                } else {
                                    glossaryCategoryDisplayLabel(kategori)
                                },
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = GlossaryHudCard,
                            labelColor = GlossaryHudMuted,
                            selectedContainerColor = accent.copy(alpha = 0.2f),
                            selectedLabelColor = accent
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = GlossaryHudBorder,
                            selectedBorderColor = accent
                        ),
                        modifier = Modifier.testTag("chip_glossary_kat_${kategori.lowercase()}")
                    )
                }
            }

            // Filter chips AUDIENS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlossaryAudiens.all.forEach { audiens ->
                    val isSelected = selectedAudiens == audiens
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedAudiens = audiens },
                        label = {
                            Text(
                                text = audiens,
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = GlossaryHudQuoteBg,
                            labelColor = GlossaryHudSubtle,
                            selectedContainerColor = GlossaryHudOrange.copy(alpha = 0.2f),
                            selectedLabelColor = Color(0xFFFED7AA)
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = GlossaryHudBorder,
                            selectedBorderColor = GlossaryHudOrange
                        ),
                        modifier = Modifier.testTag("chip_glossary_aud_${audiens.lowercase()}")
                    )
                }
            }

            // Hitungan kecil di atas daftar
            Text(
                text = "${filteredEntries.size} istilah ditemukan",
                color = GlossaryHudSubtle,
                fontSize = 11.5.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            // Empty state atau daftar hasil
            if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SearchOff,
                            contentDescription = "Tidak ada hasil ditemukan",
                            tint = GlossaryHudSubtle,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Tidak ditemukan — coba kata lain atau reset filter",
                            color = GlossaryHudMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                searchQuery = ""
                                selectedKategori = GlossaryKategori.SEMUA
                                selectedAudiens = GlossaryAudiens.SEMUA
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GlossaryHudOrange,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_glossary_reset_filter")
                        ) {
                            Text(
                                text = "Reset Filter",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("list_glossary_entries"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedKategori == GlossaryKategori.SEMUA) {
                        groupedByCategory.forEach { (cat, catEntries) ->
                            stickyHeader(key = "header_$cat") {
                                GlossaryCategoryHeader(
                                    kategori = cat,
                                    count = catEntries.size
                                )
                            }
                            items(catEntries, key = { it.id }) { entry ->
                                GlossaryEntryCard(
                                    entry = entry,
                                    onClick = { selectedEntry = entry }
                                )
                            }
                        }
                    } else {
                        items(filteredEntries, key = { it.id }) { entry ->
                            GlossaryEntryCard(
                                entry = entry,
                                onClick = { selectedEntry = entry }
                            )
                        }
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    selectedEntry?.let { active ->
        GlossaryBottomSheet(
            entry = active,
            onDismiss = { selectedEntry = null },
            onEntryClick = { next -> selectedEntry = next }
        )
    }
}

@Composable
private fun GlossaryCategoryHeader(
    kategori: String,
    count: Int
) {
    val accent = glossaryCategoryColor(kategori)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(GlossaryHudBg)
            .padding(top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(16.dp)
                .background(accent, RoundedCornerShape(2.dp))
        )
        Text(
            text = glossaryCategoryDisplayLabel(kategori),
            color = accent,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp
        )
        Text(
            text = "($count)",
            color = GlossaryHudSubtle,
            fontSize = 11.sp
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GlossaryEntryCard(
    entry: GlossaryEntry,
    onClick: () -> Unit
) {
    val categoryColor = glossaryCategoryColor(entry.kategori)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = GlossaryHudCard,
        border = BorderStroke(1.dp, GlossaryHudBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("card_glossary_${entry.id.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = entry.istilah,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = entry.definisiSingkat,
                    color = GlossaryHudMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GlossaryBadge(
                        text = glossaryCategoryDisplayLabel(entry.kategori),
                        accent = categoryColor
                    )
                    entry.audiens.forEach { aud ->
                        GlossaryBadge(
                            text = GlossaryAudiens.label(aud),
                            accent = GlossaryHudSubtle,
                            filled = false
                        )
                    }
                }
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = GlossaryHudYellow.copy(alpha = 0.85f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
