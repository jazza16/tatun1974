package com.example.ui.components

import android.widget.Toast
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.NikAidDistributionRecord
import com.example.data.repository.PoskoLogisticCommodity
import com.example.data.repository.PoskoLogisticsRepository
import com.example.data.repository.PoskoLogisticsRepository.EmergencyRapidAidItemInput
import com.example.data.repository.PoskoRefugeeUnit
import com.example.util.EmergencyAidDistributionPdfExporter
import org.json.JSONArray
import org.json.JSONObject

private val EmergencyCardBg = Color(0xFF1E293B)
private val EmergencyAmber = Color(0xFFF59E0B)
private val EmergencyOrange = Color(0xFFEA580C)
private val EmergencyBannerBg = Color(0xFF451A03)
private val EmergencyErrorBg = Color(0xFF450A0A)
private val EmergencyErrorBorder = Color(0xFFDC2626)
private val EmergencyCyan = Color(0xFF38BDF8)

private val EmergencyVulnerabilityOptions = listOf(
    "Umum / KK Terdampak",
    "Lansia",
    "Balita",
    "Ibu Hamil",
    "Disabilitas",
    "Pengungsi Campuran"
)

private val UnregisteredUnitPresets = listOf(
    "Paket",
    "Bungkus",
    "Dus",
    "Lembar",
    "Unit",
    "Buah",
    "Karpet",
    "Kg",
    "Gulung",
    "Batang",
    "Lusin"
)

private data class UnregisteredItemDraft(
    val name: String = "",
    val unit: String = "Paket",
    val quantity: String = "1"
)

private data class RegisteredItemDraft(
    val commodityCode: String = "",
    val quantity: String = "1"
)

private fun encodeUnregisteredDrafts(items: List<UnregisteredItemDraft>): String {
    val arr = JSONArray()
    items.forEach { item ->
        arr.put(
            JSONObject()
                .put("name", item.name)
                .put("unit", item.unit)
                .put("quantity", item.quantity)
        )
    }
    return arr.toString()
}

private fun decodeUnregisteredDrafts(json: String): List<UnregisteredItemDraft> {
    return try {
        val arr = JSONArray(json)
        val result = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    UnregisteredItemDraft(
                        name = obj.optString("name", ""),
                        unit = obj.optString("unit", "Paket").ifBlank { "Paket" },
                        quantity = obj.optString("quantity", "1")
                    )
                )
            }
        }
        result.ifEmpty { listOf(UnregisteredItemDraft()) }
    } catch (_: Exception) {
        listOf(UnregisteredItemDraft())
    }
}

private fun encodeRegisteredDrafts(items: List<RegisteredItemDraft>): String {
    val arr = JSONArray()
    items.forEach { item ->
        arr.put(
            JSONObject()
                .put("code", item.commodityCode)
                .put("quantity", item.quantity)
        )
    }
    return arr.toString()
}

private fun decodeRegisteredDrafts(json: String, fallbackCode: String): List<RegisteredItemDraft> {
    return try {
        val arr = JSONArray(json)
        val result = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    RegisteredItemDraft(
                        commodityCode = obj.optString("code", fallbackCode),
                        quantity = obj.optString("quantity", "1")
                    )
                )
            }
        }
        result.ifEmpty { listOf(RegisteredItemDraft(commodityCode = fallbackCode)) }
    } catch (_: Exception) {
        listOf(RegisteredItemDraft(commodityCode = fallbackCode))
    }
}

/**
 * Tombol pintas di Tab 1 (Gudang & FEFO) untuk langsung membuka Form Distribusi Logistik Darurat
 * (Tindakan Awal / Tanpa Scan e-KTP) saat terjadi kondisi mendesak di lapangan.
 */
@Composable
fun EmergencyRapidDistributionQuickBanner(
    onOpenEmergencyForm: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onOpenEmergencyForm,
        shape = RoundedCornerShape(12.dp),
        color = EmergencyBannerBg,
        border = BorderStroke(1.2.dp, EmergencyAmber.copy(alpha = 0.85f)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag("btn_quick_open_emergency_distribution")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = EmergencyOrange,
                modifier = Modifier.size(36.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ElectricBolt,
                        contentDescription = "Buka Form Distribusi Darurat Tanpa Scan e-KTP",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DISTRIBUSI DARURAT AWAL (TANPA SCAN e-KTP)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFDE68A)
                )
                Text(
                    text = "Tindakan cepat pemenuhan kebutuhan dasar (stok gudang & item non-register) + cetak Berita Acara PDF.",
                    fontSize = 10.5.sp,
                    color = Color(0xFFFED7AA),
                    lineHeight = 14.sp
                )
            }
        }
    }
}

/**
 * Form Distribusi Logistik Darurat (Tindakan Awal / Non-Scan e-KTP) untuk situasi mendesak
 * sesuai UU 24/2007 Pasal 51–55 (Pemenuhan Kebutuhan Dasar Korban Bencana).
 * Mendukung komoditas dari Stok Gudang maupun Item Non-Register (pengadaan mendesak/donatur),
 * serta dilengkapi tombol Cetak Langsung dan Unduh Berita Acara PDF resmi.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EmergencyLogisticsDistributionForm(
    logisticStocks: List<PoskoLogisticCommodity>,
    poskoUnits: List<PoskoRefugeeUnit>,
    selectedPoskoCode: String,
    onSelectPoskoCode: (String) -> Unit,
    emergencyRecords: List<NikAidDistributionRecord>,
    officerName: String,
    officerNip: String,
    officerRole: String,
    activeIncidentCode: String = "",
    onSubmitEmergencyDistribution: (
        recipientName: String,
        recipientNikOptional: String,
        beneficiaryAddressOrDesa: String,
        vulnerabilityGroup: String,
        recipientCountPersons: Int,
        commodityCode: String,
        quantity: Int,
        poskoCode: String,
        urgencyReason: String,
        isUnregisteredItem: Boolean,
        customItemName: String,
        customItemUnit: String,
        unregisteredItemSource: String
    ) -> Result<NikAidDistributionRecord>,
    onSubmitEmergencyDistributionBatch: ((
        recipientName: String,
        recipientNikOptional: String,
        beneficiaryAddressOrDesa: String,
        vulnerabilityGroup: String,
        recipientCountPersons: Int,
        poskoCode: String,
        urgencyReason: String,
        items: List<EmergencyRapidAidItemInput>
    ) -> Result<List<NikAidDistributionRecord>>)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var recipientNameInput by rememberSaveable { mutableStateOf("") }
    var beneficiaryAddressInput by rememberSaveable { mutableStateOf("") }
    var optionalNikInput by rememberSaveable { mutableStateOf("") }
    var urgencyReasonInput by rememberSaveable {
        mutableStateOf(PoskoLogisticsRepository.EMERGENCY_URGENCY_PRESETS.first())
    }
    var selectedVuln by rememberSaveable { mutableStateOf(EmergencyVulnerabilityOptions.first()) }
    var personCountInput by rememberSaveable { mutableStateOf("1") }

    // Pemilih sumber item bantuan: Stok Register Gudang vs Item Non-Register (Pengadaan Mendesak)
    val defaultCommodityCode = logisticStocks.firstOrNull()?.code ?: "LOG-SEMBAKO"
    var isUnregisteredItem by rememberSaveable { mutableStateOf(false) }
    var unregisteredItemsJson by rememberSaveable {
        mutableStateOf(encodeUnregisteredDrafts(listOf(UnregisteredItemDraft())))
    }
    var registeredItemsJson by rememberSaveable {
        mutableStateOf(encodeRegisteredDrafts(listOf(RegisteredItemDraft(commodityCode = defaultCommodityCode))))
    }
    var unregisteredItemSourceInput by rememberSaveable {
        mutableStateOf(PoskoLogisticsRepository.UNREGISTERED_ITEM_SOURCE_PRESETS.first())
    }

    val unregisteredItems = remember(unregisteredItemsJson) {
        decodeUnregisteredDrafts(unregisteredItemsJson)
    }
    val registeredItems = remember(registeredItemsJson, defaultCommodityCode) {
        decodeRegisteredDrafts(registeredItemsJson, defaultCommodityCode)
    }
    val updateUnregisteredItems: (List<UnregisteredItemDraft>) -> Unit = { updated ->
        unregisteredItemsJson = encodeUnregisteredDrafts(updated.ifEmpty { listOf(UnregisteredItemDraft()) })
    }
    val updateRegisteredItems: (List<RegisteredItemDraft>) -> Unit = { updated ->
        registeredItemsJson = encodeRegisteredDrafts(
            updated.ifEmpty { listOf(RegisteredItemDraft(commodityCode = defaultCommodityCode)) }
        )
    }

    var poskoDropdownExpanded by remember { mutableStateOf(false) }
    var expandedCommodityDropdownIndex by remember { mutableStateOf<Int?>(null) }
    var vulnDropdownExpanded by remember { mutableStateOf(false) }
    var errorBannerText by remember { mutableStateOf<String?>(null) }

    val selectedPosko = poskoUnits.firstOrNull { it.poskoCode == selectedPoskoCode }
        ?: poskoUnits.firstOrNull()
    val activeItemCount = if (isUnregisteredItem) unregisteredItems.size else registeredItems.size

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = EmergencyCardBg),
        border = BorderStroke(1.5.dp, EmergencyAmber.copy(alpha = 0.75f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("card_emergency_non_ktp_distribution_form")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = "Mode Tindakan Awal Darurat",
                    tint = EmergencyAmber,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "FORM DISTRIBUSI DARURAT (TINDAKAN AWAL NON-SCAN e-KTP)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = EmergencyAmber
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = EmergencyBannerBg,
                border = BorderStroke(1.dp, EmergencyAmber.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("banner_emergency_non_scan_notice")
            ) {
                Text(
                    text = "Opsi Antisipasi Darurat: Tidak menggunakan mekanisme Scan e-KTP agar kebutuhan dasar warga terdampak/korban segera terpenuhi. Alasan mendesak wajib dicatat untuk pertanggungjawaban audit BMN/BMD.",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFFEF3C7),
                    lineHeight = 14.sp,
                    modifier = Modifier.padding(10.dp)
                )
            }

            // Posko Penyalur
            ExposedDropdownMenuBox(
                expanded = poskoDropdownExpanded,
                onExpandedChange = { poskoDropdownExpanded = !poskoDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = selectedPosko?.let {
                        "${it.poskoCode} • ${it.district} (${it.totalJiwa} Jiwa)"
                    } ?: selectedPoskoCode,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Posko Penyalur (${poskoUnits.size} Posko)") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = poskoDropdownExpanded)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = EmergencyAmber,
                        unfocusedLabelColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = poskoDropdownExpanded,
                    onDismissRequest = { poskoDropdownExpanded = false }
                ) {
                    poskoUnits.forEach { posko ->
                        DropdownMenuItem(
                            text = { Text("${posko.poskoCode} • ${posko.poskoName}") },
                            onClick = {
                                onSelectPoskoCode(posko.poskoCode)
                                poskoDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            // Pilihan cepat Alasan Mendesak + isian teks
            Text(
                text = "Alasan Mendesak (Tanpa Scan e-KTP) *",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFDE68A)
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PoskoLogisticsRepository.EMERGENCY_URGENCY_PRESETS.forEach { preset ->
                    val isSelected = urgencyReasonInput == preset
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            urgencyReasonInput = preset
                            errorBannerText = null
                        },
                        label = {
                            Text(
                                text = preset,
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color(0xFF0F172A),
                            labelColor = Color(0xFFCBD5E1),
                            selectedContainerColor = EmergencyOrange,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            OutlinedTextField(
                value = urgencyReasonInput,
                onValueChange = {
                    urgencyReasonInput = it
                    errorBannerText = null
                },
                label = { Text("Keterangan Alasan Mendesak *", fontSize = 11.sp) },
                placeholder = { Text("Jelaskan alasan mendesak penyaluran tanpa Scan e-KTP") },
                minLines = 2,
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = EmergencyAmber,
                    unfocusedLabelColor = Color(0xFF94A3B8),
                    focusedBorderColor = EmergencyAmber,
                    unfocusedBorderColor = Color(0xFF475569)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_emergency_urgency_reason")
            )

            OutlinedTextField(
                value = recipientNameInput,
                onValueChange = {
                    recipientNameInput = it
                    errorBannerText = null
                },
                singleLine = true,
                label = { Text("Nama Warga Terdampak / Perwakilan KK *", fontSize = 11.sp) },
                placeholder = { Text("Contoh: Ahmad Yani (KK Terdampak Banjir)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = EmergencyAmber,
                    unfocusedLabelColor = Color(0xFF94A3B8),
                    focusedBorderColor = EmergencyAmber,
                    unfocusedBorderColor = Color(0xFF475569)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_emergency_recipient_name")
            )

            OutlinedTextField(
                value = beneficiaryAddressInput,
                onValueChange = {
                    beneficiaryAddressInput = it
                    errorBannerText = null
                },
                singleLine = true,
                label = { Text("Desa / Lokasi / Tenda Pengungsian *", fontSize = 11.sp) },
                placeholder = { Text("Contoh: Desa Pondok Batu / Tenda Evakuasi 2") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = EmergencyAmber,
                    unfocusedLabelColor = Color(0xFF94A3B8),
                    focusedBorderColor = EmergencyAmber,
                    unfocusedBorderColor = Color(0xFF475569)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_emergency_beneficiary_address")
            )

            OutlinedTextField(
                value = optionalNikInput,
                onValueChange = { raw ->
                    optionalNikInput = raw.filter { it.isDigit() }.take(16)
                    errorBannerText = null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text("NIK (Opsional — Kosongkan jika KTP hilang/tidak dibawa)", fontSize = 11.sp) },
                placeholder = { Text("16 digit bila ingat, atau kosongkan (DARURAT-NON-KTP)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = EmergencyCyan,
                    unfocusedLabelColor = Color(0xFF94A3B8)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_emergency_optional_nik")
            )

            // Pemilih Jenis Item Bantuan: Dari Stok Register Gudang vs Item Non-Register (Pengadaan Mendesak)
            Text(
                text = "Asal Item Bantuan Kebutuhan Dasar *",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFDE68A)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        isUnregisteredItem = false
                        errorBannerText = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (!isUnregisteredItem) Color(0xFF0284C7) else Color(0xFF0F172A)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (!isUnregisteredItem) EmergencyCyan else Color(0xFF334155)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_emergency_item_registered")
                ) {
                    Icon(
                        imageVector = Icons.Default.Inventory2,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Dari Stok Gudang",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = {
                        isUnregisteredItem = true
                        errorBannerText = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isUnregisteredItem) EmergencyOrange else Color(0xFF0F172A)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isUnregisteredItem) EmergencyAmber else Color(0xFF334155)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_emergency_item_unregistered")
                ) {
                    Text(
                        text = "Item Non-Register",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!isUnregisteredItem) {
                // Daftar Komoditas Bantuan dari Stok Register Gudang (Mendukung >1 Item)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daftar Komoditas Gudang (${registeredItems.size} Item)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmergencyCyan
                    )
                    Text(
                        text = "FEFO Otomatis",
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8)
                    )
                }

                registeredItems.forEachIndexed { index, draft ->
                    val selectedCommodity = logisticStocks.firstOrNull { it.code == draft.commodityCode }
                        ?: logisticStocks.firstOrNull()
                    val isDropdownExpanded = expandedCommodityDropdownIndex == index

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0F172A),
                        border = BorderStroke(1.dp, EmergencyCyan.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_emergency_registered_item_$index")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFF0284C7).copy(alpha = 0.25f)
                                ) {
                                    Text(
                                        text = "KOMODITAS #${index + 1}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = EmergencyCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (registeredItems.size > 1) {
                                    IconButton(
                                        onClick = {
                                            expandedCommodityDropdownIndex = null
                                            updateRegisteredItems(registeredItems.filterIndexed { i, _ -> i != index })
                                            errorBannerText = null
                                        },
                                        modifier = Modifier.testTag("btn_emergency_remove_registered_item_$index")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Hapus komoditas #${index + 1}",
                                            tint = Color(0xFFF87171),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = isDropdownExpanded,
                                onExpandedChange = {
                                    expandedCommodityDropdownIndex = if (isDropdownExpanded) null else index
                                }
                            ) {
                                OutlinedTextField(
                                    value = selectedCommodity?.let {
                                        "${it.name} (Sisa: ${it.currentStock} ${it.unit} • ${it.rackBinLocation})"
                                    } ?: "",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Pilih Komoditas Stok Register Gudang", fontSize = 11.sp) },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = isDropdownExpanded)
                                    },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedLabelColor = EmergencyAmber,
                                        unfocusedLabelColor = Color(0xFF94A3B8)
                                    ),
                                    modifier = Modifier
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = isDropdownExpanded,
                                    onDismissRequest = { expandedCommodityDropdownIndex = null }
                                ) {
                                    logisticStocks.forEach { item ->
                                        DropdownMenuItem(
                                            text = {
                                                Text("${item.name} • Stok: ${item.currentStock} ${item.unit} (${item.rackBinLocation})")
                                            },
                                            onClick = {
                                                val updated = registeredItems.toMutableList()
                                                updated[index] = draft.copy(commodityCode = item.code)
                                                updateRegisteredItems(updated)
                                                expandedCommodityDropdownIndex = null
                                                errorBannerText = null
                                            }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = draft.quantity,
                                onValueChange = { raw ->
                                    val updated = registeredItems.toMutableList()
                                    updated[index] = draft.copy(quantity = raw.filter { it.isDigit() })
                                    updateRegisteredItems(updated)
                                    errorBannerText = null
                                },
                                label = { Text("Jumlah (${selectedCommodity?.unit ?: "Unit"})", fontSize = 11.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedLabelColor = EmergencyAmber,
                                    unfocusedLabelColor = Color(0xFF94A3B8)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(if (index == 0) "input_emergency_quantity" else "input_emergency_quantity_$index")
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        val usedCodes = registeredItems.map { it.commodityCode }.toSet()
                        val nextCommodity = logisticStocks.firstOrNull { it.code !in usedCodes }
                            ?: logisticStocks.firstOrNull()
                        updateRegisteredItems(
                            registeredItems + RegisteredItemDraft(
                                commodityCode = nextCommodity?.code ?: defaultCommodityCode,
                                quantity = "1"
                            )
                        )
                        errorBannerText = null
                    },
                    border = BorderStroke(1.2.dp, EmergencyCyan),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_emergency_add_registered_item")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Tambah komoditas gudang",
                        tint = EmergencyCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Tambah Item Komoditas Gudang",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmergencyCyan
                    )
                }
            } else {
                // Input Item Bantuan Non-Register (Pengadaan Mendesak / Bantuan Spontan / Dapur Umum)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF0F172A),
                    border = BorderStroke(1.dp, EmergencyAmber.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("banner_emergency_unregistered_item_info")
                ) {
                    Text(
                        text = "Mode Item Non-Register: Untuk bantuan mendesak yang belum/tidak masuk register stok gudang (belanja mendadak BTT, nasi bungkus dapur umum, atau bantuan spontan donatur). Tidak memotong saldo stok gudang terdaftar.",
                        fontSize = 10.5.sp,
                        color = Color(0xFFFDE68A),
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daftar Komoditas Non-Register (${unregisteredItems.size} Item)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFDE68A)
                    )
                    Text(
                        text = "Multi-Komoditas",
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8)
                    )
                }

                unregisteredItems.forEachIndexed { index, draft ->
                    val activeUnitLabel = draft.unit.trim().ifBlank { "Unit" }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0F172A),
                        border = BorderStroke(1.dp, EmergencyAmber.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_emergency_unregistered_item_$index")
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = EmergencyOrange.copy(alpha = 0.25f)
                                ) {
                                    Text(
                                        text = "ITEM #${index + 1}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = EmergencyAmber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (unregisteredItems.size > 1) {
                                    IconButton(
                                        onClick = {
                                            updateUnregisteredItems(
                                                unregisteredItems.filterIndexed { i, _ -> i != index }
                                            )
                                            errorBannerText = null
                                        },
                                        modifier = Modifier.testTag("btn_emergency_remove_item_$index")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Hapus item #${index + 1}",
                                            tint = Color(0xFFF87171),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = draft.name,
                                onValueChange = { value ->
                                    val updated = unregisteredItems.toMutableList()
                                    updated[index] = draft.copy(name = value)
                                    updateUnregisteredItems(updated)
                                    errorBannerText = null
                                },
                                singleLine = true,
                                label = { Text("Nama Item Bantuan (Non-Register) *", fontSize = 11.sp) },
                                placeholder = { Text("Contoh: Nasi Bungkus Siap Saji / Pampers Bayi / Terpal Darurat") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedLabelColor = EmergencyAmber,
                                    unfocusedLabelColor = Color(0xFF94A3B8),
                                    focusedBorderColor = EmergencyAmber,
                                    unfocusedBorderColor = Color(0xFF475569)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(
                                        if (index == 0) "input_emergency_custom_item_name"
                                        else "input_emergency_custom_item_name_$index"
                                    )
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = draft.unit,
                                    onValueChange = { value ->
                                        val updated = unregisteredItems.toMutableList()
                                        updated[index] = draft.copy(unit = value)
                                        updateUnregisteredItems(updated)
                                        errorBannerText = null
                                    },
                                    singleLine = true,
                                    label = { Text("Satuan Item Non-Register *", fontSize = 11.sp) },
                                    placeholder = { Text("Paket / Bungkus / Dus") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedLabelColor = EmergencyAmber,
                                        unfocusedLabelColor = Color(0xFF94A3B8)
                                    ),
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .testTag(
                                            if (index == 0) "input_emergency_custom_item_unit"
                                            else "input_emergency_custom_item_unit_$index"
                                        )
                                )

                                OutlinedTextField(
                                    value = draft.quantity,
                                    onValueChange = { raw ->
                                        val updated = unregisteredItems.toMutableList()
                                        updated[index] = draft.copy(quantity = raw.filter { it.isDigit() })
                                        updateUnregisteredItems(updated)
                                        errorBannerText = null
                                    },
                                    label = { Text("Jumlah ($activeUnitLabel)", fontSize = 11.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedLabelColor = EmergencyAmber,
                                        unfocusedLabelColor = Color(0xFF94A3B8)
                                    ),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .testTag(
                                            if (index == 0) "input_emergency_quantity"
                                            else "input_emergency_quantity_$index"
                                        )
                                )
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                UnregisteredUnitPresets.forEach { unitPreset ->
                                    val isSelected = draft.unit.equals(unitPreset, ignoreCase = true)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            val updated = unregisteredItems.toMutableList()
                                            updated[index] = draft.copy(unit = unitPreset)
                                            updateUnregisteredItems(updated)
                                            errorBannerText = null
                                        },
                                        label = {
                                            Text(
                                                text = unitPreset,
                                                fontSize = 10.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = EmergencyCardBg,
                                            labelColor = Color(0xFFCBD5E1),
                                            selectedContainerColor = EmergencyOrange,
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        updateUnregisteredItems(unregisteredItems + UnregisteredItemDraft())
                        errorBannerText = null
                    },
                    border = BorderStroke(1.2.dp, EmergencyAmber),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_emergency_add_item")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Tambah item bantuan non-register",
                        tint = EmergencyAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Tambah Item Komoditas",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmergencyAmber
                    )
                }

                Text(
                    text = if (unregisteredItems.size > 1) {
                        "Sumber Pengadaan / Bantuan (berlaku untuk ${unregisteredItems.size} item)"
                    } else {
                        "Sumber Pengadaan / Bantuan Non-Register"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF93C5FD)
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PoskoLogisticsRepository.UNREGISTERED_ITEM_SOURCE_PRESETS.forEach { sourcePreset ->
                        val isSelected = unregisteredItemSourceInput == sourcePreset
                        FilterChip(
                            selected = isSelected,
                            onClick = { unregisteredItemSourceInput = sourcePreset },
                            label = {
                                Text(
                                    text = sourcePreset,
                                    fontSize = 10.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Color(0xFF0F172A),
                                labelColor = Color(0xFFCBD5E1),
                                selectedContainerColor = Color(0xFF0284C7),
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = unregisteredItemSourceInput,
                    onValueChange = { unregisteredItemSourceInput = it },
                    singleLine = true,
                    label = { Text("Keterangan Sumber Pengadaan / Donatur", fontSize = 11.sp) },
                    placeholder = { Text("Contoh: Belanja BTT Posko / Donatur Warga Desa") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = EmergencyCyan,
                        unfocusedLabelColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_emergency_custom_item_source")
                )
            }

            OutlinedTextField(
                value = personCountInput,
                onValueChange = { raw -> personCountInput = raw.filter { it.isDigit() } },
                label = { Text("Jiwa Terbantu (KK / Penerima)", fontSize = 11.sp) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = EmergencyAmber,
                    unfocusedLabelColor = Color(0xFF94A3B8)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_emergency_person_count")
            )

            // Kategori Kelompok Rentan / Prioritas
            ExposedDropdownMenuBox(
                expanded = vulnDropdownExpanded,
                onExpandedChange = { vulnDropdownExpanded = !vulnDropdownExpanded }
            ) {
                OutlinedTextField(
                    value = selectedVuln,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Kategori Penerima / Kelompok Rentan") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = vulnDropdownExpanded)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = EmergencyAmber,
                        unfocusedLabelColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = vulnDropdownExpanded,
                    onDismissRequest = { vulnDropdownExpanded = false }
                ) {
                    EmergencyVulnerabilityOptions.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                selectedVuln = option
                                vulnDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            if (errorBannerText != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = EmergencyErrorBg,
                    border = BorderStroke(1.5.dp, EmergencyErrorBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("banner_emergency_dist_error")
                ) {
                    Text(
                        text = errorBannerText.orEmpty(),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val itemsToSubmit = if (isUnregisteredItem) {
                        unregisteredItems.map { draft ->
                            EmergencyRapidAidItemInput(
                                commodityCode = "",
                                quantity = draft.quantity.toIntOrNull() ?: 0,
                                isUnregisteredItem = true,
                                customItemName = draft.name,
                                customItemUnit = draft.unit,
                                unregisteredItemSource = unregisteredItemSourceInput
                            )
                        }
                    } else {
                        registeredItems.map { draft ->
                            EmergencyRapidAidItemInput(
                                commodityCode = draft.commodityCode,
                                quantity = draft.quantity.toIntOrNull() ?: 0,
                                isUnregisteredItem = false
                            )
                        }
                    }

                    val personCount = personCountInput.toIntOrNull() ?: 1
                    val batchResult: Result<List<NikAidDistributionRecord>> =
                        if (onSubmitEmergencyDistributionBatch != null) {
                            onSubmitEmergencyDistributionBatch(
                                recipientNameInput,
                                optionalNikInput,
                                beneficiaryAddressInput,
                                selectedVuln,
                                personCount,
                                selectedPoskoCode,
                                urgencyReasonInput,
                                itemsToSubmit
                            )
                        } else {
                            // Fallback kompatibilitas bila pemanggil lama hanya mengirim callback tunggal
                            run {
                                val collected = mutableListOf<NikAidDistributionRecord>()
                                itemsToSubmit.forEach { item ->
                                    val singleRes = onSubmitEmergencyDistribution(
                                        recipientNameInput,
                                        optionalNikInput,
                                        beneficiaryAddressInput,
                                        selectedVuln,
                                        personCount,
                                        item.commodityCode,
                                        item.quantity,
                                        selectedPoskoCode,
                                        urgencyReasonInput,
                                        item.isUnregisteredItem,
                                        item.customItemName,
                                        item.customItemUnit,
                                        item.unregisteredItemSource
                                    )
                                    val rec = singleRes.getOrElse { return@run Result.failure(it) }
                                    collected.add(rec)
                                }
                                Result.success(collected)
                            }
                        }

                    batchResult.onSuccess { savedList ->
                        errorBannerText = null
                        recipientNameInput = ""
                        beneficiaryAddressInput = ""
                        optionalNikInput = ""
                        personCountInput = "1"
                        if (isUnregisteredItem) {
                            updateUnregisteredItems(listOf(UnregisteredItemDraft()))
                        } else {
                            updateRegisteredItems(listOf(RegisteredItemDraft(commodityCode = defaultCommodityCode)))
                        }
                        val firstRec = savedList.firstOrNull()
                        val tagMode = if (isUnregisteredItem) " [Non-Register]" else ""
                        val message = if (savedList.size == 1 && firstRec != null) {
                            "Bantuan Darurat$tagMode (${firstRec.quantity} ${firstRec.unit} ${firstRec.commodityName}) untuk ${firstRec.recipientName} dicatat!"
                        } else {
                            val summaryName = firstRec?.recipientName ?: "Penerima"
                            "Bantuan Darurat$tagMode (${savedList.size} komoditas) untuk $summaryName dicatat!"
                        }
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        errorBannerText = err.message
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmergencyOrange),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_submit_emergency_non_ktp_distribution")
            ) {
                Icon(
                    imageVector = Icons.Default.LocalShipping,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        isUnregisteredItem && activeItemCount > 1 ->
                            "CATAT $activeItemCount ITEM BANTUAN DARURAT (NON-REGISTER)"
                        isUnregisteredItem ->
                            "CATAT BANTUAN DARURAT (NON-REGISTER)"
                        activeItemCount > 1 ->
                            "SERAHKAN $activeItemCount ITEM BANTUAN DARURAT"
                        else ->
                            "SERAHKAN BANTUAN DARURAT (NON-SCAN e-KTP)"
                    },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.5.sp
                )
            }

            HorizontalDivider(color = Color(0xFF334155))

            // Kartu Fungsi Cetak & Unduh Berita Acara Penyaluran Logistik Darurat (PDF Resmi A4)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF0F172A),
                border = BorderStroke(1.dp, EmergencyCyan.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_emergency_distribution_document_actions")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DOKUMEN BERITA ACARA DARURAT (PDF)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = EmergencyCyan,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (emergencyRecords.isNotEmpty()) Color(0xFF065F46) else Color(0xFF334155)
                        ) {
                            Text(
                                text = "${emergencyRecords.size} Transaksi",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "Cetak langsung atau unduh Berita Acara Penyaluran Bantuan Darurat Awal (termasuk item non-register & alasan mendesak) dalam format PDF A4 resmi.",
                        fontSize = 10.5.sp,
                        color = Color(0xFFCBD5E1),
                        lineHeight = 14.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                EmergencyAidDistributionPdfExporter.printEmergencyDistributionPdf(
                                    context = context,
                                    records = emergencyRecords,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole,
                                    incidentCode = activeIncidentCode
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_print_emergency_distribution_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = "Cetak Langsung Berita Acara Darurat",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Cetak Dokumen",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                EmergencyAidDistributionPdfExporter.exportEmergencyDistributionPdf(
                                    context = context,
                                    records = emergencyRecords,
                                    officerName = officerName,
                                    officerNip = officerNip,
                                    officerRole = officerRole,
                                    incidentCode = activeIncidentCode
                                )
                            },
                            border = BorderStroke(1.2.dp, EmergencyAmber),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("btn_export_emergency_distribution_pdf")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PictureAsPdf,
                                contentDescription = "Unduh atau Bagikan PDF Berita Acara Darurat",
                                tint = EmergencyAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Unduh PDF",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = EmergencyAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
