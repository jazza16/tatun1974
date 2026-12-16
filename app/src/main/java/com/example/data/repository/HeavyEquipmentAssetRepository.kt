package com.example.data.repository

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class HeavyEquipmentAsset(
    val assetId: String,
    val equipmentName: String,
    val serialNumber: String,
    val operationalStatus: String,
    val assignedDriverOrOperator: String,
    val location: String,
    val lastServiceIso: String,
    val nextServiceIso: String,
    val engineHours: Double
)

class HeavyEquipmentAssetRepository private constructor() {
    private val _assets = MutableStateFlow<List<HeavyEquipmentAsset>>(
        listOf(
            HeavyEquipmentAsset(
                "HE-01",
                "Excavator Standar BPBD",
                "EXC-MMK-2024-01",
                "SIAP_OPERASI",
                "Slamet Riyadi (Operator TRC)",
                "Gudang Logistik Utama Pusdalops",
                "10 Nov 2026",
                "10 Des 2026",
                1245.5
            ),
            HeavyEquipmentAsset(
                "HE-02",
                "Perahu Karet Rescue 45 PK",
                "BOAT-SAR-02",
                "DIGUNAKAN",
                "Hitatun Arazak, S.A.P. (Danru TRC)",
                "Posko Taktis Ipuh",
                "01 Des 2026",
                "01 Jan 2027",
                320.0
            ),
            HeavyEquipmentAsset(
                "HE-03",
                "Genset Diesel 50 KVA Mobile",
                "GEN-50K-03",
                "SIAP_OPERASI",
                "Budi Santoso (Logistik)",
                "Pusdalops Pasar Mukomuko",
                "15 Okt 2026",
                "15 Des 2026",
                850.2
            ),
            HeavyEquipmentAsset(
                "HE-04",
                "Bulldozer D6H Land Clearing",
                "BLD-D6-01",
                "MAINTENANCE",
                "Ahmad Zulkarnain",
                "Bengkel Rekonstruksi Air Manjunto",
                "20 Sep 2026",
                "20 Nov 2026",
                2100.0
            ),
            HeavyEquipmentAsset(
                "HE-05",
                "Mobil Rescue Double Cabin 4x4",
                "ESC-4X4-07",
                "SIAP_OPERASI",
                "Yudha Sofrianto, S.A.P.",
                "Garasi Siaga Utama BPBD",
                "05 Des 2026",
                "05 Jan 2027",
                4500.8
            )
        )
    )
    val assets: StateFlow<List<HeavyEquipmentAsset>> = _assets.asStateFlow()

    fun updateAssetStatus(assetId: String, newStatus: String) {
        _assets.value = _assets.value.map { item ->
            if (item.assetId == assetId) item.copy(operationalStatus = newStatus) else item
        }
    }

    companion object {
        @Volatile
        private var instance: HeavyEquipmentAssetRepository? = null
        fun getInstance(): HeavyEquipmentAssetRepository =
            instance ?: synchronized(this) {
                instance ?: HeavyEquipmentAssetRepository().also { instance = it }
            }
    }
}
