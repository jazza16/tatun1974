package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CrossModuleOpsFormatter
import com.example.model.CrossModuleOpsSnapshot

/**
 * Kartu sajian informasi otomatis lintas modul untuk Pimpinan di dalam Form Laporan Harian Pusdalops.
 *
 * - Terisi otomatis saat terjadi Kejadian Bencana / Status Darurat aktif atau data modul tersedia.
 * - **BTT & DSP dikecualikan** secara eksplisit karena tanggung jawab keuangan spesifik.
 * - Data RFL/DVI dan GBV/TPKS hanya memuat **agregat anonim bebas PII** (UU PDP & UU TPKS Ps. 68).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CrossModuleDailyBriefingCard(
    snapshot: CrossModuleOpsSnapshot,
    isMergedIntoReport: Boolean,
    onMergeIntoNarrative: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = snapshot.hasActiveEventOrData
    val accent = if (active) Color(0xFF0F766E) else Color(0xFF64748B)
    val headerBg = if (active) Color(0xFFF0FDFA) else Color(0xFFF8FAFC)

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (active) Color(0xFF5EEAD4) else Color(0xFFCBD5E1)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_cross_module_daily_briefing")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = headerBg,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Hub,
                        contentDescription = "Sajian Informasi Lintas Modul",
                        tint = accent,
                        modifier = Modifier.padding(7.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sajian Lintas Modul untuk Pimpinan",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = if (active) {
                            "Otomatis terhubung (${snapshot.disasterStatus}) • Non-PII"
                        } else {
                            "Standby — aktif otomatis saat ada kejadian/data modul."
                        },
                        fontSize = 11.sp,
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (active) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BriefingPill("Shelter: ${snapshot.totalShelters} (Alert ${snapshot.overcapacityOrWaterAlertShelters})", Color(0xFF1D4ED8))
                    BriefingPill("Kesehatan: ${snapshot.totalHealthDailyReports} • Rujukan: ${snapshot.totalPatientReferrals}", Color(0xFF0369A1))
                    BriefingPill("Dapur: ${snapshot.totalKitchenPortions} porsi • WASH: ${snapshot.totalWashLogs}", Color(0xFF0F766E))
                    BriefingPill("RFL Aktif: ${snapshot.rflActiveMissingCount} • Anak: ${snapshot.rflSeparatedChildrenCount} • DVI: ${snapshot.rflDviReferredCount}", Color(0xFFB45309))
                    BriefingPill("Huntara: ${snapshot.huntaraCompliantCount}/${snapshot.huntaraUnitsCount} layak • Alat Bantu: ${snapshot.disabilityAidsFulfilledQty}/${snapshot.disabilityAidsNeededQty + snapshot.disabilityAidsFulfilledQty}", Color(0xFF6D28D9))
                    BriefingPill("GBV (Anonim): ${snapshot.gbvAggregateReportCount} kasus", Color(0xFF7E22CE))
                    BriefingPill("Ternak: ${snapshot.livestockAliveCount} hidup • Aset: ${snapshot.livelihoodAssetsCount} • Pakan: ${snapshot.feedDistributionsCount}", Color(0xFF15803D))
                    BriefingPill("OPD: ${snapshot.opdCoordinationsCount} • Donasi: ${snapshot.donationRecordsCount} • Rehab: ${snapshot.rehabRecordsCount}", Color(0xFF334155))
                }
            }

            // Catatan Tegas Pengecualian BTT & DSP
            Surface(
                color = Color(0xFFFFFBEB),
                border = BorderStroke(1.dp, Color(0xFFFCD34D)),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = Color(0xFFB45309),
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = CrossModuleOpsFormatter.BTT_DSP_EXCLUSION_NOTE,
                        fontSize = 10.5.sp,
                        color = Color(0xFF92400E),
                        lineHeight = 14.sp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Button(
                onClick = onMergeIntoNarrative,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_sync_cross_module_to_daily_report")
            ) {
                Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isMergedIntoReport) "Perbarui Sajian Lintas Modul di Laporan & PDF" else "Masukkan Sajian Lintas Modul ke Laporan & PDF",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun BriefingPill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
