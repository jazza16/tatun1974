package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LivelihoodAssetEntity
import com.example.data.local.LivestockFeedDistributionEntity
import com.example.data.local.LivestockShelterEntity
import com.example.data.local.OfficerAuthManager
import com.example.data.repository.LivestockLivelihoodManager
import com.example.model.FeedSupportType
import com.example.model.InsuranceProgramType
import com.example.model.LivelihoodAssetCondition
import com.example.model.LivelihoodSector
import com.example.model.LivestockLivelihoodEvaluator
import com.example.model.LivestockLivelihoodLegalBasisCatalog
import com.example.model.LivestockSpecies
import com.example.model.MukomukoDistricts
import com.example.model.ShelterVetReadiness
import kotlinx.coroutines.launch
import java.util.Locale

private val LvkBg = Color(0xFF09111E)
private val LvkCard = Color(0xFF132033)
private val LvkBorder = Color(0xFF334155)
private val LvkGreen = Color(0xFF16A34A)
private val LvkLime = Color(0xFF4ADE80)
private val LvkAmber = Color(0xFFFBBF24)
private val LvkCyan = Color(0xFF38BDF8)
private val LvkRed = Color(0xFFDC2626)

/**
 * Panel Tactical Dark HUD untuk Tahap 5 Master PRD:
 * **Penanganan Aset Mata Pencaharian, Perahu Kerja & Evakuasi Ternak**.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LivestockLivelihoodPanel(
    officerName: String,
    officerRole: String,
    incidentId: String,
    incidentName: String,
    modifier: Modifier = Modifier,
    officerNip: String = ""
) {
    val context = LocalContext.current
    val effectiveOfficerNip = remember(officerNip, context) {
        officerNip.ifBlank { OfficerAuthManager(context).getOfficerBadgeId() }
    }
    val scope = rememberCoroutineScope()
    val manager = remember(context) { LivestockLivelihoodManager.createDefault(context) }

    val shelters by manager.observeShelters().collectAsStateWithLifecycle(initialValue = emptyList())
    val assets by manager.observeAssets().collectAsStateWithLifecycle(initialValue = emptyList())
    val feeds by manager.observeFeedDistributions().collectAsStateWithLifecycle(initialValue = emptyList())

    val canManage = remember(officerRole) { LivestockLivelihoodEvaluator.canManageLivestockAndLivelihood(officerRole) }

    DisposableEffect(manager, context) {
        manager.observeConnectivityAndSync(context, scope)
        onDispose { manager.unregisterConnectivityObserver(context) }
    }

    var activeSubTab by rememberSaveable { mutableIntStateOf(0) } // 0: Ternak, 1: Aset & Perahu, 2: Pakan & Vet, 3: Dasar Hukum
    var isSyncing by remember { mutableStateOf(false) }

    val totalAlive = remember(shelters) { shelters.sumOf { (it.headCount - it.deceasedCount).coerceAtLeast(0) } }
    val totalDeceased = remember(shelters) { shelters.sumOf { it.deceasedCount } }
    val compliantShelters = remember(shelters) {
        shelters.count {
            LivestockLivelihoodEvaluator.evaluateShelterReadiness(
                it.hasCleanWater, it.hasFeedSupply, it.hasVetAccess, it.hasHealthySickSegregation
            ) == ShelterVetReadiness.LAYAK_PERMENTAN_14
        }
    }
    val totalAssetUnits = remember(assets) { assets.sumOf { it.quantity } }
    val insuredCount = remember(assets) { assets.count { it.insuranceCode != InsuranceProgramType.BELUM_TERDAFTAR.code } }
    val totalLoss = remember(assets) { assets.sumOf { it.estimatedLossRupiah } }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LvkBg)
            .testTag("panel_livestock_livelihood"),
        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = LvkCard),
                border = BorderStroke(1.dp, LvkLime.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = LvkLime.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Pets, contentDescription = "Evakuasi Ternak dan Aset Mata Pencaharian", tint = LvkLime, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TERNAK & ASET MATA PENCAHARIAN",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Permentan 14/2024 • UU 18/2009 jo. 41/2014 • UU 19/2013 • UU 7/2016",
                                color = LvkLime,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        IconButton(
                            onClick = {
                                if (!isSyncing) {
                                    isSyncing = true
                                    scope.launch {
                                        val synced = runCatching { manager.syncPendingToFirestore() }.getOrDefault(0)
                                        isSyncing = false
                                        Toast.makeText(
                                            context,
                                            if (synced > 0) "$synced catatan tersinkron ke cloud." else "Data lokal aman; tidak ada antrean cloud.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            modifier = Modifier.testTag("btn_sync_livestock")
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = "Sinkronisasi data ternak dan aset", tint = if (isSyncing) LvkAmber else LvkLime)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LvkBadge(if (canManage) "LINTAS_DINAS_SIAP" else "LIHAT_SAJA", if (canManage) LvkLime else LvkAmber)
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                val text = LivestockLivelihoodEvaluator.buildNonPiiSummaryShareText(
                                    incidentName = incidentName,
                                    shelterCount = shelters.size,
                                    totalLivestockAlive = totalAlive,
                                    totalLivestockDeceased = totalDeceased,
                                    compliantShelters = compliantShelters,
                                    boatOrAssetCount = totalAssetUnits,
                                    insuredAssetCount = insuredCount,
                                    totalEstimatedLossRupiah = totalLoss,
                                    feedDistributionCount = feeds.size
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Ringkasan Ternak & Aset Mata Pencaharian")
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                runCatching { context.startActivity(Intent.createChooser(intent, "Bagikan Ringkasan Non-PII")) }
                                    .onFailure { Toast.makeText(context, "Tidak ada aplikasi berbagi tersedia.", Toast.LENGTH_SHORT).show() }
                            },
                            border = BorderStroke(1.dp, LvkLime.copy(alpha = 0.7f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_share_livestock_summary")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = LvkLime, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Non-PII", color = LvkLime, fontSize = 11.sp, fontWeight = FontWeight.Bold, softWrap = false)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LvkKpiBox("KANDANG LAYAK", "$compliantShelters/${shelters.size}", LvkLime, Modifier.weight(1f).fillMaxHeight())
                        LvkKpiBox("TERNAK HIDUP", "$totalAlive", LvkCyan, Modifier.weight(1f).fillMaxHeight())
                        LvkKpiBox("ASET/PERAHU", "$totalAssetUnits", LvkAmber, Modifier.weight(1f).fillMaxHeight())
                        LvkKpiBox("LOG PAKAN", "${feeds.size}", LvkGreen, Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(0, "Kandang Ternak", "subtab_livestock_shelters"),
                    Triple(1, "Perahu & Aset Kerja", "subtab_livelihood_assets"),
                    Triple(2, "Pakan & Veteriner", "subtab_livestock_feed"),
                    Triple(3, "Dasar Hukum", "subtab_livestock_legal")
                ).forEach { (idx, label, tag) ->
                    val selected = activeSubTab == idx
                    FilterChip(
                        selected = selected,
                        onClick = { activeSubTab = idx },
                        label = { Text(label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = LvkCard,
                            selectedContainerColor = LvkLime.copy(alpha = 0.22f),
                            labelColor = Color(0xFF94A3B8),
                            selectedLabelColor = LvkLime
                        ),
                        border = BorderStroke(1.dp, if (selected) LvkLime else LvkBorder),
                        modifier = Modifier.heightIn(min = 48.dp).testTag(tag)
                    )
                }
            }
        }

        when (activeSubTab) {
            0 -> {
                item {
                    LivestockShelterFormCard(
                        canManage = canManage,
                        onSave = { name, dist, sp, head, sick, dead, water, feed, vet, seg, san, notes ->
                            scope.launch {
                                val res = manager.saveShelter(
                                    incidentId = incidentId, shelterName = name, district = dist, species = sp,
                                    headCount = head, sickCount = sick, deceasedCount = dead,
                                    hasCleanWater = water, hasFeedSupply = feed, hasVetAccess = vet,
                                    hasHealthySickSegregation = seg, carcassSanitized = san,
                                    notes = notes, officerName = officerName, officerRole = officerRole, context = context, officerNip = effectiveOfficerNip
                                )
                                Toast.makeText(
                                    context,
                                    res.fold(onSuccess = { "Kandang ${it.shelterName} tersimpan." }, onFailure = { it.message ?: "Gagal menyimpan." }),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
                if (shelters.isEmpty()) {
                    item { LvkEmptyCard("Belum ada titik kandang pengungsian darurat ternak (Permentan 14/2024).") }
                } else {
                    items(shelters, key = { it.shelterId }) { s ->
                        LivestockShelterItemCard(
                            shelter = s,
                            canManage = canManage,
                            onToggleSanitized = { done ->
                                scope.launch { manager.markCarcassSanitized(s.shelterId, done, officerRole, context) }
                            }
                        )
                    }
                }
            }

            1 -> {
                item {
                    LivelihoodAssetFormCard(
                        canManage = canManage,
                        onSave = { dist, sector, ownerCode, name, qty, cond, ins, loss, notes ->
                            scope.launch {
                                val res = manager.saveAsset(
                                    incidentId = incidentId, district = dist, sector = sector, ownerCode = ownerCode,
                                    assetName = name, quantity = qty, condition = cond, insurance = ins,
                                    estimatedLossRupiah = loss, notes = notes,
                                    officerName = officerName, officerRole = officerRole, context = context, officerNip = effectiveOfficerNip
                                )
                                Toast.makeText(
                                    context,
                                    res.fold(onSuccess = { "Aset ${it.assetName} tercatat." }, onFailure = { it.message ?: "Gagal menyimpan." }),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
                if (assets.isEmpty()) {
                    item { LvkEmptyCard("Belum ada catatan perahu kerja, alat tangkap, sawah, atau alsintan terdampak.") }
                } else {
                    items(assets, key = { it.assetId }) { a -> LivelihoodAssetItemCard(a) }
                }
            }

            2 -> {
                item {
                    FeedDistributionFormCard(
                        canManage = canManage,
                        shelters = shelters,
                        onSave = { sId, sName, type, qty, unit, agency, notes ->
                            scope.launch {
                                val res = manager.saveFeedDistribution(
                                    incidentId = incidentId, shelterId = sId, shelterName = sName,
                                    supportType = type, quantity = qty, unitLabel = unit,
                                    sourceAgency = agency, notes = notes,
                                    officerName = officerName, officerRole = officerRole, context = context, officerNip = effectiveOfficerNip
                                )
                                Toast.makeText(
                                    context,
                                    res.fold(onSuccess = { "Log dukungan pakan/veteriner tersimpan." }, onFailure = { it.message ?: "Gagal menyimpan." }),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    )
                }
                if (feeds.isEmpty()) {
                    item { LvkEmptyCard("Belum ada log pengiriman pakan, air bersih ternak, atau dukungan veteriner.") }
                } else {
                    items(feeds, key = { it.distId }) { f -> FeedDistributionItemCard(f) }
                }
            }

            3 -> {
                items(LivestockLivelihoodLegalBasisCatalog.ALL_REGULATIONS, key = { it.id }) { reg ->
                    Card(colors = CardDefaults.cardColors(containerColor = LvkCard), border = BorderStroke(1.dp, LvkBorder), shape = RoundedCornerShape(12.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Gavel, contentDescription = null, tint = LvkAmber, modifier = Modifier.size(18.dp))
                                Text(reg.regulationNumber, color = LvkAmber, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                            }
                            Text(reg.title, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text(reg.keyProvision, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                            Surface(color = LvkLime.copy(alpha = 0.1f), shape = RoundedCornerShape(6.dp)) {
                                Text("Penerapan Sistem: ${reg.operationalImpact}", color = LvkLime, fontSize = 10.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LivestockShelterFormCard(
    canManage: Boolean,
    onSave: (String, String, LivestockSpecies, Int, Int, Int, Boolean, Boolean, Boolean, Boolean, Boolean, String) -> Unit
) {
    val districts = remember { MukomukoDistricts.list.map { it.name } }
    var name by remember { mutableStateOf("") }
    var district by remember { mutableStateOf(districts.firstOrNull() ?: "Kota Mukomuko") }
    var distExp by remember { mutableStateOf(false) }
    var species by remember { mutableStateOf(LivestockSpecies.SAPI_KERBAU) }
    var spExp by remember { mutableStateOf(false) }
    var headText by remember { mutableStateOf("20") }
    var sickText by remember { mutableStateOf("0") }
    var deadText by remember { mutableStateOf("0") }
    var hasWater by remember { mutableStateOf(true) }
    var hasFeed by remember { mutableStateOf(true) }
    var hasVet by remember { mutableStateOf(false) }
    var hasSeg by remember { mutableStateOf(true) }
    var carcassSanitized by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }

    val head = headText.toIntOrNull() ?: 0
    val sick = sickText.toIntOrNull() ?: 0
    val dead = deadText.toIntOrNull() ?: 0
    val readiness = LivestockLivelihoodEvaluator.evaluateShelterReadiness(hasWater, hasFeed, hasVet, hasSeg)
    val readinessColor = when (readiness) {
        ShelterVetReadiness.LAYAK_PERMENTAN_14 -> LvkLime
        ShelterVetReadiness.PERLU_SEGREGASI_ZOONOSIS -> LvkAmber
        ShelterVetReadiness.KRITIS_PAKAN_AIR -> LvkRed
    }
    val estFeedKg = LivestockLivelihoodEvaluator.estimateDailyFeedKg(species, (head - dead).coerceAtLeast(0))

    Card(colors = CardDefaults.cardColors(containerColor = LvkCard), border = BorderStroke(1.dp, LvkBorder), shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tambah Titik Kandang Evakuasi", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                LvkBadge(readiness.label, readinessColor)
            }
            Text(
                text = String.format(Locale.forLanguageTag("id-ID"), "Est. kebutuhan pakan harian: %.1f kg/hari (%s)", estFeedKg, species.label),
                color = LvkCyan,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace
            )
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Titik Kandang / Shelter Ternak") }, singleLine = true, colors = lvkFieldColors(), modifier = Modifier.fillMaxWidth().testTag("input_livestock_shelter_name"))
            ExposedDropdownMenuBox(expanded = distExp, onExpandedChange = { distExp = !distExp }) {
                OutlinedTextField(value = district, onValueChange = {}, readOnly = true, label = { Text("Kecamatan") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(distExp) }, colors = lvkFieldColors(), modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                ExposedDropdownMenu(expanded = distExp, onDismissRequest = { distExp = false }) {
                    districts.forEach { d -> DropdownMenuItem(text = { Text(d) }, onClick = { district = d; distExp = false }) }
                }
            }
            ExposedDropdownMenuBox(expanded = spExp, onExpandedChange = { spExp = !spExp }) {
                OutlinedTextField(value = species.label, onValueChange = {}, readOnly = true, label = { Text("Jenis Ternak") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(spExp) }, colors = lvkFieldColors(), modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                ExposedDropdownMenu(expanded = spExp, onDismissRequest = { spExp = false }) {
                    LivestockSpecies.entries.forEach { s -> DropdownMenuItem(text = { Text(s.label) }, onClick = { species = s; spExp = false }) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = headText, onValueChange = { headText = it.filter(Char::isDigit) }, label = { Text("Total") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = lvkFieldColors(), modifier = Modifier.weight(1f))
                OutlinedTextField(value = sickText, onValueChange = { sickText = it.filter(Char::isDigit) }, label = { Text("Sakit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = lvkFieldColors(), modifier = Modifier.weight(1f))
                OutlinedTextField(value = deadText, onValueChange = { deadText = it.filter(Char::isDigit) }, label = { Text("Mati") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = lvkFieldColors(), modifier = Modifier.weight(1f))
            }
            LvkCheckRow("Tersedia air bersih ternak", hasWater) { hasWater = it }
            LvkCheckRow("Stok pakan darurat tersedia", hasFeed) { hasFeed = it }
            LvkCheckRow("Akses dokter hewan / paramedik veteriner", hasVet) { hasVet = it }
            LvkCheckRow("Pemisahan (segregasi) ternak sehat vs sakit", hasSeg) { hasSeg = it }
            if (dead > 0) LvkCheckRow("Bangkai sudah dikubur/dibakar saniter (cegah zoonosis)", carcassSanitized) { carcassSanitized = it }
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan kandang / koordinasi Dinas Pertanian") }, colors = lvkFieldColors(), modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    onSave(name, district, species, head, sick, dead, hasWater, hasFeed, hasVet, hasSeg, carcassSanitized, notes)
                    name = ""; notes = ""
                },
                enabled = canManage,
                colors = ButtonDefaults.buttonColors(containerColor = LvkLime, contentColor = Color(0xFF061A0E)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_livestock_shelter")
            ) {
                Text("Simpan Titik Kandang Ternak", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun LivestockShelterItemCard(shelter: LivestockShelterEntity, canManage: Boolean, onToggleSanitized: (Boolean) -> Unit) {
    val readiness = LivestockLivelihoodEvaluator.evaluateShelterReadiness(
        shelter.hasCleanWater, shelter.hasFeedSupply, shelter.hasVetAccess, shelter.hasHealthySickSegregation
    )
    val sp = LivestockSpecies.fromCode(shelter.speciesCode)
    val color = when (readiness) {
        ShelterVetReadiness.LAYAK_PERMENTAN_14 -> LvkLime
        ShelterVetReadiness.PERLU_SEGREGASI_ZOONOSIS -> LvkAmber
        ShelterVetReadiness.KRITIS_PAKAN_AIR -> LvkRed
    }
    Card(colors = CardDefaults.cardColors(containerColor = LvkCard), border = BorderStroke(1.dp, color.copy(alpha = 0.55f)), shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(shelter.shelterName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                LvkBadge(readiness.label, color)
            }
            Text("Kec. ${shelter.district} • ${sp.label}: ${shelter.headCount} ekor (Sakit: ${shelter.sickCount}, Mati: ${shelter.deceasedCount})", color = Color(0xFFCBD5E1), fontSize = 11.sp)
            if (shelter.deceasedCount > 0 && canManage) {
                LvkCheckRow("Sanitasi bangkai selesai (Permentan 14/2024)", shelter.carcassSanitized, onToggleSanitized)
            }
            if (shelter.notes.isNotBlank()) Text(shelter.notes, color = Color(0xFF94A3B8), fontSize = 11.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LivelihoodAssetFormCard(
    canManage: Boolean,
    onSave: (String, LivelihoodSector, String, String, Int, LivelihoodAssetCondition, InsuranceProgramType, Long, String) -> Unit
) {
    val districts = remember { MukomukoDistricts.list.map { it.name } }
    var district by remember { mutableStateOf(districts.firstOrNull() ?: "Kota Mukomuko") }
    var distExp by remember { mutableStateOf(false) }
    var sector by remember { mutableStateOf(LivelihoodSector.PERIKANAN_NELAYAN) }
    var ownerCode by remember { mutableStateOf("") }
    var assetName by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var condition by remember { mutableStateOf(LivelihoodAssetCondition.RUSAK_RINGAN) }
    var insurance by remember { mutableStateOf(InsuranceProgramType.BELUM_TERDAFTAR) }
    var insExp by remember { mutableStateOf(false) }
    var lossText by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }

    Card(colors = CardDefaults.cardColors(containerColor = LvkCard), border = BorderStroke(1.dp, LvkBorder), shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.DirectionsBoat, contentDescription = null, tint = LvkCyan, modifier = Modifier.size(18.dp))
                Icon(Icons.Default.Agriculture, contentDescription = null, tint = LvkAmber, modifier = Modifier.size(18.dp))
                Text("Catat Aset Kerja, Perahu & Sawah", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LivelihoodSector.entries.forEach { s ->
                    FilterChip(
                        selected = sector == s,
                        onClick = { sector = s },
                        label = { Text(s.shortLabel, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                        colors = HudFilterChipDefaults.colors(accent = LvkAmber),
                        border = HudFilterChipDefaults.border(selected = sector == s, accent = LvkAmber),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            ExposedDropdownMenuBox(expanded = distExp, onExpandedChange = { distExp = !distExp }) {
                OutlinedTextField(value = district, onValueChange = {}, readOnly = true, label = { Text("Kecamatan") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(distExp) }, colors = lvkFieldColors(), modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                ExposedDropdownMenu(expanded = distExp, onDismissRequest = { distExp = false }) {
                    districts.forEach { d -> DropdownMenuItem(text = { Text(d) }, onClick = { district = d; distExp = false }) }
                }
            }
            OutlinedTextField(value = ownerCode, onValueChange = { ownerCode = it }, label = { Text("Kode Kelompok / Pemilik (Non-PII, mis. KUB-04)") }, singleLine = true, colors = lvkFieldColors(), modifier = Modifier.fillMaxWidth().testTag("input_asset_owner_code"))
            OutlinedTextField(value = assetName, onValueChange = { assetName = it }, label = { Text("Nama Aset (mis. Perahu Motor 5 GT / Traktor / Sawah)") }, singleLine = true, colors = lvkFieldColors(), modifier = Modifier.fillMaxWidth().testTag("input_asset_name"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = qtyText, onValueChange = { qtyText = it.filter(Char::isDigit) }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = lvkFieldColors(), modifier = Modifier.weight(0.6f))
                OutlinedTextField(value = lossText, onValueChange = { lossText = it.filter(Char::isDigit) }, label = { Text("Est. Rugi (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, colors = lvkFieldColors(), modifier = Modifier.weight(1.4f))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LivelihoodAssetCondition.entries.forEach { c ->
                    FilterChip(
                        selected = condition == c,
                        onClick = { condition = c },
                        label = { Text(c.shortLabel, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, softWrap = false) },
                        colors = HudFilterChipDefaults.colors(accent = LvkCyan),
                        border = HudFilterChipDefaults.border(selected = condition == c, accent = LvkCyan),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            ExposedDropdownMenuBox(expanded = insExp, onExpandedChange = { insExp = !insExp }) {
                OutlinedTextField(value = insurance.shortLabel, onValueChange = {}, readOnly = true, label = { Text("Status Asuransi (AUTP / AUTS / KKP)") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(insExp) }, colors = lvkFieldColors(), modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                ExposedDropdownMenu(expanded = insExp, onDismissRequest = { insExp = false }) {
                    InsuranceProgramType.entries.forEach { i -> DropdownMenuItem(text = { Text(i.shortLabel) }, onClick = { insurance = i; insExp = false }) }
                }
            }
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan kerusakan / koordinasi Dinas") }, colors = lvkFieldColors(), modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    onSave(district, sector, ownerCode, assetName, qtyText.toIntOrNull() ?: 1, condition, insurance, lossText.toLongOrNull() ?: 0L, notes)
                    ownerCode = ""; assetName = ""; notes = ""
                },
                enabled = canManage,
                colors = ButtonDefaults.buttonColors(containerColor = LvkCyan, contentColor = Color(0xFF06131F)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_livelihood_asset")
            ) {
                Text("Simpan Aset Mata Pencaharian", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun LivelihoodAssetItemCard(asset: LivelihoodAssetEntity) {
    val cond = LivelihoodAssetCondition.fromCode(asset.conditionCode)
    val ins = InsuranceProgramType.fromCode(asset.insuranceCode)
    val condColor = when (cond) {
        LivelihoodAssetCondition.SELAMAT_EVAKUASI -> LvkLime
        LivelihoodAssetCondition.RUSAK_RINGAN -> LvkAmber
        else -> LvkRed
    }
    Card(colors = CardDefaults.cardColors(containerColor = LvkCard), border = BorderStroke(1.dp, condColor.copy(alpha = 0.5f)), shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${asset.assetName} (×${asset.quantity})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                LvkBadge(cond.shortLabel, condColor)
            }
            Text("${LivelihoodSector.fromCode(asset.sectorCode).shortLabel} • Kode: ${asset.ownerCode} • Kec. ${asset.district}", color = Color(0xFFCBD5E1), fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LvkBadge(ins.shortLabel, if (ins == InsuranceProgramType.BELUM_TERDAFTAR) LvkAmber else LvkCyan)
                if (asset.estimatedLossRupiah > 0) LvkBadge(LivestockLivelihoodEvaluator.formatRupiah(asset.estimatedLossRupiah), LvkRed)
            }
            if (asset.notes.isNotBlank()) Text(asset.notes, color = Color(0xFF94A3B8), fontSize = 11.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedDistributionFormCard(
    canManage: Boolean,
    shelters: List<LivestockShelterEntity>,
    onSave: (String, String, FeedSupportType, Double, String, String, String) -> Unit
) {
    var shelterName by remember { mutableStateOf(shelters.firstOrNull()?.shelterName.orEmpty()) }
    var supportType by remember { mutableStateOf(FeedSupportType.PAKAN_HIJAUAN) }
    var typeExp by remember { mutableStateOf(false) }
    var qtyText by remember { mutableStateOf("100") }
    var unitLabel by remember { mutableStateOf("kg") }
    var agency by remember { mutableStateOf("Dinas Pertanian & Peternakan") }
    var notes by remember { mutableStateOf("") }

    Card(colors = CardDefaults.cardColors(containerColor = LvkCard), border = BorderStroke(1.dp, LvkBorder), shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Grass, contentDescription = null, tint = LvkLime, modifier = Modifier.size(18.dp))
                Text("Distribusi Pakan, Air & Veteriner", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            OutlinedTextField(value = shelterName, onValueChange = { shelterName = it }, label = { Text("Titik Kandang Tujuan") }, singleLine = true, colors = lvkFieldColors(), modifier = Modifier.fillMaxWidth().testTag("input_feed_shelter_name"))
            ExposedDropdownMenuBox(expanded = typeExp, onExpandedChange = { typeExp = !typeExp }) {
                OutlinedTextField(value = supportType.shortLabel, onValueChange = {}, readOnly = true, label = { Text("Jenis Dukungan") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(typeExp) }, colors = lvkFieldColors(), modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                ExposedDropdownMenu(expanded = typeExp, onDismissRequest = { typeExp = false }) {
                    FeedSupportType.entries.forEach { t -> DropdownMenuItem(text = { Text(t.shortLabel) }, onClick = { supportType = t; typeExp = false }) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = qtyText, onValueChange = { qtyText = it }, label = { Text("Jumlah") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, colors = lvkFieldColors(), modifier = Modifier.weight(1f))
                OutlinedTextField(value = unitLabel, onValueChange = { unitLabel = it }, label = { Text("Satuan (kg/L/dosis)") }, singleLine = true, colors = lvkFieldColors(), modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = agency, onValueChange = { agency = it }, label = { Text("Instansi Pengirim / Mitra") }, singleLine = true, colors = lvkFieldColors(), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan penyerahan / dokter hewan") }, colors = lvkFieldColors(), modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    val matchedId = shelters.firstOrNull { it.shelterName.equals(shelterName.trim(), ignoreCase = true) }?.shelterId.orEmpty()
                    onSave(matchedId, shelterName, supportType, qtyText.replace(",", ".").toDoubleOrNull() ?: 0.0, unitLabel, agency, notes)
                    notes = ""
                },
                enabled = canManage,
                colors = ButtonDefaults.buttonColors(containerColor = LvkGreen, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("btn_save_feed_dist")
            ) {
                Text("Catat Pengiriman Pakan / Vet", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun FeedDistributionItemCard(feed: LivestockFeedDistributionEntity) {
    Card(colors = CardDefaults.cardColors(containerColor = LvkCard), border = BorderStroke(1.dp, LvkGreen.copy(alpha = 0.5f)), shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(FeedSupportType.fromCode(feed.supportTypeCode).shortLabel, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                LvkBadge("${feed.quantity} ${feed.unitLabel}", LvkLime)
            }
            Text("Tujuan: ${feed.shelterName} • Dari: ${feed.sourceAgency}", color = Color(0xFFCBD5E1), fontSize = 11.sp)
            Text(LivestockLivelihoodEvaluator.formatTimestampWib(feed.createdAt), color = LvkCyan, fontSize = 10.sp)
            if (feed.notes.isNotBlank()) Text(feed.notes, color = Color(0xFF94A3B8), fontSize = 11.sp)
        }
    }
}

@Composable
private fun LvkKpiBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(color = color.copy(alpha = 0.1f), border = BorderStroke(1.dp, color.copy(alpha = 0.4f)), shape = RoundedCornerShape(10.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, color = color, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, fontFamily = FontFamily.Monospace, softWrap = false)
            Text(label, color = Color(0xFF94A3B8), fontSize = 8.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LvkBadge(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.16f), border = BorderStroke(1.dp, color.copy(alpha = 0.5f)), shape = RoundedCornerShape(6.dp)) {
        Text(text, color = color, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, softWrap = false, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
    }
}

@Composable
private fun LvkCheckRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange, colors = CheckboxDefaults.colors(checkedColor = LvkLime, checkmarkColor = Color(0xFF061A0E)))
        Text(label, color = Color(0xFFE2E8F0), fontSize = 11.5.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun LvkEmptyCard(message: String) {
    Card(colors = CardDefaults.cardColors(containerColor = LvkCard), border = BorderStroke(1.dp, LvkBorder), shape = RoundedCornerShape(12.dp)) {
        Text(message, color = Color(0xFF94A3B8), fontSize = 12.sp, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun lvkFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedBorderColor = LvkLime,
    unfocusedBorderColor = LvkBorder,
    focusedLabelColor = LvkLime,
    unfocusedLabelColor = Color(0xFF94A3B8),
    cursorColor = LvkLime
)
