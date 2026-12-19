package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CrossModuleOpsSnapshot

/**
 * Jalur navigasi & indikator live koordinasi lintas modul di layar Komando TRC.
 * Memudahkan petugas melompat antar-modul yang saling berkaitan (Shelter ↔ Dapur/WASH ↔ RFL/DVI ↔ Huntara/GEDSI ↔ Ternak ↔ OPD)
 * sambil menjaga pemisahan modul keuangan spesifik BTT & DSP.
 */
@Composable
fun CrossModuleCoordinationStrip(
    snapshot: CrossModuleOpsSnapshot,
    selectedTabIndex: Int,
    onJumpToTab: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val links = listOf(
        Triple(8, "Shelter ${snapshot.totalShelters}", Color(0xFF38BDF8)),
        Triple(7, "Medis ${snapshot.totalHealthDailyReports}", Color(0xFF60A5FA)),
        Triple(16, "Dapur/WASH ${snapshot.totalWashLogs}", Color(0xFF2DD4BF)),
        Triple(17, "RFL ${snapshot.rflActiveMissingCount}", Color(0xFFFBBF24)),
        Triple(19, "Huntara ${snapshot.huntaraUnitsCount}", Color(0xFFA78BFA)),
        Triple(20, "Ternak ${snapshot.livestockAliveCount}", Color(0xFF4ADE80)),
        Triple(21, "Destana ${snapshot.destanaCount}", Color(0xFF14B8A6)),
        Triple(22, "Rentan ${snapshot.vulnerableEvacTotalCount}", Color(0xFFF43F5E)),
        Triple(23, "Pasca/DALA", Color(0xFF818CF8)),
        Triple(24, "JITUPASNA ${snapshot.jitupasnaTotalItems}", Color(0xFF818CF8)),
        Triple(25, "R3P/Huntap ${snapshot.r3pHuntapTotalItems}", Color(0xFF2DD4BF)),
        Triple(13, "EWS ${snapshot.ewsActiveAlertCount}/${snapshot.ewsTotalSensors}", Color(0xFF22D3EE)),
        Triple(14, "Rute/SAR ${snapshot.activeRoadBlocksCount}/${snapshot.sarActiveGridsCount}", Color(0xFFF97316)),
        Triple(9, "OPD ${snapshot.opdCoordinationsCount}", Color(0xFF94A3B8)),
        Triple(26, "Eksternal ${snapshot.externalTasksActiveCount}", Color(0xFF22D3EE)),
        Triple(27, "Mesh Relay ${snapshot.meshRelayPendingCount}", Color(0xFFF97316)),
        Triple(28, "DIBI ${snapshot.dibiExportsCount}", Color(0xFF818CF8))
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0A111D))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("strip_cross_module_coordination"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Hub,
            contentDescription = "Koordinasi lintas modul",
            tint = Color(0xFF38BDF8),
            modifier = Modifier.size(16.dp)
        )
        links.forEach { (tabIdx, label, accent) ->
            val selected = selectedTabIndex == tabIdx
            FilterChip(
                selected = selected,
                onClick = { onJumpToTab(tabIdx) },
                label = {
                    Text(
                        text = label,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        softWrap = false
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Color(0xFF132033),
                    selectedContainerColor = accent.copy(alpha = 0.24f),
                    labelColor = Color(0xFFCBD5E1),
                    selectedLabelColor = accent
                ),
                border = BorderStroke(1.dp, if (selected) accent else Color(0xFF334155)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("chip_cross_jump_$tabIdx")
            )
        }
    }
}
