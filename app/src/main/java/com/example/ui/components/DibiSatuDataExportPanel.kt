package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DibiExportAuditEntity
import com.example.data.repository.CrossModuleOpsAggregator
import com.example.data.repository.DibiSatuDataExportManager
import com.example.model.CrossModuleOpsSnapshot
import com.example.model.DibiExportFormat
import com.example.model.DibiHazardCode
import com.example.model.DibiSatuDataLegalBasisCatalog
import com.example.model.DibiSatuDataMapper
import com.example.model.MukomukoKemendagriCodeCatalog
import kotlinx.coroutines.launch

private val DibiVoid = Color(0xFF070B12)
private val DibiSurface = Color(0xFF0F172A)
private val DibiCard = Color(0xFF162033)
private val DibiBorder = Color(0xFF283548)
private val DibiIndigo = Color(0xFF818CF8)
private val DibiCyan = Color(0xFF22D3EE)
private val DibiGreen = Color(0xFF22C55E)
private val DibiAmber = Color(0xFFFBBF24)
private val DibiSlate = Color(0xFF94A3B8)

@Composable
fun DibiSatuDataExportPanel(
    officerName: String,
    officerNip: String,
    officerRole: String,
    incidentId: String = "ACTIVE_INCIDENT"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val manager = remember(context) { DibiSatuDataExportManager.createDefault(context) }
    val snapshot by remember(context) {
        CrossModuleOpsAggregator.observeSnapshot(context)
    }.collectAsStateWithLifecycle(initialValue = CrossModuleOpsSnapshot())
    val exportLogs by manager.observeExports().collectAsStateWithLifecycle(initialValue = emptyList())

    var subTab by remember { mutableIntStateOf(0) } // 0=Ekspor, 1=Kode & Pratinjau, 2=Audit & Hukum
    var selectedDistrict by remember { mutableStateOf("Kota Mukomuko") }
    var selectedHazard by remember { mutableStateOf(DibiHazardCode.BANJIR) }
    var selectedFormat by remember { mutableStateOf(DibiExportFormat.JSON_SATUDATA) }
    var lastPreviewContent by remember { mutableStateOf("") }

    val payload = remember(snapshot, incidentId, selectedDistrict, selectedHazard, officerNip) {
        manager.buildPayloadFromSnapshot(snapshot, incidentId, selectedDistrict, selectedHazard, officerNip)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DibiVoid)
            .testTag("panel_dibi_satudata_export"),
        contentPadding = PaddingValues(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = DibiSurface),
                border = BorderStroke(1.2.dp, DibiIndigo),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(DibiIndigo.copy(alpha = 0.16f))
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = "Ekspor DIBI BNPB", tint = DibiIndigo)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "EKSPOR DIBI BNPB & SATU DATA",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace,
                                color = DibiIndigo
                            )
                            Text(
                                text = "Mapper ${DibiSatuDataMapper.MAPPER_VERSION} • Kode Kemendagri 17.06 • Non-PII SSOT",
                                fontSize = 9.5.sp,
                                color = DibiSlate
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                    ) {
                        DibiStatBox("KODE WILAYAH", payload.districtCode, DibiCyan, Modifier.weight(1f).fillMaxHeight())
                        DibiStatBox("KODE DIBI", selectedHazard.code, DibiAmber, Modifier.weight(1f).fillMaxHeight())
                        DibiStatBox("RIWAYAT", "${exportLogs.size}x", DibiGreen, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Ekspor SSOT", "Pratinjau & Kode", "Audit & Hukum").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = subTab == idx,
                        onClick = { subTab = idx },
                        label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                        colors = HudFilterChipDefaults.colors(accent = DibiIndigo),
                        border = HudFilterChipDefaults.border(selected = subTab == idx, accent = DibiIndigo),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("tab_dibi_sub_$idx")
                    )
                }
            }
        }

        when (subTab) {
            0 -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DibiSurface,
                        border = BorderStroke(1.dp, DibiBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("1. Pilih Kecamatan (Kepmendagri 100.1.1-6117/2022)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = DibiCyan)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MukomukoKemendagriCodeCatalog.DISTRICT_CODES.keys.forEach { dist ->
                                    FilterChip(
                                        selected = selectedDistrict == dist,
                                        onClick = { selectedDistrict = dist },
                                        label = { Text(dist, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                                        colors = HudFilterChipDefaults.colors(accent = DibiCyan),
                                        border = HudFilterChipDefaults.border(selected = selectedDistrict == dist, accent = DibiCyan),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            Text("2. Taksonomi Kejadian DIBI BNPB", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = DibiAmber)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DibiHazardCode.entries.forEach { hz ->
                                    FilterChip(
                                        selected = selectedHazard == hz,
                                        onClick = { selectedHazard = hz },
                                        label = { Text("${hz.code} ${hz.label}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                                        colors = HudFilterChipDefaults.colors(accent = DibiAmber),
                                        border = HudFilterChipDefaults.border(selected = selectedHazard == hz, accent = DibiAmber),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            Text("3. Format Ekspor Standar", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = DibiGreen)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DibiExportFormat.entries.forEach { fmt ->
                                    FilterChip(
                                        selected = selectedFormat == fmt,
                                        onClick = { selectedFormat = fmt },
                                        label = { Text(fmt.label, fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                                        colors = HudFilterChipDefaults.colors(accent = DibiGreen),
                                        border = HudFilterChipDefaults.border(selected = selectedFormat == fmt, accent = DibiGreen),
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("chip_dibi_fmt_${fmt.extension}")
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = DibiCard,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Ringkasan SSOT Non-PII:\nShelter: ${payload.activeShelters} • RFL Aktif/Reuni: ${payload.activeMissingPersons}/${payload.reunitedPersons} • SAR: ${payload.sarFoundVictims}\nJITUPASNA Damage/Loss: ${payload.jitupasnaDamageItems}/${payload.jitupasnaLossItems} • R3P: ${payload.r3pProgramCount} • Huntap: ${payload.huntapCompletedUnits}/${payload.huntapTargetUnits}\nDestana/SPAB: ${payload.destanaCount}/${payload.spabCount} • EWS: ${payload.ewsSensorCount} • Blokade: ${payload.activeRoadBlocksCount}",
                                    fontSize = 9.5.sp,
                                    color = Color(0xFFE2E8F0),
                                    lineHeight = 14.sp,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        scope.launch {
                                            manager.generateAndAuditExport(
                                                context = context,
                                                payload = payload,
                                                format = selectedFormat,
                                                officerName = officerName,
                                                officerNip = officerNip,
                                                officerRole = officerRole
                                            ).onSuccess { res ->
                                                lastPreviewContent = res.content
                                                Toast.makeText(
                                                    context,
                                                    "Ekspor ${res.auditEntity.exportId} selesai (${res.auditEntity.fileSizeBytes} B • SHA-256 tercatat).",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, err.message ?: "Ekspor gagal", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DibiIndigo),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_generate_dibi_export")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Generate & Audit", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val shareText = lastPreviewContent.ifBlank { DibiSatuDataMapper.toJson(payload) }
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "DIBI_${payload.districtCode}_${selectedHazard.code}")
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "Bagikan Ekspor DIBI BNPB"))
                                    },
                                    border = BorderStroke(1.dp, DibiCyan),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_share_dibi_export")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Bagikan ekspor DIBI", tint = DibiCyan, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                val preview = when (selectedFormat) {
                    DibiExportFormat.JSON_SATUDATA -> DibiSatuDataMapper.toJson(payload)
                    DibiExportFormat.CSV_EXCEL_DIBI -> DibiSatuDataMapper.toCsv(payload)
                    DibiExportFormat.XML_DIBI_BNPB -> DibiSatuDataMapper.toXml(payload)
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DibiCard,
                        border = BorderStroke(1.dp, DibiCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = preview,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFE2E8F0),
                            lineHeight = 13.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            2 -> {
                items(exportLogs, key = { it.exportId }) { log ->
                    DibiAuditCard(log)
                }
                item {
                    Text(
                        text = "DASAR HUKUM INTEROPERABILITAS & KEARSIPAN",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        color = DibiIndigo
                    )
                }
                items(DibiSatuDataLegalBasisCatalog.ALL_REGULATIONS, key = { it.id }) { reg ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DibiCard,
                        border = BorderStroke(1.dp, DibiBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${reg.regulationNumber} — ${reg.title}", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(reg.keyProvision, fontSize = 9.5.sp, color = DibiSlate, lineHeight = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DibiStatBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(10.dp), color = DibiCard, border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)), modifier = modifier) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(label, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = accent, maxLines = 1)
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, color = Color.White, maxLines = 1)
        }
    }
}

@Composable
private fun DibiAuditCard(log: DibiExportAuditEntity) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = DibiSurface,
        border = BorderStroke(1.dp, DibiGreen.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${log.exportId} • ${log.formatCode}", fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, color = DibiIndigo)
                Text(log.syncStatus, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = DibiGreen)
            }
            Text("Wilayah: ${log.kemendagriCode} (${log.districtName}) • DIBI ${log.hazardCode}", fontSize = 9.5.sp, color = DibiCyan)
            Text(log.recordSummaryNonPii, fontSize = 9.5.sp, color = Color(0xFFCBD5E1))
            Text("SHA-256: ${log.sha256Checksum.take(18)}... • ${log.fileSizeBytes} B • NIP: ${log.exportedByNip}", fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, color = DibiSlate)
        }
    }
}
