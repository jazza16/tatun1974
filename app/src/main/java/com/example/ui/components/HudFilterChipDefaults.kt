package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Standar warna & bingkai FilterChip kontras tinggi untuk seluruh panel mode Tactical Dark HUD.
 * Mencegah fallback ke skema terang (LightColorScheme.onSurfaceVariant gelap di atas kartu gelap)
 * sehingga tetap terbaca jelas oleh pengguna dengan gangguan penglihatan (rasio kontras tinggi).
 */
object HudFilterChipDefaults {
    val UnselectedContainer = Color(0xFF1E293B)
    val UnselectedLabel = Color(0xFFF1F5F9)
    val UnselectedBorder = Color(0xFF64748B)
    val SelectedLabel = Color.White
    val DefaultAccent = Color(0xFF22D3EE)

    @Composable
    fun colors(accent: Color = DefaultAccent): SelectableChipColors =
        FilterChipDefaults.filterChipColors(
            containerColor = UnselectedContainer,
            labelColor = UnselectedLabel,
            iconColor = Color(0xFFE2E8F0),
            selectedContainerColor = accent.copy(alpha = 0.24f),
            selectedLabelColor = SelectedLabel,
            selectedLeadingIconColor = accent,
            disabledContainerColor = Color(0xFF0F172A),
            disabledLabelColor = Color(0xFF94A3B8)
        )

    @Composable
    fun border(
        selected: Boolean,
        accent: Color = DefaultAccent,
        enabled: Boolean = true
    ): BorderStroke = FilterChipDefaults.filterChipBorder(
        enabled = enabled,
        selected = selected,
        borderColor = UnselectedBorder,
        selectedBorderColor = accent,
        borderWidth = 1.dp,
        selectedBorderWidth = 1.5.dp
    )
}
