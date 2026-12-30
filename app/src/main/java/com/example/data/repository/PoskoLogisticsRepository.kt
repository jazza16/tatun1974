package com.example.data.repository

import android.content.Context
import com.example.data.local.MukomukoVolunteerPoskoCatalog
import com.example.data.local.VolunteerPoskoPoint
import com.example.model.DalaAssessmentState
import com.example.model.UrgentNeedCategory
import com.example.model.UrgentNeedStatus
import com.example.util.MukomukoNikValidator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max

data class PoskoRefugeeUnit(
    val poskoId: String,
    val poskoCode: String,
    val poskoName: String,
    val district: String,
    val incidentId: String,
    val maxCapacity: Int,
    val totalJiwa: Int,
    val lansia: Int,
    val ibuHamil: Int,
    val balita: Int,
    val disabilitas: Int,
    val updatedAtIso: String,
    val updatedByOfficer: String
) {
    val totalKelompokRentan: Int
        get() = lansia + ibuHamil + balita + disabilitas

    val isFromDala: Boolean
        get() = poskoId.startsWith(PoskoLogisticsRepository.DALA_POSKO_ID_PREFIX)

    val isFromTrc: Boolean
        get() = poskoId.startsWith(PoskoLogisticsRepository.TRC_POSKO_ID_PREFIX)

    val occupancyPercent: Int
        get() = if (maxCapacity <= 0) 0 else ((totalJiwa * 100) / maxCapacity).coerceIn(0, 100)

    val operationalStatus: String
        get() = when {
            totalJiwa <= 0 && !isFromTrc -> "SIAGA"
            occupancyPercent >= 85 -> "PENUH"
            isFromTrc -> "DARURAT TRC"
            isFromDala -> "DARURAT DALA"
            else -> "AKTIF"
        }

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("poskoId", poskoId)
        put("poskoCode", poskoCode)
        put("poskoName", poskoName)
        put("district", district)
        put("incidentId", incidentId)
        put("maxCapacity", maxCapacity)
        put("totalJiwa", totalJiwa)
        put("lansia", lansia)
        put("ibuHamil", ibuHamil)
        put("balita", balita)
        put("disabilitas", disabilitas)
        put("updatedAtIso", updatedAtIso)
        put("updatedByOfficer", updatedByOfficer)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): PoskoRefugeeUnit = PoskoRefugeeUnit(
            poskoId = obj.optString("poskoId", ""),
            poskoCode = obj.optString("poskoCode", ""),
            poskoName = obj.optString("poskoName", ""),
            district = obj.optString("district", ""),
            incidentId = obj.optString("incidentId", "INC-202611-MM-0001"),
            maxCapacity = obj.optInt("maxCapacity", 500),
            totalJiwa = obj.optInt("totalJiwa", 0),
            lansia = obj.optInt("lansia", 0),
            ibuHamil = obj.optInt("ibuHamil", 0),
            balita = obj.optInt("balita", 0),
            disabilitas = obj.optInt("disabilitas", 0),
            updatedAtIso = obj.optString("updatedAtIso", ""),
            updatedByOfficer = obj.optString("updatedByOfficer", "Petugas Posko")
        )
    }
}

object WarehouseStandards {
    const val ZONE_A_PANGAN = "Zona A - Pangan Kering"
    const val ZONE_B_MEDIS = "Zona B - Medis & P3K"
    const val ZONE_C_HUNIAN = "Zona C - Hunian & Peralatan"
    const val ZONE_D_AIR = "Zona D - Air & Sanitasi"

    val ALL_ZONES = listOf(
        ZONE_A_PANGAN,
        ZONE_B_MEDIS,
        ZONE_C_HUNIAN,
        ZONE_D_AIR
    )

    val SOURCE_FUND_OPTIONS = listOf(
        "APBD BPBD Mukomuko",
        "BNPB Pusat",
        "Kemensos / Dinsos",
        "Hibah / CSR / Donatur"
    )

    val ITEM_CONDITIONS = listOf(
        "BAIK",
        "RUSAK_RINGAN",
        "KARANTINA_FEFO"
    )

    fun defaultZoneForCategory(category: String): String = when (category.uppercase(Locale.US)) {
        "PANGAN" -> ZONE_A_PANGAN
        "MEDIS" -> ZONE_B_MEDIS
        "HUNIAN" -> ZONE_C_HUNIAN
        "AIR_SANITASI" -> ZONE_D_AIR
        else -> ZONE_A_PANGAN
    }

    fun defaultRackForCategory(category: String): String = when (category.uppercase(Locale.US)) {
        "PANGAN" -> "RAK-A1-01"
        "MEDIS" -> "RAK-B1-02"
        "HUNIAN" -> "PALET-C1-01"
        "AIR_SANITASI" -> "PALET-D1-01"
        else -> "RAK-A2-01"
    }

    fun defaultStorageConditionForCategory(category: String): String = when (category.uppercase(Locale.US)) {
        "PANGAN" -> "Suhu Ruang Kering (18–25°C), Alas Pallet >=15cm"
        "MEDIS" -> "Ruang Sejuk Terlindung Cahaya (15–25°C)"
        "HUNIAN" -> "Area Pallet Kering Bebas Lembap"
        "AIR_SANITASI" -> "Area Tertutup Teduh Bebas Sinar Matahari Langsung"
        else -> "Suhu Ruang Kering Terkendali"
    }
}

data class PoskoLogisticCommodity(
    val code: String,
    val name: String,
    val category: String, // "PANGAN", "HUNIAN", "MEDIS", "AIR_SANITASI"
    val unit: String,
    val currentStock: Int,
    val minThreshold: Int = 10,
    val expiryDateIso: String? = null, // YYYY-MM-DD (FEFO tracking)
    val poskoCode: String = "POSKO-MM-001",
    val updatedAtIso: String = "",
    // Metadata WMS (Warehouse Management System) & Rantai Pasok Kebencanaan
    val warehouseZone: String = WarehouseStandards.defaultZoneForCategory(category),
    val rackBinLocation: String = WarehouseStandards.defaultRackForCategory(category),
    val batchNumber: String = "BCH-2026-MM01",
    val reorderPoint: Int = max(minThreshold * 2, 20),
    val maxStockCapacity: Int = 100,
    val storageCondition: String = WarehouseStandards.defaultStorageConditionForCategory(category),
    val sourceFund: String = "APBD BPBD Mukomuko",
    val itemCondition: String = "BAIK" // "BAIK", "RUSAK_RINGAN", "KARANTINA_FEFO"
) {
    /**
     * Aturan PRD SIPAGAR KITA: Jika stok < 10, status otomatis KRITIS (Merah Menyala).
     */
    val isCritical: Boolean
        get() = currentStock < minThreshold

    /**
     * Reorder Point (ROP) Rantai Pasok: Stok di atas kritis namun sudah menyentuh ambang buffer pemesanan ulang.
     */
    val isBelowReorderPoint: Boolean
        get() = !isCritical && currentStock <= reorderPoint

    val needsReplenishment: Boolean
        get() = currentStock <= reorderPoint || isExpired || itemCondition == "KARANTINA_FEFO"

    val recommendedRestockQty: Int
        get() = (maxStockCapacity - currentStock).coerceAtLeast(0)

    val utilizationPercent: Int
        get() = if (maxStockCapacity <= 0) 0 else ((currentStock * 100) / maxStockCapacity).coerceIn(0, 100)

    val daysUntilExpiry: Long?
        get() {
            val raw = expiryDateIso?.trim().orEmpty()
            if (raw.isEmpty()) return null
            return try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val target = sdf.parse(raw) ?: return null
                val diffMs = target.time - System.currentTimeMillis()
                TimeUnit.MILLISECONDS.toDays(diffMs)
            } catch (_: Exception) {
                null
            }
        }

    val isExpired: Boolean
        get() = (daysUntilExpiry ?: 999L) < 0L

    val isExpiringSoonFefo: Boolean
        get() {
            val days = daysUntilExpiry ?: return false
            return days in 0L..30L
        }

    val stockHealthLabel: String
        get() = when {
            isExpired || itemCondition == "KARANTINA_FEFO" -> "KARANTINA / EXP"
            isCritical -> "STATUS KRITIS (< 10)"
            isBelowReorderPoint -> "PERLU REORDER (ROP)"
            isExpiringSoonFefo -> "PRIORITAS FEFO"
            else -> "STOK AMAN"
        }

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("code", code)
        put("name", name)
        put("category", category)
        put("unit", unit)
        put("currentStock", currentStock)
        put("minThreshold", minThreshold)
        put("expiryDateIso", expiryDateIso ?: "")
        put("poskoCode", poskoCode)
        put("updatedAtIso", updatedAtIso)
        put("warehouseZone", warehouseZone)
        put("rackBinLocation", rackBinLocation)
        put("batchNumber", batchNumber)
        put("reorderPoint", reorderPoint)
        put("maxStockCapacity", maxStockCapacity)
        put("storageCondition", storageCondition)
        put("sourceFund", sourceFund)
        put("itemCondition", itemCondition)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): PoskoLogisticCommodity {
            val rawExp = obj.optString("expiryDateIso", "").trim()
            val category = obj.optString("category", "PANGAN")
            val minThreshold = obj.optInt("minThreshold", 10)
            return PoskoLogisticCommodity(
                code = obj.optString("code", ""),
                name = obj.optString("name", ""),
                category = category,
                unit = obj.optString("unit", "Paket"),
                currentStock = obj.optInt("currentStock", 0),
                minThreshold = minThreshold,
                expiryDateIso = rawExp.ifEmpty { null },
                poskoCode = obj.optString("poskoCode", "POSKO-MM-001"),
                updatedAtIso = obj.optString("updatedAtIso", ""),
                warehouseZone = obj.optString("warehouseZone", "").ifBlank {
                    WarehouseStandards.defaultZoneForCategory(category)
                },
                rackBinLocation = obj.optString("rackBinLocation", "").ifBlank {
                    WarehouseStandards.defaultRackForCategory(category)
                },
                batchNumber = obj.optString("batchNumber", "").ifBlank { "BCH-2026-MM01" },
                reorderPoint = obj.optInt("reorderPoint", max(minThreshold * 2, 20)),
                maxStockCapacity = obj.optInt("maxStockCapacity", 100).coerceAtLeast(10),
                storageCondition = obj.optString("storageCondition", "").ifBlank {
                    WarehouseStandards.defaultStorageConditionForCategory(category)
                },
                sourceFund = obj.optString("sourceFund", "").ifBlank { "APBD BPBD Mukomuko" },
                itemCondition = obj.optString("itemCondition", "").ifBlank { "BAIK" }
            )
        }
    }
}

/**
 * Buku Besar Mutasi Gudang & Rantai Pasok (Inbound Receiving, Outbound Dispatch ke Posko,
 * Stock Opname Fisik, serta Distribusi Bantuan NIK 16 Digit).
 */
data class WarehouseMovementRecord(
    val movementId: String,
    val movementType: String, // "INBOUND", "OUTBOUND_POSKO", "ADJUSTMENT_OPNAME", "DISTRIBUSI_NIK"
    val commodityCode: String,
    val commodityName: String,
    val quantityDelta: Int,
    val stockBefore: Int,
    val stockAfter: Int,
    val unit: String,
    val batchNumber: String,
    val warehouseZone: String,
    val rackBinLocation: String,
    val sourceOrDestination: String,
    val referenceDocNo: String,
    val notes: String,
    val officerName: String,
    val timestampIso: String
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("movementId", movementId)
        put("movementType", movementType)
        put("commodityCode", commodityCode)
        put("commodityName", commodityName)
        put("quantityDelta", quantityDelta)
        put("stockBefore", stockBefore)
        put("stockAfter", stockAfter)
        put("unit", unit)
        put("batchNumber", batchNumber)
        put("warehouseZone", warehouseZone)
        put("rackBinLocation", rackBinLocation)
        put("sourceOrDestination", sourceOrDestination)
        put("referenceDocNo", referenceDocNo)
        put("notes", notes)
        put("officerName", officerName)
        put("timestampIso", timestampIso)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): WarehouseMovementRecord = WarehouseMovementRecord(
            movementId = obj.optString("movementId", ""),
            movementType = obj.optString("movementType", "INBOUND"),
            commodityCode = obj.optString("commodityCode", ""),
            commodityName = obj.optString("commodityName", ""),
            quantityDelta = obj.optInt("quantityDelta", 0),
            stockBefore = obj.optInt("stockBefore", 0),
            stockAfter = obj.optInt("stockAfter", 0),
            unit = obj.optString("unit", "Paket"),
            batchNumber = obj.optString("batchNumber", "BCH-2026-MM01"),
            warehouseZone = obj.optString("warehouseZone", WarehouseStandards.ZONE_A_PANGAN),
            rackBinLocation = obj.optString("rackBinLocation", "RAK-A1-01"),
            sourceOrDestination = obj.optString("sourceOrDestination", "Gudang Utama BPBD"),
            referenceDocNo = obj.optString("referenceDocNo", "-"),
            notes = obj.optString("notes", ""),
            officerName = obj.optString("officerName", "Petugas Logistik"),
            timestampIso = obj.optString("timestampIso", "")
        )
    }
}

data class WarehouseZoneSummary(
    val zoneName: String,
    val skuCount: Int,
    val totalUnits: Int,
    val totalCapacity: Int,
    val criticalCount: Int,
    val belowRopCount: Int
) {
    val utilizationPercent: Int
        get() = if (totalCapacity <= 0) 0 else ((totalUnits * 100) / totalCapacity).coerceIn(0, 100)
}

data class WarehouseAnalyticsSummary(
    val totalSku: Int,
    val totalUnitsStored: Int,
    val totalMaxCapacity: Int,
    val overallUtilizationPercent: Int,
    val criticalCount: Int,
    val belowRopCount: Int,
    val fefoExpiringCount: Int,
    val expiredOrQuarantineCount: Int,
    val zoneSummaries: List<WarehouseZoneSummary>
)

data class ReorderRecommendation(
    val commodity: PoskoLogisticCommodity,
    val urgencyLevel: String, // "SEGERA (KRITIS)", "PRIORITAS (<= ROP)", "GANTI STOK (EXP)"
    val suggestedOrderQty: Int,
    val rationale: String
)

data class NikAidDistributionRecord(
    val distributionId: String,
    val recipientNik: String, // CHAR(16) Primary Key Anti-Data Ganda atau "DARURAT-NON-KTP" saat tindakan awal mendesak
    val recipientNoKk: String = "",
    val recipientName: String,
    val vulnerabilityGroup: String,
    val commodityCode: String,
    val commodityName: String,
    val quantity: Int,
    val unit: String,
    val poskoCode: String,
    val distributedByOfficer: String,
    val timestampIso: String,
    val isSyncedOfflineFirst: Boolean = false,
    val originRegionCode: String = "", // 6 digit Kemendagri (mis. 170602)
    val originRegionLabel: String = "", // Label wilayah asal (mis. Kec. Kota Mukomuko, Kab. Mukomuko (170602))
    val isMukomukoNik: Boolean = true,
    val domicileVerifierRole: String = "", // Wajib terisi jika KTP luar 1706 disetujui bersyarat
    val nonMukomukoDomicileReason: String = "", // Alasan domisili / catatan audit kemanusiaan UU 24/2007
    val isVerifiedByKtpScan: Boolean = true, // Kunci anti-kecurangan: wajib berasal dari Scan Cepat e-KTP kecuali mode Darurat Awal
    val ktpScanSource: String = "SCAN_KAMERA_EKTP", // SCAN_KAMERA_EKTP, SCAN_FOTO_EKTP, atau DARURAT_TANPA_SCAN_EKTP
    val isEmergencyInitialAction: Boolean = false, // True jika distribusi tindakan awal darurat tanpa mekanisme Scan e-KTP
    val emergencyUrgencyReason: String = "", // Alasan mendesak penggunaan form tanpa Scan e-KTP
    val beneficiaryVillageOrAddress: String = "", // Desa / Kelurahan / Posko pengungsian penerima tindakan awal
    val recipientCountPersons: Int = 1, // Jumlah jiwa terbantu dalam KK/kelompok penerima
    val isUnregisteredEmergencyItem: Boolean = false, // True jika bantuan darurat belum/tidak terdaftar di stok register gudang
    val unregisteredItemSource: String = "" // Sumber pengadaan mendesak / donatur spontan non-register
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("distributionId", distributionId)
        put("recipientNik", recipientNik)
        put("recipientNoKk", recipientNoKk)
        put("recipientName", recipientName)
        put("vulnerabilityGroup", vulnerabilityGroup)
        put("commodityCode", commodityCode)
        put("commodityName", commodityName)
        put("quantity", quantity)
        put("unit", unit)
        put("poskoCode", poskoCode)
        put("distributedByOfficer", distributedByOfficer)
        put("timestampIso", timestampIso)
        put("isSyncedOfflineFirst", isSyncedOfflineFirst)
        put("originRegionCode", originRegionCode)
        put("originRegionLabel", originRegionLabel)
        put("isMukomukoNik", isMukomukoNik)
        put("domicileVerifierRole", domicileVerifierRole)
        put("nonMukomukoDomicileReason", nonMukomukoDomicileReason)
        put("isVerifiedByKtpScan", isVerifiedByKtpScan)
        put("ktpScanSource", ktpScanSource)
        put("isEmergencyInitialAction", isEmergencyInitialAction)
        put("emergencyUrgencyReason", emergencyUrgencyReason)
        put("beneficiaryVillageOrAddress", beneficiaryVillageOrAddress)
        put("recipientCountPersons", recipientCountPersons)
        put("isUnregisteredEmergencyItem", isUnregisteredEmergencyItem)
        put("unregisteredItemSource", unregisteredItemSource)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): NikAidDistributionRecord {
            val rawNik = obj.optString("recipientNik", "")
            val isEmergencyInitial = obj.optBoolean("isEmergencyInitialAction", false)
            val parsedNik = if (rawNik.count { it.isDigit() } == 16) {
                MukomukoNikValidator.verifyNikStructure(rawNik)
            } else {
                null
            }
            val regionCode = obj.optString("originRegionCode", "").ifBlank {
                parsedNik?.regionCode6.orEmpty().ifBlank {
                    if (rawNik.any { it.isDigit() }) rawNik.take(6) else "DARURAT"
                }
            }
            val regionLabel = obj.optString("originRegionLabel", "").ifBlank {
                parsedNik?.regionSummaryLabel.orEmpty().ifBlank {
                    MukomukoNikValidator.getMukomukoDistrictName(regionCode)?.let {
                        "Kec. $it, Kab. Mukomuko ($regionCode)"
                    } ?: obj.optString("beneficiaryVillageOrAddress", "").ifBlank { "Kode Wilayah $regionCode" }
                }
            }
            val isMkm = if (obj.has("isMukomukoNik")) {
                obj.optBoolean("isMukomukoNik", regionCode.startsWith(MukomukoNikValidator.MUKOMUKO_PREFIX_4))
            } else if (isEmergencyInitial && rawNik.none { it.isDigit() }) {
                true
            } else {
                regionCode.startsWith(MukomukoNikValidator.MUKOMUKO_PREFIX_4) &&
                    MukomukoNikValidator.getMukomukoDistrictName(regionCode) != null
            }
            return NikAidDistributionRecord(
                distributionId = obj.optString("distributionId", ""),
                recipientNik = rawNik,
                recipientNoKk = obj.optString("recipientNoKk", ""),
                recipientName = obj.optString("recipientName", ""),
                vulnerabilityGroup = obj.optString("vulnerabilityGroup", "Lansia"),
                commodityCode = obj.optString("commodityCode", ""),
                commodityName = obj.optString("commodityName", ""),
                quantity = obj.optInt("quantity", 1),
                unit = obj.optString("unit", "Paket"),
                poskoCode = obj.optString("poskoCode", "POSKO-MM-001"),
                distributedByOfficer = obj.optString("distributedByOfficer", "Petugas Posko"),
                timestampIso = obj.optString("timestampIso", ""),
                isSyncedOfflineFirst = obj.optBoolean("isSyncedOfflineFirst", false),
                originRegionCode = regionCode,
                originRegionLabel = regionLabel,
                isMukomukoNik = isMkm,
                domicileVerifierRole = obj.optString("domicileVerifierRole", ""),
                nonMukomukoDomicileReason = obj.optString("nonMukomukoDomicileReason", ""),
                isVerifiedByKtpScan = obj.optBoolean("isVerifiedByKtpScan", true),
                ktpScanSource = obj.optString("ktpScanSource", "SCAN_KAMERA_EKTP"),
                isEmergencyInitialAction = isEmergencyInitial,
                emergencyUrgencyReason = obj.optString("emergencyUrgencyReason", ""),
                beneficiaryVillageOrAddress = obj.optString("beneficiaryVillageOrAddress", ""),
                recipientCountPersons = obj.optInt("recipientCountPersons", 1).coerceAtLeast(1),
                isUnregisteredEmergencyItem = obj.optBoolean("isUnregisteredEmergencyItem", false),
                unregisteredItemSource = obj.optString("unregisteredItemSource", "")
            )
        }
    }
}

data class PoskoDalaLockedSnapshot(
    val incidentId: String,
    val activePoskoCount: Int,
    val totalJiwa: Int,
    val lansia: Int,
    val ibuHamil: Int,
    val balita: Int,
    val disabilitas: Int,
    val lockedAtIso: String,
    val lockedByOfficer: String,
    val isLocked: Boolean = true
) {
    val totalKelompokRentan: Int
        get() = lansia + ibuHamil + balita + disabilitas

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("incidentId", incidentId)
        put("activePoskoCount", activePoskoCount)
        put("totalJiwa", totalJiwa)
        put("lansia", lansia)
        put("ibuHamil", ibuHamil)
        put("balita", balita)
        put("disabilitas", disabilitas)
        put("lockedAtIso", lockedAtIso)
        put("lockedByOfficer", lockedByOfficer)
        put("isLocked", isLocked)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): PoskoDalaLockedSnapshot = PoskoDalaLockedSnapshot(
            incidentId = obj.optString("incidentId", "INC-202611-MM-0001"),
            activePoskoCount = obj.optInt("activePoskoCount", 15),
            totalJiwa = obj.optInt("totalJiwa", 0),
            lansia = obj.optInt("lansia", 0),
            ibuHamil = obj.optInt("ibuHamil", 0),
            balita = obj.optInt("balita", 0),
            disabilitas = obj.optInt("disabilitas", 0),
            lockedAtIso = obj.optString("lockedAtIso", ""),
            lockedByOfficer = obj.optString("lockedByOfficer", ""),
            isLocked = obj.optBoolean("isLocked", true)
        )
    }
}

/**
 * Antrean Tindak Lanjut Logistik & Droping Posko dari Temuan Kaji Cepat TRC
 * yang telah mendapat Persetujuan Kepala Pelaksana (Kalaksa) BPBD.
 */
data class TrcLogisticsFollowUpRequest(
    val requestId: String,
    val trcReportId: String,
    val assignmentLetterNumber: String,
    val poskoId: String,
    val poskoCode: String,
    val poskoName: String,
    val district: String,
    val commodityCode: String,
    val itemName: String,
    val requestedQuantity: Int,
    val unit: String,
    val priority: String,
    val notes: String,
    val kalaksaName: String,
    val approvedAtIso: String,
    val status: String = "MENUNGGU_DROPING", // "MENUNGGU_DROPING" | "TERPENUHI"
    val fulfilledRefDocNo: String = "",
    val fulfilledAtIso: String = ""
) {
    val isPending: Boolean
        get() = status == "MENUNGGU_DROPING"

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("requestId", requestId)
        put("trcReportId", trcReportId)
        put("assignmentLetterNumber", assignmentLetterNumber)
        put("poskoId", poskoId)
        put("poskoCode", poskoCode)
        put("poskoName", poskoName)
        put("district", district)
        put("commodityCode", commodityCode)
        put("itemName", itemName)
        put("requestedQuantity", requestedQuantity)
        put("unit", unit)
        put("priority", priority)
        put("notes", notes)
        put("kalaksaName", kalaksaName)
        put("approvedAtIso", approvedAtIso)
        put("status", status)
        put("fulfilledRefDocNo", fulfilledRefDocNo)
        put("fulfilledAtIso", fulfilledAtIso)
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): TrcLogisticsFollowUpRequest = TrcLogisticsFollowUpRequest(
            requestId = obj.optString("requestId", ""),
            trcReportId = obj.optString("trcReportId", ""),
            assignmentLetterNumber = obj.optString("assignmentLetterNumber", ""),
            poskoId = obj.optString("poskoId", ""),
            poskoCode = obj.optString("poskoCode", "POSKO-MM-001"),
            poskoName = obj.optString("poskoName", ""),
            district = obj.optString("district", "Kota Mukomuko"),
            commodityCode = obj.optString("commodityCode", "LOG-SEMBAKO"),
            itemName = obj.optString("itemName", ""),
            requestedQuantity = obj.optInt("requestedQuantity", 1),
            unit = obj.optString("unit", "Paket"),
            priority = obj.optString("priority", "KRITIS (0–6 JAM)"),
            notes = obj.optString("notes", ""),
            kalaksaName = obj.optString("kalaksaName", "RURI IRWANDI, ST, MT"),
            approvedAtIso = obj.optString("approvedAtIso", ""),
            status = obj.optString("status", "MENUNGGU_DROPING"),
            fulfilledRefDocNo = obj.optString("fulfilledRefDocNo", ""),
            fulfilledAtIso = obj.optString("fulfilledAtIso", "")
        )
    }
}

/**
 * Repository Offline-First untuk Pengelolaan Pengungsi, Seluruh 15+ Posko Kecamatan/DALA/TRC,
 * serta Sistem Manajemen Gudang (WMS) & Rantai Pasok Logistik BPBD Kabupaten Mukomuko.
 */
class PoskoLogisticsRepository internal constructor(
    private val prefs: android.content.SharedPreferences?,
    private val appContext: Context? = null
) {

    private val _poskoUnits = MutableStateFlow<List<PoskoRefugeeUnit>>(emptyList())
    val poskoUnits: StateFlow<List<PoskoRefugeeUnit>> = _poskoUnits.asStateFlow()

    private val _logisticStocks = MutableStateFlow<List<PoskoLogisticCommodity>>(emptyList())
    val logisticStocks: StateFlow<List<PoskoLogisticCommodity>> = _logisticStocks.asStateFlow()

    private val _distributionLedger = MutableStateFlow<List<NikAidDistributionRecord>>(emptyList())
    val distributionLedger: StateFlow<List<NikAidDistributionRecord>> = _distributionLedger.asStateFlow()

    private val _movementLedger = MutableStateFlow<List<WarehouseMovementRecord>>(emptyList())
    val movementLedger: StateFlow<List<WarehouseMovementRecord>> = _movementLedger.asStateFlow()

    private val _dalaLockedSnapshot = MutableStateFlow<PoskoDalaLockedSnapshot?>(null)
    val dalaLockedSnapshot: StateFlow<PoskoDalaLockedSnapshot?> = _dalaLockedSnapshot.asStateFlow()

    private val _dalaSyncedPoskoPoints = MutableStateFlow<List<VolunteerPoskoPoint>>(emptyList())
    val dalaSyncedPoskoPoints: StateFlow<List<VolunteerPoskoPoint>> = _dalaSyncedPoskoPoints.asStateFlow()

    private val _trcFollowUpRequests = MutableStateFlow<List<TrcLogisticsFollowUpRequest>>(emptyList())
    val trcFollowUpRequests: StateFlow<List<TrcLogisticsFollowUpRequest>> = _trcFollowUpRequests.asStateFlow()

    init {
        loadFromLocalStorage()
    }

    private fun nowIsoString(): String {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            sdf.format(Date())
        } catch (_: Exception) {
            "2026-11-28 08:00"
        }
    }

    private fun generateRefCode(prefix: String): String {
        val suffix = (System.currentTimeMillis() % 1_000_000L).toString().padStart(6, '0')
        return "$prefix-$suffix"
    }

    /**
     * Memastikan seluruh 15 Posko Induk Kecamatan Kabupaten Mukomuko selalu tampil di Manajemen Posko
     * tanpa menghapus atau menimpa data pengungsi yang sudah diperbarui petugas maupun Posko baru DALA.
     */
    private fun ensureAll15DistrictPoskoPresent(loaded: List<PoskoRefugeeUnit>): List<PoskoRefugeeUnit> {
        val canonicalSeed = defaultPoskoSeed()
        val existingByDistrict = loaded
            .filterNot { it.poskoId.startsWith(DALA_POSKO_ID_PREFIX) }
            .associateBy { it.district.trim().lowercase(Locale.US) }
        val existingById = loaded.associateBy { it.poskoId }

        val mergedBase = canonicalSeed.map { seedUnit ->
            existingById[seedUnit.poskoId]
                ?: existingByDistrict[seedUnit.district.trim().lowercase(Locale.US)]
                ?: seedUnit
        }

        val mergedIds = mergedBase.map { it.poskoId }.toSet()
        val extraUnits = loaded.filter { it.poskoId !in mergedIds }
        return mergedBase + extraUnits
    }

    private fun loadFromLocalStorage() {
        // 1. Load Posko Units (otomatis lengkapi 15 Kecamatan + seluruh Posko DALA)
        val poskoRaw = prefs?.getString(KEY_POSKO_UNITS, null)
        val loadedPosko = if (!poskoRaw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(poskoRaw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val itemObj = arr.optJSONObject(i)
                        if (itemObj != null) add(PoskoRefugeeUnit.fromJsonObject(itemObj))
                    }
                }
            }.getOrNull()
        } else null

        if (loadedPosko.isNullOrEmpty()) {
            _poskoUnits.value = defaultPoskoSeed()
            savePoskoUnits()
        } else {
            val completePoskoList = ensureAll15DistrictPoskoPresent(loadedPosko)
            _poskoUnits.value = completePoskoList
            if (completePoskoList.size != loadedPosko.size) {
                savePoskoUnits()
            }
        }

        // 2. Load Logistic Stocks (dengan auto-migrasi field WMS bawaan)
        val stockRaw = prefs?.getString(KEY_LOGISTIC_STOCKS, null)
        val loadedStocks = if (!stockRaw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(stockRaw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val itemObj = arr.optJSONObject(i)
                        if (itemObj != null) add(PoskoLogisticCommodity.fromJsonObject(itemObj))
                    }
                }
            }.getOrNull()
        } else null

        if (loadedStocks.isNullOrEmpty()) {
            _logisticStocks.value = defaultLogisticsSeed()
            saveLogisticStocks()
        } else {
            _logisticStocks.value = loadedStocks
        }

        // 3. Load Distribution Ledger
        val ledgerRaw = prefs?.getString(KEY_DISTRIBUTION_LEDGER, null)
        val loadedLedger = if (!ledgerRaw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(ledgerRaw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val itemObj = arr.optJSONObject(i)
                        if (itemObj != null) add(NikAidDistributionRecord.fromJsonObject(itemObj))
                    }
                }
            }.getOrNull()
        } else null

        if (loadedLedger.isNullOrEmpty()) {
            _distributionLedger.value = defaultDistributionSeed()
            saveDistributionLedger()
        } else {
            _distributionLedger.value = loadedLedger
        }

        // 4. Load Warehouse Movement Ledger (Buku Besar Mutasi Gudang)
        val movementsRaw = prefs?.getString(KEY_WAREHOUSE_MOVEMENTS, null)
        val loadedMovements = if (!movementsRaw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(movementsRaw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val itemObj = arr.optJSONObject(i)
                        if (itemObj != null) add(WarehouseMovementRecord.fromJsonObject(itemObj))
                    }
                }
            }.getOrNull()
        } else null

        if (loadedMovements.isNullOrEmpty()) {
            _movementLedger.value = defaultWarehouseMovementSeed()
            saveMovementLedger()
        } else {
            _movementLedger.value = loadedMovements
        }

        // 5. Load Locked DaLA Snapshot
        val snapshotRaw = prefs?.getString(KEY_DALA_SNAPSHOT, null)
        if (!snapshotRaw.isNullOrBlank()) {
            _dalaLockedSnapshot.value = runCatching {
                PoskoDalaLockedSnapshot.fromJsonObject(JSONObject(snapshotRaw))
            }.getOrNull()
        }

        // 6. Load DALA-Synced Posko Points (fallback baca langsung dari draft Form DALA jika belum tersimpan)
        val dalaPoskoRaw = prefs?.getString(KEY_DALA_SYNCED_POSKO_POINTS, null)
        val loadedDalaPosko = if (!dalaPoskoRaw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(dalaPoskoRaw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val itemObj = arr.optJSONObject(i)
                        if (itemObj != null) add(VolunteerPoskoPoint.fromJsonObject(itemObj))
                    }
                }
            }.getOrNull()
        } else {
            val draftJson = appContext
                ?.getSharedPreferences("bpbd_dala_autosave_prefs", Context.MODE_PRIVATE)
                ?.getString("dala_assessment_draft_json", null)
            draftJson?.let { raw ->
                DalaAssessmentState.fromJson(raw)?.let { savedAssessment ->
                    MukomukoVolunteerPoskoCatalog.createDalaPoskoPoints(savedAssessment)
                }
            }
        }
        _dalaSyncedPoskoPoints.value = loadedDalaPosko.orEmpty()

        // 7. Load Antrean Tindak Lanjut Logistik TRC Disetujui Kalaksa BPBD
        val trcReqRaw = prefs?.getString(KEY_TRC_FOLLOW_UP_REQUESTS, null)
        val loadedTrcReqs = if (!trcReqRaw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(trcReqRaw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val itemObj = arr.optJSONObject(i)
                        if (itemObj != null) add(TrcLogisticsFollowUpRequest.fromJsonObject(itemObj))
                    }
                }
            }.getOrNull()
        } else null
        _trcFollowUpRequests.value = loadedTrcReqs.orEmpty()
    }

    private fun saveTrcFollowUpRequests() {
        runCatching {
            val arr = JSONArray()
            _trcFollowUpRequests.value.forEach { arr.put(it.toJsonObject()) }
            prefs?.edit()?.putString(KEY_TRC_FOLLOW_UP_REQUESTS, arr.toString())?.apply()
        }
    }

    /**
     * Sinkronisasi langsung hasil Kaji Cepat TRC ke Modul Manajemen Posko & Logistik:
     * 1. Mengaktifkan / memperbarui Posko Lapangan TRC beserta data pengungsi & kelompok rentan.
     * 2. Meneruskan seluruh kebutuhan mendesak TRC menjadi antrean tindak lanjut droping gudang WMS.
     */
    fun syncTrcApprovedFindings(
        report: TrcRapidAssessmentState,
        assignmentLetterNumber: String = "",
        kalaksaName: String = "RURI IRWANDI, ST, MT"
    ): Pair<PoskoRefugeeUnit, List<TrcLogisticsFollowUpRequest>> {
        val now = nowIsoString()
        val normalizedDistrict = MukomukoVolunteerPoskoCatalog.normalizeDistrictName(report.district)
        val safeTotal = max(report.totalEvacuees, report.totalVulnerable)

        val syncedPosko: PoskoRefugeeUnit
        val currentUnits = ensureAll15DistrictPoskoPresent(_poskoUnits.value).toMutableList()
        if (report.poskoActivated && report.activatedPoskoName.isNotBlank()) {
            val cleanId = "$TRC_POSKO_ID_PREFIX${report.incidentCode.replace(Regex("[^A-Za-z0-9_]"), "_")}"
            val existingIdx = currentUnits.indexOfFirst { it.poskoId == cleanId }
            val trcCode = "TRC-${report.incidentCode.takeLast(3).ifBlank { "001" }}"
            val unit = PoskoRefugeeUnit(
                poskoId = cleanId,
                poskoCode = trcCode,
                poskoName = report.activatedPoskoName.trim(),
                district = normalizedDistrict,
                incidentId = report.incidentCode,
                maxCapacity = max(200, safeTotal + 50),
                totalJiwa = safeTotal,
                lansia = report.lansia,
                ibuHamil = report.ibuHamil,
                balita = report.balita,
                disabilitas = report.disabilitas,
                updatedAtIso = now,
                updatedByOfficer = "TRC (Acc Kalaksa: $kalaksaName)"
            )
            if (existingIdx >= 0) currentUnits[existingIdx] = unit else currentUnits.add(unit)
            syncedPosko = unit
        } else {
            val districtIdx = currentUnits.indexOfFirst {
                !it.isFromDala && !it.isFromTrc && it.district.equals(normalizedDistrict, ignoreCase = true)
            }.takeIf { it >= 0 } ?: 0
            val base = currentUnits[districtIdx]
            val updated = base.copy(
                incidentId = report.incidentCode,
                totalJiwa = max(base.totalJiwa, safeTotal),
                lansia = max(base.lansia, report.lansia),
                ibuHamil = max(base.ibuHamil, report.ibuHamil),
                balita = max(base.balita, report.balita),
                disabilitas = max(base.disabilitas, report.disabilitas),
                updatedAtIso = now,
                updatedByOfficer = "TRC (Acc Kalaksa: $kalaksaName)"
            )
            currentUnits[districtIdx] = updated
            syncedPosko = updated
        }
        _poskoUnits.value = currentUnits
        savePoskoUnits()

        val existingById = _trcFollowUpRequests.value.associateBy { it.requestId }
        val newRequests = report.urgentNeeds.mapIndexed { idx, need ->
            val reqId = "REQ-${report.incidentCode}-${need.id.ifBlank { idx.toString() }}"
            val prev = existingById[reqId]
            val mappedSkuCode = when (need.category) {
                UrgentNeedCategory.LOGISTIK -> "LOG-SEMBAKO"
                UrgentNeedCategory.AIR_BERSIH -> "LOG-AIR"
                UrgentNeedCategory.TENDA -> "LOG-TENDA"
                UrgentNeedCategory.MEDIS -> "LOG-OBAT"
                UrgentNeedCategory.ALAT_BERAT -> "LOG-TENDA"
            }
            TrcLogisticsFollowUpRequest(
                requestId = reqId,
                trcReportId = report.incidentCode,
                assignmentLetterNumber = assignmentLetterNumber,
                poskoId = syncedPosko.poskoId,
                poskoCode = syncedPosko.poskoCode,
                poskoName = syncedPosko.poskoName,
                district = syncedPosko.district,
                commodityCode = mappedSkuCode,
                itemName = need.category.label,
                requestedQuantity = need.quantity.coerceAtLeast(1),
                unit = need.unit.ifBlank { need.category.defaultUnit },
                priority = if (need.status == UrgentNeedStatus.MENDESAK) "MENDESAK" else "TERSEDIA",
                notes = need.notes,
                kalaksaName = kalaksaName,
                approvedAtIso = now,
                status = prev?.status ?: "MENUNGGU_DROPING",
                fulfilledRefDocNo = prev?.fulfilledRefDocNo ?: "",
                fulfilledAtIso = prev?.fulfilledAtIso ?: ""
            )
        }

        val otherRequests = _trcFollowUpRequests.value.filterNot { it.trcReportId == report.incidentCode }
        _trcFollowUpRequests.value = newRequests + otherRequests
        saveTrcFollowUpRequests()
        return syncedPosko to newRequests
    }

    /**
     * Memenuhi permintaan droping logistik TRC yang telah disetujui Kalaksa BPBD
     * langsung dari Gudang WMS ke Posko TRC beserta penerbitan Surat Jalan otomatis.
     */
    fun fulfillTrcFollowUpRequest(
        requestId: String,
        officerName: String
    ): Result<WarehouseMovementRecord> {
        val req = _trcFollowUpRequests.value.firstOrNull { it.requestId == requestId }
            ?: return Result.failure(IllegalArgumentException("Permintaan tindak lanjut TRC tidak ditemukan."))
        if (!req.isPending) {
            return Result.failure(IllegalStateException("Permintaan droping ini sudah dipenuhi (${req.fulfilledRefDocNo})."))
        }

        val matchingSku = _logisticStocks.value.firstOrNull { it.code == req.commodityCode }
            ?: _logisticStocks.value.firstOrNull { it.name.contains(req.itemName, ignoreCase = true) }

        val dispatchResult = if (matchingSku != null) {
            dispatchStockToPosko(
                commodityCode = matchingSku.code,
                quantity = req.requestedQuantity,
                destinationPoskoCode = req.poskoCode,
                destinationPoskoName = req.poskoName,
                notes = "Tindak Lanjut TRC (${req.trcReportId} / Acc Kalaksa ${req.kalaksaName}): ${req.notes}",
                officerName = officerName
            )
        } else {
            val now = nowIsoString()
            val refDoc = generateRefCode("SJ-TRC")
            val customMovement = WarehouseMovementRecord(
                movementId = generateRefCode("MOV-OUT"),
                movementType = "OUTBOUND_POSKO",
                commodityCode = req.commodityCode.ifBlank { "TRC-CUSTOM" },
                commodityName = req.itemName,
                quantityDelta = -req.requestedQuantity,
                stockBefore = req.requestedQuantity,
                stockAfter = 0,
                unit = req.unit,
                batchNumber = "TRC-NON-SKU",
                warehouseZone = WarehouseStandards.ZONE_C_HUNIAN,
                rackBinLocation = "STAGING-TRC",
                sourceOrDestination = "${req.poskoCode} • ${req.poskoName}",
                referenceDocNo = refDoc,
                notes = "Tindak Lanjut Non-SKU TRC (${req.trcReportId} / Acc Kalaksa ${req.kalaksaName}): ${req.notes}",
                officerName = officerName.ifBlank { "Petugas Gudang BPBD" },
                timestampIso = now
            )
            appendMovement(customMovement)
            Result.success(customMovement)
        }

        return dispatchResult.onSuccess { mov ->
            _trcFollowUpRequests.value = _trcFollowUpRequests.value.map { item ->
                if (item.requestId == requestId) {
                    item.copy(
                        status = "TERPENUHI",
                        fulfilledRefDocNo = mov.referenceDocNo,
                        fulfilledAtIso = mov.timestampIso
                    )
                } else {
                    item
                }
            }
            saveTrcFollowUpRequests()
        }
    }

    private fun saveDalaSyncedPoskoPoints() {
        runCatching {
            val arr = JSONArray()
            _dalaSyncedPoskoPoints.value.forEach { arr.put(it.toJsonObject()) }
            prefs?.edit()?.putString(KEY_DALA_SYNCED_POSKO_POINTS, arr.toString())?.apply()
        }
    }

    /**
     * Mensinkronkan seluruh Titik Pengungsian / Posko baru yang diinput di Form DALA
     * secara otomatis ke Peta Sebaran Posko & Relawan serta daftar Unit Posko Pengungsian.
     */
    fun syncDalaEvacuationSites(assessment: DalaAssessmentState): List<VolunteerPoskoPoint> {
        val syncedPoints = MukomukoVolunteerPoskoCatalog.createDalaPoskoPoints(assessment)
        _dalaSyncedPoskoPoints.value = syncedPoints
        saveDalaSyncedPoskoPoints()

        val existingNonDalaUnits = ensureAll15DistrictPoskoPresent(
            _poskoUnits.value.filterNot { it.poskoId.startsWith(DALA_POSKO_ID_PREFIX) }
        )
        val existingDalaById = _poskoUnits.value
            .filter { it.poskoId.startsWith(DALA_POSKO_ID_PREFIX) }
            .associateBy { it.poskoId }

        val officerLabel = assessment.officerName.ifBlank { "Petugas DaLA" }
        val incidentLabel = assessment.assessmentId.ifBlank { "DALA-AKTIF" }
        val syncedUnits = syncedPoints.mapIndexed { idx, point ->
            val unitId = "$DALA_POSKO_ID_PREFIX${point.dalaSiteId}"
            val previous = existingDalaById[unitId]
            PoskoRefugeeUnit(
                poskoId = unitId,
                poskoCode = "DALA-${(idx + 1).toString().padStart(2, '0')}",
                poskoName = point.poskoName,
                district = point.districtName,
                incidentId = incidentLabel,
                maxCapacity = max(previous?.maxCapacity ?: 150, point.evacueeCount + 50),
                totalJiwa = point.evacueeCount,
                lansia = previous?.lansia ?: 0,
                ibuHamil = previous?.ibuHamil ?: 0,
                balita = previous?.balita ?: 0,
                disabilitas = previous?.disabilitas ?: 0,
                updatedAtIso = nowIsoString(),
                updatedByOfficer = officerLabel
            )
        }
        _poskoUnits.value = existingNonDalaUnits + syncedUnits
        savePoskoUnits()
        return syncedPoints
    }

    private fun savePoskoUnits() {
        runCatching {
            val arr = JSONArray()
            _poskoUnits.value.forEach { arr.put(it.toJsonObject()) }
            prefs?.edit()?.putString(KEY_POSKO_UNITS, arr.toString())?.apply()
        }
    }

    private fun saveLogisticStocks() {
        runCatching {
            val arr = JSONArray()
            _logisticStocks.value.forEach { arr.put(it.toJsonObject()) }
            prefs?.edit()?.putString(KEY_LOGISTIC_STOCKS, arr.toString())?.apply()
        }
    }

    private fun saveDistributionLedger() {
        runCatching {
            val arr = JSONArray()
            _distributionLedger.value.forEach { arr.put(it.toJsonObject()) }
            prefs?.edit()?.putString(KEY_DISTRIBUTION_LEDGER, arr.toString())?.apply()
        }
    }

    private fun saveMovementLedger() {
        runCatching {
            val arr = JSONArray()
            _movementLedger.value.take(250).forEach { arr.put(it.toJsonObject()) }
            prefs?.edit()?.putString(KEY_WAREHOUSE_MOVEMENTS, arr.toString())?.apply()
        }
    }

    private fun appendMovement(record: WarehouseMovementRecord) {
        _movementLedger.value = (listOf(record) + _movementLedger.value).take(250)
        saveMovementLedger()
    }

    // =============================================================================================
    // ANALITIK GUDANG & RANTAI PASOK (WMS KPI, FEFO PICKING QUEUE, REORDER POINT RECOMMENDATIONS)
    // =============================================================================================

    fun getWarehouseAnalytics(stocks: List<PoskoLogisticCommodity> = _logisticStocks.value): WarehouseAnalyticsSummary {
        val totalUnits = stocks.sumOf { it.currentStock }
        val totalCap = stocks.sumOf { it.maxStockCapacity }.coerceAtLeast(1)
        val overallUtil = ((totalUnits * 100) / totalCap).coerceIn(0, 100)

        val zoneNames = (WarehouseStandards.ALL_ZONES + stocks.map { it.warehouseZone }).distinct()
        val zoneSummaries = zoneNames.map { zone ->
            val itemsInZone = stocks.filter { it.warehouseZone == zone }
            WarehouseZoneSummary(
                zoneName = zone,
                skuCount = itemsInZone.size,
                totalUnits = itemsInZone.sumOf { it.currentStock },
                totalCapacity = itemsInZone.sumOf { it.maxStockCapacity },
                criticalCount = itemsInZone.count { it.isCritical },
                belowRopCount = itemsInZone.count { it.isBelowReorderPoint }
            )
        }.filter { it.skuCount > 0 }

        return WarehouseAnalyticsSummary(
            totalSku = stocks.size,
            totalUnitsStored = totalUnits,
            totalMaxCapacity = totalCap,
            overallUtilizationPercent = overallUtil,
            criticalCount = stocks.count { it.isCritical },
            belowRopCount = stocks.count { it.isBelowReorderPoint },
            fefoExpiringCount = stocks.count { it.isExpiringSoonFefo },
            expiredOrQuarantineCount = stocks.count { it.isExpired || it.itemCondition == "KARANTINA_FEFO" },
            zoneSummaries = zoneSummaries
        )
    }

    /**
     * Antrean Picking FEFO (First Expired, First Out): Mengurutkan barang gudang dari masa kedaluwarsa
     * paling dekat agar petugas gudang mengeluarkan batch prioritas terlebih dahulu.
     */
    fun getFefoPickingQueue(stocks: List<PoskoLogisticCommodity> = _logisticStocks.value): List<PoskoLogisticCommodity> {
        return stocks.sortedWith(
            compareBy<PoskoLogisticCommodity> { item ->
                when {
                    item.isExpired || item.itemCondition == "KARANTINA_FEFO" -> 0
                    item.isExpiringSoonFefo -> 1
                    item.daysUntilExpiry != null -> 2
                    else -> 3
                }
            }.thenBy { it.daysUntilExpiry ?: Long.MAX_VALUE }
                .thenBy { it.currentStock }
        )
    }

    /**
     * Rekomendasi Pengadaan Ulang / Restock Otomatis berbasis Reorder Point (ROP) & Buffer Stock.
     */
    fun getReorderRecommendations(stocks: List<PoskoLogisticCommodity> = _logisticStocks.value): List<ReorderRecommendation> {
        return stocks
            .filter { it.needsReplenishment }
            .sortedWith(
                compareBy<PoskoLogisticCommodity> {
                    when {
                        it.isCritical -> 0
                        it.isExpired || it.itemCondition == "KARANTINA_FEFO" -> 1
                        else -> 2
                    }
                }.thenBy { it.currentStock }
            )
            .map { item ->
                val urgency = when {
                    item.isCritical -> "SEGERA (KRITIS < ${item.minThreshold})"
                    item.isExpired || item.itemCondition == "KARANTINA_FEFO" -> "GANTI BATCH (KARANTINA)"
                    else -> "PRIORITAS REORDER (<= ROP ${item.reorderPoint})"
                }
                val suggested = item.recommendedRestockQty.coerceAtLeast(item.reorderPoint)
                val rationale = when {
                    item.isCritical -> "Stok tersisa ${item.currentStock} ${item.unit} di bawah batas kritis (${item.minThreshold}). Segera ajukan droping/pengadaan ke ${item.sourceFund}."
                    item.isExpired || item.itemCondition == "KARANTINA_FEFO" -> "Batch ${item.batchNumber} (${item.rackBinLocation}) perlu ditarik/karantina FEFO dan diganti stok baru."
                    else -> "Stok (${item.currentStock} ${item.unit}) menyentuh Reorder Point (${item.reorderPoint} ${item.unit}). Rekomendasi isi ulang +$suggested ${item.unit} ke kapasitas optimal (${item.maxStockCapacity})."
                }
                ReorderRecommendation(
                    commodity = item,
                    urgencyLevel = urgency,
                    suggestedOrderQty = suggested,
                    rationale = rationale
                )
            }
    }

    // =============================================================================================
    // TRANSAKSI OPERASIONAL GUDANG (INBOUND RECEIVING, OUTBOUND DISPATCH POSKO, STOCK OPNAME FISIK)
    // =============================================================================================

    /**
     * 1. Penerimaan Barang Masuk Gudang (Goods Receipt / Inbound) dengan penempatan Zona, Rak/Bin, Batch & FEFO.
     */
    fun receiveInboundStock(
        commodityCode: String,
        quantity: Int,
        batchNumber: String,
        expiryDateIso: String?,
        warehouseZone: String,
        rackBinLocation: String,
        sourceFund: String,
        referenceDocNo: String,
        notes: String,
        officerName: String
    ): Result<WarehouseMovementRecord> {
        if (quantity <= 0) {
            return Result.failure(IllegalArgumentException("Jumlah penerimaan barang masuk harus minimal 1 unit."))
        }
        val existing = _logisticStocks.value.firstOrNull { it.code == commodityCode }
            ?: return Result.failure(IllegalArgumentException("Komoditas logistik tidak ditemukan di gudang."))

        val stockBefore = existing.currentStock
        val stockAfter = stockBefore + quantity
        val cleanBatch = batchNumber.trim().ifBlank { existing.batchNumber }
        val cleanZone = warehouseZone.trim().ifBlank { existing.warehouseZone }
        val cleanRack = rackBinLocation.trim().ifBlank { existing.rackBinLocation }
        val cleanSource = sourceFund.trim().ifBlank { existing.sourceFund }
        val cleanExp = expiryDateIso?.trim()?.ifBlank { null } ?: existing.expiryDateIso
        val now = nowIsoString()

        _logisticStocks.value = _logisticStocks.value.map { item ->
            if (item.code == commodityCode) {
                item.copy(
                    currentStock = stockAfter,
                    maxStockCapacity = max(item.maxStockCapacity, stockAfter),
                    batchNumber = cleanBatch,
                    expiryDateIso = cleanExp,
                    warehouseZone = cleanZone,
                    rackBinLocation = cleanRack,
                    sourceFund = cleanSource,
                    itemCondition = "BAIK",
                    updatedAtIso = now
                )
            } else {
                item
            }
        }
        saveLogisticStocks()

        val movement = WarehouseMovementRecord(
            movementId = generateRefCode("MOV-IN"),
            movementType = "INBOUND",
            commodityCode = existing.code,
            commodityName = existing.name,
            quantityDelta = quantity,
            stockBefore = stockBefore,
            stockAfter = stockAfter,
            unit = existing.unit,
            batchNumber = cleanBatch,
            warehouseZone = cleanZone,
            rackBinLocation = cleanRack,
            sourceOrDestination = cleanSource,
            referenceDocNo = referenceDocNo.trim().ifBlank { generateRefCode("BAST-IN") },
            notes = notes.trim().ifBlank { "Penerimaan barang masuk gudang (Put-away $cleanRack)" },
            officerName = officerName.ifBlank { "Petugas Gudang BPBD" },
            timestampIso = now
        )
        appendMovement(movement)
        evaluateLogisticsTriageIfOfficerActive()
        return Result.success(movement)
    }

    /**
     * 2. Pengiriman / Droping Logistik dari Gudang Utama ke salah satu dari 15+ Posko Kecamatan / DALA.
     */
    fun dispatchStockToPosko(
        commodityCode: String,
        quantity: Int,
        destinationPoskoCode: String,
        destinationPoskoName: String,
        notes: String,
        officerName: String
    ): Result<WarehouseMovementRecord> {
        if (quantity <= 0) {
            return Result.failure(IllegalArgumentException("Jumlah pengiriman ke Posko harus minimal 1 unit."))
        }
        val existing = _logisticStocks.value.firstOrNull { it.code == commodityCode }
            ?: return Result.failure(IllegalArgumentException("Komoditas logistik tidak ditemukan."))

        if (existing.isExpired || existing.itemCondition == "KARANTINA_FEFO") {
            return Result.failure(
                IllegalStateException("BLOKIR FEFO: ${existing.name} (Batch ${existing.batchNumber}) berstatus KEDALUWARSA/KARANTINA dan tidak boleh dikirim ke Posko!")
            )
        }
        if (existing.currentStock < quantity) {
            return Result.failure(
                IllegalStateException("Stok Gudang Tidak Mencukupi: Sisa ${existing.name} hanya ${existing.currentStock} ${existing.unit}.")
            )
        }

        val stockBefore = existing.currentStock
        val stockAfter = stockBefore - quantity
        val now = nowIsoString()

        _logisticStocks.value = _logisticStocks.value.map { item ->
            if (item.code == commodityCode) {
                item.copy(
                    currentStock = stockAfter,
                    updatedAtIso = now
                )
            } else {
                item
            }
        }
        saveLogisticStocks()

        val destLabel = "$destinationPoskoCode • ${destinationPoskoName.ifBlank { destinationPoskoCode }}"
        val movement = WarehouseMovementRecord(
            movementId = generateRefCode("MOV-OUT"),
            movementType = "OUTBOUND_POSKO",
            commodityCode = existing.code,
            commodityName = existing.name,
            quantityDelta = -quantity,
            stockBefore = stockBefore,
            stockAfter = stockAfter,
            unit = existing.unit,
            batchNumber = existing.batchNumber,
            warehouseZone = existing.warehouseZone,
            rackBinLocation = existing.rackBinLocation,
            sourceOrDestination = destLabel,
            referenceDocNo = generateRefCode("SJ-MMK"),
            notes = notes.trim().ifBlank { "Pengiriman droping logistik ke $destLabel (FEFO)" },
            officerName = officerName.ifBlank { "Petugas Gudang BPBD" },
            timestampIso = now
        )
        appendMovement(movement)
        evaluateLogisticsTriageIfOfficerActive()
        return Result.success(movement)
    }

    /**
     * 3. Stock Opname Fisik & Rekonsiliasi Selisih Gudang (Cycle Count / Adjustment).
     */
    fun recordStockOpnameAdjustment(
        commodityCode: String,
        physicalCount: Int,
        itemCondition: String,
        reasonNotes: String,
        officerName: String
    ): Result<WarehouseMovementRecord> {
        if (physicalCount < 0) {
            return Result.failure(IllegalArgumentException("Hasil hitung fisik tidak boleh bernilai negatif."))
        }
        val existing = _logisticStocks.value.firstOrNull { it.code == commodityCode }
            ?: return Result.failure(IllegalArgumentException("Komoditas logistik tidak ditemukan."))

        val stockBefore = existing.currentStock
        val delta = physicalCount - stockBefore
        val cleanCondition = itemCondition.trim().ifBlank { existing.itemCondition }
        val now = nowIsoString()

        _logisticStocks.value = _logisticStocks.value.map { item ->
            if (item.code == commodityCode) {
                item.copy(
                    currentStock = physicalCount,
                    itemCondition = cleanCondition,
                    updatedAtIso = now
                )
            } else {
                item
            }
        }
        saveLogisticStocks()

        val varianceLabel = when {
            delta > 0 -> "Selisih Lebih (+$delta ${existing.unit})"
            delta < 0 -> "Selisih Kurang ($delta ${existing.unit})"
            else -> "Cocok 100% (Nol Selisih)"
        }
        val movement = WarehouseMovementRecord(
            movementId = generateRefCode("MOV-SO"),
            movementType = "ADJUSTMENT_OPNAME",
            commodityCode = existing.code,
            commodityName = existing.name,
            quantityDelta = delta,
            stockBefore = stockBefore,
            stockAfter = physicalCount,
            unit = existing.unit,
            batchNumber = existing.batchNumber,
            warehouseZone = existing.warehouseZone,
            rackBinLocation = existing.rackBinLocation,
            sourceOrDestination = "Opname Rak ${existing.rackBinLocation} ($cleanCondition)",
            referenceDocNo = generateRefCode("BA-SO"),
            notes = reasonNotes.trim().ifBlank { "Stock Opname Fisik: $varianceLabel • Kondisi: $cleanCondition" },
            officerName = officerName.ifBlank { "Petugas Stock Opname" },
            timestampIso = now
        )
        appendMovement(movement)
        evaluateLogisticsTriageIfOfficerActive()
        return Result.success(movement)
    }

    /**
     * Validasi & Simpan Data Pengungsi Posko.
     * Menolak input jika (Lansia + Ibu Hamil + Balita + Disabilitas) > Total Jiwa.
     * Mengizinkan 0 jiwa jika seluruh kelompok rentan juga 0 (mengembalikan Posko ke status SIAGA).
     */
    fun validateAndUpdatePoskoRefugees(
        poskoId: String,
        totalJiwa: Int,
        lansia: Int,
        ibuHamil: Int,
        balita: Int,
        disabilitas: Int,
        officerName: String
    ): Result<PoskoRefugeeUnit> {
        if (totalJiwa < 0 || lansia < 0 || ibuHamil < 0 || balita < 0 || disabilitas < 0) {
            return Result.failure(IllegalArgumentException("Validasi Ditolak: Jumlah pengungsi tidak boleh negatif."))
        }
        val sumVulnerable = lansia + ibuHamil + balita + disabilitas
        if (sumVulnerable > totalJiwa) {
            return Result.failure(
                IllegalArgumentException(
                    "VALIDASI DITOLAK: Jumlah Kelompok Rentan (Lansia $lansia + Ibu Hamil $ibuHamil + Balita $balita + Disabilitas $disabilitas = $sumVulnerable jiwa) TIDAK BOLEH melebihi Total Jiwa ($totalJiwa jiwa)!"
                )
            )
        }

        val currentList = _poskoUnits.value.toMutableList()
        val index = currentList.indexOfFirst { it.poskoId == poskoId }
        if (index == -1) {
            return Result.failure(IllegalArgumentException("Posko tidak ditemukan."))
        }

        val updated = currentList[index].copy(
            totalJiwa = totalJiwa,
            lansia = lansia,
            ibuHamil = ibuHamil,
            balita = balita,
            disabilitas = disabilitas,
            updatedAtIso = nowIsoString(),
            updatedByOfficer = officerName.ifBlank { "Petugas Posko" }
        )
        currentList[index] = updated
        _poskoUnits.value = currentList
        savePoskoUnits()
        return Result.success(updated)
    }

    /**
     * Update stok komoditas logistik, lokasi rak/zona gudang, ROP & tanggal kedaluwarsa FEFO.
     */
    fun updateCommodityStock(
        code: String,
        newStock: Int,
        newExpiryDateIso: String? = null,
        newWarehouseZone: String? = null,
        newRackBinLocation: String? = null,
        newBatchNumber: String? = null,
        newReorderPoint: Int? = null,
        newMaxCapacity: Int? = null,
        newItemCondition: String? = null
    ) {
        val sanitizedStock = newStock.coerceAtLeast(0)
        _logisticStocks.value = _logisticStocks.value.map { item ->
            if (item.code == code) {
                val updatedMax = (newMaxCapacity ?: item.maxStockCapacity).coerceAtLeast(max(sanitizedStock, 10))
                item.copy(
                    currentStock = sanitizedStock,
                    expiryDateIso = newExpiryDateIso ?: item.expiryDateIso,
                    warehouseZone = newWarehouseZone?.takeIf { it.isNotBlank() } ?: item.warehouseZone,
                    rackBinLocation = newRackBinLocation?.takeIf { it.isNotBlank() } ?: item.rackBinLocation,
                    batchNumber = newBatchNumber?.takeIf { it.isNotBlank() } ?: item.batchNumber,
                    reorderPoint = (newReorderPoint ?: item.reorderPoint).coerceAtLeast(item.minThreshold),
                    maxStockCapacity = updatedMax,
                    itemCondition = newItemCondition?.takeIf { it.isNotBlank() } ?: item.itemCondition,
                    updatedAtIso = nowIsoString()
                )
            } else {
                item
            }
        }
        saveLogisticStocks()
        evaluateLogisticsTriageIfOfficerActive()
    }

    fun addCustomCommodity(
        name: String,
        category: String,
        unit: String,
        initialStock: Int,
        expiryDateIso: String?,
        poskoCode: String,
        warehouseZone: String = WarehouseStandards.defaultZoneForCategory(category),
        rackBinLocation: String = WarehouseStandards.defaultRackForCategory(category),
        batchNumber: String = "BCH-2026-NEW",
        reorderPoint: Int = 20,
        maxStockCapacity: Int = max(initialStock, 100),
        sourceFund: String = "APBD BPBD Mukomuko",
        officerName: String = "Petugas Gudang BPBD"
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val newCode = "LOG-${System.currentTimeMillis().toString().takeLast(5)}"
        val safeStock = initialStock.coerceAtLeast(0)
        val now = nowIsoString()
        val newItem = PoskoLogisticCommodity(
            code = newCode,
            name = cleanName,
            category = category,
            unit = unit.ifBlank { "Paket" },
            currentStock = safeStock,
            minThreshold = 10,
            expiryDateIso = expiryDateIso?.takeIf { it.isNotBlank() },
            poskoCode = poskoCode,
            updatedAtIso = now,
            warehouseZone = warehouseZone.ifBlank { WarehouseStandards.defaultZoneForCategory(category) },
            rackBinLocation = rackBinLocation.ifBlank { WarehouseStandards.defaultRackForCategory(category) },
            batchNumber = batchNumber.ifBlank { "BCH-2026-NEW" },
            reorderPoint = reorderPoint.coerceAtLeast(10),
            maxStockCapacity = max(maxStockCapacity, max(safeStock, 20)),
            storageCondition = WarehouseStandards.defaultStorageConditionForCategory(category),
            sourceFund = sourceFund.ifBlank { "APBD BPBD Mukomuko" },
            itemCondition = "BAIK"
        )
        _logisticStocks.value = _logisticStocks.value + newItem
        saveLogisticStocks()

        if (safeStock > 0) {
            appendMovement(
                WarehouseMovementRecord(
                    movementId = generateRefCode("MOV-IN"),
                    movementType = "INBOUND",
                    commodityCode = newItem.code,
                    commodityName = newItem.name,
                    quantityDelta = safeStock,
                    stockBefore = 0,
                    stockAfter = safeStock,
                    unit = newItem.unit,
                    batchNumber = newItem.batchNumber,
                    warehouseZone = newItem.warehouseZone,
                    rackBinLocation = newItem.rackBinLocation,
                    sourceOrDestination = newItem.sourceFund,
                    referenceDocNo = generateRefCode("SKU-INIT"),
                    notes = "Registrasi SKU baru & penempatan rak ${newItem.rackBinLocation}",
                    officerName = officerName.ifBlank { "Petugas Gudang BPBD" },
                    timestampIso = now
                )
            )
        }
        evaluateLogisticsTriageIfOfficerActive()
    }

    private fun evaluateLogisticsTriageIfOfficerActive() {
        val ctx = appContext ?: return
        runCatching {
            val signal = com.example.util.DisasterTriageNotificationManager.evaluatePoskoLogistics(
                commodities = _logisticStocks.value
            )
            com.example.util.DisasterTriageNotificationManager.evaluateAndNotify(
                context = ctx,
                signal = signal
            )
        }
    }

    /**
     * Distribusi bantuan kepada warga/pengungsi dengan validasi NIK 16 Digit & Anti-Data Ganda.
     */
    fun distributeLogisticToNik(
        recipientNik: String,
        recipientNoKk: String,
        recipientName: String,
        vulnerabilityGroup: String,
        commodityCode: String,
        quantity: Int,
        poskoCode: String,
        officerName: String,
        allowNonMukomukoOverride: Boolean = false,
        domicileVerifierRole: String = "",
        nonMukomukoDomicileReason: String = "",
        isVerifiedByKtpScan: Boolean = false,
        ktpScanSource: String = ""
    ): Result<NikAidDistributionRecord> {
        // Kunci Anti-Kecurangan Mutlak: NIK & Nama wajib berasal dari hasil Scan Cepat e-KTP
        if (!isVerifiedByKtpScan) {
            return Result.failure(
                IllegalStateException(
                    "KUNCI ANTI-KECURANGAN: NIK dan Nama Penerima Bantuan WAJIB diisi melalui hasil Scan Cepat e-KTP (Kamera atau Foto e-KTP). Penginputan manual dikunci oleh sistem."
                )
            )
        }

        val cleanNik = recipientNik.trim()
        val nikCheck = MukomukoNikValidator.verifyNikStructure(cleanNik)
        if (!nikCheck.isValidStructure) {
            return Result.failure(
                IllegalArgumentException(
                    nikCheck.errorMessage
                        ?: "Validasi NIK Gagal: NIK Penerima wajib 16 digit angka valid sesuai standar wilayah Kemendagri/Dukcapil."
                )
            )
        }

        // Pengaman KTP Luar Daerah (Non-170601..170615 Kab. Mukomuko)
        val cleanVerifierRole = domicileVerifierRole.trim()
        val cleanDomicileReason = nonMukomukoDomicileReason.trim()
        if (!nikCheck.isMukomukoResident) {
            if (!allowNonMukomukoOverride) {
                return Result.failure(
                    IllegalStateException(
                        "PENGAMAN KTP LUAR DAERAH: NIK $cleanNik terdeteksi sebagai ${nikCheck.regionSummaryLabel} (bukan KTP Kab. Mukomuko 170601–170615). Aktifkan opsi Bantuan Bersyarat & isi verifikasi domisili Kades/Lurah jika penerima benar berdomisili/terdampak di Mukomuko."
                    )
                )
            }
            if (cleanVerifierRole.isBlank()) {
                return Result.failure(
                    IllegalArgumentException(
                        "Audit KTP Luar Daerah: Pilih dasar verifikasi domisili (Kades/Lurah, RT/RW, atau Pengungsi Terdampak UU 24/2007)."
                    )
                )
            }
            if (cleanDomicileReason.length < 10) {
                return Result.failure(
                    IllegalArgumentException(
                        "Audit KTP Luar Daerah: Wajib mengisi catatan alamat domisili di Mukomuko & nama verifikator (minimal 10 karakter) untuk jejak audit bantuan."
                    )
                )
            }
        }

        if (recipientName.isBlank()) {
            return Result.failure(
                IllegalArgumentException("Nama lengkap penerima bantuan wajib terbaca dari hasil Scan Cepat e-KTP.")
            )
        }
        if (quantity <= 0) {
            return Result.failure(
                IllegalArgumentException("Jumlah distribusi harus minimal 1 unit.")
            )
        }

        // Cek Anti-Data Ganda: Apakah NIK ini sudah pernah menerima komoditas yang sama?
        val duplicateRecord = _distributionLedger.value.firstOrNull {
            it.recipientNik == cleanNik && it.commodityCode == commodityCode
        }
        if (duplicateRecord != null) {
            return Result.failure(
                IllegalStateException(
                    "ANTI-DATA GANDA (NIK PK): NIK $cleanNik (${duplicateRecord.recipientName}) SUDAH MENERIMA ${duplicateRecord.commodityName} di ${duplicateRecord.poskoCode} pada ${duplicateRecord.timestampIso}!"
                )
            )
        }

        val commodity = _logisticStocks.value.firstOrNull { it.code == commodityCode }
            ?: return Result.failure(IllegalArgumentException("Komoditas logistik tidak ditemukan."))

        if (commodity.currentStock < quantity) {
            return Result.failure(
                IllegalStateException(
                    "Stok Tidak Cukup: Sisa stok ${commodity.name} hanya ${commodity.currentStock} ${commodity.unit}."
                )
            )
        }

        val stockBefore = commodity.currentStock
        val stockAfter = stockBefore - quantity
        val now = nowIsoString()

        // Kurangi stok posko secara otomatis
        updateCommodityStock(
            code = commodityCode,
            newStock = stockAfter
        )

        val resolvedScanSource = ktpScanSource.ifBlank { "SCAN_KAMERA_EKTP" }
        val record = NikAidDistributionRecord(
            distributionId = "DIST-${System.currentTimeMillis().toString().takeLast(6)}",
            recipientNik = cleanNik,
            recipientNoKk = recipientNoKk.trim(),
            recipientName = recipientName.trim(),
            vulnerabilityGroup = vulnerabilityGroup,
            commodityCode = commodity.code,
            commodityName = commodity.name,
            quantity = quantity,
            unit = commodity.unit,
            poskoCode = poskoCode,
            distributedByOfficer = officerName.ifBlank { "Petugas Posko" },
            timestampIso = now,
            isSyncedOfflineFirst = false,
            originRegionCode = nikCheck.regionCode6,
            originRegionLabel = nikCheck.regionSummaryLabel,
            isMukomukoNik = nikCheck.isMukomukoResident,
            domicileVerifierRole = if (nikCheck.isMukomukoResident) "" else cleanVerifierRole,
            nonMukomukoDomicileReason = if (nikCheck.isMukomukoResident) "" else cleanDomicileReason,
            isVerifiedByKtpScan = true,
            ktpScanSource = resolvedScanSource
        )

        _distributionLedger.value = listOf(record) + _distributionLedger.value
        saveDistributionLedger()

        val regionAuditNote = if (record.isMukomukoNik) {
            "KTP Mukomuko Terverifikasi (${record.originRegionLabel})"
        } else {
            "KTP Luar Daerah (${record.originRegionLabel}) • Disetujui Bersyarat [${record.domicileVerifierRole}]: ${record.nonMukomukoDomicileReason}"
        }

        appendMovement(
            WarehouseMovementRecord(
                movementId = generateRefCode("MOV-NIK"),
                movementType = "DISTRIBUSI_NIK",
                commodityCode = commodity.code,
                commodityName = commodity.name,
                quantityDelta = -quantity,
                stockBefore = stockBefore,
                stockAfter = stockAfter,
                unit = commodity.unit,
                batchNumber = commodity.batchNumber,
                warehouseZone = commodity.warehouseZone,
                rackBinLocation = commodity.rackBinLocation,
                sourceOrDestination = "NIK ${cleanNik.take(6)}****** • ${record.recipientName} ($poskoCode)",
                referenceDocNo = record.distributionId,
                notes = "Distribusi langsung [TERKUNCI $resolvedScanSource] ke warga (${record.vulnerabilityGroup}) di $poskoCode • $regionAuditNote",
                officerName = record.distributedByOfficer,
                timestampIso = now
            )
        )

        return Result.success(record)
    }

    /**
     * Form Distribusi Logistik Tindakan Awal Darurat (Tanpa Mekanisme Scan e-KTP)
     * untuk pemenuhan kebutuhan dasar warga terdampak/korban dengan alasan mendesak
     * sesuai UU 24/2007 Pasal 51-55 & Perka BNPB No. 13/2008.
     *
     * Mendukung item terdaftar di stok gudang maupun item non-register (pengadaan mendesak / BTT /
     * dapur umum / bantuan spontan masyarakat yang belum tercatat di register aset gudang).
     */
    fun distributeEmergencyRapidAid(
        recipientName: String,
        recipientNikOptional: String = "",
        beneficiaryAddressOrDesa: String,
        vulnerabilityGroup: String,
        recipientCountPersons: Int = 1,
        commodityCode: String,
        quantity: Int,
        poskoCode: String,
        urgencyReason: String,
        officerName: String,
        isUnregisteredItem: Boolean = false,
        customItemName: String = "",
        customItemUnit: String = "Paket",
        unregisteredItemSource: String = ""
    ): Result<NikAidDistributionRecord> {
        val cleanName = recipientName.trim()
        if (cleanName.length < 3) {
            return Result.failure(
                IllegalArgumentException("Nama penerima / perwakilan KK terdampak wajib diisi (minimal 3 huruf).")
            )
        }

        val cleanAddress = beneficiaryAddressOrDesa.trim()
        if (cleanAddress.length < 3) {
            return Result.failure(
                IllegalArgumentException("Desa/Kelurahan atau lokasi pengungsian warga terdampak wajib diisi (minimal 3 karakter).")
            )
        }

        val cleanUrgencyReason = urgencyReason.trim()
        if (cleanUrgencyReason.length < 5) {
            return Result.failure(
                IllegalArgumentException("Alasan mendesak (tanpa Scan e-KTP) wajib diisi minimal 5 karakter untuk jejak audit.")
            )
        }

        if (recipientCountPersons <= 0) {
            return Result.failure(
                IllegalArgumentException("Jumlah jiwa terbantu harus minimal 1 orang.")
            )
        }
        if (quantity <= 0) {
            return Result.failure(
                IllegalArgumentException("Jumlah distribusi harus minimal 1 unit.")
            )
        }

        val cleanCustomItemName = customItemName.trim()
        val cleanCustomItemUnit = customItemUnit.trim().ifBlank { "Paket" }
        val cleanUnregisteredSource = unregisteredItemSource.trim().ifBlank {
            "Belanja Mendesak Lapangan / Non-Register"
        }
        if (isUnregisteredItem && cleanCustomItemName.length < 3) {
            return Result.failure(
                IllegalArgumentException("Nama item bantuan non-register wajib diisi (minimal 3 huruf).")
            )
        }

        val cleanOptionalNik = recipientNikOptional.filter { it.isDigit() }
        val hasOptionalNik = cleanOptionalNik.isNotEmpty()
        val nikCheck = if (hasOptionalNik) {
            val check = MukomukoNikValidator.verifyNikStructure(cleanOptionalNik)
            if (!check.isValidStructure) {
                return Result.failure(
                    IllegalArgumentException(
                        check.errorMessage
                            ?: "Jika NIK opsional diisi, wajib 16 digit valid Kemendagri (atau kosongkan bila korban kehilangan e-KTP)."
                    )
                )
            }
            val duplicate = _distributionLedger.value.firstOrNull {
                it.recipientNik == cleanOptionalNik && (
                    (!isUnregisteredItem && it.commodityCode == commodityCode) ||
                        (isUnregisteredItem && it.commodityName.equals(cleanCustomItemName, ignoreCase = true))
                    )
            }
            if (duplicate != null) {
                return Result.failure(
                    IllegalStateException(
                        "ANTI-DATA GANDA (NIK OPSIONAL): NIK $cleanOptionalNik (${duplicate.recipientName}) SUDAH MENERIMA ${duplicate.commodityName} di ${duplicate.poskoCode}!"
                    )
                )
            }
            check
        } else {
            null
        }

        val now = nowIsoString()
        val seq = emergencyDistributionSeq.getAndIncrement()
        val resolvedId = "DAR-${System.currentTimeMillis().toString().takeLast(6)}-$seq"

        val resolvedCommodityCode: String
        val resolvedCommodityName: String
        val resolvedUnit: String
        val stockBefore: Int
        val stockAfter: Int
        val registeredCommodity: PoskoLogisticCommodity?

        if (isUnregisteredItem) {
            val slug = cleanCustomItemName.uppercase(Locale.US)
                .replace(Regex("[^A-Z0-9]+"), "")
                .take(8)
                .ifBlank { "ITEM" }
            resolvedCommodityCode = "NON-REG-$slug-$seq"
            resolvedCommodityName = cleanCustomItemName
            resolvedUnit = cleanCustomItemUnit
            stockBefore = 0
            stockAfter = 0
            registeredCommodity = null
        } else {
            val commodity = _logisticStocks.value.firstOrNull { it.code == commodityCode }
                ?: return Result.failure(IllegalArgumentException("Komoditas logistik tidak ditemukan."))

            if (commodity.currentStock < quantity) {
                return Result.failure(
                    IllegalStateException(
                        "Stok Tidak Cukup: Sisa stok ${commodity.name} hanya ${commodity.currentStock} ${commodity.unit}."
                    )
                )
            }

            stockBefore = commodity.currentStock
            stockAfter = stockBefore - quantity
            updateCommodityStock(
                code = commodityCode,
                newStock = stockAfter
            )
            resolvedCommodityCode = commodity.code
            resolvedCommodityName = commodity.name
            resolvedUnit = commodity.unit
            registeredCommodity = commodity
        }

        val resolvedNik = if (hasOptionalNik) cleanOptionalNik else "DARURAT-NON-KTP"
        val resolvedRegionCode = nikCheck?.regionCode6.orEmpty().ifBlank { "DARURAT" }
        val resolvedRegionLabel = nikCheck?.regionSummaryLabel?.takeIf { it.isNotBlank() }
            ?: "Darurat Awal • $cleanAddress"
        val isMkm = nikCheck?.isMukomukoResident ?: true

        val record = NikAidDistributionRecord(
            distributionId = resolvedId,
            recipientNik = resolvedNik,
            recipientNoKk = "",
            recipientName = cleanName,
            vulnerabilityGroup = vulnerabilityGroup.ifBlank { "Umum / KK Terdampak" },
            commodityCode = resolvedCommodityCode,
            commodityName = resolvedCommodityName,
            quantity = quantity,
            unit = resolvedUnit,
            poskoCode = poskoCode,
            distributedByOfficer = officerName.ifBlank { "Petugas Posko" },
            timestampIso = now,
            isSyncedOfflineFirst = false,
            originRegionCode = resolvedRegionCode,
            originRegionLabel = resolvedRegionLabel,
            isMukomukoNik = isMkm,
            domicileVerifierRole = if (!isMkm) "Darurat Kemanusiaan UU 24/2007" else "",
            nonMukomukoDomicileReason = if (!isMkm) cleanUrgencyReason else "",
            isVerifiedByKtpScan = false,
            ktpScanSource = "DARURAT_TANPA_SCAN_EKTP",
            isEmergencyInitialAction = true,
            emergencyUrgencyReason = cleanUrgencyReason,
            beneficiaryVillageOrAddress = cleanAddress,
            recipientCountPersons = recipientCountPersons,
            isUnregisteredEmergencyItem = isUnregisteredItem,
            unregisteredItemSource = if (isUnregisteredItem) cleanUnregisteredSource else ""
        )

        _distributionLedger.value = listOf(record) + _distributionLedger.value
        saveDistributionLedger()

        if (isUnregisteredItem) {
            appendMovement(
                WarehouseMovementRecord(
                    movementId = generateRefCode("MOV-NREG"),
                    movementType = "DISTRIBUSI_DARURAT_NON_REG",
                    commodityCode = resolvedCommodityCode,
                    commodityName = resolvedCommodityName,
                    quantityDelta = 0, // Non-register tidak memotong saldo stok gudang terdaftar
                    stockBefore = 0,
                    stockAfter = 0,
                    unit = resolvedUnit,
                    batchNumber = "NON-REGISTER",
                    warehouseZone = "LAPANGAN-DARURAT",
                    rackBinLocation = "NON-SKU",
                    sourceOrDestination = "NON-REGISTER ($cleanUnregisteredSource) → ${record.recipientName} ($cleanAddress / $poskoCode)",
                    referenceDocNo = record.distributionId,
                    notes = "Distribusi Item Non-Register ($quantity $resolvedUnit • $recipientCountPersons Jiwa • ${record.vulnerabilityGroup}) • Sumber: $cleanUnregisteredSource • Alasan mendesak: $cleanUrgencyReason",
                    officerName = record.distributedByOfficer,
                    timestampIso = now
                )
            )
        } else {
            val commodity = registeredCommodity!!
            appendMovement(
                WarehouseMovementRecord(
                    movementId = generateRefCode("MOV-DAR"),
                    movementType = "DISTRIBUSI_DARURAT",
                    commodityCode = commodity.code,
                    commodityName = commodity.name,
                    quantityDelta = -quantity,
                    stockBefore = stockBefore,
                    stockAfter = stockAfter,
                    unit = commodity.unit,
                    batchNumber = commodity.batchNumber,
                    warehouseZone = commodity.warehouseZone,
                    rackBinLocation = commodity.rackBinLocation,
                    sourceOrDestination = "TINDAKAN AWAL NON-KTP • ${record.recipientName} ($cleanAddress / $poskoCode)",
                    referenceDocNo = record.distributionId,
                    notes = "Distribusi Darurat Awal tanpa Scan e-KTP ($recipientCountPersons Jiwa • ${record.vulnerabilityGroup}) • Alasan mendesak: $cleanUrgencyReason",
                    officerName = record.distributedByOfficer,
                    timestampIso = now
                )
            )
        }

        return Result.success(record)
    }

    /**
     * Input satu baris komoditas untuk penyaluran bantuan darurat multi-item
     * (baik dari Stok Register Gudang maupun Item Non-Register).
     */
    data class EmergencyRapidAidItemInput(
        val commodityCode: String = "",
        val quantity: Int = 1,
        val isUnregisteredItem: Boolean = false,
        val customItemName: String = "",
        val customItemUnit: String = "Paket",
        val unregisteredItemSource: String = ""
    )

    /**
     * Penyaluran bantuan darurat awal multi-komoditas secara atomik (validasi menyeluruh
     * sebelum pencatatan agar tidak terjadi data parsial jika salah satu item tidak valid
     * atau stok tidak mencukupi).
     */
    fun distributeEmergencyRapidAidBatch(
        recipientName: String,
        recipientNikOptional: String = "",
        beneficiaryAddressOrDesa: String,
        vulnerabilityGroup: String,
        recipientCountPersons: Int = 1,
        poskoCode: String,
        urgencyReason: String,
        officerName: String,
        items: List<EmergencyRapidAidItemInput>
    ): Result<List<NikAidDistributionRecord>> {
        if (items.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("Minimal 1 item komoditas bantuan wajib diisi.")
            )
        }

        val cleanName = recipientName.trim()
        if (cleanName.length < 3) {
            return Result.failure(
                IllegalArgumentException("Nama penerima / perwakilan KK terdampak wajib diisi (minimal 3 huruf).")
            )
        }

        val cleanAddress = beneficiaryAddressOrDesa.trim()
        if (cleanAddress.length < 3) {
            return Result.failure(
                IllegalArgumentException("Desa/Kelurahan atau lokasi pengungsian warga terdampak wajib diisi (minimal 3 karakter).")
            )
        }

        val cleanUrgencyReason = urgencyReason.trim()
        if (cleanUrgencyReason.length < 5) {
            return Result.failure(
                IllegalArgumentException("Alasan mendesak (tanpa Scan e-KTP) wajib diisi minimal 5 karakter untuk jejak audit.")
            )
        }

        if (recipientCountPersons <= 0) {
            return Result.failure(
                IllegalArgumentException("Jumlah jiwa terbantu harus minimal 1 orang.")
            )
        }

        val cleanOptionalNik = recipientNikOptional.filter { it.isDigit() }
        val hasOptionalNik = cleanOptionalNik.isNotEmpty()
        if (hasOptionalNik) {
            val check = MukomukoNikValidator.verifyNikStructure(cleanOptionalNik)
            if (!check.isValidStructure) {
                return Result.failure(
                    IllegalArgumentException(
                        check.errorMessage
                            ?: "Jika NIK opsional diisi, wajib 16 digit valid Kemendagri (atau kosongkan bila korban kehilangan e-KTP)."
                    )
                )
            }
        }

        // Pra-validasi seluruh baris komoditas agar tidak terjadi pencatatan parsial
        val requestedStockByCode = mutableMapOf<String, Int>()
        val seenRegisteredCodes = mutableSetOf<String>()
        val seenUnregisteredNames = mutableSetOf<String>()

        items.forEachIndexed { idx, item ->
            val rowNum = idx + 1
            if (item.quantity <= 0) {
                return Result.failure(
                    IllegalArgumentException("Item #$rowNum: Jumlah distribusi harus minimal 1 unit.")
                )
            }

            if (item.isUnregisteredItem) {
                val cleanCustomName = item.customItemName.trim()
                if (cleanCustomName.length < 3) {
                    return Result.failure(
                        IllegalArgumentException("Item #$rowNum: Nama item bantuan non-register wajib diisi (minimal 3 huruf).")
                    )
                }
                val normName = cleanCustomName.lowercase(Locale.ROOT)
                if (!seenUnregisteredNames.add(normName)) {
                    return Result.failure(
                        IllegalArgumentException("Item #$rowNum: Komoditas \"$cleanCustomName\" sudah ada di daftar. Gabungkan jumlahnya pada satu baris.")
                    )
                }
                if (hasOptionalNik) {
                    val duplicate = _distributionLedger.value.firstOrNull {
                        it.recipientNik == cleanOptionalNik &&
                            it.commodityName.equals(cleanCustomName, ignoreCase = true)
                    }
                    if (duplicate != null) {
                        return Result.failure(
                            IllegalStateException(
                                "ANTI-DATA GANDA (Item #$rowNum): NIK $cleanOptionalNik (${duplicate.recipientName}) SUDAH MENERIMA ${duplicate.commodityName} di ${duplicate.poskoCode}!"
                            )
                        )
                    }
                }
            } else {
                val commodity = _logisticStocks.value.firstOrNull { it.code == item.commodityCode }
                    ?: return Result.failure(
                        IllegalArgumentException("Item #$rowNum: Komoditas logistik tidak ditemukan.")
                    )
                if (!seenRegisteredCodes.add(item.commodityCode)) {
                    return Result.failure(
                        IllegalArgumentException("Item #$rowNum: Komoditas \"${commodity.name}\" dipilih lebih dari sekali. Gabungkan jumlahnya pada satu baris.")
                    )
                }
                val totalRequested = (requestedStockByCode[item.commodityCode] ?: 0) + item.quantity
                if (commodity.currentStock < totalRequested) {
                    return Result.failure(
                        IllegalStateException(
                            "Item #$rowNum (${commodity.name}): Stok tidak cukup (sisa ${commodity.currentStock} ${commodity.unit}, diminta $totalRequested ${commodity.unit})."
                        )
                    )
                }
                requestedStockByCode[item.commodityCode] = totalRequested

                if (hasOptionalNik) {
                    val duplicate = _distributionLedger.value.firstOrNull {
                        it.recipientNik == cleanOptionalNik && it.commodityCode == item.commodityCode
                    }
                    if (duplicate != null) {
                        return Result.failure(
                            IllegalStateException(
                                "ANTI-DATA GANDA (Item #$rowNum): NIK $cleanOptionalNik (${duplicate.recipientName}) SUDAH MENERIMA ${duplicate.commodityName} di ${duplicate.poskoCode}!"
                            )
                        )
                    }
                }
            }
        }

        // Seluruh baris valid -> catat setiap komoditas ke buku besar distribusi & mutasi
        val savedRecords = mutableListOf<NikAidDistributionRecord>()
        items.forEach { item ->
            val res = distributeEmergencyRapidAid(
                recipientName = cleanName,
                recipientNikOptional = cleanOptionalNik,
                beneficiaryAddressOrDesa = cleanAddress,
                vulnerabilityGroup = vulnerabilityGroup,
                recipientCountPersons = recipientCountPersons,
                commodityCode = item.commodityCode,
                quantity = item.quantity,
                poskoCode = poskoCode,
                urgencyReason = cleanUrgencyReason,
                officerName = officerName,
                isUnregisteredItem = item.isUnregisteredItem,
                customItemName = item.customItemName,
                customItemUnit = item.customItemUnit,
                unregisteredItemSource = item.unregisteredItemSource
            )
            val record = res.getOrElse { return Result.failure(it) }
            savedRecords.add(record)
        }

        return Result.success(savedRecords)
    }

    /**
     * Mengambil data agregat live dari seluruh Posko Aktif untuk Auto-Populate ke DaLA.
     */
    fun getLiveAggregatedSnapshot(): PoskoDalaLockedSnapshot {
        val list = _poskoUnits.value
        val activeWithRefugees = list.count { it.totalJiwa > 0 }
        return PoskoDalaLockedSnapshot(
            incidentId = list.firstOrNull()?.incidentId ?: "INC-202611-MM-0001",
            activePoskoCount = if (activeWithRefugees > 0) activeWithRefugees else list.size,
            totalJiwa = list.sumOf { it.totalJiwa },
            lansia = list.sumOf { it.lansia },
            ibuHamil = list.sumOf { it.ibuHamil },
            balita = list.sumOf { it.balita },
            disabilitas = list.sumOf { it.disabilitas },
            lockedAtIso = "LIVE-FEED POSKO (Belum Dikunci)",
            lockedByOfficer = "-",
            isLocked = false
        )
    }

    /**
     * Mengunci Snapshot Data Posko agar laporan DaLA tidak berubah meskipun Posko mengupdate data.
     */
    fun captureAndLockDalaSnapshot(officerName: String): PoskoDalaLockedSnapshot {
        val live = getLiveAggregatedSnapshot()
        val locked = live.copy(
            lockedAtIso = nowIsoString(),
            lockedByOfficer = officerName.ifBlank { "Petugas DaLA" },
            isLocked = true
        )
        _dalaLockedSnapshot.value = locked
        runCatching {
            prefs?.edit()?.putString(KEY_DALA_SNAPSHOT, locked.toJsonObject().toString())?.apply()
        }
        return locked
    }

    /**
     * Seluruh 15 Posko Induk Kecamatan Kabupaten Mukomuko sinkron dengan [MukomukoVolunteerPoskoCatalog.POSKO_LIST].
     * 3 Posko utama tanggap darurat langsung memiliki data baseline pengungsi, sedangkan 12 Posko kecamatan lainnya
     * siap dimonitor (SIAGA) dan diperbarui langsung oleh petugas lapangan.
     */
    private fun defaultPoskoSeed(): List<PoskoRefugeeUnit> {
        val now = nowIsoString()
        val activeThree = listOf(
            PoskoRefugeeUnit(
                poskoId = "posko_mm_01",
                poskoCode = "POSKO-MM-001",
                poskoName = "Posko Utama Pusdalops Pasar Mukomuko (Kota Mukomuko)",
                district = "Kota Mukomuko",
                incidentId = "INC-202611-MM-0001",
                maxCapacity = 500,
                totalJiwa = 185,
                lansia = 28,
                ibuHamil = 9,
                balita = 34,
                disabilitas = 6,
                updatedAtIso = now,
                updatedByOfficer = "Operator Pusdalops"
            ),
            PoskoRefugeeUnit(
                poskoId = "posko_mm_02",
                poskoCode = "POSKO-MM-002",
                poskoName = "Posko Siaga Banjir Pasar Bantal (Teramang Jaya)",
                district = "Teramang Jaya",
                incidentId = "INC-202611-MM-0001",
                maxCapacity = 350,
                totalJiwa = 112,
                lansia = 19,
                ibuHamil = 5,
                balita = 21,
                disabilitas = 4,
                updatedAtIso = now,
                updatedByOfficer = "Petugas Posko Teramang"
            ),
            PoskoRefugeeUnit(
                poskoId = "posko_mm_03",
                poskoCode = "POSKO-MM-003",
                poskoName = "Posko Taktis Pantai Pasar Ipuh (Ipuh)",
                district = "Ipuh",
                incidentId = "INC-202611-MM-0001",
                maxCapacity = 400,
                totalJiwa = 94,
                lansia = 14,
                ibuHamil = 4,
                balita = 18,
                disabilitas = 3,
                updatedAtIso = now,
                updatedByOfficer = "Petugas Posko Ipuh"
            )
        )

        val seededDistricts = activeThree.map { it.district.lowercase(Locale.US) }.toSet()
        val remainingTwelve = MukomukoVolunteerPoskoCatalog.POSKO_LIST
            .filter { it.districtName.lowercase(Locale.US) !in seededDistricts }
            .mapIndexed { idx, point ->
                val number = idx + 4
                val padded2 = number.toString().padStart(2, '0')
                val padded3 = number.toString().padStart(3, '0')
                PoskoRefugeeUnit(
                    poskoId = "posko_mm_$padded2",
                    poskoCode = "POSKO-MM-$padded3",
                    poskoName = "${point.poskoName} (${point.districtName})",
                    district = point.districtName,
                    incidentId = "INC-202611-MM-0001",
                    maxCapacity = when (point.districtName) {
                        "Penarik", "Lubuk Pinang", "Pondok Suguh" -> 350
                        else -> 250
                    },
                    totalJiwa = 0,
                    lansia = 0,
                    ibuHamil = 0,
                    balita = 0,
                    disabilitas = 0,
                    updatedAtIso = now,
                    updatedByOfficer = "Siaga Pusdalops"
                )
            }

        return activeThree + remainingTwelve
    }

    private fun defaultLogisticsSeed(): List<PoskoLogisticCommodity> = listOf(
        PoskoLogisticCommodity(
            code = "LOG-SEMBAKO",
            name = "Paket Sembako & Pangan Keluarga",
            category = "PANGAN",
            unit = "Paket",
            currentStock = 42,
            minThreshold = 10,
            expiryDateIso = "2027-04-15",
            poskoCode = "POSKO-MM-001",
            updatedAtIso = nowIsoString(),
            warehouseZone = WarehouseStandards.ZONE_A_PANGAN,
            rackBinLocation = "RAK-A1-01",
            batchNumber = "BCH-2026-PG04",
            reorderPoint = 30,
            maxStockCapacity = 120,
            storageCondition = WarehouseStandards.defaultStorageConditionForCategory("PANGAN"),
            sourceFund = "APBD BPBD Mukomuko",
            itemCondition = "BAIK"
        ),
        PoskoLogisticCommodity(
            code = "LOG-TENDA",
            name = "Tenda Pengungsi Regu & Keluarga",
            category = "HUNIAN",
            unit = "Unit",
            currentStock = 6, // < 10 -> STATUS KRITIS (MERAH)
            minThreshold = 10,
            expiryDateIso = null,
            poskoCode = "POSKO-MM-001",
            updatedAtIso = nowIsoString(),
            warehouseZone = WarehouseStandards.ZONE_C_HUNIAN,
            rackBinLocation = "PALET-C1-02",
            batchNumber = "BCH-2025-HN02",
            reorderPoint = 15,
            maxStockCapacity = 40,
            storageCondition = WarehouseStandards.defaultStorageConditionForCategory("HUNIAN"),
            sourceFund = "BNPB Pusat",
            itemCondition = "BAIK"
        ),
        PoskoLogisticCommodity(
            code = "LOG-OBAT",
            name = "Paket Obat Darurat & Kotak P3K",
            category = "MEDIS",
            unit = "Kotak",
            currentStock = 8, // < 10 -> STATUS KRITIS (MERAH)
            minThreshold = 10,
            expiryDateIso = "2026-12-10", // <= 30 hari -> FEFO Warning
            poskoCode = "POSKO-MM-001",
            updatedAtIso = nowIsoString(),
            warehouseZone = WarehouseStandards.ZONE_B_MEDIS,
            rackBinLocation = "RAK-B1-01",
            batchNumber = "BCH-2025-MD12",
            reorderPoint = 20,
            maxStockCapacity = 60,
            storageCondition = WarehouseStandards.defaultStorageConditionForCategory("MEDIS"),
            sourceFund = "APBD BPBD Mukomuko",
            itemCondition = "BAIK"
        ),
        PoskoLogisticCommodity(
            code = "LOG-AIR",
            name = "Air Bersih & Mineral Kemasan",
            category = "AIR_SANITASI",
            unit = "Galon",
            currentStock = 65,
            minThreshold = 10,
            expiryDateIso = "2027-08-20",
            poskoCode = "POSKO-MM-001",
            updatedAtIso = nowIsoString(),
            warehouseZone = WarehouseStandards.ZONE_D_AIR,
            rackBinLocation = "PALET-D1-01",
            batchNumber = "BCH-2026-AR08",
            reorderPoint = 35,
            maxStockCapacity = 150,
            storageCondition = WarehouseStandards.defaultStorageConditionForCategory("AIR_SANITASI"),
            sourceFund = "APBD BPBD Mukomuko",
            itemCondition = "BAIK"
        ),
        PoskoLogisticCommodity(
            code = "LOG-SELIMUT",
            name = "Selimut Wol & Matras Pengungsi",
            category = "HUNIAN",
            unit = "Set",
            currentStock = 18, // <= ROP 25 -> PERLU REORDER (Buffer Warning)
            minThreshold = 10,
            expiryDateIso = null,
            poskoCode = "POSKO-MM-001",
            updatedAtIso = nowIsoString(),
            warehouseZone = WarehouseStandards.ZONE_C_HUNIAN,
            rackBinLocation = "RAK-C2-04",
            batchNumber = "BCH-2026-SL03",
            reorderPoint = 25,
            maxStockCapacity = 100,
            storageCondition = WarehouseStandards.defaultStorageConditionForCategory("HUNIAN"),
            sourceFund = "Kemensos / Dinsos",
            itemCondition = "BAIK"
        ),
        PoskoLogisticCommodity(
            code = "LOG-HYGIENE",
            name = "Family Kit & Perlengkapan Bayi/Sanitasi",
            category = "AIR_SANITASI",
            unit = "Paket",
            currentStock = 28,
            minThreshold = 10,
            expiryDateIso = "2027-02-28",
            poskoCode = "POSKO-MM-001",
            updatedAtIso = nowIsoString(),
            warehouseZone = WarehouseStandards.ZONE_D_AIR,
            rackBinLocation = "RAK-D2-02",
            batchNumber = "BCH-2026-HY02",
            reorderPoint = 20,
            maxStockCapacity = 80,
            storageCondition = WarehouseStandards.defaultStorageConditionForCategory("AIR_SANITASI"),
            sourceFund = "BNPB Pusat",
            itemCondition = "BAIK"
        )
    )

    private fun defaultWarehouseMovementSeed(): List<WarehouseMovementRecord> {
        val now = nowIsoString()
        return listOf(
            WarehouseMovementRecord(
                movementId = "MOV-IN-261101",
                movementType = "INBOUND",
                commodityCode = "LOG-SEMBAKO",
                commodityName = "Paket Sembako & Pangan Keluarga",
                quantityDelta = 50,
                stockBefore = 0,
                stockAfter = 50,
                unit = "Paket",
                batchNumber = "BCH-2026-PG04",
                warehouseZone = WarehouseStandards.ZONE_A_PANGAN,
                rackBinLocation = "RAK-A1-01",
                sourceOrDestination = "APBD BPBD Mukomuko",
                referenceDocNo = "BAST-IN-2026-011",
                notes = "Penerimaan stok buffer pangan triwulan IV Gudang Utama BPBD",
                officerName = "Pengurus Barang BPBD",
                timestampIso = now
            ),
            WarehouseMovementRecord(
                movementId = "MOV-OUT-261102",
                movementType = "OUTBOUND_POSKO",
                commodityCode = "LOG-SEMBAKO",
                commodityName = "Paket Sembako & Pangan Keluarga",
                quantityDelta = -8,
                stockBefore = 50,
                stockAfter = 42,
                unit = "Paket",
                batchNumber = "BCH-2026-PG04",
                warehouseZone = WarehouseStandards.ZONE_A_PANGAN,
                rackBinLocation = "RAK-A1-01",
                sourceOrDestination = "POSKO-MM-002 • Posko Siaga Banjir Pasar Bantal (Teramang Jaya)",
                referenceDocNo = "SJ-MMK-2026-009",
                notes = "Droping tanggap darurat gelombang 1 ke Posko Teramang Jaya",
                officerName = "Operator Pusdalops",
                timestampIso = now
            )
        )
    }

    private fun defaultDistributionSeed(): List<NikAidDistributionRecord> = listOf(
        NikAidDistributionRecord(
            distributionId = "DIST-890112",
            recipientNik = "1706021503600004",
            recipientNoKk = "1706020101100001",
            recipientName = "Rahmat Hidayat",
            vulnerabilityGroup = "Lansia",
            commodityCode = "LOG-SEMBAKO",
            commodityName = "Paket Sembako & Pangan Keluarga",
            quantity = 1,
            unit = "Paket",
            poskoCode = "POSKO-MM-001",
            distributedByOfficer = "Petugas Posko Koto Jaya",
            timestampIso = nowIsoString(),
            isSyncedOfflineFirst = true,
            originRegionCode = "170602",
            originRegionLabel = "Kec. Kota Mukomuko, Kab. Mukomuko (170602)",
            isMukomukoNik = true
        )
    )

    companion object {
        private val emergencyDistributionSeq = java.util.concurrent.atomic.AtomicInteger(1)

        val EMERGENCY_URGENCY_PRESETS = listOf(
            "Korban kehilangan / tidak membawa e-KTP saat evakuasi",
            "Kondisi mendesak kebutuhan pangan / air bersih / medis awal",
            "Antrean pengungsi massal darurat (tindakan cepat)",
            "Lokasi terdampak gelap / listrik padam (scan tidak memadai)"
        )

        val UNREGISTERED_ITEM_SOURCE_PRESETS = listOf(
            "Belanja Mendesak Lapangan / BTT",
            "Bantuan Spontan Masyarakat / Donatur",
            "Dapur Umum / Stok Non-Register Posko",
            "Pinjam Pakai / Swadaya Desa Terdampak"
        )

        private const val PREFS_NAME = "sipagar_posko_logistics_offline_prefs"
        private const val KEY_POSKO_UNITS = "posko_refugee_units_json"
        private const val KEY_LOGISTIC_STOCKS = "posko_logistic_stocks_json"
        private const val KEY_DISTRIBUTION_LEDGER = "posko_nik_distribution_ledger_json"
        private const val KEY_WAREHOUSE_MOVEMENTS = "posko_warehouse_movement_ledger_json"
        private const val KEY_DALA_SNAPSHOT = "posko_dala_locked_snapshot_json"
        private const val KEY_DALA_SYNCED_POSKO_POINTS = "posko_dala_synced_map_points_json"
        private const val KEY_TRC_FOLLOW_UP_REQUESTS = "posko_trc_kalaksa_followup_requests_json"
        const val DALA_POSKO_ID_PREFIX = "posko_dala_"
        const val TRC_POSKO_ID_PREFIX = "posko_trc_"

        @Volatile
        private var INSTANCE: PoskoLogisticsRepository? = null

        fun getInstance(context: Context): PoskoLogisticsRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PoskoLogisticsRepository(
                    prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                    appContext = context.applicationContext
                ).also { INSTANCE = it }
            }
        }

        fun createForInMemoryTest(): PoskoLogisticsRepository {
            return PoskoLogisticsRepository(prefs = null)
        }

        fun resetForTesting() {
            synchronized(this) {
                INSTANCE = null
            }
        }
    }
}
