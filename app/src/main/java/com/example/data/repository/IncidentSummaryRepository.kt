package com.example.data.repository

import android.content.Context
import com.example.data.local.AppDatabase
import com.example.data.local.PoskoHealthSyncStatus
import com.example.data.local.TrcAssetDatabase
import com.example.data.local.TrcAssetStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Model data Single Source of Truth (SSOT) Ringkasan Insiden Bencana Kabupaten Mukomuko.
 * Mengkonsolidasikan data Posko, Pengungsi, Kelompok Rentan, Kerusakan Rumah DALA,
 * Distribusi Logistik, Kesiapan Aset TRC, dan Status Kesehatan Posko.
 */
data class IncidentSummaryData(
    // 1. Posko, Pengungsi & Kelompok Rentan (SSOT dinamis — 0 saat Clean Slate)
    val totalPengungsi: Int = 0,
    val totalPoskoAktif: Int = 0,
    val totalKelompokRentan: Int = 0,
    val balita: Int = 0,
    val lansia: Int = 0,
    val ibuHamil: Int = 0,
    val disabilitas: Int = 0,
    val primaryDistrict: String = "Kota Mukomuko",

    // 2. Kerusakan Fisik Rumah DALA (0 saat Clean Slate)
    val totalRumahRusak: Int = 0,
    val houseHeavyDamaged: Int = 0,
    val houseModerateDamaged: Int = 0,
    val houseLightDamaged: Int = 0,
    val estimatedLossIdr: Long = 0L,

    // 3. Logistik Tersalur (Distribusi NIK + Mutasi Gudang Outbound)
    val totalLogistikTersalur: Int = 0,

    // 4. Aset / Peralatan TRC (tabel trc_assets)
    val totalAsetTotal: Int = 0,
    val totalAsetSiap: Int = 0,
    val totalAsetDeploy: Int = 0,

    // 5. Kesehatan Posko & Status KLB
    val statusKlbRingkas: String = "NORMAL",
    val klbAlasanRingkas: String = "Terkendali",

    // 6. Shelter & Sanitasi
    val shelterOvercapacityCount: Int = 0,
    val shelterWaterCriticalCount: Int = 0,

    // 7. Metadata Transparansi Publik
    val dataSourceLabel: String = "SSOT Pusdalops-PB & DALA Mukomuko",
    val lastUpdatedIso: String = ""
)

/**
 * IncidentSummaryRepository — Penyedia Single Source of Truth (SSOT) untuk seluruh ringkasan
 * di layar Komando TRC & Kaji Cepat, Kapasitas Shelter, Kesehatan Posko, Rehabilitasi Rumah,
 * dan Transparansi Publik.
 *
 * Seluruh data dihitung dinamis dari Room & StateFlow yang sudah ada, tanpa dummy statis terpisah.
 */
class IncidentSummaryRepository private constructor(
    private val context: Context,
    private val trcRepo: TrcRapidAssessmentRepository,
    private val poskoRepo: PoskoLogisticsRepository,
    private val appDb: AppDatabase,
    private val trcAssetDb: TrcAssetDatabase
) {
    private val trcAssetDao = trcAssetDb.trcAssetDao()
    private val shelterFacilityDao = appDb.shelterFacilityDao()
    private val poskoHealthDao = appDb.poskoHealthDao()

    /**
     * Menghasilkan Flow reaktif agregat SSOT yang otomatis terupdate saat terjadi perubahan
     * pada kaji cepat insiden, data posko, mutasi logistik, inventaris aset TRC, fasilitas shelter,
     * atau laporan surveilans kesehatan posko.
     */
    fun observeSummary(): Flow<IncidentSummaryData> {
        val flowPart1 = combine(
            trcRepo.assessment,
            poskoRepo.poskoUnits,
            poskoRepo.distributionLedger
        ) { assessment, poskoUnits, distributions ->
            Triple(assessment, poskoUnits, distributions)
        }

        val flowPart2 = combine(
            poskoRepo.movementLedger,
            trcAssetDao.getAllAssetsFlow()
        ) { movements, assets ->
            Pair(movements, assets)
        }

        val flowPart3 = combine(
            shelterFacilityDao.observeAllFacilities(),
            poskoHealthDao.getAllHealthDailyFlow()
        ) { facilities, healthReports ->
            Pair(facilities, healthReports)
        }

        return combine(flowPart1, flowPart2, flowPart3) { (assessment, poskoUnits, distributions), (movements, assets), (facilities, healthReports) ->
            calculateSummary(
                assessment = assessment,
                poskoUnits = poskoUnits,
                distributions = distributions,
                movements = movements,
                assets = assets,
                facilities = facilities,
                healthReports = healthReports
            )
        }
    }

    /**
     * Snapshot sinkron untuk initialValue Compose State.
     */
    fun getSnapshot(): IncidentSummaryData {
        val assessment = trcRepo.assessment.value
        val poskoUnits = poskoRepo.poskoUnits.value
        val distributions = poskoRepo.distributionLedger.value
        val movements = poskoRepo.movementLedger.value
        return calculateSummary(
            assessment = assessment,
            poskoUnits = poskoUnits,
            distributions = distributions,
            movements = movements,
            assets = emptyList(),
            facilities = emptyList(),
            healthReports = emptyList()
        )
    }

    private fun calculateSummary(
        assessment: TrcRapidAssessmentState,
        poskoUnits: List<PoskoRefugeeUnit>,
        distributions: List<NikAidDistributionRecord>,
        movements: List<WarehouseMovementRecord>,
        assets: List<com.example.data.local.TrcAssetEntity>,
        facilities: List<com.example.data.local.ShelterFacilityEntity>,
        healthReports: List<com.example.data.local.ShelterHealthDailyEntity>
    ): IncidentSummaryData {
        // 1. Posko & Pengungsi (tanpa baseline dummy)
        val evacuees = if (assessment.totalEvacuees > 0) {
            assessment.totalEvacuees
        } else {
            poskoUnits.sumOf { it.totalJiwa }
        }

        val activePoskoCount = poskoUnits.count { it.totalJiwa > 0 }

        val rentanSum = assessment.totalVulnerable.takeIf { it > 0 }
            ?: (assessment.balita + assessment.lansia + assessment.ibuHamil + assessment.disabilitas).takeIf { it > 0 }
            ?: poskoUnits.sumOf { it.balita + it.lansia + it.ibuHamil + it.disabilitas }

        // 2. Rumah Rusak DALA (tanpa baseline dummy)
        val heavy = assessment.houseHeavy.coerceAtLeast(0)
        val moderate = assessment.houseModerate.coerceAtLeast(0)
        val light = assessment.houseLight.coerceAtLeast(0)
        val totalDamaged = heavy + moderate + light
        val loss = assessment.estimatedLossIdr.coerceAtLeast(0L)

        // 3. Logistik Tersalur (Distribusi NIK + Outbound movements)
        val distTotal = distributions.sumOf { it.quantity }
        val outboundTotal = movements
            .filter { it.quantityDelta < 0 || it.movementType.contains("OUT") || it.movementType.contains("DISTRIBUSI") }
            .sumOf { abs(it.quantityDelta) }
        val totalLogistik = distTotal + outboundTotal

        // 4. Aset / Peralatan TRC
        val totalAssets = assets.size
        val readyAssets = assets.count { it.status == TrcAssetStatus.READY }
        val deployAssets = assets.count { it.status == TrcAssetStatus.IN_USE }

        // 5. Status KLB Kesehatan Posko
        val now = System.currentTimeMillis()
        val oneDayAgo = now - (24L * 60L * 60L * 1000L)
        val reportsIn24h = healthReports.filter { it.timestamp in oneDayAgo..now }
        val totalKlbCases = reportsIn24h.sumOf { it.kasusDiare + it.kasusDemam + it.kasusIspa }
        val maxRefugeesInReports = reportsIn24h.maxOfOrNull { it.totalPengungsi } ?: evacuees
        val ratio = if (maxRefugeesInReports > 0) totalKlbCases.toDouble() / maxRefugeesInReports.toDouble() else 0.0

        val (klbStatus, klbAlasan) = when {
            totalKlbCases >= 3 || ratio > 0.05 -> {
                "WASPADA_KLB" to "Terdeteksi $totalKlbCases kasus Diare/Demam/ISPA dalam 24 jam"
            }
            else -> {
                "NORMAL" to "Terkendali ($totalKlbCases kasus dalam 24 jam)"
            }
        }

        // 6. Fasilitas Shelter & Sanitasi
        val overcapacity = if (facilities.isNotEmpty()) {
            facilities.count { it.currentOccupancy > it.capacityMax || it.overcapacityAlert }
        } else {
            poskoUnits.count { it.totalJiwa > 0 && (it.occupancyPercent >= 85 || it.totalJiwa > it.maxCapacity) }
        }

        val waterCritical = if (facilities.isNotEmpty()) {
            facilities.count { it.cleanWaterStatus != "CUKUP" }
        } else {
            0
        }

        val nowIso = SimpleDateFormat("yyyy-MM-dd HH:mm 'WIB'", Locale("id", "ID")).format(Date())

        return IncidentSummaryData(
            totalPengungsi = evacuees,
            totalPoskoAktif = activePoskoCount,
            totalKelompokRentan = rentanSum,
            balita = assessment.balita.takeIf { it > 0 } ?: poskoUnits.sumOf { it.balita },
            lansia = assessment.lansia.takeIf { it > 0 } ?: poskoUnits.sumOf { it.lansia },
            ibuHamil = assessment.ibuHamil.takeIf { it > 0 } ?: poskoUnits.sumOf { it.ibuHamil },
            disabilitas = assessment.disabilitas.takeIf { it > 0 } ?: poskoUnits.sumOf { it.disabilitas },
            primaryDistrict = assessment.district.ifBlank { "Kota Mukomuko" },
            totalRumahRusak = totalDamaged,
            houseHeavyDamaged = heavy,
            houseModerateDamaged = moderate,
            houseLightDamaged = light,
            estimatedLossIdr = loss,
            totalLogistikTersalur = totalLogistik,
            totalAsetTotal = totalAssets,
            totalAsetSiap = readyAssets,
            totalAsetDeploy = deployAssets,
            statusKlbRingkas = klbStatus,
            klbAlasanRingkas = klbAlasan,
            shelterOvercapacityCount = overcapacity,
            shelterWaterCriticalCount = waterCritical,
            dataSourceLabel = "SSOT Pusdalops-PB & DALA Mukomuko",
            lastUpdatedIso = nowIso
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: IncidentSummaryRepository? = null

        fun getInstance(context: Context): IncidentSummaryRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: IncidentSummaryRepository(
                    context = context.applicationContext,
                    trcRepo = TrcRapidAssessmentRepository.getInstance(context),
                    poskoRepo = PoskoLogisticsRepository.getInstance(context),
                    appDb = AppDatabase.getDatabase(context),
                    trcAssetDb = TrcAssetDatabase.getInstance(context)
                ).also { INSTANCE = it }
            }
        }
    }
}
