package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.OfficerAuthManager
import com.example.model.BnpbRegulationRule
import com.example.model.DigitalArchivingRegulationRule
import com.example.model.DisasterRegulationCatalog
import com.example.model.FeatureLegalMapping
import com.example.model.Uu24ArticleRule
import com.example.util.TechnicalArchitecturePdfExporter

/**
 * Komponen Literasi & Perbendaharaan Aturan Penanggulangan Bencana:
 * Memetakan UU No. 24 Tahun 2007 & Peraturan Kepala BNPB ke seluruh Tab, Halaman Fitur,
 * dan Fungsi Operasional Aplikasi SIPAGAR KITA.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisasterLegalRepositorySection(
    isDark: Boolean,
    onNavigateToTab: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val officerAuth = remember { OfficerAuthManager(context) }
    val isOfficerSessionActive = officerAuth.isOfficerLoggedIn()
    val officerName = remember(isOfficerSessionActive) {
        if (isOfficerSessionActive) {
            officerAuth.getOfficerName().ifBlank { "Pusdalops-PB BPBD Kab. Mukomuko" }
        } else {
            ""
        }
    }
    val officerNip = remember(isOfficerSessionActive) {
        if (isOfficerSessionActive) {
            officerAuth.getOfficerBadgeId().ifBlank { "-" }
        } else {
            "-"
        }
    }

    // 0 = Pemetaan Tab & Fitur Aplikasi, 1 = Pasal UU No. 24/2007, 2 = Peraturan Kepala BNPB
    var selectedView by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedKey by remember { mutableStateOf("TAB 0") }

    val cardBg = if (isDark) Color(0xFF17253D) else Color(0xFFF8FAFC)
    val cardBorder = if (isDark) Color(0xFF33496B) else Color(0xFFCBD5E1)
    val accentNavy = if (isDark) Color(0xFF60A5FA) else Color(0xFF1E3A8A)
    val accentGreen = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
    val accentAmber = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    val redAccent = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
    val primaryTextColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val secondaryTextColor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)
    val mutedTextColor = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    val pillBgColor = if (isDark) Color(0xFF283D5E) else Color(0xFFE2E8F0)
    val pillTextColor = if (isDark) Color(0xFFF1F5F9) else Color(0xFF334155)
    val noteBoxBg = if (isDark) Color(0xFF1E3252) else Color(0xFFEFF6FF)

    val q = searchQuery.trim().lowercase()

    val filteredMappings = remember(q) {
        if (q.isBlank()) {
            DisasterRegulationCatalog.featureLegalMappings
        } else {
            DisasterRegulationCatalog.featureLegalMappings.filter {
                it.code.lowercase().contains(q) ||
                    it.featureName.lowercase().contains(q) ||
                    it.functionSummary.lowercase().contains(q) ||
                    it.uu24Articles.lowercase().contains(q) ||
                    it.perkaBnpbRefs.lowercase().contains(q) ||
                    it.additionalLegalRefs.lowercase().contains(q) ||
                    it.literacyNote.lowercase().contains(q)
            }
        }
    }

    val filteredUuArticles = remember(q) {
        if (q.isBlank()) {
            DisasterRegulationCatalog.uu24Articles
        } else {
            DisasterRegulationCatalog.uu24Articles.filter {
                it.articleRef.lowercase().contains(q) ||
                    it.phaseTag.lowercase().contains(q) ||
                    it.title.lowercase().contains(q) ||
                    it.summary.lowercase().contains(q) ||
                    it.sipagarImplementation.lowercase().contains(q)
            }
        }
    }

    val filteredBnpbRules = remember(q) {
        if (q.isBlank()) {
            DisasterRegulationCatalog.bnpbRegulations
        } else {
            DisasterRegulationCatalog.bnpbRegulations.filter {
                it.regulationNumber.lowercase().contains(q) ||
                    it.categoryTag.lowercase().contains(q) ||
                    it.title.lowercase().contains(q) ||
                    it.scopeSummary.lowercase().contains(q) ||
                    it.appliedModules.lowercase().contains(q)
            }
        }
    }

    val filteredArchivingRules = remember(q) {
        if (q.isBlank()) {
            DisasterRegulationCatalog.digitalArchivingRegulations
        } else {
            DisasterRegulationCatalog.digitalArchivingRegulations.filter {
                it.regulationNumber.lowercase().contains(q) ||
                    it.categoryTag.lowercase().contains(q) ||
                    it.title.lowercase().contains(q) ||
                    it.scopeSummary.lowercase().contains(q) ||
                    it.studyAndRationale.lowercase().contains(q) ||
                    it.appliedModules.lowercase().contains(q)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("disaster_legal_repository_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Banner Judul Perbendaharaan Aturan PB
        Surface(
            color = if (isDark) Color(0xFF122138) else Color(0xFFEFF6FF),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.2.dp, accentNavy.copy(alpha = 0.45f)),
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
                    Surface(
                        color = accentNavy.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccountBalance,
                            contentDescription = "Perbendaharaan Hukum Penanggulangan Bencana",
                            tint = accentNavy,
                            modifier = Modifier
                                .padding(7.dp)
                                .size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Perbendaharaan Aturan & Literasi Penanggulangan Bencana",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) Color(0xFF93C5FD) else accentNavy,
                            lineHeight = 18.sp
                        )
                        Text(
                            text = "${DisasterRegulationCatalog.PRIMARY_STATUTE} • Peraturan Kepala BNPB • UU 43/2009 (Kearsipan), UU ITE & SPBE",
                            fontSize = 10.5.sp,
                            color = mutedTextColor,
                            lineHeight = 14.sp
                        )
                    }
                }

                // Ringkasan Statistik Katalog Hukum
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LegalStatBadge(
                        text = "${DisasterRegulationCatalog.featureLegalMappings.size} Tab & Modul Terpetakan",
                        color = accentNavy
                    )
                    LegalStatBadge(
                        text = "${DisasterRegulationCatalog.uu24Articles.size} Gugus Pasal UU 24/2007",
                        color = redAccent
                    )
                    LegalStatBadge(
                        text = "${DisasterRegulationCatalog.bnpbRegulations.size} Perka / Peraturan BNPB",
                        color = accentGreen
                    )
                    LegalStatBadge(
                        text = "${DisasterRegulationCatalog.digitalArchivingRegulations.size} Regulasi Kearsipan & SPBE",
                        color = accentAmber
                    )
                }

                // Tombol Unduh & Bagikan PDF Literasi Dasar Hukum
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            TechnicalArchitecturePdfExporter.exportLegalLiteracyToPdf(
                                context = context,
                                officerName = officerName,
                                officerNip = officerNip,
                                preferDirectView = true
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDark) Color(0xFF2563EB) else Color(0xFF1E3A8A)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_download_legal_literacy_pdf")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Unduh PDF Dasar Hukum PB",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Unduh PDF Aturan",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            TechnicalArchitecturePdfExporter.exportLegalLiteracyToPdf(
                                context = context,
                                officerName = officerName,
                                officerNip = officerNip,
                                preferDirectView = false
                            )
                        },
                        border = BorderStroke(1.dp, accentNavy),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_share_legal_literacy_pdf")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Bagikan PDF Dasar Hukum PB",
                            tint = accentNavy,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Bagikan PDF",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentNavy
                        )
                    }
                }
            }
        }

        // Kolom Pencarian Pasal / Perka / Tab / Fitur
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = "Cari UU 24/2007, Perka BNPB, Kearsipan Digital, SPBE, atau TTE...",
                    fontSize = 12.sp,
                    color = mutedTextColor
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Cari Aturan Penanggulangan Bencana",
                    tint = accentNavy
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Bersihkan Pencarian",
                            tint = mutedTextColor
                        )
                    }
                }
            },
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedTextColor = primaryTextColor,
                unfocusedTextColor = primaryTextColor,
                focusedContainerColor = cardBg,
                unfocusedContainerColor = cardBg,
                focusedBorderColor = accentNavy,
                unfocusedBorderColor = cardBorder,
                cursorColor = accentNavy
            ),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_search_legal_rules")
        )

        // Filter 3 Kategori Literasi
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedView == 0,
                onClick = { selectedView = 0 },
                label = {
                    Text(
                        text = "Pemetaan Tab & Fitur (${filteredMappings.size})",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = cardBg,
                    labelColor = secondaryTextColor,
                    selectedContainerColor = if (isDark) Color(0xFF1E3A8A) else accentNavy.copy(alpha = 0.16f),
                    selectedLabelColor = if (isDark) Color(0xFF93C5FD) else accentNavy
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedView == 0,
                    borderColor = cardBorder,
                    selectedBorderColor = accentNavy
                ),
                modifier = Modifier.testTag("chip_legal_tab_mapping")
            )
            FilterChip(
                selected = selectedView == 1,
                onClick = { selectedView = 1 },
                label = {
                    Text(
                        text = "UU No. 24 Tahun 2007 (${filteredUuArticles.size})",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = cardBg,
                    labelColor = secondaryTextColor,
                    selectedContainerColor = if (isDark) Color(0xFF7F1D1D) else Color(0xFFDC2626).copy(alpha = 0.16f),
                    selectedLabelColor = redAccent
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedView == 1,
                    borderColor = cardBorder,
                    selectedBorderColor = redAccent
                ),
                modifier = Modifier.testTag("chip_legal_uu24")
            )
            FilterChip(
                selected = selectedView == 2,
                onClick = { selectedView = 2 },
                label = {
                    Text(
                        text = "Peraturan Kepala BNPB (${filteredBnpbRules.size})",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = cardBg,
                    labelColor = secondaryTextColor,
                    selectedContainerColor = if (isDark) Color(0xFF14532D) else accentGreen.copy(alpha = 0.16f),
                    selectedLabelColor = accentGreen
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedView == 2,
                    borderColor = cardBorder,
                    selectedBorderColor = accentGreen
                ),
                modifier = Modifier.testTag("chip_legal_perka_bnpb")
            )
            FilterChip(
                selected = selectedView == 3,
                onClick = { selectedView = 3 },
                label = {
                    Text(
                        text = "Kearsipan Digital & SPBE (${filteredArchivingRules.size})",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = cardBg,
                    labelColor = secondaryTextColor,
                    selectedContainerColor = if (isDark) Color(0xFF78350F) else accentAmber.copy(alpha = 0.16f),
                    selectedLabelColor = accentAmber
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedView == 3,
                    borderColor = cardBorder,
                    selectedBorderColor = accentAmber
                ),
                modifier = Modifier.testTag("chip_legal_kearsipan_digital")
            )
        }

        // Daftar Konten Berdasarkan Filter
        when (selectedView) {
            0 -> {
                if (filteredMappings.isEmpty()) {
                    EmptyLegalSearchCard(
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        textColor = secondaryTextColor
                    )
                } else {
                    filteredMappings.forEach { item ->
                        val itemKey = "MAP_${item.code}"
                        val isExpanded = expandedKey == itemKey || expandedKey == item.code || q.isNotBlank()
                        FeatureLegalMappingCard(
                            item = item,
                            isExpanded = isExpanded,
                            onToggle = { expandedKey = if (expandedKey == itemKey) "" else itemKey },
                            onOpenTab = { idx -> onNavigateToTab(idx) },
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            accentNavy = accentNavy,
                            accentGreen = accentGreen,
                            redAccent = redAccent,
                            primaryTextColor = primaryTextColor,
                            secondaryTextColor = secondaryTextColor,
                            pillBgColor = pillBgColor,
                            pillTextColor = pillTextColor,
                            noteBoxBg = noteBoxBg
                        )
                    }
                }
            }

            1 -> {
                if (filteredUuArticles.isEmpty()) {
                    EmptyLegalSearchCard(
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        textColor = secondaryTextColor
                    )
                } else {
                    filteredUuArticles.forEach { art ->
                        val itemKey = "UU_${art.articleRef}"
                        val isExpanded = expandedKey == itemKey || q.isNotBlank()
                        Uu24ArticleCard(
                            article = art,
                            isExpanded = isExpanded,
                            onToggle = { expandedKey = if (expandedKey == itemKey) "" else itemKey },
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            accentNavy = accentNavy,
                            redAccent = redAccent,
                            primaryTextColor = primaryTextColor,
                            secondaryTextColor = secondaryTextColor,
                            noteBoxBg = noteBoxBg
                        )
                    }
                }
            }

            2 -> {
                if (filteredBnpbRules.isEmpty()) {
                    EmptyLegalSearchCard(
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        textColor = secondaryTextColor
                    )
                } else {
                    filteredBnpbRules.forEach { reg ->
                        val itemKey = "BNPB_${reg.regulationNumber}"
                        val isExpanded = expandedKey == itemKey || q.isNotBlank()
                        BnpbRegulationCard(
                            rule = reg,
                            isExpanded = isExpanded,
                            onToggle = { expandedKey = if (expandedKey == itemKey) "" else itemKey },
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            accentGreen = accentGreen,
                            accentAmber = accentAmber,
                            primaryTextColor = primaryTextColor,
                            secondaryTextColor = secondaryTextColor,
                            noteBoxBg = noteBoxBg
                        )
                    }
                }
            }

            else -> {
                if (filteredArchivingRules.isEmpty()) {
                    EmptyLegalSearchCard(
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        textColor = secondaryTextColor
                    )
                } else {
                    filteredArchivingRules.forEach { rule ->
                        val itemKey = "ARSIP_${rule.regulationNumber}"
                        val isExpanded = expandedKey == itemKey || q.isNotBlank()
                        DigitalArchivingRegulationCard(
                            rule = rule,
                            isExpanded = isExpanded,
                            onToggle = { expandedKey = if (expandedKey == itemKey) "" else itemKey },
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            accentAmber = accentAmber,
                            accentNavy = accentNavy,
                            primaryTextColor = primaryTextColor,
                            secondaryTextColor = secondaryTextColor,
                            noteBoxBg = noteBoxBg
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalStatBadge(
    text: String,
    color: Color
) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun EmptyLegalSearchCard(
    cardBg: Color,
    cardBorder: Color,
    textColor: Color
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = "Tidak ditemukan aturan atau fitur yang cocok dengan kata kunci pencarian Anda.",
            fontSize = 12.sp,
            color = textColor,
            modifier = Modifier.padding(14.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeatureLegalMappingCard(
    item: FeatureLegalMapping,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onOpenTab: (Int) -> Unit,
    cardBg: Color,
    cardBorder: Color,
    accentNavy: Color,
    accentGreen: Color,
    redAccent: Color,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    pillBgColor: Color,
    pillTextColor: Color,
    noteBoxBg: Color
) {
    val isMainTab = item.code.startsWith("TAB")
    val badgeColor = if (isMainTab) accentNavy else accentGreen

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(if (isExpanded) 1.4.dp else 1.dp, if (isExpanded) badgeColor else cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggle() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = badgeColor.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = item.code,
                                fontSize = 9.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            color = pillBgColor,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.categoryGroup,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = pillTextColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = item.featureName,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 17.sp,
                        color = primaryTextColor
                    )
                    Text(
                        text = item.uu24Articles,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = redAccent
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Tutup rincian" else "Buka rincian",
                    tint = badgeColor
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = cardBorder)
                    Text(
                        text = "• Fungsi di Aplikasi: ${item.functionSummary}",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = secondaryTextColor
                    )
                    Text(
                        text = "• Dasar UU 24/2007: ${item.uu24Articles}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryTextColor
                    )
                    Text(
                        text = "• Peraturan Kepala BNPB: ${item.perkaBnpbRefs}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentGreen
                    )
                    if (item.additionalLegalRefs.isNotBlank()) {
                        Text(
                            text = "• Regulasi Kearsipan, SPBE & TTE: ${item.additionalLegalRefs}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentNavy
                        )
                    }
                    Surface(
                        color = noteBoxBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Literasi PB: ${item.literacyNote}",
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            color = secondaryTextColor,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    if (item.targetTabIndex != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            OutlinedButton(
                                onClick = { onOpenTab(item.targetTabIndex) },
                                border = BorderStroke(1.dp, badgeColor),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text(
                                    text = "Buka Tab Terkait ↗",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Uu24ArticleCard(
    article: Uu24ArticleRule,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    cardBg: Color,
    cardBorder: Color,
    accentNavy: Color,
    redAccent: Color,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    noteBoxBg: Color
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(if (isExpanded) 1.4.dp else 1.dp, if (isExpanded) redAccent else cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggle() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = redAccent.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = article.articleRef,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = redAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            color = accentNavy.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = article.phaseTag,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentNavy,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = article.title,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 17.sp,
                        color = primaryTextColor
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Tutup pasal" else "Buka pasal",
                    tint = redAccent
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = cardBorder)
                    Text(
                        text = "Substansi UU 24/2007: ${article.summary}",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = secondaryTextColor
                    )
                    Surface(
                        color = noteBoxBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accentNavy.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Penerapan di SIPAGAR KITA: ${article.sipagarImplementation}",
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = primaryTextColor,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BnpbRegulationCard(
    rule: BnpbRegulationRule,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    cardBg: Color,
    cardBorder: Color,
    accentGreen: Color,
    accentAmber: Color,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    noteBoxBg: Color
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(if (isExpanded) 1.4.dp else 1.dp, if (isExpanded) accentGreen else cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggle() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = accentGreen.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = rule.regulationNumber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentGreen,
                                lineHeight = 14.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = accentAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = rule.categoryTag,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentAmber,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = rule.title,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 17.sp,
                        color = primaryTextColor
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Tutup regulasi" else "Buka regulasi",
                    tint = accentGreen
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = cardBorder)
                    Text(
                        text = "Pokok Pengaturan: ${rule.scopeSummary}",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = secondaryTextColor
                    )
                    Surface(
                        color = noteBoxBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accentGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Diterapkan pada Tab/Fitur: ${rule.appliedModules}",
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryTextColor,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DigitalArchivingRegulationCard(
    rule: DigitalArchivingRegulationRule,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    cardBg: Color,
    cardBorder: Color,
    accentAmber: Color,
    accentNavy: Color,
    primaryTextColor: Color,
    secondaryTextColor: Color,
    noteBoxBg: Color
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(if (isExpanded) 1.4.dp else 1.dp, if (isExpanded) accentAmber else cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onToggle() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = accentAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = rule.regulationNumber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentAmber,
                                lineHeight = 14.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = accentNavy.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = rule.categoryTag,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = accentNavy,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = rule.title,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 17.sp,
                        color = primaryTextColor
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Tutup regulasi kearsipan" else "Buka regulasi kearsipan",
                    tint = accentAmber
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HorizontalDivider(color = cardBorder)
                    Text(
                        text = "Pokok Pengaturan: ${rule.scopeSummary}",
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        color = secondaryTextColor
                    )
                    Surface(
                        color = noteBoxBg,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, accentAmber.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = rule.studyAndRationale,
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = primaryTextColor,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Text(
                        text = "• Diterapkan pada Fitur: ${rule.appliedModules}",
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentNavy
                    )
                }
            }
        }
    }
}

/**
 * Dialog Modal Penuh untuk membaca & mengunduh Perbendaharaan Aturan Penanggulangan Bencana
 * (UU No. 24 Tahun 2007 & Peraturan Kepala BNPB) dari Menu Info Aplikasi (`i`).
 */
@Composable
fun DisasterLegalRepositoryDialog(
    isDark: Boolean,
    onNavigateToTab: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val dialogSurfaceColor = if (isDark) Color(0xFF0B1528) else Color(0xFFFFFFFF)
    val dialogBorderColor = if (isDark) Color(0xFF38BDF8) else Color(0xFF93C5FD)

    BalancedModalDialog(
        onDismissRequest = onDismiss,
        horizontalMargin = 10.dp,
        extraVerticalMargin = 8.dp,
        maxWidth = 640.dp
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = dialogSurfaceColor,
            border = BorderStroke(1.5.dp, dialogBorderColor),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0F2547))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = "Literasi Dasar Hukum PB",
                            tint = Color(0xFF93C5FD),
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Literasi & Dasar Hukum PB",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "UU 24/2007, Perka BNPB, Kearsipan Digital & SPBE",
                                fontSize = 11.sp,
                                color = Color(0xFFBFDBFE)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("btn_close_legal_literacy_dialog")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Tutup Dialog Dasar Hukum",
                            tint = Color.White
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 28.dp)
                ) {
                    item {
                        DisasterLegalRepositorySection(
                            isDark = isDark,
                            onNavigateToTab = { tabIdx ->
                                onDismiss()
                                onNavigateToTab(tabIdx)
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Dialog Rincian Dasar Hukum Khusus untuk 1 Tab atau 1 Modul Operasional
 * (dipicu dari Card Keselarasan di masing-masing Tab atau Badge Aturan di Ruang Kerja).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeatureLegalDetailDialog(
    mapping: FeatureLegalMapping,
    isDark: Boolean,
    onOpenFullRepository: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val dialogContainerColor = if (isDark) Color(0xFF111D33) else Color(0xFFFFFFFF)
    val primaryTextColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val secondaryTextColor = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E293B)
    val pillBgColor = if (isDark) Color(0xFF283D5E) else Color(0xFFE2E8F0)
    val pillTextColor = if (isDark) Color(0xFFF1F5F9) else Color(0xFF334155)
    val accentNavy = if (isDark) Color(0xFF60A5FA) else Color(0xFF1E3A8A)
    val accentGreen = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
    val redAccent = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogContainerColor,
        titleContentColor = primaryTextColor,
        textContentColor = secondaryTextColor,
        icon = {
            Icon(
                imageVector = Icons.Default.Gavel,
                contentDescription = "Landasan Hukum Penanggulangan Bencana",
                tint = accentNavy
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = accentNavy.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = mapping.code,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentNavy,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = pillBgColor,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = mapping.categoryGroup,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pillTextColor,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = mapping.featureName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 20.sp,
                    color = primaryTextColor
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = if (isDark) Color(0xFF3B1821) else redAccent.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, redAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "UNDANG-UNDANG NO. 24 TAHUN 2007",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = redAccent
                        )
                        Text(
                            text = mapping.uu24Articles,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryTextColor
                        )
                    }
                }

                Surface(
                    color = if (isDark) Color(0xFF132F23) else accentGreen.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, accentGreen.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "PERATURAN KEPALA / PERATURAN BNPB",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentGreen
                        )
                        Text(
                            text = mapping.perkaBnpbRefs,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryTextColor
                        )
                    }
                }

                if (mapping.additionalLegalRefs.isNotBlank()) {
                    Surface(
                        color = if (isDark) Color(0xFF2B2112) else Color(0xFFFFFBEB),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "KEARSIPAN DIGITAL, SPBE, ITE & TATA NASKAH DINAS",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
                            )
                            Text(
                                text = mapping.additionalLegalRefs,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryTextColor
                            )
                        }
                    }
                }

                Text(
                    text = "Fungsi Operasional:\n${mapping.functionSummary}",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = secondaryTextColor
                )

                Surface(
                    color = if (isDark) Color(0xFF1E3252) else accentNavy.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, accentNavy.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Literasi PB: ${mapping.literacyNote}",
                        fontSize = 11.sp,
                        lineHeight = 15.5.sp,
                        color = secondaryTextColor,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            if (onOpenFullRepository != null) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenFullRepository()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDark) Color(0xFF2563EB) else Color(0xFF1E3A8A)
                    )
                ) {
                    Text(
                        text = "Katalog Lengkap ↗",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("Tutup")
                }
            }
        },
        dismissButton = {
            if (onOpenFullRepository != null) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = "Tutup",
                        color = accentNavy,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    )
}

/**
 * Badge ringkas 1 baris untuk Modul Operasional di Ruang Kerja (ICS, TRC, Logistik, DaLA,
 * Relawan, Sirene, Konsol Pusdalops) & Panduan Evakuasi. Saat diketuk membuka rincian pasal
 * UU No. 24 Tahun 2007 & Peraturan Kepala BNPB terkait tanpa memenuhi layar utama.
 */
@Composable
fun OperationalLegalBasisBadge(
    moduleCode: String,
    isDark: Boolean = true,
    onNavigateToTab: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val mapping = remember(moduleCode) {
        DisasterRegulationCatalog.findMappingByCode(moduleCode)
    } ?: return

    var showDetailDialog by remember { mutableStateOf(false) }
    var showFullRepoDialog by remember { mutableStateOf(false) }

    val bgColor = if (isDark) Color(0xFF11223D) else Color(0xFFEFF6FF)
    val borderColor = if (isDark) Color(0xFF3B82F6).copy(alpha = 0.55f) else Color(0xFF1E3A8A).copy(alpha = 0.35f)
    val textColor = if (isDark) Color(0xFF93C5FD) else Color(0xFF1E3A8A)
    val pillBg = if (isDark) Color(0xFF1E3A8A) else Color(0xFF1E3A8A)

    val compactSummary = remember(mapping) {
        val shortUu = mapping.uu24Articles
            .replace("UU No. 24 Tahun 2007", "UU 24/2007")
        val shortExtra = mapping.additionalLegalRefs
            .substringBefore("•")
            .trim()
        val shortPerka = mapping.perkaBnpbRefs
            .substringBefore("(")
            .trim()
        if (shortExtra.isNotBlank()) {
            "$shortUu • $shortExtra • $shortPerka"
        } else {
            "$shortUu • $shortPerka"
        }
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .clickable { showDetailDialog = true }
            .testTag("badge_legal_${moduleCode.lowercase().replace(" ", "_")}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Gavel,
                contentDescription = "Dasar Hukum $moduleCode",
                tint = textColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = compactSummary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                lineHeight = 13.5.sp,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = pillBg,
                shape = RoundedCornerShape(5.dp)
            ) {
                Text(
                    text = "Aturan ↗",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }

    if (showDetailDialog) {
        FeatureLegalDetailDialog(
            mapping = mapping,
            isDark = isDark,
            onOpenFullRepository = { showFullRepoDialog = true },
            onDismiss = { showDetailDialog = false }
        )
    }

    if (showFullRepoDialog) {
        DisasterLegalRepositoryDialog(
            isDark = isDark,
            onNavigateToTab = { tabIdx ->
                showFullRepoDialog = false
                onNavigateToTab?.invoke(tabIdx)
            },
            onDismiss = { showFullRepoDialog = false }
        )
    }
}

