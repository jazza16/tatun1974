package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.api.BmkgHotspotMonthlyRelease
import com.example.data.api.BmkgOfficialHotspotReleaseSummary
import com.example.data.repository.KarhutlaHotspotRepository
import com.example.model.District
import com.example.model.MukomukoDistricts
import com.example.ui.theme.OrangePrimary

// Official BMKG Signature Palette (Navy Atmosphere Blue, Ocean Blue, Emerald Climatology Green, Solar Gold)
private val BmkgNavyBlue = Color(0xFF003B73)
private val BmkgOceanBlue = Color(0xFF0077B6)
private val BmkgEmeraldGreen = Color(0xFF00994C)
private val BmkgSolarGold = Color(0xFFFACC15)

private enum class BmkgReleaseYearFilter(val label: String) {
    ALL_SINCE_2025("Semua (2025–Kini)"),
    YEAR_2025("Thn 2025"),
    YEAR_CURRENT("2026–Kini")
}

private enum class BmkgReleaseDetailMode(val label: String) {
    MONTHLY_BULLETIN("Rincian Bulanan"),
    DISTRICT_DISTRIBUTION("Sebaran Kecamatan")
}

/**
 * Payload autofill tindak lanjut titik panas dari Rilis Resmi Hotspot BMKG / Sipongi
 * ke Form Laporan Warga atau Form Laporan Harian / Log BPBD.
 */
data class HotspotFollowUpDraft(
    val requestId: Long = System.currentTimeMillis(),
    val disasterTypeCitizen: String = "Kebakaran Hutan & Lahan (Karhutla)",
    val disasterTypeDailyForm: String = "Kebakaran Hutan & Lahan",
    val primaryDistrictName: String,
    val dominantSubDistrictsText: String,
    val releaseDateText: String,
    val hotspotCount: Int,
    val isHighConfidenceOnly: Boolean,
    val bulletinCode: String,
    val periodLabel: String,
    val descriptionText: String
)

private fun resolvePrimaryMukomukoDistrictName(
    dominantSubDistricts: String,
    fallbackDistrict: District
): String {
    val tokens = dominantSubDistricts
        .split(",", "/", "&", ";")
        .map { it.trim().removePrefix("Kec.").removePrefix("Kecamatan").trim() }
        .filter { it.isNotBlank() }

    for (token in tokens) {
        val exact = MukomukoDistricts.list.firstOrNull {
            it.name.equals(token, ignoreCase = true)
        }
        if (exact != null) return exact.name
    }
    for (token in tokens) {
        val partial = MukomukoDistricts.list.firstOrNull {
            token.contains(it.name, ignoreCase = true) || it.name.contains(token, ignoreCase = true)
        }
        if (partial != null) return partial.name
    }
    return fallbackDistrict.name.ifBlank { "Kota Mukomuko" }
}

private fun buildHotspotFollowUpDraft(
    dominantSubDistricts: String,
    releaseDateFormatted: String,
    periodLabel: String,
    bulletinCode: String,
    totalCount: Int,
    highConfidenceCount: Int,
    isHighConfidenceOnly: Boolean,
    fallbackDistrict: District
): HotspotFollowUpDraft {
    val cleanDate = releaseDateFormatted.substringBefore(",").trim().ifBlank { periodLabel }
    val cleanDominant = dominantSubDistricts.trim().ifBlank { fallbackDistrict.name }
    val primaryDistrict = resolvePrimaryMukomukoDistrictName(cleanDominant, fallbackDistrict)
    val effectiveCount = if (isHighConfidenceOnly) highConfidenceCount else totalCount
    val description = if (isHighConfidenceOnly) {
        "Berdasarkan Rilis Sipongi BMKG tanggal $cleanDate ($periodLabel, No. $bulletinCode), terdapat $effectiveCount titik panas kategori Tinggi (High Confidence >80%) yang dominan di Kec. $cleanDominant."
    } else {
        "Berdasarkan Rilis Sipongi BMKG tanggal $cleanDate ($periodLabel, No. $bulletinCode), terdapat $effectiveCount titik panas (High Conf >80%: $highConfidenceCount titik) yang dominan di Kec. $cleanDominant."
    }
    return HotspotFollowUpDraft(
        requestId = System.currentTimeMillis(),
        primaryDistrictName = primaryDistrict,
        dominantSubDistrictsText = cleanDominant,
        releaseDateText = cleanDate,
        hotspotCount = effectiveCount,
        isHighConfidenceOnly = isHighConfidenceOnly,
        bulletinCode = bulletinCode,
        periodLabel = periodLabel,
        descriptionText = description
    )
}

/**
 * Compact & Illustrated BMKG Official Hotspot Release Card (2025 – Saat Ini):
 * - Uses BMKG signature blue-green colors & custom atmospheric/climatology wave illustration
 *   on the "BMKG Stasiun Klimatologi Bengkulu & Satelit Cuaca Sipongi" strip with minimal footprint.
 * - Supports High Confidence (>80%) filtering & quick "Tindak Lanjuti" autofill to Laporan Warga / Log BPBD.
 */
@Composable
fun BmkgOfficialHotspotReleaseCard(
    currentDistrict: District,
    isDark: Boolean = false,
    onFollowUpHotspot: ((HotspotFollowUpDraft) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val repository = remember { KarhutlaHotspotRepository(context) }
    val isOfficerSessionActive = remember(context, onFollowUpHotspot) {
        com.example.data.local.OfficerAuthManager(context).isOfficerLoggedIn()
    }
    val effectiveOnFollowUpHotspot = if (isOfficerSessionActive) onFollowUpHotspot else null

    var releaseSummary by remember { mutableStateOf<BmkgOfficialHotspotReleaseSummary?>(null) }
    var selectedYearFilter by remember { mutableStateOf(BmkgReleaseYearFilter.ALL_SINCE_2025) }
    var onlyHighConfidence by remember { mutableStateOf(false) }
    var selectedDetailMode by remember { mutableStateOf(BmkgReleaseDetailMode.MONTHLY_BULLETIN) }
    var selectedMonthIndex by remember { mutableIntStateOf(-1) }
    var showAllRows by remember { mutableStateOf(false) }

    val jan2025EpochUtc = 1735689600_000L
    val liveHotspotsSince2025 by remember {
        repository.observeHotspotsSince(jan2025EpochUtc)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(liveHotspotsSince2025.size) {
        releaseSummary = repository.getOfficialBmkgReleaseSummarySince2025(forceRefresh = false)
    }

    val summary = releaseSummary
    // Subtle BMKG blue-green tinted card surface instead of stark plain white
    val containerBg = if (isDark) Color(0xFF0B1727) else Color(0xFFF2F9F9)
    val borderColor = if (isDark) BmkgEmeraldGreen.copy(alpha = 0.45f) else BmkgOceanBlue.copy(alpha = 0.35f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bmkg_official_hotspot_release_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = containerBg),
        border = BorderStroke(1.2.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // 1. COMPACT HEADER: Full Title & Subtitle (No refresh button blocking the text)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(BmkgNavyBlue, BmkgEmeraldGreen)
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Radar,
                        contentDescription = "Rilis Resmi Hotspot BMKG",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rilis Resmi Hotspot BMKG (2025 – Saat Ini)",
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Rekapitulasi Temuan Titik Panas Kab. Mukomuko • Update Berkala",
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        color = if (isDark) Color(0xFF38BDF8) else BmkgOceanBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(7.dp))

            if (summary != null) {
                // 2. COMPACT ILLUSTRATED BMKG STATION BANNER ("BMKG Stasiun Klimatologi Bengkulu & Satelit Cuaca Sipongi")
                // Uses BMKG signature Blue-Emerald gradient + atmospheric/earth wave illustration, without logo
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    BmkgNavyBlue,
                                    BmkgOceanBlue,
                                    BmkgEmeraldGreen
                                )
                            )
                        )
                        .drawBehind {
                            // Subtle BMKG decorative atmospheric & climatology wave arcs + satellite orbit lines
                            val w = size.width
                            val h = size.height
                            val wavePath1 = Path().apply {
                                moveTo(w * 0.55f, h)
                                cubicTo(w * 0.68f, h * 0.15f, w * 0.82f, h * 0.85f, w, h * 0.1f)
                            }
                            drawPath(
                                path = wavePath1,
                                color = Color.White.copy(alpha = 0.14f),
                                style = Stroke(width = 2.dp.toPx())
                            )
                            val wavePath2 = Path().apply {
                                moveTo(w * 0.40f, 0f)
                                cubicTo(w * 0.60f, h * 0.75f, w * 0.78f, h * 0.20f, w, h * 0.90f)
                            }
                            drawPath(
                                path = wavePath2,
                                color = BmkgSolarGold.copy(alpha = 0.22f),
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = h * 0.85f,
                                center = Offset(w * 0.92f, h * 0.2f)
                            )
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("bmkg_station_illustrated_banner")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = summary.issuingStation,
                            fontSize = 10.5.sp,
                            lineHeight = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = summary.bulletinReferenceCode,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = BmkgSolarGold,
                                maxLines = 1
                            )
                            Text(
                                text = "•",
                                fontSize = 9.sp,
                                color = Color.White.copy(alpha = 0.75f)
                            )
                            Text(
                                text = "Rilis: ${summary.releaseFormattedWib}",
                                fontSize = 9.sp,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                    }

                    ContextualSopInfoButton(
                        moduleKey = com.example.model.SopModuleKey.KARHUTLA,
                        iconTint = Color.White,
                        buttonSize = 30.dp,
                        iconSize = 20.dp,
                        isDark = isDark,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 3. COMPACT CUMULATIVE SUMMARY METRICS (2025 - PRESENT)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BmkgReleaseMetricBox(
                        title = "Total 2025–Kini",
                        value = "${summary.cumulativeTotalSince2025}",
                        subtitle = "Akumulasi Titik",
                        accentColor = BmkgOceanBlue,
                        isDark = isDark,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    BmkgReleaseMetricBox(
                        title = "Rilis Thn 2025",
                        value = "${summary.total2025Count}",
                        subtitle = "Jan–Des 2025",
                        accentColor = BmkgEmeraldGreen,
                        isDark = isDark,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    BmkgReleaseMetricBox(
                        title = "Thn 2026–Kini",
                        value = "${summary.total2026ToDateCount}",
                        subtitle = "Rilis Berjalan",
                        accentColor = OrangePrimary,
                        isDark = isDark,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    BmkgReleaseMetricBox(
                        title = "Kategori Tinggi",
                        value = "${summary.highConfidenceTotal}",
                        subtitle = "High Conf.",
                        accentColor = Color(0xFFDC2626),
                        isDark = isDark,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 4. COMPACT YEAR FILTER PILLS, HIGH-CONFIDENCE FILTER CHIP & CHART
                val yearFilteredMonths = remember(summary.monthlyReleases, selectedYearFilter) {
                    when (selectedYearFilter) {
                        BmkgReleaseYearFilter.ALL_SINCE_2025 -> summary.monthlyReleases
                        BmkgReleaseYearFilter.YEAR_2025 -> summary.monthlyReleases.filter { it.year == 2025 }
                        BmkgReleaseYearFilter.YEAR_CURRENT -> summary.monthlyReleases.filter { it.year >= 2026 }
                    }
                }
                val displayedMonths = remember(yearFilteredMonths, onlyHighConfidence) {
                    if (onlyHighConfidence) {
                        yearFilteredMonths.filter { it.highConfidenceCount > 0 }
                    } else {
                        yearFilteredMonths
                    }
                }

                Surface(
                    color = if (isDark) Color(0xFF132338) else Color(0xFFE6F4F1).copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (onlyHighConfidence) Color(0xFFDC2626).copy(alpha = 0.45f)
                        else if (isDark) Color(0xFF1E3A5F)
                        else BmkgOceanBlue.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bmkg_release_monthly_chart_box")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        // Baris 1: Judul Grafik & Indikator Skala Puncak (Sejajar & Tidak Bertabrakan)
                        val maxMonthlyCount = (displayedMonths.maxOfOrNull { month ->
                            if (onlyHighConfidence) month.highConfidenceCount else month.totalHotspots
                        } ?: 1).coerceAtLeast(1)
                        val midMonthlyCount = (maxMonthlyCount / 2).coerceAtLeast(1)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (onlyHighConfidence) Icons.Default.LocalFireDepartment else Icons.Default.BarChart,
                                    contentDescription = null,
                                    tint = if (onlyHighConfidence) Color(0xFFDC2626) else BmkgOceanBlue,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (onlyHighConfidence) {
                                        "Tren High Conf (>80%) (${displayedMonths.size} Bln)"
                                    } else {
                                        "Tren Bulanan (${displayedMonths.size} Bln)"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Surface(
                                color = if (onlyHighConfidence) Color(0xFFDC2626).copy(alpha = 0.14f) else BmkgOceanBlue.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (onlyHighConfidence) Color(0xFFDC2626).copy(alpha = 0.4f) else BmkgOceanBlue.copy(alpha = 0.35f)
                                )
                            ) {
                                Text(
                                    text = if (onlyHighConfidence) "Maks: $maxMonthlyCount High" else "Maks: $maxMonthlyCount Titik",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (onlyHighConfidence) Color(0xFFDC2626) else if (isDark) Color(0xFF38BDF8) else BmkgNavyBlue,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Baris 2: Filter Periode Tahun (Horizontal Rata & Single-Line tanpa Terpotong "Ki"/"ni")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BmkgReleaseYearFilter.entries.forEach { filter ->
                                val selected = selectedYearFilter == filter
                                Surface(
                                    color = if (selected) BmkgOceanBlue else Color.Transparent,
                                    shape = RoundedCornerShape(7.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) BmkgOceanBlue else BmkgOceanBlue.copy(alpha = 0.45f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            selectedYearFilter = filter
                                            selectedMonthIndex = -1
                                        }
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = filter.label,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Baris 2B: Chip Toggle Filter High Confidence (>80%) di atas Grafik
                        FilterChip(
                            selected = onlyHighConfidence,
                            onClick = {
                                onlyHighConfidence = !onlyHighConfidence
                                selectedMonthIndex = -1
                            },
                            label = {
                                Text(
                                    text = "Hanya Tampilkan High Conf (>80%)",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (onlyHighConfidence) Icons.Default.Check else Icons.Default.LocalFireDepartment,
                                    contentDescription = "Filter kategori tinggi di atas 80 persen",
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFDC2626),
                                selectedLabelColor = Color.White,
                                selectedLeadingIconColor = Color.White,
                                containerColor = if (isDark) Color(0xFF0B1727) else Color.White.copy(alpha = 0.9f),
                                labelColor = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                iconColor = Color(0xFFDC2626)
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = onlyHighConfidence,
                                borderColor = Color(0xFFDC2626).copy(alpha = 0.5f),
                                selectedBorderColor = Color(0xFFB91C1C)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chip_filter_high_confidence")
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Baris 3: Area Grafik Batang + Sumbu Y yang Sejajar dan Rapi
                        if (displayedMonths.isEmpty()) {
                            Surface(
                                color = if (isDark) Color(0xFF0B1727) else Color.White.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.8.dp, Color(0xFFDC2626).copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Tidak ada titik panas kategori Tinggi (>80%) pada periode terpilih.",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 18.dp)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                // Sumbu Y (Kiri): Label Skala Sejajar (Maks, Tengah, 0) dengan lebar tetap agar tidak menumpuk
                                Column(
                                    modifier = Modifier
                                        .widthIn(min = 26.dp)
                                        .fillMaxHeight()
                                        .padding(top = 4.dp, bottom = 16.dp, end = 6.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        text = "$maxMonthlyCount",
                                        fontSize = 8.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = "$midMonthlyCount",
                                        fontSize = 8.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = "0",
                                        fontSize = 8.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                // Garis pembatas vertikal Sumbu Y
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .padding(top = 4.dp, bottom = 16.dp)
                                        .background(
                                            if (onlyHighConfidence) Color(0xFFDC2626).copy(alpha = 0.35f)
                                            else BmkgOceanBlue.copy(alpha = 0.28f)
                                        )
                                )

                                Spacer(modifier = Modifier.width(6.dp))

                                // Deretan Batang Bulanan (Scrollable dengan Padding Kanan Cukup)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(end = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Bottom
                                ) {
                                    displayedMonths.forEachIndexed { idx, monthItem ->
                                        val isSelectedBar = selectedMonthIndex == idx
                                        val barValue = if (onlyHighConfidence) monthItem.highConfidenceCount else monthItem.totalHotspots
                                        val ratio = (barValue.toFloat() / maxMonthlyCount.toFloat()).coerceIn(0.15f, 1f)
                                        val barBrush = when {
                                            isSelectedBar -> Brush.verticalGradient(listOf(OrangePrimary, Color(0xFFDC2626)))
                                            onlyHighConfidence -> Brush.verticalGradient(listOf(Color(0xFFEF4444), Color(0xFF991B1B)))
                                            monthItem.year >= 2026 -> Brush.verticalGradient(listOf(BmkgEmeraldGreen, BmkgOceanBlue))
                                            else -> Brush.verticalGradient(listOf(BmkgOceanBlue, BmkgNavyBlue))
                                        }

                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Bottom,
                                            modifier = Modifier
                                                .width(36.dp)
                                                .fillMaxHeight()
                                                .clickable {
                                                    selectedMonthIndex = if (selectedMonthIndex == idx) -1 else idx
                                                }
                                        ) {
                                            Text(
                                                text = "$barValue",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = when {
                                                    isSelectedBar -> OrangePrimary
                                                    onlyHighConfidence -> Color(0xFFDC2626)
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Box(
                                                modifier = Modifier
                                                    .width(20.dp)
                                                    .fillMaxHeight(ratio * 0.66f)
                                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                                    .background(barBrush)
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = monthItem.periodCode.substringAfter("-").let { m ->
                                                    "$m/'${monthItem.year.toString().takeLast(2)}"
                                                },
                                                fontSize = 8.5.sp,
                                                fontWeight = if (isSelectedBar) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Highlighted Month Compact Strip + Tombol Aksi Cepat "Tindak Lanjuti"
                        val highlightedMonth: BmkgHotspotMonthlyRelease? =
                            displayedMonths.getOrNull(selectedMonthIndex) ?: displayedMonths.lastOrNull()

                        if (highlightedMonth != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                color = if (isDark) Color(0xFF0B1727) else Color.White.copy(alpha = 0.92f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (onlyHighConfidence) Color(0xFFDC2626).copy(alpha = 0.45f)
                                    else BmkgEmeraldGreen.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${highlightedMonth.monthName} (${highlightedMonth.releaseBulletinNumber})",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            ConfidenceMiniPill("H:${highlightedMonth.highConfidenceCount}", Color(0xFFDC2626))
                                            if (!onlyHighConfidence) {
                                                ConfidenceMiniPill("N:${highlightedMonth.nominalConfidenceCount}", Color(0xFFEA580C))
                                                ConfidenceMiniPill("L:${highlightedMonth.lowConfidenceCount}", Color(0xFFD97706))
                                            } else {
                                                ConfidenceMiniPill("High >80%", Color(0xFF991B1B))
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Dominan: Kec. ${highlightedMonth.dominantSubDistricts} • Verifikasi Darat: ${highlightedMonth.verifiedGroundCount}",
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (effectiveOnFollowUpHotspot != null) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            HotspotFollowUpActionChip(
                                                onClick = {
                                                    effectiveOnFollowUpHotspot(
                                                        buildHotspotFollowUpDraft(
                                                            dominantSubDistricts = highlightedMonth.dominantSubDistricts,
                                                            releaseDateFormatted = summary.releaseFormattedWib,
                                                            periodLabel = highlightedMonth.monthName,
                                                            bulletinCode = highlightedMonth.releaseBulletinNumber,
                                                            totalCount = highlightedMonth.totalHotspots,
                                                            highConfidenceCount = highlightedMonth.highConfidenceCount,
                                                            isHighConfidenceOnly = onlyHighConfidence,
                                                            fallbackDistrict = currentDistrict
                                                        )
                                                    )
                                                },
                                                modifier = Modifier.testTag("btn_tindak_lanjuti_hotspot_highlight")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 5. COMPACT VIEW MODE TOGGLE & EXPANDABLE LIST
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BmkgReleaseDetailMode.entries.forEach { mode ->
                        val isSelected = selectedDetailMode == mode
                        Surface(
                            color = if (isSelected) BmkgNavyBlue else Color.Transparent,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) BmkgNavyBlue else BmkgOceanBlue.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedDetailMode = mode }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (mode == BmkgReleaseDetailMode.MONTHLY_BULLETIN) {
                                        Icons.Default.Analytics
                                    } else {
                                        Icons.Default.LocationOn
                                    },
                                    contentDescription = null,
                                    tint = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = mode.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Surface(
                        color = BmkgEmeraldGreen.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.8.dp, BmkgEmeraldGreen.copy(alpha = 0.5f)),
                        modifier = Modifier.clickable { showAllRows = !showAllRows }
                    ) {
                        Text(
                            text = if (showAllRows) "Ringkas" else "Semua",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = BmkgEmeraldGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                val rowLimit = if (showAllRows) 12 else 4
                if (selectedDetailMode == BmkgReleaseDetailMode.MONTHLY_BULLETIN) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        displayedMonths.reversed().take(rowLimit).forEach { item ->
                            Surface(
                                color = if (isDark) Color(0xFF132338) else Color.White.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (onlyHighConfidence) Color(0xFFDC2626).copy(alpha = 0.5f)
                                    else if (item.isCurrentPeriodLive) BmkgEmeraldGreen
                                    else if (isDark) Color(0xFF1E3A5F) else Color(0xFFCBD5E1)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = item.monthName,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = item.releaseBulletinNumber,
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = BmkgOceanBlue,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            ConfidenceMiniPill("H:${item.highConfidenceCount}", Color(0xFFDC2626))
                                            if (!onlyHighConfidence) {
                                                ConfidenceMiniPill("N:${item.nominalConfidenceCount}", Color(0xFFEA580C))
                                            }
                                            Surface(
                                                color = if (onlyHighConfidence) Color(0xFFDC2626) else BmkgOceanBlue,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = if (onlyHighConfidence) "${item.highConfidenceCount} High" else "${item.totalHotspots} Titik",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Dominan: Kec. ${item.dominantSubDistricts}",
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f),
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (effectiveOnFollowUpHotspot != null) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            HotspotFollowUpActionChip(
                                                onClick = {
                                                    effectiveOnFollowUpHotspot(
                                                        buildHotspotFollowUpDraft(
                                                            dominantSubDistricts = item.dominantSubDistricts,
                                                            releaseDateFormatted = summary.releaseFormattedWib,
                                                            periodLabel = item.monthName,
                                                            bulletinCode = item.releaseBulletinNumber,
                                                            totalCount = item.totalHotspots,
                                                            highConfidenceCount = item.highConfidenceCount,
                                                            isHighConfidenceOnly = onlyHighConfidence,
                                                            fallbackDistrict = currentDistrict
                                                        )
                                                    )
                                                },
                                                modifier = Modifier.testTag("btn_tindak_lanjuti_hotspot_${item.periodCode}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val displayedDistrictRecaps = remember(summary.districtRecaps, displayedMonths, onlyHighConfidence) {
                        if (!onlyHighConfidence) {
                            summary.districtRecaps
                        } else {
                            val highDominantJoined = displayedMonths.joinToString(",") { it.dominantSubDistricts }
                            val matched = summary.districtRecaps.filter { recap ->
                                highDominantJoined.contains(recap.subDistrictName, ignoreCase = true)
                            }
                            matched.ifEmpty { summary.districtRecaps.filter { it.totalCount > 0 } }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        displayedDistrictRecaps.take(rowLimit).forEach { distRecap ->
                            val isCurrentDistrict = distRecap.subDistrictName.equals(currentDistrict.name, ignoreCase = true)
                            Surface(
                                color = if (isCurrentDistrict) BmkgEmeraldGreen.copy(alpha = 0.14f)
                                else if (isDark) Color(0xFF132338) else Color.White.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (onlyHighConfidence) Color(0xFFDC2626).copy(alpha = 0.45f)
                                    else if (isCurrentDistrict) BmkgEmeraldGreen
                                    else if (isDark) Color(0xFF1E3A5F) else Color(0xFFCBD5E1)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Kec. ${distRecap.subDistrictName}" +
                                                if (isCurrentDistrict) " (Aktif)" else "",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (onlyHighConfidence) {
                                                ConfidenceMiniPill("Prioritas >80%", Color(0xFFDC2626))
                                            } else {
                                                ConfidenceMiniPill("'25:${distRecap.count2025}", BmkgNavyBlue)
                                                ConfidenceMiniPill("'26:${distRecap.count2026ToDate}", BmkgEmeraldGreen)
                                            }
                                            Surface(
                                                color = if (onlyHighConfidence) Color(0xFFDC2626) else BmkgOceanBlue,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "Σ ${distRecap.totalCount}",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = distRecap.highRiskZone,
                                            fontSize = 9.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (effectiveOnFollowUpHotspot != null) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            HotspotFollowUpActionChip(
                                                onClick = {
                                                    effectiveOnFollowUpHotspot(
                                                        buildHotspotFollowUpDraft(
                                                            dominantSubDistricts = distRecap.subDistrictName,
                                                            releaseDateFormatted = summary.releaseFormattedWib,
                                                            periodLabel = "Rekap Sebaran Kecamatan",
                                                            bulletinCode = summary.bulletinReferenceCode,
                                                            totalCount = distRecap.totalCount,
                                                            highConfidenceCount = summary.highConfidenceTotal.coerceAtMost(distRecap.totalCount),
                                                            isHighConfidenceOnly = onlyHighConfidence,
                                                            fallbackDistrict = currentDistrict
                                                        )
                                                    )
                                                },
                                                modifier = Modifier.testTag("btn_tindak_lanjuti_dist_${distRecap.subDistrictName}")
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
    }
}

@Composable
private fun BmkgReleaseMetricBox(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (isDark) Color(0xFF132338) else Color.White.copy(alpha = 0.88f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.38f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                fontSize = 8.5.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Text(
                text = subtitle,
                fontSize = 8.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ConfidenceMiniPill(
    text: String,
    color: Color
) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(5.dp),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = text,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = color,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
        )
    }
}

@Composable
private fun HotspotFollowUpActionChip(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = OrangePrimary,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(0.8.dp, Color(0xFFC2410C)),
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "Tindak Lanjuti Titik Panas",
                tint = Color.White,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = "Tindak Lanjuti",
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

